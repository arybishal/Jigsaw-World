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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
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
import com.jigsawworld.app.ui.components.collectionAccent
import com.jigsawworld.app.ui.components.rememberAssetImage
import com.jigsawworld.app.ui.theme.JigsawColors

/**
 * Candy Arcade collections (direction B): "Pick a WORLD!" header and
 * full-width world cards with accent footers, star count, lock badges.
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 120.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = Color.White)) { append("Pick a ") }
                            withStyle(SpanStyle(color = JigsawColors.CandyYellow)) { append("WORLD!") }
                        },
                        fontSize = 29.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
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
                    modifier = Modifier.fillMaxWidth().height(104.dp),
                )
            } else {
                Box(Modifier.fillMaxWidth().height(104.dp).background(Color.White.copy(alpha = 0.25f)))
            }
            if (!card.unlocked) {
                // Locked worlds read as locked at a glance: dimmed cover + flat lock badge.
                Box(Modifier.fillMaxWidth().height(104.dp).background(Color.Black.copy(alpha = 0.42f)))
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(JigsawColors.CandyPurpleDeep.copy(alpha = 0.92f))
                        .padding(10.dp),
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
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = card.title,
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (card.unlocked) {
                    Text(
                        text = "›",
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
            }
            if (card.unlocked) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${card.completed}/${card.total} complete  •  ",
                        color = Color.White.copy(alpha = 0.96f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Icon(
                        painter = painterResource(R.drawable.ic_star),
                        contentDescription = null,
                        tint = Color.Unspecified,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = " ${card.stars}/${card.maxStars}",
                        color = Color.White.copy(alpha = 0.96f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                CandyProgress(
                    fraction = if (card.total == 0) 0f else card.completed.toFloat() / card.total,
                )
            } else {
                Text(
                    text = if (card.previousShortTitle.isNotEmpty()) {
                        "Finish ${card.neededToUnlock} more ${card.previousShortTitle} puzzles to unlock"
                    } else {
                        stringResource(R.string.collections_locked_until, card.neededToUnlock)
                    },
                    color = Color.White.copy(alpha = 0.96f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CandyProgress(
                        fraction = if (card.unlockRequired == 0) 0f
                        else card.unlockDone.toFloat() / card.unlockRequired,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "  ${card.unlockDone}/${card.unlockRequired}",
                        color = Color.White.copy(alpha = 0.96f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
