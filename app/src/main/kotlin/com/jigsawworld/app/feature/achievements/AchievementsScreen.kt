package com.jigsawworld.app.feature.achievements

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.jigsawworld.app.JigsawApplication
import com.jigsawworld.app.R
import com.jigsawworld.app.domain.AchievementId
import com.jigsawworld.app.domain.AchievementState
import com.jigsawworld.app.ui.theme.JigsawColors
import com.jigsawworld.app.ui.theme.JigsawRadii
import com.jigsawworld.app.ui.theme.JigsawSpacing
import java.text.DateFormat
import java.util.Date

@Composable
fun AchievementsScreen(modifier: Modifier = Modifier) {
    val application = LocalContext.current.applicationContext as JigsawApplication
    val viewModel: AchievementsViewModel = viewModel(
        factory = viewModelFactory { initializer { AchievementsViewModel(application) } },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()

    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = JigsawSpacing.Xl, end = JigsawSpacing.Xl, top = JigsawSpacing.Xxl, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Md),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Xs)) {
                Text(
                    text = stringResource(R.string.achievements_title),
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = stringResource(
                        R.string.achievements_unlocked_count,
                        state.unlocked,
                        state.total,
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (state.loading) {
            item {
                Text(
                    text = stringResource(R.string.common_loading),
                    style = MaterialTheme.typography.bodyLarge,
                    color = JigsawColors.TextSecondary,
                )
            }
        }

        val error = state.error
        if (error != null) {
            item {
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        items(state.achievements, key = { it.spec.id.name }) { achievement ->
            AchievementRow(achievement = achievement)
        }
    }
}

@Composable
private fun AchievementRow(achievement: AchievementState) {
    val id = achievement.spec.id
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (achievement.isUnlocked) JigsawColors.Surface else JigsawColors.Divider,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (achievement.isUnlocked) 2.dp else 0.dp),
    ) {
        Row(
            modifier = Modifier.padding(JigsawSpacing.Md),
            horizontalArrangement = Arrangement.spacedBy(JigsawSpacing.Md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_cutout_trophy),
                contentDescription = null,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(JigsawColors.Background)
                    .padding(6.dp),
                tint = Color.Unspecified,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Xs),
            ) {
                Text(
                    text = titleFor(id),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (achievement.isUnlocked) JigsawColors.TextPrimary else JigsawColors.TextSecondary,
                )
                Text(
                    text = descriptionFor(id),
                    style = MaterialTheme.typography.bodyMedium,
                    color = JigsawColors.TextSecondary,
                )
                LinearProgressIndicator(
                    progress = {
                        if (achievement.spec.target <= 0) 0f
                        else achievement.displayProgress.toFloat() / achievement.spec.target
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = JigsawSpacing.Xs)
                        .clip(RoundedCornerShape(JigsawRadii.Small)),
                    color = if (achievement.isUnlocked) JigsawColors.Success else JigsawColors.Primary,
                    trackColor = JigsawColors.Divider,
                    drawStopIndicator = {},
                )
                Text(
                    text = if (achievement.isUnlocked) {
                        val at = achievement.unlockedAtEpochMillis
                        if (at != null) {
                            val date = remember(at) {
                                DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(at))
                            }
                            stringResource(R.string.achievement_unlocked_on, date)
                        } else {
                            stringResource(R.string.achievement_locked)
                        }
                    } else {
                        stringResource(
                            R.string.achievement_progress,
                            achievement.displayProgress,
                            achievement.spec.target,
                        )
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (achievement.isUnlocked) JigsawColors.Success else JigsawColors.TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun titleFor(id: AchievementId): String = stringResource(
    when (id) {
        AchievementId.FIRST_FINISH -> R.string.achievement_first_finish_title
        AchievementId.PUZZLE_EXPLORER -> R.string.achievement_explorer_title
        AchievementId.CENTURY -> R.string.achievement_century_title
        AchievementId.PHOTO_CREATOR -> R.string.achievement_photo_title
        AchievementId.DAILY_FIRST -> R.string.achievement_daily_title
        AchievementId.DAILY_STREAK_3 -> R.string.achievement_streak_title
        AchievementId.PIECE_MASTER -> R.string.achievement_piece_master_title
        AchievementId.STAR_COLLECTOR -> R.string.achievement_stars_title
    },
)

@Composable
private fun descriptionFor(id: AchievementId): String = stringResource(
    when (id) {
        AchievementId.FIRST_FINISH -> R.string.achievement_first_finish_description
        AchievementId.PUZZLE_EXPLORER -> R.string.achievement_explorer_description
        AchievementId.CENTURY -> R.string.achievement_century_description
        AchievementId.PHOTO_CREATOR -> R.string.achievement_photo_description
        AchievementId.DAILY_FIRST -> R.string.achievement_daily_description
        AchievementId.DAILY_STREAK_3 -> R.string.achievement_streak_description
        AchievementId.PIECE_MASTER -> R.string.achievement_piece_master_description
        AchievementId.STAR_COLLECTOR -> R.string.achievement_stars_description
    },
)
