package com.swadesh.trainer.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Переключение корневых экранов приложения по состоянию модели. */
@Composable
fun AppRoot(vm: AppViewModel) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        when (vm.screen) {
            Screen.Languages -> LanguageScreen(vm)
            Screen.Quiz -> QuizScreen(vm)
            Screen.Result -> ResultScreen(vm)
            Screen.History -> HistoryScreen(vm)
        }
    }
}
