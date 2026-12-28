package app.wristbreeze

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

sealed interface Tela {
    data object Carregando : Tela
    data object Login : Tela
    data class Escolha(val aparelhos: List<Aparelho>) : Tela
    data class Controle(val ar: Ar) : Tela
    data class Falha(val mensagem: Mensagem) : Tela
}

class ArViewModel(app: Application) : AndroidViewModel(app) {
    private val cliente = ClienteTcl(Cofre(app))
    private val fila = Mutex() // o cliente atende uma chamada por vez, na ordem dos toques

    var tela by mutableStateOf<Tela>(Tela.Carregando); private set
    var aviso by mutableStateOf<Mensagem?>(null); private set
    private val preferencias = app.getSharedPreferences("preferencias", Context.MODE_PRIVATE)
    /** De 0 (cores para o quarto escuro) a 100 (cores para ler de dia). */
    var brilho by mutableIntStateOf(preferencias.getInt("brilho", 0)); private set
    var ocupado by mutableStateOf(false); private set

    private class Pendente(val valor: Int, val ate: Long)
    private val pendentes = mutableMapOf<String, Pendente>()
    private var ultimo: Map<String, Double> = emptyMap()
    private var envioTemperatura: Job? = null
    private var conferencia: Job? = null
    private var ambiente: String? = null
    private var tipo = ""
    private var cadastroConferido = false

    /** Chamado ao abrir o app e, com ele aberto, a cada poucos segundos. */
    suspend fun atualizar() {
        if (tela is Tela.Login || tela is Tela.Escolha || ocupado) return
        try {
            if (!naFila { cliente.temLogin }) { tela = Tela.Login; return }
            val id = naFila { cliente.aparelhoId }
            if (id == null) procurarAparelhos() else {
                ambiente = naFila { cliente.ambiente }
                tipo = naFila { cliente.tipo }
                lerEstado(id)
                if (conferencia?.isActive != true) aviso = null
                conferirCadastro(id)
            }
        } catch (e: Exception) {
            falhou(e)
        }
    }

    /** Uma vez por abertura: o cômodo pode ter mudado de nome no TCL Home. */
    private suspend fun conferirCadastro(id: String) {
        if (cadastroConferido) return
        cadastroConferido = true
        try {
            val aparelho = naFila { cliente.aparelhos() }.firstOrNull { it.id == id } ?: return
            naFila { cliente.escolher(aparelho) }
            ambiente = aparelho.ambiente
            tipo = aparelho.tipo
            mostrar()
        } catch (e: ErroTcl) {
            cadastroConferido = false // o controle funciona sem isso; tenta na próxima atualização
        }
    }

    fun mudarBrilho(valor: Int) {
        brilho = valor.coerceIn(0, 100)
        preferencias.edit().putInt("brilho", brilho).apply()
    }

    fun tentarDeNovo() {
        tela = Tela.Carregando
        viewModelScope.launch { atualizar() }
    }

    fun entrar(email: String, senha: String) = comOcupado {
        naFila { cliente.entrar(email, senha) }
        procurarAparelhos()
    }

    fun escolher(aparelho: Aparelho) = comOcupado { abrir(aparelho) }

    fun sair() {
        envioTemperatura?.cancel(); conferencia?.cancel()
        pendentes.clear(); ultimo = emptyMap(); aviso = null
        viewModelScope.launch { naFila { cliente.sair() }; tela = Tela.Login }
    }

    fun ligarDesligar() {
        val ar = arAtual() ?: return
        enviar(mapOf("powerSwitch" to if (ar.ligado) 0 else 1))
    }

    /** Vários toques seguidos viram um envio só. */
    fun mudarTemperatura(passo: Int) {
        val ar = arAtual()?.takeIf { it.ligado } ?: return
        val nova = (ar.alvo + passo).coerceIn(ar.minimo, ar.maximo)
        if (nova == ar.alvo) return
        val mudancas = buildMap {
            put("targetTemperature", nova)
            if (ar.tem("targetFahrenheitTemp")) put("targetFahrenheitTemp", (nova * 9 / 5.0 + 32).roundToInt())
        }
        mostrarJa(mudancas)
        envioTemperatura?.cancel()
        envioTemperatura = viewModelScope.launch {
            delay(600)
            enviar(mudancas)
        }
    }

    fun mudarAltura(valor: Int) = mudarAleta("verticalDirection", "verticalSwitch", valor)
    fun mudarLado(valor: Int) = mudarAleta("horizontalDirection", "horizontalSwitch", valor)

    private fun mudarAleta(direcao: String, oscilar: String, valor: Int) {
        val ar = arAtual() ?: return
        enviar(buildMap {
            put(direcao, valor)
            if (ar.tem("verticalSwitch") && ar.tem("horizontalSwitch")) put(oscilar, if (valor < 8) 1 else 0)
        })
    }

