package com.brainwise.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.brainwise.app.ui.BrainWiseRoot
import com.brainwise.app.ui.MainViewModel

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        // Hold the splash until the saved theme is loaded, so the app never flashes another theme's colours.
        splash.setKeepOnScreenCondition { !vm.ready.value }
        splash.setOnExitAnimationListener { provider ->
            provider.view.animate()
                .alpha(0f).scaleX(1.15f).scaleY(1.15f).setDuration(350)
                .withEndAction { provider.remove() }
                .start()
        }
        enableEdgeToEdge()
        setContent { BrainWiseRoot(vm) }
    }
}
