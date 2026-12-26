package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.app.configureAppCheck
import com.example.ui.JarvisApp
import com.example.ui.theme.JarvisTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Step 1: Configure Firebase App Check with launch intent BEFORE UI or ViewModel creation.
        configureAppCheck(this, intent)

        // Step 2: Edge-to-edge dark obsidian chrome.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.parseColor("#050A14")),
            navigationBarStyle = SystemBarStyle.dark(Color.parseColor("#050A14"))
        )

        setContent {
            JarvisTheme {
                JarvisApp()
            }
        }
    }
}
