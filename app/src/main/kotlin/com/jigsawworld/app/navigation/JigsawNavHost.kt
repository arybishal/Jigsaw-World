package com.jigsawworld.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.jigsawworld.app.feature.achievements.AchievementsScreen
import com.jigsawworld.app.feature.collections.CollectionDetailScreen
import com.jigsawworld.app.feature.collections.CollectionsScreen
import com.jigsawworld.app.domain.DailyDates
import com.jigsawworld.app.feature.daily.DailyChallengeScreen
import com.jigsawworld.app.feature.gallery.GalleryScreen
import com.jigsawworld.app.feature.gameplay.GameplayScreen
import com.jigsawworld.app.feature.gameplay.PuzzleTarget
import com.jigsawworld.app.feature.home.HomeScreen
import com.jigsawworld.app.feature.photos.MyPhotosScreen
import com.jigsawworld.app.feature.settings.SettingsScreen

object Routes {
    const val COLLECTION_ID = "collectionId"
    const val LEVEL_ID = "levelId"
    const val CUSTOM_PUZZLE_ID = "customPuzzleId"
    const val COLLECTION = "collection/{$COLLECTION_ID}"
    const val GAMEPLAY = "gameplay/{$LEVEL_ID}"
    const val CUSTOM_GAMEPLAY = "custom_play/{$CUSTOM_PUZZLE_ID}"
    const val DAILY = "daily"
    const val DAILY_GAMEPLAY = "daily_play/{$LEVEL_ID}"

    fun dailyGameplay(isoDate: String): String = "daily_play/$isoDate"
    const val SETTINGS = "settings"

    fun collection(collectionId: String): String = "collection/$collectionId"

    fun gameplay(levelId: String): String = "gameplay/$levelId"

    fun customGameplay(customPuzzleId: String): String = "custom_play/$customPuzzleId"
}

@Composable
fun JigsawNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = TopLevelDestination.Home.route,
        modifier = modifier,
    ) {
        composable(TopLevelDestination.Home.route) {
            HomeScreen(
                onResumeLevel = { levelId -> navController.navigate(Routes.gameplay(levelId)) },
                onBrowseCollections = {
                    navController.navigate(TopLevelDestination.Collections.route) {
                        launchSingleTop = true
                    }
                },
                onOpenDaily = {
                    navController.navigate(Routes.DAILY) { launchSingleTop = true }
                },
                onOpenSettings = {
                    navController.navigate(Routes.SETTINGS) { launchSingleTop = true }
                },
                onOpenCollection = { collectionId ->
                    navController.navigate(Routes.collection(collectionId))
                },
            )
        }
        composable(Routes.DAILY) {
            DailyChallengeScreen(
                onBack = { navController.popBackStack() },
                onPlay = { isoDate ->
                    navController.navigate(Routes.dailyGameplay(isoDate)) { launchSingleTop = true }
                },
            )
        }
        composable(
            route = Routes.DAILY_GAMEPLAY,
            arguments = listOf(navArgument(Routes.LEVEL_ID) { type = NavType.StringType }),
        ) { entry ->
            val isoDate = entry.arguments?.getString(Routes.LEVEL_ID)
                ?: DailyDates.isoDate(DailyDates.todayEpochDay())
            GameplayScreen(
                target = PuzzleTarget.Daily(isoDate),
                onBack = { navController.popBackStack() },
                onOpenNextLevel = { },
                onGoHome = {
                    navController.popBackStack(TopLevelDestination.Home.route, inclusive = false)
                },
            )
        }
        composable(TopLevelDestination.Collections.route) {
            CollectionsScreen(
                onOpenCollection = { collectionId ->
                    navController.navigate(Routes.collection(collectionId))
                },
            )
        }
        composable(
            route = Routes.COLLECTION,
            arguments = listOf(navArgument(Routes.COLLECTION_ID) { type = NavType.StringType }),
        ) { entry ->
            val collectionId = entry.arguments?.getString(Routes.COLLECTION_ID).orEmpty()
            CollectionDetailScreen(
                collectionId = collectionId,
                onBack = { navController.popBackStack() },
                onOpenLevel = { levelId -> navController.navigate(Routes.gameplay(levelId)) },
            )
        }
        composable(
            route = Routes.GAMEPLAY,
            arguments = listOf(navArgument(Routes.LEVEL_ID) { type = NavType.StringType }),
        ) { entry ->
            val levelId = entry.arguments?.getString(Routes.LEVEL_ID).orEmpty()
            GameplayScreen(
                target = PuzzleTarget.Classic(levelId),
                onBack = { navController.popBackStack() },
                onOpenNextLevel = { nextLevelId ->
                    navController.navigate(Routes.gameplay(nextLevelId)) {
                        popUpTo(Routes.GAMEPLAY) { inclusive = true }
                    }
                },
                onGoHome = {
                    navController.popBackStack(TopLevelDestination.Home.route, inclusive = false)
                },
            )
        }
        composable(
            route = Routes.CUSTOM_GAMEPLAY,
            arguments = listOf(navArgument(Routes.CUSTOM_PUZZLE_ID) { type = NavType.StringType }),
        ) { entry ->
            val customPuzzleId = entry.arguments?.getString(Routes.CUSTOM_PUZZLE_ID).orEmpty()
            GameplayScreen(
                target = PuzzleTarget.Custom(customPuzzleId),
                onBack = { navController.popBackStack() },
                onOpenNextLevel = { },
                onGoHome = {
                    navController.popBackStack(TopLevelDestination.Home.route, inclusive = false)
                },
            )
        }
        composable(TopLevelDestination.MyPhotos.route) {
            MyPhotosScreen(
                onOpenPuzzle = { customPuzzleId ->
                    navController.navigate(Routes.customGameplay(customPuzzleId))
                },
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
        composable(TopLevelDestination.Gallery.route) { GalleryScreen() }
        composable(TopLevelDestination.Achievements.route) { AchievementsScreen() }
    }
}
