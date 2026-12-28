package app.wristbreeze

import java.net.URLEncoder
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** Assinatura SigV4, exigida pela AWS, onde a TCL guarda o estado dos aparelhos. */
object AssinaturaAws {
    fun codificar(texto: String): String =
        URLEncoder.encode(texto, "UTF-8").replace("+", "%20").replace("*", "%2A").replace("%7E", "~")

    /** [caminho] já vem codificado, como vai na URL; a AWS assina ele codificado de novo. */
    fun cabecalhos(
        metodo: String, host: String, caminho: String, consulta: String, corpo: ByteArray,
        regiao: String, servico: String, chave: String, segredo: String, token: String?,
        agora: Date = Date(),
    ): Map<String, String> {
        val formato = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US)
        formato.timeZone = TimeZone.getTimeZone("UTC")
        val dataHora = formato.format(agora)
        val dia = dataHora.substring(0, 8)

        val assinados = sortedMapOf("host" to host, "x-amz-date" to dataHora)
        if (token != null) assinados["x-amz-security-token"] = token
        val nomes = assinados.keys.joinToString(";")
        val canonico = listOf(
            metodo,
            caminho.split("/").joinToString("/") { codificar(it) },
            consulta,
            assinados.entries.joinToString("") { "${it.key}:${it.value}\n" },
            nomes,
            hex(sha256(corpo)),
        ).joinToString("\n")

        val escopo = "$dia/$regiao/$servico/aws4_request"
        val paraAssinar = "AWS4-HMAC-SHA256\n$dataHora\n$escopo\n${hex(sha256(canonico.toByteArray()))}"
        var k = hmac("AWS4$segredo".toByteArray(), dia)
        for (parte in listOf(regiao, servico, "aws4_request")) k = hmac(k, parte)

        return assinados.filterKeys { it != "host" } + mapOf(
            "Authorization" to "AWS4-HMAC-SHA256 Credential=$chave/$escopo, SignedHeaders=$nomes, " +
                "Signature=${hex(hmac(k, paraAssinar))}"
        )
    }

    fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it) }
    private fun sha256(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b)
    private fun hmac(chave: ByteArray, texto: String): ByteArray =
        Mac.getInstance("HmacSHA256").run { init(SecretKeySpec(chave, algorithm)); doFinal(texto.toByteArray()) }
}
