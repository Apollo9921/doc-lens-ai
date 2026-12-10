package com.apollo9921.doclensai.presentation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.navigation.compose.rememberNavController
import com.apollo9921.doclensai.presentation.navigation.NavigationHost
import com.apollo9921.doclensai.presentation.theme.DocLensAITheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DocLensAITheme {
                NavigationHost(rememberNavController())
            }
        }
    }
}