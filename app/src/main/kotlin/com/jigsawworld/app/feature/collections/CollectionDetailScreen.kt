package com.jigsawworld.app.feature.collections

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.jigsawworld.app.JigsawApplication
import com.jigsawworld.app.R
import com.jigsawworld.app.ui.components.rememberAssetImage
import com.jigsawworld.app.ui.theme.JigsawColors
import com.jigsawworld.app.ui.theme.JigsawRadii
import com.jigsawworld.app.ui.theme.JigsawSizes
import com.jigsawworld.app.ui.theme.JigsawSpacing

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

    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = JigsawSpacing.Lg),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = JigsawSpacing.Lg, bottom = JigsawSpacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(JigsawSpacing.Xs),
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.common_back),
                    tint = JigsawColors.TextPrimary,
                )
            }
            Text(
                text = state.title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
            Text(
                text = stringResource(R.string.collections_completed_count, state.completed, state.total),
                style = MaterialTheme.typography.labelLarge,
                color = JigsawColors.TextSecondary,
            )
        }

        if (state.loading) {
            Text(
                text = stringResource(R.string.common_loading),
                style = MaterialTheme.typography.bodyLarge,
                color = JigsawColors.TextSecondary,
                modifier = Modifier.padding(top = JigsawSpacing.Xl),
            )
        }

        val error = state.error
        if (error != null) {
            Text(
                text = error,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = JigsawSpacing.Xl),
            )
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 104.dp),
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(JigsawSpacing.Md),
            verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Md),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                top = JigsawSpacing.Sm,
                bottom = JigsawSpacing.Xxxl,
            ),
        ) {
            items(state.tiles, key = { it.id }) { tile ->
                LevelTileCard(tile = tile, onClick = { onOpenLevel(tile.id) })
            }
        }
    }
}

@Composable
private fun LevelTileCard(tile: LevelTile, onClick: () -> Unit) {
    val image = rememberAssetImage(tile.imagePath, targetWidth = 320)
    val unlocked = tile.state == LevelTileState.AVAILABLE ||
        tile.state == LevelTileState.IN_PROGRESS ||
        tile.state == LevelTileState.COMPLETED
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

    Card(
        onClick = onClick,
        enabled = unlocked,
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = description
            },
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (unlocked) JigsawColors.Surface else JigsawColors.Divider,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (unlocked) 2.dp else 0.dp),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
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
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x99F7F8FC)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_3d_lock),
                            contentDescription = null,
                            modifier = Modifier.size(36.dp),
                            tint = Color.Unspecified,
                        )
                    }
                }
                if (tile.state == LevelTileState.IN_PROGRESS) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(JigsawSpacing.Xs)
                            .size(28.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_3d_play),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            tint = Color.Unspecified,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = JigsawSpacing.Sm, vertical = JigsawSpacing.Sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.level_number, tile.number),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (unlocked) JigsawColors.TextPrimary else JigsawColors.TextSecondary,
                    )
                    Text(
                        text = stringResource(R.string.level_pieces, tile.pieceCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = JigsawColors.TextSecondary,
                    )
                }
                if (tile.state == LevelTileState.COMPLETED) {
                    Row {
                        repeat(3) { index ->
                            Icon(
                                painter = painterResource(R.drawable.ic_3d_star),
                                contentDescription = if (index < tile.stars) {
                                    stringResource(R.string.level_star_earned)
                                } else {
                                    stringResource(R.string.level_star_empty)
                                },
                                modifier = Modifier
                                    .size(16.dp)
                                    .alpha(if (index < tile.stars) 1f else 0.25f),
                                tint = Color.Unspecified,
                            )
                        }
                    }
                } else if (tile.state == LevelTileState.IN_PROGRESS || tile.state == LevelTileState.AVAILABLE) {
                    Icon(
                        painter = painterResource(R.drawable.ic_3d_play),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = Color.Unspecified,
                    )
                }
            }
        }
    }
}
