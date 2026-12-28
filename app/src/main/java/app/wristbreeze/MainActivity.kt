package app.wristbreeze

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val vm: ArViewModel by viewModels()

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        Idioma.ler(base).configuracao()?.let(::applyOverrideConfiguration)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val idioma = Idioma.ler(this)
        setContent {
            AppDoAr(vm, idioma) {
                if (it != idioma) {
                    Idioma.gravar(this, it)
                    recreate() // refaz a tela, no mesmo lugar, com os textos do novo idioma
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    vm.atualizar()
                    delay(15_000)
                }
            }
        }
    }
}
