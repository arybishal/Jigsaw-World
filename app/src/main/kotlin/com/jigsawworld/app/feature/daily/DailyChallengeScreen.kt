package com.jigsawworld.app.feature.daily

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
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
import com.jigsawworld.app.domain.DailyDayState
import com.jigsawworld.app.domain.DailyPuzzleSpec
import com.jigsawworld.app.domain.Difficulty
import com.jigsawworld.app.ui.components.CandyBackground
import com.jigsawworld.app.ui.components.CandyProgress
import com.jigsawworld.app.ui.components.HudPill
import com.jigsawworld.app.ui.components.MonthlyRewardDialog
import com.jigsawworld.app.ui.theme.JigsawColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Monthly Daily Puzzle calendar (Candy style, like Bishal's screenshot):
 * hero card with today's generated artwork, month name and date badge,
 * streak flame, "Month X/N" progress, then a 2-column grid of the whole
 * month. Only today is unlocked; missed/future days are locked, completed
 * days show a check and stars. A fresh set generates on the 1st.
 */
@Composable
fun DailyChallengeScreen(
    onBack: () -> Unit,
    onPlay: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val application = LocalContext.current.applicationContext as JigsawApplication
    val viewModel: DailyChallengeViewModel = viewModel(
        factory = viewModelFactory { initializer { DailyChallengeViewModel(application) } },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val soundManager = application.container.soundManager

    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    CandyBackground(modifier = modifier) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 40.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .shadow(6.dp, RoundedCornerShape(16.dp))
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White)
                            .clickable {
                                soundManager.playButton()
                                onBack()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "‹",
                            color = JigsawColors.CandyPurpleDeep,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.daily_title),
                            color = Color.White,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            text = state.monthName,
                            color = JigsawColors.CandyYellow,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                    HudPill(
                        text = stringResource(R.string.daily_streak_label, state.streak),
                        container = Color.White,
                        contentColor = JigsawColors.CandyPurpleDeep,
                    )
                }
            }

            if (state.loading) {
                item(span = { GridItemSpan(maxLineSpan) }) {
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
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(text = error, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }

            val today = state.today
            if (today != null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    DailyHeroCard(
                        spec = today,
                        monthName = state.monthName,
                        todayState = state.todayState,
                        onPlay = {
                            soundManager.playButton()
                            onPlay(today.isoDate)
                        },
                    )
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.daily_month_progress,
                                    state.monthName,
                                    state.completedCount,
                                    state.totalDays,
                                ),
                                color = Color.White,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Black,
                            )
                            Text(
                                text = stringResource(R.string.daily_longest_streak, state.longestStreak),
                                color = Color.White.copy(alpha = 0.92f),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        CandyProgress(
                            fraction = if (state.totalDays == 0) 0f
                            else state.completedCount.toFloat() / state.totalDays,
                        )
                        Text(
                            text = stringResource(R.string.daily_only_today),
                            color = Color.White.copy(alpha = 0.94f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            items(state.days, key = { it.spec.isoDate }) { day ->
                DailyDayCard(
                    day = day,
                    onClick = {
                        when (day.state) {
                            DailyDayState.TODAY -> {
                                soundManager.play(
                                    com.jigsawworld.app.audio.SoundEffect.DAILY_UNLOCK,
                                )
                                onPlay(day.spec.isoDate)
                            }
                            DailyDayState.COMPLETED -> soundManager.playButton()
                            DailyDayState.MISSED, DailyDayState.FUTURE -> soundManager.playWrong()
                        }
                    },
                )
            }
        }
    }

    if (state.monthlyRewardCoins > 0) {
        MonthlyRewardDialog(
            coins = state.monthlyRewardCoins,
            balance = state.coinBalance,
            onDismiss = { soundManager.playButton() },
        )
    }
}

@Composable
private fun DailyHeroCard(
    spec: DailyPuzzleSpec,
    monthName: String,
    todayState: DailyDayState,
    onPlay: () -> Unit,
) {
    val artwork = rememberDailyArtwork(spec, width = 800, height = 600)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(12.dp, RoundedCornerShape(28.dp))
            .clip(RoundedCornerShape(28.dp))
            .background(JigsawColors.CandyCream),
    ) {
        Box {
            val image = artwork
            if (image != null) {
                Image(
                    bitmap = image,
                    contentDescription = stringResource(R.string.daily_image_description, spec.theme.title),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f),
                )
            } else {
                Box(
                    Modifier.fillMaxWidth().aspectRatio(4f / 3f)
                        .background(JigsawColors.CandyPurple.copy(alpha = 0.35f)),
                )
            }
            // Date badge, like the screenshot's big day number.
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(14.dp)
                    .size(62.dp)
                    .shadow(6.dp, CircleShape)
                    .clip(CircleShape)
                    .background(JigsawColors.CandyYellow),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = spec.day.toString(),
                    color = JigsawColors.CandyInk,
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(14.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "$monthName ${spec.day} • ${spec.theme.title}",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(
                        R.string.daily_hard_label,
                        spec.pieceCount,
                        Difficulty.label(spec.pieceCount),
                        Difficulty.rewardCoins(spec.pieceCount),
                    ),
                    color = JigsawColors.CandyPurpleDeep,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Black,
                )
                if (todayState == DailyDayState.COMPLETED) {
                    Text(
                        text = stringResource(R.string.daily_completed),
                        color = Color(0xFF1B7A43),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
            }
            if (todayState == DailyDayState.TODAY) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(6.dp, RoundedCornerShape(20.dp))
                        .clip(RoundedCornerShape(20.dp))
                        .background(JigsawColors.CandyGreen)
                        .clickable(onClick = onPlay)
                        .padding(vertical = 15.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.daily_play_today),
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyDayCard(day: DailyCalendarDay, onClick: () -> Unit) {
    val spec = day.spec
    val artwork = rememberDailyArtwork(spec, width = 400, height = 300)
    val isToday = day.state == DailyDayState.TODAY
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White)
            .then(
                if (isToday) {
                    Modifier.border(4.dp, JigsawColors.CandyYellow, RoundedCornerShape(22.dp))
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick),
    ) {
        Box {
            val image = artwork
            if (image != null) {
                Image(
                    bitmap = image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .alpha(
                            when (day.state) {
                                DailyDayState.FUTURE -> 0.55f
                                DailyDayState.MISSED -> 0.42f
                                else -> 1f
                            },
                        ),
                )
            } else {
                Box(
                    Modifier.fillMaxWidth().aspectRatio(4f / 3f)
                        .background(JigsawColors.CandyPurple.copy(alpha = 0.30f)),
                )
            }
            // Date badge.
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                        if (isToday) JigsawColors.CandyYellow
                        else JigsawColors.CandyPurpleDeep.copy(alpha = 0.88f),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = spec.day.toString(),
                    color = if (isToday) JigsawColors.CandyInk else Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            when (day.state) {
                DailyDayState.TODAY -> Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(JigsawColors.CandyGreen)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.daily_today),
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
                DailyDayState.COMPLETED -> Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(JigsawColors.CandyGreen),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("✓", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Black)
                }
                DailyDayState.MISSED, DailyDayState.FUTURE -> Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(JigsawColors.CandyPurpleDeep.copy(alpha = 0.82f))
                        .padding(9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_cutout_lock),
                        contentDescription = stringResource(R.string.daily_locked),
                        tint = Color.Unspecified,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = when (day.state) {
                    DailyDayState.TODAY -> stringResource(R.string.daily_today)
                    DailyDayState.COMPLETED -> "★".repeat(day.stars.coerceIn(0, 3))
                    DailyDayState.MISSED -> stringResource(R.string.daily_missed)
                    DailyDayState.FUTURE -> stringResource(R.string.daily_locked)
                },
                color = when (day.state) {
                    DailyDayState.TODAY -> Color(0xFF1B7A43)
                    DailyDayState.COMPLETED -> Color(0xFFB45309)
                    else -> JigsawColors.TextSecondary
                },
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = "${spec.pieceCount}",
                color = JigsawColors.TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/** Generated daily artwork, rendered off the main thread and cached. */
@Composable
private fun rememberDailyArtwork(spec: DailyPuzzleSpec, width: Int, height: Int): ImageBitmap? {
    val artwork by produceState<ImageBitmap?>(initialValue = null, spec.isoDate, width, height) {
        value = withContext(Dispatchers.Default) {
            DailyArtworkGenerator.bitmap(spec, width, height).asImageBitmap()
        }
    }
    return artwork
}
