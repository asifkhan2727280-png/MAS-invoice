package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.ui.MasAppRoot
import com.example.ui.theme.MasEngineeringTheme
import com.example.util.AppPreferences

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = AppPreferences(this)
        setContent {
            var isDarkTheme by remember { mutableStateOf(prefs.isDarkTheme()) }
            MasEngineeringTheme(darkTheme = isDarkTheme) {
                MasAppRoot(
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = { dark ->
                        isDarkTheme = dark
                        prefs.setDarkTheme(dark)
                    },
                )
            }
        }
    }
}
