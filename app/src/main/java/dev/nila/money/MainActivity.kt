package dev.nila.money

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.luminance
import dev.nila.money.ui.NilaApp
import dev.nila.money.ui.NilaTheme
import dev.nila.money.ui.colors
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    private val model: MoneyModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NilaTheme(model.theme) {
                val dark = colors.background.luminance() < .5f
                SideEffect {
                    val bars = if (dark) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0x55000000)
                    enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
                }
                NilaApp(model)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        model.nav.refresh(LocalDate.now())
    }
}
