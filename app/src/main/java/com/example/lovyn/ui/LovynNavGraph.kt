package com.example.lovyn.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.lovyn.ui.screens.*

@Composable
fun LovynNavGraph(navController: NavHostController) {
    val homeViewModel: HomeViewModel = viewModel()
    val chatViewModel: ChatViewModel = viewModel()

    NavHost(
        navController = navController,
        startDestination = "home"
    ) {
        composable("home") {
            HomeScreen(homeViewModel = homeViewModel)
        }
        composable("map") {
            val status by homeViewModel.partnerStatus.collectAsState()
            MapScreen(partnerLatLng = status)
        }
        composable(
            route = "chat",
            enterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(250)
                )
            },
            exitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(250)
                )
            },
            popEnterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(250)
                )
            },
            popExitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(250)
                )
            }
        ) {
            ChatScreen(
                viewModel = chatViewModel,
                onImageClick = { messageId ->
                    navController.navigate("gallery/$messageId")
                }
            )
        }
        composable(
            route = "gallery/{messageId}",
            arguments = listOf(navArgument("messageId") { type = NavType.StringType })
        ) { backStackEntry ->
            val messageId = backStackEntry.arguments?.getString("messageId") ?: ""
            ImageGalleryScreen(
                viewModel = chatViewModel,
                initialMessageId = messageId,
                onBack = { navController.popBackStack() }
            )
        }
        composable("mural") {
            MuralScreen()
        }
        composable("settings") {
            SettingsScreen(onNavigateToLogs = { navController.navigate("logs_detailed") })
        }
        composable("logs_detailed") {
            DetailedLogsScreen()
        }
    }
}
