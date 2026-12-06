package com.swadesh.trainer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.swadesh.trainer.ui.AppRoot
import com.swadesh.trainer.ui.AppViewModel
import com.swadesh.trainer.ui.theme.SwadeshTrainerTheme

/** Единственная активность приложения: весь интерфейс — Compose. */
class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels {
        viewModelFactory { initializer { AppViewModel(application) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SwadeshTrainerTheme {
                AppRoot(vm)
            }
        }
    }
}
