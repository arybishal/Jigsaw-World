package com.jigsawworld.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.jigsawworld.app.navigation.JigsawWorldApp
import com.jigsawworld.app.ui.theme.JigsawWorldTheme

class MainActivity : ComponentActivity() {
    private val soundManager get() = (application as JigsawApplication).container.soundManager

    override fun onStart() {
        super.onStart()
        // Music/SFX only while the app is in the foreground.
        soundManager.onForeground()
    }

    override fun onStop() {
        soundManager.onBackground()
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JigsawWorldTheme {
                JigsawWorldApp()
            }
        }
    }
}
