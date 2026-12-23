package com.example.pomodoro.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.pomodoro.PomotimerApplication

/** [PomotimerApplication] を受け取って ViewModel を作るファクトリ。 */
inline fun <reified VM : ViewModel> appViewModelFactory(
    crossinline create: (PomotimerApplication) -> VM
): ViewModelProvider.Factory = viewModelFactory {
    initializer { create(this[APPLICATION_KEY] as PomotimerApplication) }
}
