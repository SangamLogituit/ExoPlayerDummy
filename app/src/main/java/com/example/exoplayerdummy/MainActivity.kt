package com.example.exoplayerdummy

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.exoplayerdummy.data.VideoRepository
import com.example.exoplayerdummy.player.CacheConfig
import com.example.exoplayerdummy.ui.screens.HomeScreen
import com.example.exoplayerdummy.ui.screens.PlayerScreen
import com.example.exoplayerdummy.ui.theme.ExoPlayerDummyTheme
import com.example.exoplayerdummy.viewmodel.PlayerViewModel

/**
 * =====================================================================
 * MAIN ACTIVITY
 * =====================================================================
 *
 * Single Activity architecture with Jetpack Navigation Compose.
 *
 * NAVIGATION FLOW:
 * HomeScreen (video list) → PlayerScreen (video player)
 *
 * KEY DESIGN DECISIONS:
 * 1. Single Activity: Modern Android pattern. Navigation handled by Compose.
 * 2. ViewModel scoped to Activity: Player survives configuration changes.
 * 3. configChanges in manifest: Prevents Activity recreation on rotation.
 * 4. Edge-to-edge: Modern immersive UI.
 *
 * TAG: MainActivity
 * =====================================================================
 */
class MainActivity : ComponentActivity() {

    companion object {
        private const val TAG = "MainActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.i(TAG, "🏗️ onCreate")
        enableEdgeToEdge()

        setContent {
            ExoPlayerDummyTheme {
                ExoPlayerApp()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.i(TAG, "🗑️ onDestroy - Releasing cache")
        CacheConfig.release()
    }
}

/**
 * Main App composable with Navigation.
 *
 * NAVIGATION ARCHITECTURE:
 * - NavController: Manages the back stack
 * - NavHost: Container that swaps screens
 * - composable("route"): Defines each screen
 *
 * We pass videoId as a navigation argument to PlayerScreen.
 * The PlayerScreen then looks up the full VideoItem from the repository.
 *
 * TAG: AppNavigation
 */
@Composable
fun ExoPlayerApp() {
    val navController = rememberNavController()
    // ViewModel scoped to the composable tree (effectively Activity scope)
    val viewModel: PlayerViewModel = viewModel()

    NavHost(navController = navController, startDestination = "home") {
        composable("home") {
            HomeScreen(
                viewModel = viewModel,
                onVideoClick = { video ->
                    Log.i("AppNavigation", "🔗 Navigating to player: videoId=${video.id}")
                    navController.navigate("player/${video.id}")
                }
            )
        }

        composable(
            route = "player/{videoId}",
            arguments = listOf(navArgument("videoId") { type = NavType.StringType })
        ) { backStackEntry ->
            val videoId = backStackEntry.arguments?.getString("videoId") ?: return@composable
            val videoItem = VideoRepository.getVideoById(videoId) ?: return@composable

            PlayerScreen(
                viewModel = viewModel,
                videoItem = videoItem,
                onBackClick = {
                    Log.i("AppNavigation", "🔙 Navigating back to home")
                    navController.popBackStack()
                }
            )
        }
    }
}