package com.apollo9921.doclensai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.apollo9921.doclensai.presentation.DocLensScreenRoute
import com.apollo9921.doclensai.ui.theme.DocLensAITheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DocLensAITheme {
                DocLensScreenRoute()
            }
        }
    }
}