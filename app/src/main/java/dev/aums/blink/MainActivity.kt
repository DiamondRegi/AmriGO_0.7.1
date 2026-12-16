package dev.aums.blink

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.aums.blink.ui.BlinkApp
import dev.aums.blink.ui.theme.BlinkTheme

/**
 * Single-activity host for AUMS Blink.
 *
 * Draws edge-to-edge from the start; inset handling lives in the Compose tree
 * (the Scaffold in [BlinkApp] applies the system bar and navigation bar insets).
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            BlinkTheme {
                BlinkApp()
            }
        }
    }
}
