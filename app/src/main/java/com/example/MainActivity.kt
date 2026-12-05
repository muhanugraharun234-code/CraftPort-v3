package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.example.ui.navigation.BedrockForgeApp
import com.example.ui.theme.BedrockForgeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before setContent or any Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            BedrockForgeTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    BedrockForgeApp()
                }
            }
        }
    }
}
