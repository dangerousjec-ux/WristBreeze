package app.wristbreeze

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import kotlin.math.roundToInt

enum class Modo(val valor: Int, @StringRes val nome: Int, @DrawableRes val icone: Int) {
    FRIO(1, R.string.modo_frio, R.drawable.ic_frio),
    QUENTE(4, R.string.modo_quente, R.drawable.ic_quente),
    DESUMIDIFICAR(2, R.string.modo_desumidificar, R.drawable.ic_desumidificar),
    VENTILAR(3, R.string.modo_ventilar, R.drawable.ic_ventilar),
    AUTOMATICO(0, R.string.modo_automatico, R.drawable.ic_automatico),
}

/** [nivel] é o "windSpeed" enviado; [marcha], o "windSpeed7Gear" dos modelos com sete marchas. */
enum class Velocidade(@StringRes val nome: Int, val nivel: Int, val marcha: Int?) {
    AUTOMATICA(R.string.vel_automatica, 0, 0),
    SILENCIOSA(R.string.vel_silenciosa, 2, null),
    BAIXA(R.string.vel_baixa, 2, 1),
    MEDIA_BAIXA(R.string.vel_media_baixa, 3, 2),
    MEDIA(R.string.vel_media, 4, 3),
    MEDIA_ALTA(R.string.vel_media_alta, 5, 4),
    ALTA(R.string.vel_alta, 6, 5),
    MUITO_ALTA(R.string.vel_muito_alta, 6, 6),
    TURBO(R.string.vel_turbo, 6, 7),
}

/** Funções de ligar e desligar da lista "Mais". */
enum class Funcao(val campo: String, @StringRes val nome: Int) {
    VENTO_SUAVE("softWind", R.string.vento_suave),
    ECO("ECO", R.string.eco),
    REPOUSO("sleep", R.string.repouso),
    SAUDE("healthy", R.string.saude),
    SECAGEM("antiMoldew", R.string.secagem),
}

/**
 * O TCL Home guarda em inglês os cômodos da lista dele ("Bedroom"), mesmo com o celular em outro idioma.
 * Devolve null para nomes digitados pela pessoa, que aparecem como ela escreveu.
 */
@StringRes
fun comodoConhecido(nome: String): Int? = when (nome.lowercase().filter { it in 'a'..'z' }) {
    "bedroom" -> R.string.comodo_quarto
    "masterbedroom", "mainbedroom" -> R.string.comodo_quarto_casal
    "guestroom", "guestbedroom" -> R.string.comodo_quarto_hospedes
    "kidsroom", "childrensroom", "childrenroom", "childroom", "kidroom" -> R.string.comodo_quarto_criancas
    "livingroom" -> R.string.comodo_sala
    "diningroom" -> R.string.comodo_sala_jantar
    "kitchen" -> R.string.comodo_cozinha
    "office", "study", "studyroom" -> R.string.comodo_escritorio
    "bathroom" -> R.string.comodo_banheiro
    "balcony" -> R.string.comodo_varanda
    else -> null
}

/** Situação do ar, já somada aos comandos que ainda estão a caminho. */
data class Ar(val valores: Map<String, Double>, val ambiente: String? = null, val tipo: String = "") {
    private fun num(campo: String) = valores[campo]?.roundToInt()
    fun tem(campo: String) = campo in valores
    val ligado get() = num("powerSwitch") == 1
    val alvo get() = num("targetTemperature") ?: 24
    val temperatura get() = num("currentTemperature")
    val minimo get() = num("lowerTemperatureLimit")?.takeIf { it in 10..30 } ?: 16
    val maximo get() = num("upperTemperatureLimit")?.takeIf { it in 20..40 } ?: 31
    val altura get() = num("verticalDirection")
    val lado get() = num("horizontalDirection")

    /** Portáteis e de janela numeram modos e velocidades de outro jeito; neles o app não mostra essas listas. */
    private val numeracaoPadrao get() = listOf("PORTABLE", "WINDOW").none { it in tipo.uppercase() }

    val trocaModo get() = numeracaoPadrao && tem("workMode")
    val modo get() = if (trocaModo) Modo.entries.firstOrNull { it.valor == num("workMode") } else null

    private val seteMarchas get() = tem("windSpeed7Gear")
    val velocidades: List<Velocidade> get() = when {
        !numeracaoPadrao -> emptyList()
        seteMarchas -> Velocidade.entries.filter { it.marcha != null }
        tem("windSpeed") && (tem("turbo") || tem("silenceSwitch")) -> Velocidade.entries.filter {
            when (it) {
                Velocidade.TURBO -> tem("turbo")
                Velocidade.SILENCIOSA -> tem("silenceSwitch")
                else -> it != Velocidade.MUITO_ALTA
            }
        }
        else -> emptyList()
    }
    val velocidade: Velocidade? get() = when {
        seteMarchas -> if (num("windSpeedAutoSwitch") == 1) Velocidade.AUTOMATICA
            else Velocidade.entries.firstOrNull { it.marcha == num("windSpeed7Gear") }
        num("turbo") == 1 -> Velocidade.TURBO
        num("silenceSwitch") == 1 -> Velocidade.SILENCIOSA
        else -> velocidades.firstOrNull { it != Velocidade.SILENCIOSA && it.nivel == num("windSpeed") }
    }

    val funcoes get() = Funcao.entries.filter { tem(it.campo) }
    fun ativa(funcao: Funcao) = (num(funcao.campo) ?: 0) > 0

    // ---- comandos: só levam campos que o próprio ar informou ter ----

    /** Como no TCL Home, trocar de modo desliga turbo e eco e devolve o vento ao automático. */
    fun comandoModo(modo: Modo): Map<String, Int> {
        val seco = modo == Modo.DESUMIDIFICAR
        return mapOf("workMode" to modo.valor) + existentes(
            "turbo" to 0, "silenceSwitch" to 0, "ECO" to 0, "eightAddHot" to 0,
            "windSpeed" to if (seco) 2 else 0,
            "windSpeed7Gear" to if (seco) 2 else 0, "windSpeedAutoSwitch" to if (seco) 0 else 1,
        )
    }

    fun comandoVelocidade(v: Velocidade): Map<String, Int> =
        if (seteMarchas) existentes(
            "windSpeed7Gear" to (v.marcha ?: 0), "windSpeedAutoSwitch" to if (v == Velocidade.AUTOMATICA) 1 else 0,
        ) else existentes(
            "windSpeed" to v.nivel, "highTemperatureWind" to 0,
            "turbo" to if (v == Velocidade.TURBO) 1 else 0, "silenceSwitch" to if (v == Velocidade.SILENCIOSA) 1 else 0,
        )

    fun confirmaVelocidade(v: Velocidade): Set<String> = setOf(
        when {
            seteMarchas -> if (v == Velocidade.AUTOMATICA && tem("windSpeedAutoSwitch")) "windSpeedAutoSwitch" else "windSpeed7Gear"
            v == Velocidade.TURBO -> "turbo"
            v == Velocidade.SILENCIOSA -> "silenceSwitch"
            else -> "windSpeed"
        }
    )

    fun comandoFuncao(funcao: Funcao, ligar: Boolean): Map<String, Int> =
        mapOf(funcao.campo to if (ligar) 1 else 0) +
            if (funcao == Funcao.ECO && ligar) existentes("turbo" to 0, "silenceSwitch" to 0, "highTemperatureWind" to 0, "windSpeed" to 0)
            else emptyMap()

    private fun existentes(vararg campos: Pair<String, Int>) = campos.filter { tem(it.first) }.toMap()
}
