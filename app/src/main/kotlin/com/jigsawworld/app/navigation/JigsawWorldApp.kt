package com.jigsawworld.app.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.jigsawworld.app.JigsawApplication
import com.jigsawworld.app.audio.AmbienceTrack
import com.jigsawworld.app.audio.SoundPolicy
import com.jigsawworld.app.feature.update.UpdateChecker
import com.jigsawworld.app.feature.update.UpdateInfo
import com.jigsawworld.app.feature.update.UpdatePopupCard
import com.jigsawworld.app.feature.update.UpdateResult
import com.jigsawworld.app.ui.theme.JigsawColors

@Composable
fun JigsawWorldApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val context = LocalContext.current
    val soundManager = (context.applicationContext as JigsawApplication).container.soundManager
    var pendingUpdate by remember { mutableStateOf<UpdateInfo?>(null) }

    // One BGM plays on every screen and never switches/restarts, so
    // routes do not touch the music. Ambience is gameplay-only; the
    // gameplay screen sets its own, and it stops on every other route.
    LaunchedEffect(currentRoute) {
        if (!SoundPolicy.isGameplayRoute(currentRoute)) {
            soundManager.setAmbience(AmbienceTrack.NONE)
        }
    }

    // Auto update check on start, throttled; a dismissed version is not re-nagged.
    LaunchedEffect(Unit) {
        if (UpdateChecker.shouldAutoCheck(context)) {
            val result = UpdateChecker.check(context)
            if (result is UpdateResult.Available &&
                !UpdateChecker.isDismissed(context, result.info.version)
            ) {
                pendingUpdate = result.info
            }
        }
    }

    val candyRoute = currentRoute == TopLevelDestination.Home.route ||
        currentRoute == TopLevelDestination.Collections.route ||
        currentRoute == TopLevelDestination.Achievements.route ||
        currentRoute == Routes.SETTINGS ||
        currentRoute?.startsWith("collection/") == true
    // Dark gradient routes get light status/navigation icons; light
    // screens keep dark icons. Bars are transparent (edge-to-edge),
    // so the screen background itself shows behind them.
    val darkBackgroundRoute = candyRoute ||
        currentRoute == Routes.DAILY ||
        currentRoute?.startsWith("gameplay/") == true ||
        currentRoute?.startsWith("custom_play/") == true ||
        currentRoute?.startsWith("daily_play/") == true
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? android.app.Activity)?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkBackgroundRoute
            controller.isAppearanceLightNavigationBars = !darkBackgroundRoute
        }
    }
    Scaffold(
        // Screens handle their own insets so the candy gradient runs
        // full-bleed behind the status bar and the floating dock
        // instead of exposing a solid container strip.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = if (darkBackgroundRoute) {
            JigsawColors.CandyPurple
        } else {
            JigsawColors.Background
        },
        bottomBar = {
            if (currentRoute == null || TopLevelDestination.entries.any { it.route == currentRoute }) {
                JigsawBottomBar(
                    currentRoute = currentRoute,
                    onSelect = { destination ->
                        soundManager.playButton()
                        navController.navigate(destination.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        JigsawNavHost(
            navController = navController,
            modifier = Modifier.padding(innerPadding),
        )
    }

    val update = pendingUpdate
    if (update != null) {
        UpdatePopupCard(
            info = update,
            onLater = { pendingUpdate = null },
            onDismissedVersion = { dismissed -> UpdateChecker.dismiss(context, dismissed) },
        )
    }
}

/** Floating purple candy dock; selected tab gets a yellow pill. */
@Composable
private fun JigsawBottomBar(
    currentRoute: String?,
    onSelect: (TopLevelDestination) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(12.dp, RoundedCornerShape(28.dp))
                .clip(RoundedCornerShape(28.dp))
                .background(JigsawColors.CandyPurpleDeep)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TopLevelDestination.entries.forEach { destination ->
                val selected = currentRoute == destination.route
                val label = stringResource(destination.labelRes)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (selected) JigsawColors.CandyYellow else Color.Transparent)
                        .clickable { onSelect(destination) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        painter = painterResource(destination.iconRes),
                        contentDescription = label,
                        tint = if (selected) JigsawColors.CandyInk else Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                    Text(
                        text = label,
                        color = if (selected) JigsawColors.CandyInk else Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
