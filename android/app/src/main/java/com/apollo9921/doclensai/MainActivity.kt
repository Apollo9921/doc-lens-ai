package com.apollo9921.doclensai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.apollo9921.doclensai.presentation.DocLensScreen
import com.apollo9921.doclensai.ui.theme.DocLensAITheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DocLensAITheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { _ ->
                    DocLensScreen()
                }
            }
        }
    }
}