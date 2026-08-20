package com.example.lovyn.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import androidx.media3.common.util.UnstableApi
import com.example.lovyn.ui.screens.*

@UnstableApi
@Composable
fun LovynNavGraph(navController: NavHostController) {
    val homeViewModel: HomeViewModel = viewModel()
    val chatViewModel: ChatViewModel = viewModel()
    val settings by homeViewModel.globalSettings.collectAsState()
    
    val startDestination = if (settings.isOnboardingCompleted) "home" else "onboarding"

    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Left,
                animationSpec = tween(300)
            )
        },
        exitTransition = {
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Left,
                animationSpec = tween(300)
            )
        },
        popEnterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Right,
                animationSpec = tween(300)
            )
        },
        popExitTransition = {
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Right,
                animationSpec = tween(300)
            )
        }
    ) {
        composable("onboarding") {
            OnboardingScreen(
                onComplete = {
                    navController.navigate("home") {
                        popUpTo("onboarding") { inclusive = true }
                    }
                }
            )
        }
        composable("home") {
            HomeScreen(
                homeViewModel = homeViewModel,
                onNavigateToSettings = { navController.navigate("settings") },
                onNavigateToMap = { navController.navigate("map") },
                onNavigateToChat = { navController.navigate("chat") },
                onNavigateToCalendar = { navController.navigate("calendar") },
                onPartnerClick = { navController.navigate("partner_hub") },
                onPostClick = { postId -> navController.navigate("feed_thread/$postId") }
            )
        }
        composable("pairing") {
            PairingScreen(
                onPair = { code, ip, fp -> 
                    homeViewModel.pairWithPartner(code, ip, fp)
                },
                onContinueLimited = {
                    navController.navigate("home") {
                        popUpTo("pairing") { inclusive = true }
                    }
                },
                onNavigateToSettings = {
                    navController.navigate("settings")
                }
            )
        }
        composable(
            route = "pairing_link?code={code}&addr={addr}&name={name}&fp={fp}",
            arguments = listOf(
                navArgument("code") { type = NavType.StringType },
                navArgument("addr") { type = NavType.StringType },
                navArgument("name") { type = NavType.StringType },
                navArgument("fp") { 
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            ),
            deepLinks = listOf(
                navDeepLink { uriPattern = "lovyn://pair/{code}?addr={addr}&name={name}&fp={fp}" }
            )
        ) { entry ->
            val code = entry.arguments?.getString("code") ?: return@composable
            val addr = entry.arguments?.getString("addr") ?: return@composable
            val name = entry.arguments?.getString("name") ?: return@composable
            val fp = entry.arguments?.getString("fp")
            
            PairingLinkHandler(
                pairingInfo = com.example.lovyn.util.PairingLinkBuilder.PairingInfo(code, addr, name, fp),
                onConfirm = {
                    homeViewModel.pairWithPartner(code, addr, fp)
                },
                onSuccess = {
                    navController.navigate("home") {
                        popUpTo("home") { inclusive = true }
                    }
                },
                onDismiss = {
                    navController.popBackStack()
                }
            )
        }
        composable("map") {
            val status by homeViewModel.partnerStatus.collectAsState()
            MapScreen(
                partnerLatLng = status,
                onBack = { navController.popBackStack() }
            )
        }
        composable(
            route = "chat?highlightMessageId={highlightMessageId}",
            arguments = listOf(
                navArgument("highlightMessageId") { 
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            ),
            deepLinks = listOf(
                navDeepLink { uriPattern = "lovyn://chat/{highlightMessageId}" }
            )
        ) { backStackEntry ->
            val highlightId = backStackEntry.arguments?.getString("highlightMessageId")
            val capturedMedia = backStackEntry.savedStateHandle.get<MediaPreviewData>("captured_media")

            @androidx.media3.common.util.UnstableApi
            ChatScreen(
                viewModel = chatViewModel,
                highlightMessageId = highlightId,
                capturedMedia = capturedMedia,
                onMediaHandled = {
                    backStackEntry.savedStateHandle.remove<MediaPreviewData>("captured_media")
                },
                onImageClick = { messageId ->
                    navController.navigate("gallery/$messageId")
                },
                onCameraOpen = {
                    navController.navigate("custom_camera")
                },
                onBack = {
                    navController.popBackStack()
                },
                onProfileClick = {
                    navController.navigate("partner_profile")
                }
            )
        }
        composable("custom_camera") {
            CustomCameraScreen(
                onMediaCaptured = { uri, isImage ->
                    // Armazena no savedStateHandle para o ChatScreen ler ao voltar
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set("captured_media", MediaPreviewData(uri, isImage))
                    navController.popBackStack()
                },
                onBack = { navController.popBackStack() }
            )
        }
        composable("partner_profile") {
            val partnerName by chatViewModel.partnerName.collectAsState()
            ChatProfileScreen(
                chatId = "default_chat_id",
                partnerName = partnerName,
                onBack = { navController.popBackStack() },
                onImageClick = { messageId ->
                    navController.navigate("gallery/$messageId")
                },
                chatViewModel = chatViewModel
            )
        }
        composable(
            route = "partner_hub",
            deepLinks = listOf(navDeepLink { uriPattern = "lovyn://partner_hub" })
        ) {
            PartnerProfileScreen(
                onNavigateBack = { navController.popBackStack() }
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
        composable(
            route = "feed",
            deepLinks = listOf(navDeepLink { uriPattern = "lovyn://feed" })
        ) {
            FeedScreen(onPostClick = { postId ->
                navController.navigate("feed_thread/$postId")
            })
        }
        composable(
            route = "story",
            deepLinks = listOf(navDeepLink { uriPattern = "lovyn://story" })
        ) {
            StoryScreen(onBack = { navController.popBackStack() })
        }
        composable(
            route = "feed_thread/{postId}",
            arguments = listOf(navArgument("postId") { type = NavType.LongType }),
            deepLinks = listOf(navDeepLink { uriPattern = "lovyn://feed/thread/{postId}" })
        ) { backStackEntry ->
            val postId = backStackEntry.arguments?.getLong("postId") ?: 0L
            FeedThreadScreen(
                postId = postId,
                onBack = { navController.popBackStack() }
            )
        }
        composable(
            route = "calendar",
            deepLinks = listOf(navDeepLink { uriPattern = "lovyn://calendar" })
        ) {
            CalendarScreen(onBack = { navController.popBackStack() })
        }
        composable("settings") {
            SettingsScreen(
                onNavigateToConnection = { navController.navigate("settings_connection") },
                onNavigateToProfile = { navController.navigate("profile") },
                onNavigateToPrivacy = { navController.navigate("settings_privacy") },
                onNavigateToHistory = { navController.navigate("story") },
                onNavigateToAdvanced = { navController.navigate("settings_advanced") },
                onBack = { navController.popBackStack() }
            )
        }
        composable("settings_connection") {
            ConnectionSettingsScreen(
                onBack = { navController.popBackStack() }
            )
        }
        composable("settings_privacy") {
            PrivacySettingsScreen(
                onBack = { navController.popBackStack() }
            )
        }
        composable("settings_history") {
            HistorySettingsScreen(
                onBack = { navController.popBackStack() }
            )
        }
        composable("settings_advanced") {
            AdvancedSettingsScreen(
                onNavigateToLogs = { navController.navigate("logs_detailed") },
                onNavigateToStorage = { navController.navigate("storage_management") },
                onNavigateToBdsm = { navController.navigate("bdsm") },
                onBack = { navController.popBackStack() }
            )
        }
        composable("storage_management") {
            StorageManagementScreen(
                onBack = { navController.popBackStack() }
            )
        }
        composable("bdsm") {
            BdsmSettingsScreen(
                onBack = { navController.popBackStack() }
            )
        }
        composable("profile") {
            ProfileScreen(onBack = { navController.popBackStack() })
        }
        composable("logs_detailed") {
            DetailedLogsScreen()
        }
    }
}
