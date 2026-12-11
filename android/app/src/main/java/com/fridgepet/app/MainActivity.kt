package com.fridgepet.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fridgepet.app.ui.navigation.FridgeNavHost
import com.fridgepet.app.ui.theme.FridgePetTheme
import com.fridgepet.app.ui.viewmodel.FridgeViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as FridgePetApp
        val factory = FridgeViewModel.Factory(app.repository)

        setContent {
            FridgePetTheme {
                val vm: FridgeViewModel = viewModel(factory = factory)
                val state by vm.uiState.collectAsStateWithLifecycle()

                LaunchedEffect(state.petProfile.onboarded, state.petProfile.notificationHour, state.petProfile.notificationMinute) {
                    if (state.petProfile.onboarded) {
                        FridgePetApp.scheduleExactDailyAlarm(
                            this@MainActivity,
                            state.petProfile.notificationHour,
                            state.petProfile.notificationMinute,
                        )
                        FridgePetApp.scheduleDailyExpiryCheck(
                            this@MainActivity,
                            state.petProfile.notificationHour,
                            state.petProfile.notificationMinute,
                        )
                    }
                }

                FridgeNavHost(state = state, viewModel = vm)
            }
        }
    }
}
