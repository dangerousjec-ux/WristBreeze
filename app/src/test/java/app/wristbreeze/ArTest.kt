package app.wristbreeze

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArTest {
    private fun ar(vararg v: Pair<String, Int>, tipo: String = "Split AC") = Ar(v.associate { it.first to it.second.toDouble() }, tipo = tipo)
    private val split = ar("workMode" to 1, "windSpeed" to 0, "turbo" to 0, "silenceSwitch" to 0, "ECO" to 1)
    private val marchas = ar("workMode" to 1, "windSpeed7Gear" to 0, "windSpeedAutoSwitch" to 1)

    /** Cada velocidade enviada precisa voltar como a mesma velocidade quando o ar a relata. */
    @Test fun velocidadesVaoEVoltam() = listOf(split, marchas).forEach { a ->
        a.velocidades.forEach { v ->
            val depois = a.copy(valores = a.valores + a.comandoVelocidade(v).mapValues { it.value.toDouble() })
            assertEquals(v, depois.velocidade)
        }
    }

    @Test fun modoSoMandaCamposQueOArTem() {
        assertEquals(mapOf("workMode" to 4), ar("workMode" to 1).comandoModo(Modo.QUENTE))
        assertEquals(setOf("workMode", "windSpeed", "turbo", "silenceSwitch", "ECO"), split.comandoModo(Modo.FRIO).keys)
    }

    @Test fun portatilNaoMostraListasIncertas() {
        val p = ar("workMode" to 1, "windSpeed" to 1, "turbo" to 0, tipo = "Portable AC")
        assertTrue(!p.trocaModo && p.velocidades.isEmpty())
    }

    @Test fun traduzSoOsComodosDaTcl() {
        assertEquals(R.string.comodo_quarto, comodoConhecido("Bedroom"))
        assertEquals(R.string.comodo_sala, comodoConhecido("living_room"))
        listOf("Quarto", "Quarto da Ana", "Bedroom 2º andar").forEach { assertEquals(null, comodoConhecido(it)) }
    }
}
