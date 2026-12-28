package com.jigsawworld.app.feature.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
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
import com.jigsawworld.app.feature.gameplay.formatElapsed
import com.jigsawworld.app.ui.components.CandyBackground
import com.jigsawworld.app.ui.components.ChunkyButton
import com.jigsawworld.app.ui.components.CoinPill
import com.jigsawworld.app.ui.components.HudPill
import com.jigsawworld.app.ui.components.collectionAccent
import com.jigsawworld.app.ui.components.rememberAssetImage
import com.jigsawworld.app.ui.theme.JigsawColors

/**
 * Candy Arcade home lobby (direction B): mascot title, HUD pills, hero,
 * huge PLAY!, yellow Daily Challenge card, "Pick a world!" cards.
 */
@Composable
fun HomeScreen(
    onResumeLevel: (String) -> Unit,
    onBrowseCollections: () -> Unit,
    onOpenDaily: () -> Unit,
    onOpenSettings: () -> Unit = {},
    onOpenCollection: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val application = LocalContext.current.applicationContext as JigsawApplication
    val viewModel: HomeViewModel = viewModel(
        factory = viewModelFactory { initializer { HomeViewModel(application) } },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val soundManager = application.container.soundManager

    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    CandyBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Title row: mascot + Jigsaw WORLD! + settings gear (only Settings entry)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_cutout_mascot),
                    contentDescription = null,
                    modifier = Modifier.size(62.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Jigsaw",
                        color = Color.White,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Black,
                        lineHeight = 34.sp,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = "WORLD!",
                        color = JigsawColors.CandyYellow,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Black,
                        lineHeight = 34.sp,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .shadow(6.dp, RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp))
                        .background(JigsawColors.CandyYellow)
                        .clickable {
                            soundManager.playButton()
                            onOpenSettings()
                        }
                        .padding(9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = stringResource(R.string.settings_title),
                        tint = JigsawColors.CandyInk,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            // HUD pills: real progress only
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                CoinPill(balance = state.coinBalance)
                HudPill(
                    text = "🧩 ${state.completedLevels} / ${state.totalLevels}",
                    container = JigsawColors.CandyYellow,
                    contentColor = JigsawColors.CandyInk,
                )
                HudPill(
                    text = "🔥 ${state.dailyStreak}-day streak",
                    container = Color.White,
                    contentColor = JigsawColors.CandyPurpleDeep,
                )
                HudPill(
                    text = if (state.dailyDone) "★ Daily done" else "★ ${state.totalStars} stars",
                    container = Color(0xFF7CF2C8),
                    contentColor = Color(0xFF065F46),
                )
            }

            // Hero with NEW! badge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(10.dp, RoundedCornerShape(28.dp))
                    .clip(RoundedCornerShape(28.dp))
                    .border(4.dp, Color.White, RoundedCornerShape(28.dp)),
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_3d_hero),
                    contentDescription = stringResource(R.string.home_hero_description),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(760f / 434f),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFFFF2E88))
                        .padding(horizontal = 14.dp, vertical = 5.dp),
                ) {
                    Text("NEW!", color = Color.White, fontWeight = FontWeight.Black, fontSize = 15.sp)
                }
            }

            // Huge PLAY! — resume saved puzzle or next unlocked level
            val playId = state.playLevelId
            ChunkyButton(
                title = if (state.playIsResume) "CONTINUE!" else "PLAY!",
                subtitle = if (playId != null) {
                    "${state.playLabel} • ${state.playPieces} pieces"
                } else {
                    stringResource(R.string.home_continue_empty)
                },
                onClick = {
                    soundManager.playButton()
                    if (playId != null) onResumeLevel(playId) else onBrowseCollections()
                },
            )

            // Daily Challenge ticket
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(8.dp, RoundedCornerShape(26.dp))
                    .clip(RoundedCornerShape(26.dp))
                    .background(JigsawColors.CandyYellow)
                    .border(3.dp, Color.White, RoundedCornerShape(26.dp))
                    .clickable {
                        soundManager.playButton()
                        onOpenDaily()
                    }
                    .padding(horizontal = 18.dp, vertical = 16.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(text = "🎁", fontSize = 38.sp)
                    Column {
                        Text(
                            text = "DAILY CHALLENGE",
                            color = Color(0xFF7C4A03),
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            text = if (state.dailyDone) {
                                "Done in ${formatElapsed(state.dailyElapsedMillis)} ✓"
                            } else {
                                "${state.dailyCollection} • ${state.dailyPieces} pieces"
                            },
                            color = Color(0xFF92400E),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = buildString {
                                if (state.dailyStreak > 0) append("🔥 ${state.dailyStreak} day streak • ")
                                append(state.dailyMonthProgress)
                                append(
                                    if (state.dailyDone) " • Come back tomorrow!"
                                    else " • Only today unlocks. Tap to play!",
                                )
                            },
                            color = Color(0xFFB45309),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Pick a world!
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Pick a world!",
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                )
                Text(
                    text = "See all ›",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            soundManager.playButton()
                            onBrowseCollections()
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                state.collections.forEach { collection ->
                    HomeWorldCard(
                        collection = collection,
                        onClick = {
                            if (collection.unlocked) {
                                soundManager.playButton()
                                onOpenCollection(collection.id)
                            } else {
                                // Locked world: wrong sound only, no navigation.
                                soundManager.playWrong()
                            }
                        },
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun HomeWorldCard(collection: HomeCollection, onClick: () -> Unit) {
    val cover = rememberAssetImage(collection.coverPath, targetWidth = 360)
    val accent = collectionAccent(collection.index)
    Column(
        modifier = Modifier
            .width(168.dp)
            .shadow(8.dp, RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp))
            .background(accent)
            .clickable(onClick = onClick),
    ) {
        Box {
            val image = cover
            if (image != null) {
                Image(
                    bitmap = image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(96.dp),
                )
            } else {
                Box(Modifier.fillMaxWidth().height(96.dp).background(Color.White.copy(alpha = 0.25f)))
            }
            if (!collection.unlocked) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(JigsawColors.CandyPurpleDeep.copy(alpha = 0.85f))
                        .padding(6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_cutout_lock),
                        contentDescription = stringResource(R.string.level_state_locked),
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = collection.shortTitle,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
            )
            Text(
                text = if (collection.unlocked) {
                    "${collection.completed}/${collection.total}"
                } else {
                    "Locked"
                },
                color = Color.White.copy(alpha = 0.92f),
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}
