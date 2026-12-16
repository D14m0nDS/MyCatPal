package com.mycatpal.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.mycatpal.app.ui.navigation.AppNavHost
import com.mycatpal.app.ui.theme.MyCatPalTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyCatPalTheme {
                AppNavHost()
            }
        }
    }
}