    fun mudarModo(modo: Modo) {
        val ar = arAtual() ?: return
        enviar(ar.comandoModo(modo), setOf("workMode"))
    }

    fun mudarVelocidade(v: Velocidade) {
        val ar = arAtual() ?: return
        enviar(ar.comandoVelocidade(v), ar.confirmaVelocidade(v))
    }

    fun alternar(funcao: Funcao) {
        val ar = arAtual() ?: return
        enviar(ar.comandoFuncao(funcao, !ar.ativa(funcao)), setOf(funcao.campo))
    }

    private fun arAtual() = (tela as? Tela.Controle)?.ar

    /** [confirma]: campos que o ar precisa relatar; os outros são ajustes que ele pode corrigir sozinho. */
    private fun enviar(mudancas: Map<String, Int>, confirma: Set<String> = mudancas.keys) {
        aviso = null
        mostrarJa(mudancas)
        viewModelScope.launch {
            try {
                naFila { cliente.comandar(cliente.aparelhoId ?: return@naFila, mudancas) }
                conferir(mudancas.filterKeys(confirma::contains))
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                mudancas.keys.forEach(pendentes::remove)
                mostrar()
                falhou(e)
            }
        }
    }

    /** O envio pode dar certo e o ar estar fora da rede; só o "reported" confirma que ele obedeceu. */
    private fun conferir(mudancas: Map<String, Int>) {
        conferencia?.cancel()
        conferencia = viewModelScope.launch {
            repeat(4) {
                delay(2_000)
                val relatado = try {
                    lerEstado(naFila { cliente.aparelhoId } ?: return@launch)
                } catch (e: ErroTcl) {
                    return@repeat
                }
                if (mudancas.all { (campo, valor) -> relatado[campo]?.roundToInt() == valor }) return@launch
            }
            aviso = Mensagem(R.string.nao_confirmou)
        }
    }

    private fun mostrarJa(mudancas: Map<String, Int>) {
        val ate = SystemClock.elapsedRealtime() + 6_000
        mudancas.forEach { (campo, valor) -> pendentes[campo] = Pendente(valor, ate) }
        mostrar()
    }

    private fun mostrar() {
        val agora = SystemClock.elapsedRealtime()
        pendentes.values.removeAll { it.ate < agora }
        tela = Tela.Controle(Ar(ultimo + pendentes.mapValues { it.value.valor.toDouble() }, ambiente, tipo))
    }

    private suspend fun procurarAparelhos() {
        val lista = naFila { cliente.aparelhos() }
        when (lista.size) {
            0 -> tela = Tela.Falha(Mensagem(R.string.erro_nenhum_ar))
            1 -> abrir(lista[0])
            else -> tela = Tela.Escolha(lista)
        }
    }

    private suspend fun abrir(aparelho: Aparelho) {
        naFila { cliente.escolher(aparelho) }
        ambiente = aparelho.ambiente
        tipo = aparelho.tipo
        cadastroConferido = true
        tela = Tela.Carregando
        lerEstado(aparelho.id)
    }

    /** Atualiza a tela e devolve só o que o próprio aparelho relatou. */
    private suspend fun lerEstado(id: String): Map<String, Double> {
        val estado = naFila { cliente.estado(id) }
        val relatado = numeros(estado.optJSONObject("reported"))
        if ("powerSwitch" !in relatado) throw ErroTcl(R.string.erro_ar_mudo)
        ultimo = relatado + numeros(estado.optJSONObject("delta"))
        mostrar()
        return relatado
    }

    private fun numeros(o: JSONObject?): Map<String, Double> {
        if (o == null) return emptyMap()
        return o.keys().asSequence().mapNotNull { k -> (o.opt(k) as? Number)?.let { k to it.toDouble() } }.toMap()
    }

    private fun falhou(e: Exception) {
        if (e is CancellationException) throw e
        val texto = (e as? ErroTcl)?.mensagem ?: Mensagem(R.string.erro_resposta)
        when {
            e is ErroTcl && e.pedeLogin -> { aviso = texto; tela = Tela.Login }
            tela is Tela.Controle || tela is Tela.Login || tela is Tela.Escolha -> aviso = texto
            else -> tela = Tela.Falha(texto)
        }
    }

    private fun comOcupado(acao: suspend () -> Unit) {
        if (ocupado) return
        ocupado = true
        aviso = null
        viewModelScope.launch {
            try {
                acao()
            } catch (e: Exception) {
                falhou(e)
            } finally {
                ocupado = false
            }
        }
    }

    private suspend fun <T> naFila(acao: () -> T): T = fila.withLock { withContext(Dispatchers.IO) { acao() } }
}
