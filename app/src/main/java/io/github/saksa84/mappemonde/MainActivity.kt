package io.github.saksa84.mappemonde

import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.saksa84.mappemonde.ui.QuizTheme
import io.github.saksa84.mappemonde.ui.MappemondeApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        volumeControlStream = AudioManager.STREAM_MUSIC
        // Fond sombre dans tous les écrans : icônes système claires, même en thème clair.
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        setContent { QuizTheme { MappemondeApp() } }
    }
}
