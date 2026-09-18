package cn.prologuez.simpleaccounting

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import cn.prologuez.simpleaccounting.domain.ThemeMode
import cn.prologuez.simpleaccounting.ui.HomeScreen
import cn.prologuez.simpleaccounting.ui.theme.SimpleAccountingTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        showStartupAnimation()
        lifecycleScope.launch {
            delay(STARTUP_LOADING_MILLIS)
            showHomeScreen()
        }
    }

    /**
     * 原生 XML 启动页比 Compose 首帧更快，能把 Android 12 的默认图标页尽早替换掉；
     * 动画持续到 [showHomeScreen] 接管，避免出现静止的空白等待。
     */
    private fun showStartupAnimation() {
        setContentView(R.layout.activity_splash)
        animateSplashText(
            view = findViewById<TextView>(R.id.splash_text_cn),
            distance = -18f,
            durationMillis = 760L,
            alphaFrom = 0.62f,
            alphaTo = 1f,
        )
        animateSplashText(
            view = findViewById<TextView>(R.id.splash_text_en),
            distance = 10f,
            durationMillis = 920L,
            alphaFrom = 0.42f,
            alphaTo = 0.8f,
        )
    }

    private fun animateSplashText(
        view: TextView,
        distance: Float,
        durationMillis: Long,
        alphaFrom: Float,
        alphaTo: Float,
    ) {
        ObjectAnimator.ofPropertyValuesHolder(
            view,
            PropertyValuesHolder.ofFloat(View.TRANSLATION_Y, 0f, distance),
            PropertyValuesHolder.ofFloat(View.ALPHA, alphaFrom, alphaTo),
        ).apply {
            duration = durationMillis
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = DecelerateInterpolator()
            start()
        }
    }

    private fun showHomeScreen() {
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

    private companion object {
        const val STARTUP_LOADING_MILLIS = 1_400L
    }
}
