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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.text.style.TextAlign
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
import com.jigsawworld.app.ui.components.collectionAccent
import com.jigsawworld.app.ui.components.rememberAssetImage
import com.jigsawworld.app.ui.theme.JigsawColors

/**
 * Candy Arcade home lobby (direction B): title, labelled HUD stats,
 * next-puzzle hero, huge PLAY!, yellow Daily Challenge card,
 * "Pick a world!" cards. v1.1.10 Home polish pass (24 fixes).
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
    val soundSettings by soundManager.settings.collectAsStateWithLifecycle()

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
                .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header: big 3D Block Gaming logo banner (sample C) with
            // real music/settings buttons overlapping its bottom-right
            // corner (covers only the swoosh tip, never the text).
            Box(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                Image(
                    painter = painterResource(R.drawable.ic_home_header),
                    contentDescription = stringResource(R.string.app_name),
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1080f / 450f)
                        .shadow(8.dp, RoundedCornerShape(28.dp))
                        .clip(RoundedCornerShape(28.dp))
                        .border(3.dp, Color.White, RoundedCornerShape(28.dp))
                        .semantics { heading() },
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(y = 24.dp)
                        .padding(end = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Quick music toggle, same setting/store as Settings.
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .shadow(6.dp, RoundedCornerShape(16.dp))
                            .clip(RoundedCornerShape(16.dp))
                            .background(JigsawColors.CandyYellow)
                            .border(2.dp, Color.White, RoundedCornerShape(16.dp))
                            .clickable {
                                soundManager.setMusicEnabled(!soundSettings.musicEnabled)
                            }
                            .padding(12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(
                                if (soundSettings.musicEnabled) R.drawable.ic_music_note
                                else R.drawable.ic_music_off,
                            ),
                            contentDescription = stringResource(
                                if (soundSettings.musicEnabled) R.string.home_music_on
                                else R.string.home_music_off,
                            ),
                            tint = Color.Unspecified,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .shadow(6.dp, RoundedCornerShape(16.dp))
                            .clip(RoundedCornerShape(16.dp))
                            .background(JigsawColors.CandyYellow)
                            .border(2.dp, Color.White, RoundedCornerShape(16.dp))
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
            }

            // HUD stats: four equal labelled pills, all fully on screen.
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                HomeStat(
                    iconRes = R.drawable.ic_coin,
                    value = state.coinBalance.toString(),
                    label = stringResource(R.string.home_stat_coins),
                    modifier = Modifier.weight(1f),
                )
                HomeStat(
                    iconRes = R.drawable.ic_puzzle_piece,
                    value = "${state.completedLevels}/${state.totalLevels}",
                    label = stringResource(R.string.home_stat_levels),
                    modifier = Modifier.weight(1f),
                )
                HomeStat(
                    iconRes = R.drawable.ic_flame,
                    value = state.dailyStreak.toString(),
                    label = stringResource(R.string.home_stat_streak),
                    modifier = Modifier.weight(1f),
                )
                HomeStat(
                    iconRes = R.drawable.ic_star,
                    value = state.totalStars.toString(),
                    label = stringResource(R.string.home_stat_stars),
                    modifier = Modifier.weight(1f),
                )
            }

            // Hero: the actual next puzzle picture, labelled, tap to play it.
            val playId = state.playLevelId
            val heroImage = rememberAssetImage(state.playImagePath.orEmpty(), targetWidth = 720)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(8.dp, RoundedCornerShape(28.dp))
                    .clip(RoundedCornerShape(28.dp))
                    .background(JigsawColors.CandyPurpleDeep)
                    .border(3.dp, Color.White, RoundedCornerShape(28.dp))
                    .clickable(enabled = playId != null) {
                        soundManager.playButton()
                        if (playId != null) onResumeLevel(playId)
                    },
            ) {
                if (heroImage != null) {
                    Image(
                        bitmap = heroImage,
                        contentDescription = stringResource(R.string.home_hero_description),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f),
                    )
                } else {
                    Box(Modifier.fillMaxWidth().aspectRatio(4f / 3f))
                }
                if (playId != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp)
                            .clip(RoundedCornerShape(50))
                            .background(JigsawColors.CandyPurpleDeep.copy(alpha = 0.88f))
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = stringResource(
                                if (state.playIsResume) R.string.home_hero_continue
                                else R.string.home_hero_next,
                            ),
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                        )
                    }
                }
            }

            // Huge PLAY! — resume saved puzzle or next unlocked level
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
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.55f))
                            .padding(10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_gift),
                            contentDescription = null,
                            tint = Color.Unspecified,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "DAILY CHALLENGE",
                            color = Color(0xFF7C4A03),
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            text = state.dailyCollection,
                            color = Color(0xFF92400E),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = if (state.dailyDone) {
                                stringResource(
                                    R.string.home_daily_done_in,
                                    formatElapsed(state.dailyElapsedMillis),
                                )
                            } else {
                                stringResource(R.string.home_daily_hard, state.dailyPieces)
                            },
                            color = Color(0xFF92400E),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = state.dailyMonthProgress,
                            color = Color(0xFFB45309),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(
                                if (state.dailyDone) R.string.home_daily_tomorrow
                                else R.string.home_daily_only_today,
                            ),
                            color = Color(0xFFB45309),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Pick a world! collections preview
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
            // Clearance so the last row scrolls fully above the floating dock.
            Spacer(Modifier.height(112.dp))
        }
    }
}

/** One labelled HUD stat: vector icon + value on top, tiny label below. */
@Composable
private fun HomeStat(iconRes: Int, value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .shadow(4.dp, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = Color.Unspecified,
                modifier = Modifier.size(19.dp),
            )
            Text(
                text = value,
                color = JigsawColors.CandyInk,
                fontWeight = FontWeight.Black,
                fontSize = 15.sp,
                maxLines = 1,
            )
        }
        Text(
            text = label,
            color = JigsawColors.CandyPurpleDeep.copy(alpha = 0.75f),
            fontWeight = FontWeight.ExtraBold,
            fontSize = 10.sp,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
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
            .border(3.dp, Color.White, RoundedCornerShape(24.dp))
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
                        painter = painterResource(R.drawable.ic_lock),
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
