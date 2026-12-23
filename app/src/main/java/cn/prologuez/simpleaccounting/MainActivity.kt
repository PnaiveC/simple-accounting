package cn.prologuez.simpleaccounting

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import cn.prologuez.simpleaccounting.domain.ThemeMode
import cn.prologuez.simpleaccounting.ui.HomeScreen
import cn.prologuez.simpleaccounting.ui.theme.SimpleAccountingTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) Reminders(this).apply { if (enabled) schedule() }
        setContent {
            val container = (applicationContext as SimpleAccountingApp).container
            val themeMode by container.themeModeStore.themeMode.collectAsState(
                initial = ThemeMode.SYSTEM,
            )
            SimpleAccountingTheme(themeMode = themeMode) {
                HomeScreen()
            }
        }
    }
}
