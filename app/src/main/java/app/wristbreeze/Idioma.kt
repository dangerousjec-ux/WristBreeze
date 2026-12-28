package app.wristbreeze

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import java.util.Locale

/** Para acrescentar um idioma: uma linha aqui e uma pasta res/values-xx com os textos. */
enum class Idioma(val codigo: String, @StringRes val nome: Int) {
    AUTOMATICO("", R.string.idioma_automatico),
    INGLES("en", R.string.idioma_en),
    PORTUGUES("pt", R.string.idioma_pt);

    /** Ajuste a aplicar na tela, ou null para seguir o relógio. */
    fun configuracao(): Configuration? =
        if (this == AUTOMATICO) null else Configuration().apply { setLocale(Locale.forLanguageTag(codigo)) }

    companion object {
        private fun preferencias(contexto: Context) = contexto.getSharedPreferences("preferencias", Context.MODE_PRIVATE)

        fun ler(contexto: Context): Idioma =
            preferencias(contexto).getString("idioma", "").let { codigo -> entries.firstOrNull { it.codigo == codigo } ?: AUTOMATICO }

        fun gravar(contexto: Context, idioma: Idioma) =
            preferencias(contexto).edit().putString("idioma", idioma.codigo).apply()
    }
}
