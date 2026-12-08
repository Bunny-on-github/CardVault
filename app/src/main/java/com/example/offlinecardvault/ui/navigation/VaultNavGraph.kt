package com.example.offlinecardvault.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.offlinecardvault.AppContainer
import com.example.offlinecardvault.security.VaultLockStatus
import com.example.offlinecardvault.ui.auth.AuthScreen
import com.example.offlinecardvault.ui.auth.AuthViewModel
import com.example.offlinecardvault.ui.details.CardDetailsScreen
import com.example.offlinecardvault.ui.editor.AddEditCardScreen
import com.example.offlinecardvault.ui.settings.SettingsScreen
import com.example.offlinecardvault.ui.settings.SettingsViewModel
import com.example.offlinecardvault.ui.stack.CardStackScreen
import com.example.offlinecardvault.ui.stack.CardStackViewModel

object VaultRoutes {
    const val CARD_STACK = "card_stack"
    const val CARD_DETAILS = "card_details/{cardId}"
    const val ADD_CARD = "add_card"
    const val EDIT_CARD = "edit_card/{cardId}"
    const val SETTINGS = "settings"

    fun cardDetails(cardId: Long) = "card_details/$cardId"
    fun editCard(cardId: Long) = "edit_card/$cardId"
}

@Composable
fun VaultAppRoot(container: AppContainer) {
    val lockStatus by container.sessionManager.lockStatus.collectAsState()

    val authViewModel = remember(container) {
        AuthViewModel(
            authManager = container.authManager,
            sessionManager = container.sessionManager,
            repository = container.cardRepository,
            isBiometricHardwareReady = container.isBiometricAvailable,
            soundEffects = container.soundEffects
        )
    }

    if (lockStatus != VaultLockStatus.UNLOCKED) {
        AuthScreen(viewModel = authViewModel)
    } else {
        UnlockedVaultNavHost(container = container)
    }
}

@Composable
private fun UnlockedVaultNavHost(container: AppContainer) {
    val navController = rememberNavController()
    val cardStackViewModel = remember(container) {
        CardStackViewModel(
            repository = container.cardRepository,
            sessionManager = container.sessionManager
        )
    }
    val settingsViewModel = remember(container) {
        SettingsViewModel(
            authManager = container.authManager,
            sessionManager = container.sessionManager,
            repository = container.cardRepository,
            hardwareKeyWrapper = container.cryptoManager,
            isBiometricHardwareReady = container.isBiometricAvailable,
            soundEffects = container.soundEffects
        )
    }

    NavHost(
        navController = navController,
        startDestination = VaultRoutes.CARD_STACK
    ) {
        composable(VaultRoutes.CARD_STACK) {
            CardStackScreen(
                viewModel = cardStackViewModel,
                soundEffects = container.soundEffects,
                onCardSelected = { cardId ->
                    navController.navigate(VaultRoutes.cardDetails(cardId))
                },
                onAddCardClick = {
                    navController.navigate(VaultRoutes.ADD_CARD)
                },
                onSettingsClick = {
                    navController.navigate(VaultRoutes.SETTINGS)
                }
            )
        }

        composable(
            route = VaultRoutes.CARD_DETAILS,
            arguments = listOf(navArgument("cardId") { type = NavType.LongType })
        ) { entry ->
            val cardId = entry.arguments?.getLong("cardId") ?: 0L
            CardDetailsScreen(
                cardId = cardId,
                repository = container.cardRepository,
                onBack = { navController.popBackStack() },
                onEdit = { id -> navController.navigate(VaultRoutes.editCard(id)) }
            )
        }

        composable(VaultRoutes.ADD_CARD) {
            AddEditCardScreen(
                editCardId = null,
                repository = container.cardRepository,
                onBack = { navController.popBackStack() },
                onSaved = {
                    cardStackViewModel.setActiveIndex(0)
                    navController.popBackStack()
                }
            )
        }

        composable(
            route = VaultRoutes.EDIT_CARD,
            arguments = listOf(navArgument("cardId") { type = NavType.LongType })
        ) { entry ->
            val cardId = entry.arguments?.getLong("cardId") ?: 0L
            AddEditCardScreen(
                editCardId = cardId,
                repository = container.cardRepository,
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() }
            )
        }

        composable(VaultRoutes.SETTINGS) {
            SettingsScreen(
                viewModel = settingsViewModel,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
