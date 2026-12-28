package com.jigsawworld.app.feature.collections

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.jigsawworld.app.JigsawApplication
import com.jigsawworld.app.R
import com.jigsawworld.app.domain.Difficulty
import com.jigsawworld.app.ui.components.CandyBackground
import com.jigsawworld.app.ui.components.rememberAssetImage
import com.jigsawworld.app.ui.theme.JigsawColors

/**
 * Collection level grid, Candy style (v1.1.12). Three columns of
 * fixed-height white cards; every text row is full card width with
 * maxLines = 1, so completed cards can never wrap text
 * letter-by-letter the way the old 4-column stars-squeezed row did.
 */
@Composable
fun CollectionDetailScreen(
    collectionId: String,
    onBack: () -> Unit,
    onOpenLevel: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val application = LocalContext.current.applicationContext as JigsawApplication
    val viewModel: CollectionDetailViewModel = viewModel(
        key = collectionId,
        factory = viewModelFactory { initializer { CollectionDetailViewModel(application, collectionId) } },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val soundManager = application.container.soundManager

    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    // First playable tile gets the clear "next" play treatment.
    val nextId = state.tiles.firstOrNull {
        it.state == LevelTileState.IN_PROGRESS || it.state == LevelTileState.AVAILABLE
    }?.id
    val totalStars = state.tiles.sumOf { it.stars }

    CandyBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .shadow(6.dp, RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp))
                        .background(JigsawColors.CandyYellow)
                        .clickable {
                            soundManager.playButton()
                            onBack()
                        }
                        .padding(11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.common_back),
                        tint = JigsawColors.CandyInk,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Text(
                    text = state.title,
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Black,
                    lineHeight = 30.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                )
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(JigsawColors.CandyYellow)
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.collections_completed_count,
                                state.completed,
                                state.total,
                            ),
                            color = JigsawColors.CandyInk,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                        )
                    }
                    if (state.total > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_star),
                                contentDescription = null,
                                tint = Color.Unspecified,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "$totalStars/${state.total * 3}",
                                color = JigsawColors.CandyInk,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            if (state.loading) {
                Text(
                    text = stringResource(R.string.common_loading),
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 24.dp),
                )
            }

            val error = state.error
            if (error != null) {
                Text(
                    text = error,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 24.dp),
                )
            }

            LazyVerticalGrid(
                // 3 columns: at 360dp each card is ~101dp wide, enough
                // for "144 pieces" on one line. 4 columns (~74dp) was
                // the root cause of the letter-by-letter wrap.
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 2.dp, bottom = 40.dp),
            ) {
                items(state.tiles, key = { it.id }) { tile ->
                    LevelTileCard(
                        tile = tile,
                        isNext = tile.id == nextId,
                        onClick = {
                            if (tile.state == LevelTileState.LOCKED) {
                                soundManager.playWrong()
                            } else {
                                soundManager.playButton()
                                onOpenLevel(tile.id)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun LevelTileCard(tile: LevelTile, isNext: Boolean, onClick: () -> Unit) {
    val image = rememberAssetImage(tile.imagePath, targetWidth = 320)
    val unlocked = tile.state != LevelTileState.LOCKED
    val completed = tile.state == LevelTileState.COMPLETED
    val stateLabel = when (tile.state) {
        LevelTileState.LOCKED -> stringResource(R.string.level_state_locked)
        LevelTileState.AVAILABLE -> stringResource(R.string.level_state_available)
        LevelTileState.IN_PROGRESS -> stringResource(R.string.level_state_in_progress)
        LevelTileState.COMPLETED -> stringResource(R.string.level_state_completed)
    }
    val description = stringResource(
        R.string.level_tile_description,
        tile.number,
        stateLabel,
        tile.pieceCount,
    )
    val tier = Difficulty.tier(tile.pieceCount)
    val borderColor = when {
        completed -> JigsawColors.CandyGreen
        isNext -> JigsawColors.CandyYellow
        else -> Color.White
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .border(3.dp, borderColor, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(8.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = description
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(14.dp))
                .background(JigsawColors.Divider),
        ) {
            if (image != null) {
                Image(
                    bitmap = image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (!unlocked) {
                // Dimmed but still recognizable, with a clear lock badge.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.42f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(JigsawColors.CandyPurpleDeep.copy(alpha = 0.9f))
                            .padding(7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_lock),
                            contentDescription = null,
                            tint = Color.Unspecified,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            } else if (isNext) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(34.dp)
                        .shadow(4.dp, CircleShape)
                        .clip(CircleShape)
                        .background(JigsawColors.CandyGreen)
                        .border(2.dp, Color.White, CircleShape)
                        .padding(7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_play),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Level + stars row: full width, stars never squeeze text below.
        Row(
            modifier = Modifier.fillMaxWidth().height(22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.level_number, tile.number),
                color = if (unlocked) JigsawColors.CandyInk else JigsawColors.TextSecondary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
            )
            if (completed) {
                Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                    repeat(3) { index ->
                        Icon(
                            painter = painterResource(R.drawable.ic_star),
                            contentDescription = if (index < tile.stars) {
                                stringResource(R.string.level_star_earned)
                            } else {
                                stringResource(R.string.level_star_empty)
                            },
                            tint = Color.Unspecified,
                            modifier = Modifier
                                .size(16.dp)
                                .alpha(if (index < tile.stars) 1f else 0.25f),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        // Difficulty pill on its own row.
        Box(
            modifier = Modifier
                .height(22.dp)
                .clip(RoundedCornerShape(50))
                .background(tierColor(tier.label))
                .padding(horizontal = 9.dp, vertical = 3.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = tier.label,
                color = if (tier.label == "BOSS") JigsawColors.CandyYellow else Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
            )
        }

        Spacer(Modifier.height(5.dp))

        Text(
            text = stringResource(R.string.level_pieces, tile.pieceCount),
            color = if (unlocked) JigsawColors.TextPrimary else JigsawColors.TextSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth().height(18.dp),
        )
        Text(
            text = stringResource(R.string.level_coins_reward, tier.rewardCoins),
            color = Color(0xFFB45309),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth().height(17.dp),
        )
    }
}

/** Tier pill colours: Boss levels get the black-and-gold treatment. */
private fun tierColor(label: String): Color = when (label) {
    "Easy" -> JigsawColors.CandyGreenDark
    "Medium" -> JigsawColors.CandyBlue
    "Hard" -> JigsawColors.CandyOrange
    "Ultra Hard" -> JigsawColors.CandyPink
    "BOSS" -> Color(0xFF1A1A1A)
    else -> JigsawColors.CandyTeal
}
