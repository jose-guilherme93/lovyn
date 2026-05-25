package com.example.lovyn.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.example.lovyn.ui.screens.*

@Composable
fun LovynNavGraph(navController: NavHostController) {
    val homeViewModel: HomeViewModel = viewModel()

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
        composable("chat") {
            ChatScreen()
        }
        composable("mural") {
            MuralScreen()
        }
        composable("settings") {
            SettingsScreen()
        }
    }
}
