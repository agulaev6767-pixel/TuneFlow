package com.example.tuneflow.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Orange = Color(0xFFFF6A00)

@Composable
fun TuneTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(
        primary = Orange, onPrimary = Color.Black,
        secondaryContainer = Color(0xFF3A2416), onSecondaryContainer = Orange,
        background = Color(0xFF121212), surface = Color(0xFF121212),
        surfaceContainer = Color(0xFF1B1B1B), surfaceVariant = Color(0xFF282828),
        onSurfaceVariant = Color(0xFFB3B3B3)
    ),
    content = content
)
