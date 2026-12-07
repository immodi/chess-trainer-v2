package com.immodi.chesstrainer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.immodi.chesstrainer.ui.theme.ChessTrainerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as ChessTrainerApp).container
        setContent {
            ChessTrainerTheme {
                ChessTrainerRoot(container)
            }
        }
    }
}
