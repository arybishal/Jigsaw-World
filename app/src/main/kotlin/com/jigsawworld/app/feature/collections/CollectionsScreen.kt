package com.jigsawworld.app.feature.collections

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.jigsawworld.app.ui.components.CandyBackground
import com.jigsawworld.app.ui.components.CandyProgress
import com.jigsawworld.app.ui.components.HudPill
import com.jigsawworld.app.ui.components.StarRow
import com.jigsawworld.app.ui.components.collectionAccent
import com.jigsawworld.app.ui.components.rememberAssetImage
import com.jigsawworld.app.ui.theme.JigsawColors

/**
 * Candy Arcade collections (direction B): "Pick a WORLD!" header and
 * full-width world cards with accent footers, stars, PLAY / lock badges.
 */
@Composable
fun CollectionsScreen(
    onOpenCollection: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val application = LocalContext.current.applicationContext as JigsawApplication
    val viewModel: CollectionsViewModel = viewModel(
        factory = viewModelFactory { initializer { CollectionsViewModel(application) } },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val soundManager = application.container.soundManager

    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    CandyBackground(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 116.dp),
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_cutout_mascot),
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pick a",
                            color = Color.White,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Black,
                            lineHeight = 30.sp,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            text = "WORLD!",
                            color = JigsawColors.CandyYellow,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Black,
                            lineHeight = 30.sp,
                        )
                    }
                    HudPill(
                        text = "${state.completedLevels} / ${state.totalLevels} done",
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

            items(state.collections, key = { it.id }) { card ->
                WorldCard(
                    card = card,
                    onOpen = {
                        soundManager.playButton()
                        onOpenCollection(card.id)
                    },
                    // Locked world: wrong sound only, no navigation.
                    onLocked = { soundManager.playWrong() },
                )
            }
        }
    }
}

@Composable
private fun WorldCard(card: CollectionCard, onOpen: () -> Unit, onLocked: () -> Unit) {
    val cover = rememberAssetImage(card.coverPath, targetWidth = 640)
    val accent = collectionAccent(card.index)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(10.dp, RoundedCornerShape(26.dp))
            .clip(RoundedCornerShape(26.dp))
            .background(accent)
            .semantics(mergeDescendants = true) { }
            .clickable(onClick = if (card.unlocked) onOpen else onLocked),
    ) {
        Box {
            val image = cover
            if (image != null) {
                Image(
                    bitmap = image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                        .alpha(if (card.unlocked) 1f else 0.72f),
                )
            } else {
                Box(Modifier.fillMaxWidth().height(132.dp).background(Color.White.copy(alpha = 0.25f)))
            }
            if (card.unlocked) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .clip(RoundedCornerShape(50))
                        .background(JigsawColors.CandyGreen)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Text("PLAY", color = Color.White, fontWeight = FontWeight.Black, fontSize = 15.sp)
                }
            } else {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(JigsawColors.CandyPurpleDeep.copy(alpha = 0.88f))
                        .padding(9.dp),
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
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = card.title,
                    color = Color.White,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (card.unlocked) {
                    // Star row shows collection progress in thirds; exact count is in text.
                    val filled = when {
                        card.stars <= 0 -> 0
                        card.stars >= card.maxStars -> 3
                        card.stars * 3 >= card.maxStars * 2 -> 2
                        else -> 1
                    }
                    StarRow(earned = filled)
                }
            }
            Text(
                text = if (card.unlocked) {
                    "${card.completed}/${card.total} complete • ★ ${card.stars}/${card.maxStars}"
                } else if (card.previousShortTitle.isNotEmpty()) {
                    "Finish ${card.neededToUnlock} more ${card.previousShortTitle} puzzles to unlock"
                } else {
                    stringResource(R.string.collections_locked_until, card.neededToUnlock)
                },
                color = Color.White.copy(alpha = 0.94f),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            if (card.unlocked) {
                CandyProgress(
                    fraction = if (card.total == 0) 0f else card.completed.toFloat() / card.total,
                )
            }
        }
    }
}
