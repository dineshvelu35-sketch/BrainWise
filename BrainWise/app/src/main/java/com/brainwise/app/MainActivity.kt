package com.brainwise.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.brainwise.app.ui.BrainWiseRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setOnExitAnimationListener { provider ->
            provider.view.animate()
                .alpha(0f).scaleX(1.15f).scaleY(1.15f).setDuration(350)
                .withEndAction { provider.remove() }
                .start()
        }
        enableEdgeToEdge()
        setContent { BrainWiseRoot() }
    }
}
