package com.jigsawworld.app.feature.collections

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.compose.ui.platform.LocalContext
import com.jigsawworld.app.JigsawApplication
import com.jigsawworld.app.R
import com.jigsawworld.app.ui.components.rememberAssetImage
import com.jigsawworld.app.ui.theme.JigsawColors
import com.jigsawworld.app.ui.theme.JigsawSpacing
import com.jigsawworld.app.ui.theme.JigsawRadii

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

    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = JigsawSpacing.Xl),
        verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Lg),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = JigsawSpacing.Xxl),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Xs)) {
                Text(
                    text = stringResource(R.string.collections_title),
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = stringResource(
                        R.string.collections_progress,
                        state.completedLevels,
                        state.totalLevels.coerceAtLeast(0),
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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

        items(state.collections, key = { it.id }) { card ->
            CollectionRow(card = card, onOpen = { onOpenCollection(card.id) })
        }
    }
}

@Composable
private fun CollectionRow(card: CollectionCard, onOpen: () -> Unit) {
    val cover = rememberAssetImage(card.coverPath, targetWidth = 320)
    val onClick = if (card.unlocked) onOpen else null
    Card(
        onClick = { onClick?.invoke() },
        enabled = card.unlocked,
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                if (!card.unlocked) {
                    disabled()
                }
            },
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (card.unlocked) JigsawColors.Surface else JigsawColors.Divider,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (card.unlocked) 2.dp else 0.dp),
    ) {
        Box {
            Row(
                modifier = Modifier.padding(JigsawSpacing.Md),
                horizontalArrangement = Arrangement.spacedBy(JigsawSpacing.Md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val image = cover
                if (image != null) {
                    Image(
                        bitmap = image,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(88.dp)
                            .clip(RoundedCornerShape(JigsawRadii.Small)),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Xs),
                ) {
                    Text(
                        text = card.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (card.unlocked) JigsawColors.TextPrimary else JigsawColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (card.unlocked) {
                            stringResource(R.string.collections_completed_count, card.completed, card.total)
                        } else {
                            stringResource(R.string.collections_locked_until, card.neededToUnlock)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = JigsawColors.TextSecondary,
                    )
                    if (card.unlocked) {
                        LinearProgressIndicator(
                            progress = { if (card.total == 0) 0f else card.completed.toFloat() / card.total },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = JigsawSpacing.Xs),
                            color = JigsawColors.Primary,
                            trackColor = JigsawColors.Divider,
                        )
                    }
                }
            }
        }
    }
}
