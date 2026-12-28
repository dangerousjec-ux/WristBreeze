package app.wristbreeze

import android.util.Base64
import androidx.annotation.StringRes
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/** Texto traduzível, resolvido só na hora de mostrar. */
class Mensagem(@StringRes val id: Int, vararg val dados: Any)

/** Erro com mensagem pronta para mostrar na tela. */
class ErroTcl(val mensagem: Mensagem, val pedeLogin: Boolean = false) : Exception() {
    constructor(@StringRes id: Int, vararg dados: Any) : this(Mensagem(id, *dados))
}

/** [nome] é null quando a TCL não informa nenhum; [ambiente] é o cômodo escolhido no TCL Home. */
data class Aparelho(val id: String, val nome: String?, val ambiente: String?, val tipo: String)

/**
 * Fala com a nuvem da TCL como o app TCL Home. A TCL não publica documentação; o protocolo segue
 * https://github.com/nemesa/ha-tcl-home-unofficial-integration (licença MIT, © 2025 András Nemes).
 * Os métodos bloqueiam: chamar fora da thread principal, um por vez.
 */
class ClienteTcl(private val cofre: Cofre) {
    private val sessao: JSONObject by lazy { cofre.ler() }

    val temLogin get() = sessao.has("usuario")
    val aparelhoId: String? get() = sessao.optString("aparelho").ifEmpty { null }
    val ambiente: String? get() = sessao.optString("ambiente").ifEmpty { null }
    val tipo: String get() = sessao.optString("tipo")

    fun entrar(email: String, senha: String) {
        limpar()
        sessao.put("usuario", email.trim()).put("senhaMd5", md5(senha))
        try {
            autenticar()
        } catch (e: Exception) {
            limpar()
            throw e
        }
    }

    fun sair() = limpar()

    fun escolher(aparelho: Aparelho) {
        sessao.put("ambiente", aparelho.ambiente ?: "").put("tipo", aparelho.tipo)
        salvar("aparelho", aparelho.id)
    }

    fun aparelhos(): List<Aparelho> {
        val token = tokens().getString("saasToken")
        val hora = System.currentTimeMillis().toString()
        val nonce = UUID.randomUUID().toString().replace("-", "").take(16)
        val resposta = enviarJson(
            urls().getString("device_url") + "/v3/user/get_things", JSONObject(),
            mapOf(
                "platform" to "android", "appversion" to "5.4.1", "thomeversion" to "4.8.1",
                "accesstoken" to token, "accept-language" to "en",
                "timestamp" to hora, "nonce" to nonce, "sign" to md5(hora + nonce + token),
            ),
        )
        val lista = resposta.optJSONArray("data") ?: JSONArray()
        val todos = (0 until lista.length()).map { lista.getJSONObject(it) }
        return todos
            .filter { (it.optString("category") + " " + it.optString("deviceType")).uppercase().split(" ", "-").contains("AC") }
            .ifEmpty { todos }
            .map {
                val comodo = comodo(it)
                Aparelho(
                    it.getString("deviceId"), it.textoOu("nickName") ?: comodo ?: it.textoOu("deviceName"),
                    comodo, it.optString("deviceType"),
                )
            }
    }

    private fun comodo(aparelho: JSONObject): String? = aparelho.textoOu("room") ?: aparelho.optJSONArray("labels")?.let { l ->
        (0 until l.length()).mapNotNull { l.optJSONObject(it) }
            .firstOrNull { it.optString("labelKey") == "room" }?.textoOu("labelValue")
    }

    /** Devolve o bloco "state" do aparelho, com "reported" e, se houver pendência, "delta". */
    fun estado(id: String): JSONObject =
        JSONObject(iot("GET", "/things/${AssinaturaAws.codificar(id)}/shadow", "", null))
            .optJSONObject("state") ?: JSONObject()

    fun comandar(id: String, mudancas: Map<String, Int>) {
        val corpo = JSONObject()
            .put("state", JSONObject().put("desired", JSONObject(mudancas)))
            .put("clientToken", "mobile_${System.currentTimeMillis() / 1000}")
        val topico = AssinaturaAws.codificar("\$aws/things/$id/shadow/update")
        iot("POST", "/topics/$topico", "qos=1", corpo.toString())
    }

    // ---- sessão: cada etapa reaproveita o que está guardado até vencer ----

    private fun autenticar(): JSONObject {
        val r = enviarJson(
            TESTE.ifEmpty { "https://pa.account.tcl.com" } + "/account/login?clientId=54148614",
            JSONObject()
                .put("equipment", 2).put("password", sessao.getString("senhaMd5")).put("osType", 1)
                .put("username", sessao.getString("usuario")).put("clientVersion", "4.8.1")
                .put("osVersion", "6.0").put("deviceModel", "AndroidAndroid SDK built for x86")
                .put("captchaRule", 2).put("channel", "app"),
            mapOf("th_platform" to "android", "th_version" to "4.8.1", "th_appbulid" to "830"),
        )
        if (r.optInt("status") != 1) {
            throw ErroTcl(Mensagem(R.string.erro_login, r.opt("status")?.toString() ?: "?"), pedeLogin = true)
        }
        listOf("urls", "tokens", "aws").forEach(sessao::remove)
        val login = JSONObject()
            .put("token", r.getString("token"))
            .put("username", r.getJSONObject("user").getString("username"))
        salvar("login", login)
        return login
    }

    private fun login(): JSONObject =
        sessao.optJSONObject("login")?.takeIf { !venceu(it.getString("token"), "exp") } ?: autenticar()

