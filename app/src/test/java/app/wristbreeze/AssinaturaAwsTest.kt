package app.wristbreeze

import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AssinaturaAwsTest {
    /** Caso "get-vanilla" da suíte de testes publicada pela AWS. */
    @Test fun assinaturaConfereComExemploDaAws() {
        val h = AssinaturaAws.cabecalhos(
            "GET", "example.amazonaws.com", "/", "", ByteArray(0), "us-east-1", "service",
            "AKIDEXAMPLE", "wJalrXUtnFEMI/K7MDENG+bPxRfiCYEXAMPLEKEY", null, Date(1440938160000L),
        )
        assertEquals("20150830T123600Z", h["x-amz-date"])
        assertTrue(h["Authorization"], h["Authorization"]!!.endsWith(
            "5fa00fa31553b73ebf1942676e86291e8372ff2a2260956d9b8aae1d763fbf31"))
    }

    @Test fun topicoCodificado() =
        assertEquals("%24aws%2Fthings%2Fab%2Fshadow%2Fupdate", AssinaturaAws.codificar("\$aws/things/ab/shadow/update"))
}
