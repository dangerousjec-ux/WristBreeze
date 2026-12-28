package app.wristbreeze

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONObject

/** Guarda a sessão no relógio, cifrada por uma chave que não sai do Android Keystore. */
class Cofre(contexto: Context) {
    private val prefs = contexto.getSharedPreferences("sessao", Context.MODE_PRIVATE)

    fun ler(): JSONObject = try {
        val bruto = Base64.decode(prefs.getString("dados", null) ?: return JSONObject(), Base64.NO_WRAP)
        val cifra = Cipher.getInstance(TRANSFORMACAO)
        cifra.init(Cipher.DECRYPT_MODE, chave(), GCMParameterSpec(128, bruto, 0, 12))
        JSONObject(String(cifra.doFinal(bruto, 12, bruto.size - 12)))
    } catch (e: Exception) {
        JSONObject() // chave perdida ou dado corrompido: pede login de novo
    }

    fun gravar(dados: JSONObject) {
        val cifra = Cipher.getInstance(TRANSFORMACAO)
        cifra.init(Cipher.ENCRYPT_MODE, chave())
        val bruto = cifra.iv + cifra.doFinal(dados.toString().toByteArray())
        prefs.edit().putString("dados", Base64.encodeToString(bruto, Base64.NO_WRAP)).apply()
    }

    private fun chave(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build()
            )
            generateKey()
        }
    }

    private companion object {
        const val ALIAS = "sessao_tcl"
        const val TRANSFORMACAO = "AES/GCM/NoPadding"
    }
}