    private fun urls(): JSONObject = sessao.optJSONObject("urls") ?: run {
        val l = login()
        enviarJson(
            TESTE.ifEmpty { "https://prod-center.aws.tcljd.com" } + "/v3/global/cloud_url_get",
            JSONObject().put("ssoId", l.getString("username")).put("ssoToken", l.getString("token")),
        ).dados().also { salvar("urls", it) }
    }

    private fun tokens(): JSONObject {
        sessao.optJSONObject("tokens")?.let {
            if (!venceu(it.getString("saasToken"), "expiredDate") && !venceu(it.getString("cognitoToken"), "exp")) return it
        }
        val l = login()
        return enviarJson(
            urls().getString("cloud_url") + "/v3/auth/refresh_tokens",
            JSONObject().put("userId", l.getString("username")).put("ssoToken", l.getString("token"))
                .put("appId", "wx6e1af3fa84fbe523"),
        ).dados().also { salvar("tokens", it) }
    }

    private fun credenciais(): JSONObject {
        sessao.optJSONObject("aws")?.let { if (it.getDouble("Expiration") > agora() + FOLGA) return it }
        val token = tokens().getString("cognitoToken")
        val r = enviarJson(
            TESTE.ifEmpty { "https://cognito-identity.${regiao()}.amazonaws.com" } + "/",
            JSONObject().put("IdentityId", jwt(token).getString("sub"))
                .put("Logins", JSONObject().put("cognito-identity.amazonaws.com", token)),
            mapOf("X-Amz-Target" to "AWSCognitoIdentityService.GetCredentialsForIdentity"),
            "application/x-amz-json-1.1",
        )
        return r.getJSONObject("Credentials").also { salvar("aws", it) }
    }

    private fun regiao() = urls().getString("cloud_region")

    private fun iot(metodo: String, caminho: String, consulta: String, corpo: String?): String {
        fun tentar(): Resposta {
            val c = credenciais()
            val base = TESTE.ifEmpty { "https://data-ats.iot.${regiao()}.amazonaws.com" }
            val url = URL(base + caminho + if (consulta.isEmpty()) "" else "?$consulta")
            val host = if (url.port == -1) url.host else "${url.host}:${url.port}"
            val bytes = corpo?.toByteArray()
            return http(
                url, metodo, bytes,
                AssinaturaAws.cabecalhos(
                    metodo, host, caminho, consulta, bytes ?: ByteArray(0), regiao(), "iotdata",
                    c.getString("AccessKeyId"), c.getString("SecretKey"), c.getString("SessionToken"),
                ),
            )
        }
        var r = tentar()
        if (r.codigo == 401 || r.codigo == 403) { // acesso temporário recusado: renova uma vez
            sessao.remove("aws"); sessao.remove("tokens")
            r = tentar()
        }
        if (r.codigo == 403) throw ErroTcl(R.string.erro_permissao)
        if (r.codigo == 404) throw ErroTcl(R.string.erro_sem_estado)
        if (r.codigo !in 200..299) throw ErroTcl(R.string.erro_codigo, r.codigo)
        return r.texto
    }

    // ---- utilidades ----

    private fun enviarJson(
        url: String, corpo: JSONObject, extras: Map<String, String> = emptyMap(),
        tipo: String = "application/json; charset=UTF-8",
    ): JSONObject {
        val r = http(URL(url), "POST", corpo.toString().toByteArray(), mapOf("user-agent" to "Android", "content-type" to tipo) + extras)
        if (r.codigo != 200) throw ErroTcl(R.string.erro_codigo, r.codigo)
        return JSONObject(r.texto)
    }

    private class Resposta(val codigo: Int, val texto: String)

    private fun http(url: URL, metodo: String, corpo: ByteArray?, cabecalhos: Map<String, String>): Resposta {
        val c = url.openConnection() as HttpURLConnection
        try {
            c.requestMethod = metodo
            c.connectTimeout = 15_000
            c.readTimeout = 15_000
            cabecalhos.forEach(c::setRequestProperty)
            if (corpo != null) {
                c.doOutput = true
                if ("content-type" !in cabecalhos) c.setRequestProperty("content-type", "application/octet-stream")
                c.outputStream.use { it.write(corpo) }
            }
            val codigo = c.responseCode
            val fluxo = if (codigo < 400) c.inputStream else c.errorStream
            return Resposta(codigo, fluxo?.bufferedReader()?.use { it.readText() } ?: "")
        } catch (e: IOException) {
            throw ErroTcl(R.string.erro_conexao)
        } finally {
            c.disconnect()
        }
    }

    private fun JSONObject.dados(): JSONObject =
        optJSONObject("data") ?: throw ErroTcl(R.string.erro_resposta)

    private fun JSONObject.textoOu(campo: String): String? =
        if (isNull(campo)) null else optString(campo).ifBlank { null }

    private fun salvar(campo: String, valor: Any) {
        sessao.put(campo, valor)
        cofre.gravar(sessao)
    }

    private fun limpar() {
        sessao.keys().asSequence().toList().forEach(sessao::remove)
        cofre.gravar(sessao)
    }

    private fun agora() = System.currentTimeMillis() / 1000.0

    private fun jwt(token: String) =
        JSONObject(String(Base64.decode(token.split(".")[1], Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)))

    private fun venceu(token: String, campo: String): Boolean {
        val validade = jwt(token).optDouble(campo, 0.0)
        val segundos = if (validade > 1e11) validade / 1000 else validade
        return segundos < agora() + FOLGA
    }

    private fun md5(texto: String) = AssinaturaAws.hex(MessageDigest.getInstance("MD5").digest(texto.toByteArray()))

    private companion object {
        val TESTE = BuildConfig.SERVIDOR_TESTE
        const val FOLGA = 60
    }
}
