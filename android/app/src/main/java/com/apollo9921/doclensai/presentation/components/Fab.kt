package com.apollo9921.doclensai.presentation.components

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Face
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import com.apollo9921.doclensai.presentation.theme.White

@Composable
fun FABComponent() {
    FloatingActionButton(
        onClick = {  },
        shape = CircleShape,
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = White
    ) {
        Icon(
            imageVector = Icons.Default.Face,
            contentDescription = "Chat with AI"
        )
    }
}