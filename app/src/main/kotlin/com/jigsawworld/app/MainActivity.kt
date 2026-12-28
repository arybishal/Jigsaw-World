package com.jigsawworld.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.jigsawworld.app.navigation.JigsawWorldApp
import com.jigsawworld.app.ui.theme.JigsawWorldTheme

class MainActivity : ComponentActivity() {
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
