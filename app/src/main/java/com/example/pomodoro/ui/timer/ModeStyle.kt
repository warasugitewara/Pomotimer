package com.example.pomodoro.ui.timer

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import com.example.pomodoro.model.SessionMode

internal val SessionMode.label: String
    get() = when (this) {
        SessionMode.WORK       -> "FOCUS"
        SessionMode.BREAK      -> "BREAK"
        SessionMode.LONG_BREAK -> "LONG BREAK"
    }

internal val SessionMode.color: Color
    @Composable @ReadOnlyComposable
    get() = when (this) {
        SessionMode.WORK       -> MaterialTheme.colorScheme.primary
        SessionMode.BREAK      -> MaterialTheme.colorScheme.secondary
        SessionMode.LONG_BREAK -> MaterialTheme.colorScheme.tertiary
    }
