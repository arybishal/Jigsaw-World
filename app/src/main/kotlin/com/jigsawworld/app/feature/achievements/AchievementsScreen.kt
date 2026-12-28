package com.jigsawworld.app.feature.achievements

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.jigsawworld.app.JigsawApplication
import com.jigsawworld.app.R
import com.jigsawworld.app.domain.AchievementId
import com.jigsawworld.app.domain.AchievementState
import com.jigsawworld.app.ui.components.CandyBackground
import com.jigsawworld.app.ui.components.CandyProgress
import com.jigsawworld.app.ui.components.HudPill
import com.jigsawworld.app.ui.components.collectionAccent
import com.jigsawworld.app.ui.theme.JigsawColors
import java.text.DateFormat
import java.util.Date

/** Candy Arcade awards: gradient world, white cards, unique icon per award. */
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

    CandyBackground(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.achievements_title),
                        color = Color.White,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    HudPill(
                        text = stringResource(
                            R.string.achievements_unlocked_count,
                            state.unlocked,
                            state.total,
                        ),
                        container = JigsawColors.CandyYellow,
                        contentColor = JigsawColors.CandyInk,
                    )
                }
            }

            if (state.loading) {
                item {
                    Text(
                        text = stringResource(R.string.common_loading),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                    )
                }
            }

            val error = state.error
            if (error != null) {
                item {
                    Text(text = error, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }

            itemsIndexed(state.achievements, key = { _, it -> it.spec.id.name }) { index, achievement ->
                AchievementRow(achievement = achievement, index = index)
            }
        }
    }
}

@Composable
private fun AchievementRow(achievement: AchievementState, index: Int) {
    val id = achievement.spec.id
    val unlocked = achievement.isUnlocked
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp))
            .background(if (unlocked) Color.White else Color(0xFFF1EEFA))
            .then(
                if (unlocked) {
                    Modifier.border(3.dp, JigsawColors.CandyYellow, RoundedCornerShape(24.dp))
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(if (unlocked) collectionAccent(index) else Color(0xFFD8D2EA))
                    .padding(13.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(iconFor(id)),
                    contentDescription = null,
                    // Locked: grey silhouette; unlocked: full-colour icon.
                    tint = if (unlocked) Color.Unspecified else Color(0xFF8A84A8),
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (!unlocked) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(JigsawColors.CandyPurpleDeep)
                        .padding(5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_lock),
                        contentDescription = stringResource(R.string.level_state_locked),
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = titleFor(id),
                    color = JigsawColors.CandyInk,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(1f),
                )
                if (unlocked) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(JigsawColors.CandyGreen)
                            .padding(horizontal = 10.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = "Unlocked",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }
            }
            Text(
                text = descriptionFor(id),
                color = Color(0xFF4A4468),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                CandyProgress(
                    fraction = if (achievement.spec.target <= 0) 0f
                    else achievement.displayProgress.toFloat() / achievement.spec.target,
                    modifier = Modifier.weight(1f),
                    fill = if (unlocked) JigsawColors.CandyGreen else JigsawColors.CandyPink,
                    track = Color(0xFFE3DEF2),
                )
                Text(
                    text = "  ${achievement.displayProgress}/${achievement.spec.target}",
                    color = JigsawColors.CandyInk,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            if (unlocked) {
                val at = achievement.unlockedAtEpochMillis
                if (at != null) {
                    val date = remember(at) {
                        DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(at))
                    }
                    Text(
                        text = stringResource(R.string.achievement_unlocked_on, date),
                        color = Color(0xFF1E7A4C),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

private fun iconFor(id: AchievementId): Int = when (id) {
    AchievementId.FIRST_FINISH -> R.drawable.ic_flag
    AchievementId.PUZZLE_EXPLORER -> R.drawable.ic_compass
    AchievementId.CENTURY -> R.drawable.ic_trophy
    AchievementId.PHOTO_CREATOR -> R.drawable.ic_camera
    AchievementId.DAILY_FIRST -> R.drawable.ic_calendar
    AchievementId.DAILY_STREAK_3 -> R.drawable.ic_flame
    AchievementId.PIECE_MASTER -> R.drawable.ic_puzzle_piece
    AchievementId.STAR_COLLECTOR -> R.drawable.ic_star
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
