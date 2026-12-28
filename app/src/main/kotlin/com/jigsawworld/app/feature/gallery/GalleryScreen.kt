package com.jigsawworld.app.feature.gallery

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.jigsawworld.app.JigsawApplication
import com.jigsawworld.app.R
import com.jigsawworld.app.data.progress.CompletionRecord
import com.jigsawworld.app.data.progress.CompletionSource
import com.jigsawworld.app.feature.daily.DailyArtworkGenerator
import com.jigsawworld.app.feature.gameplay.formatElapsed
import com.jigsawworld.app.ui.components.rememberAssetImage
import com.jigsawworld.app.ui.components.rememberFileImage
import com.jigsawworld.app.ui.theme.JigsawColors
import com.jigsawworld.app.ui.theme.JigsawRadii
import com.jigsawworld.app.ui.theme.JigsawSpacing
import java.io.File
import java.text.DateFormat
import java.util.Date

@Composable
fun GalleryScreen(modifier: Modifier = Modifier) {
    val application = LocalContext.current.applicationContext as JigsawApplication
    val viewModel: GalleryViewModel = viewModel(
        factory = viewModelFactory { initializer { GalleryViewModel(application) } },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val soundManager = application.container.soundManager

    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 150.dp),
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        horizontalArrangement = Arrangement.spacedBy(JigsawSpacing.Md),
        verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Md),
        contentPadding = PaddingValues(
            start = JigsawSpacing.Xl,
            end = JigsawSpacing.Xl,
            top = JigsawSpacing.Xxl,
            bottom = 116.dp,
        ),
    ) {
        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Xs)) {
                Text(
                    text = stringResource(R.string.gallery_title),
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = stringResource(R.string.gallery_count, state.total),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(JigsawSpacing.Sm)) {
                items(GalleryFilter.entries) { filter ->
                    FilterChip(
                        selected = state.filter == filter,
                        onClick = {
                            soundManager.playButton()
                            viewModel.onFilterSelected(filter)
                        },
                        label = { Text(text = filterLabel(filter)) },
                    )
                }
            }
        }

        if (state.loading) {
            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                Text(
                    text = stringResource(R.string.common_loading),
                    style = MaterialTheme.typography.bodyLarge,
                    color = JigsawColors.TextSecondary,
                )
            }
        }

        val error = state.error
        if (error != null) {
            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        if (!state.loading && error == null && state.items.isEmpty()) {
            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = JigsawColors.Surface),
                ) {
                    Column(
                        modifier = Modifier.padding(JigsawSpacing.Lg),
                        verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Xs),
                    ) {
                        Text(
                            text = stringResource(R.string.gallery_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = JigsawColors.TextPrimary,
                        )
                        Text(
                            text = stringResource(R.string.gallery_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = JigsawColors.TextSecondary,
                        )
                    }
                }
            }
        }

        items(state.items, key = { it.completionId }) { record ->
            GalleryCard(
                record = record,
                onClick = {
                    soundManager.playButton()
                    viewModel.onOpen(record)
                },
            )
        }
    }

    val selected = state.selected
    if (selected != null) {
        GalleryDetail(
            record = selected,
            photoDirectory = application.container.photoDirectory,
            onClose = {
                soundManager.playButton()
                viewModel.onCloseDetail()
            },
        )
    }
}

@Composable
private fun filterLabel(filter: GalleryFilter): String = stringResource(
    when (filter) {
        GalleryFilter.ALL -> R.string.gallery_filter_all
        GalleryFilter.CLASSIC -> R.string.gallery_filter_classic
        GalleryFilter.CUSTOM -> R.string.gallery_filter_custom
        GalleryFilter.DAILY -> R.string.gallery_filter_daily
    },
)

@Composable
private fun sourceLabel(source: CompletionSource): String = stringResource(
    when (source) {
        CompletionSource.CLASSIC -> R.string.gallery_filter_classic
        CompletionSource.CUSTOM -> R.string.gallery_filter_custom
        CompletionSource.DAILY -> R.string.gallery_filter_daily
    },
)

@Composable
private fun GalleryImage(
    record: CompletionRecord,
    photoDirectory: File,
    modifier: Modifier = Modifier,
    targetWidth: Int = 480,
) {
    val image = when {
        // Monthly daily artwork is generated from its date, not a file.
        record.imageRef.startsWith("daily:") -> rememberDailyGalleryImage(
            isoDate = record.imageRef.removePrefix("daily:"),
            targetWidth = targetWidth,
        )
        record.assetImage -> rememberAssetImage(path = record.imageRef, targetWidth = targetWidth)
        else -> rememberFileImage(file = File(photoDirectory, record.imageRef), targetWidth = targetWidth)
    }
    Box(modifier = modifier.background(JigsawColors.Divider)) {
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = stringResource(R.string.gallery_missing_image),
                style = MaterialTheme.typography.labelMedium,
                color = JigsawColors.TextSecondary,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(JigsawSpacing.Sm),
            )
        }
    }
}

@Composable
private fun GalleryCard(record: CompletionRecord, onClick: () -> Unit) {
    val application = LocalContext.current.applicationContext as JigsawApplication
    val dateText = remember(record.completedAtEpochMillis) {
        DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(record.completedAtEpochMillis))
    }
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = JigsawColors.Surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column {
            GalleryImage(
                record = record,
                photoDirectory = application.container.photoDirectory,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f),
                targetWidth = 320,
            )
            Column(
                modifier = Modifier.padding(JigsawSpacing.Sm),
                verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Xs),
            ) {
                Text(
                    text = record.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = JigsawColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(
                        R.string.gallery_pieces_time,
                        record.pieceCount,
                        formatElapsed(record.elapsedMillis),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = JigsawColors.TextSecondary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(JigsawSpacing.Xs)) {
                    Text(
                        text = sourceLabel(record.source),
                        style = MaterialTheme.typography.labelSmall,
                        color = JigsawColors.Primary,
                    )
                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.labelSmall,
                        color = JigsawColors.TextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun GalleryDetail(
    record: CompletionRecord,
    photoDirectory: File,
    onClose: () -> Unit,
) {
    val dateText = remember(record.completedAtEpochMillis) {
        DateFormat.getDateInstance(DateFormat.FULL).format(Date(record.completedAtEpochMillis))
    }
    Dialog(onDismissRequest = onClose) {
        Card(shape = MaterialTheme.shapes.large) {
            Column(
                modifier = Modifier.padding(JigsawSpacing.Xl),
                verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Sm),
            ) {
                Text(
                    text = record.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = JigsawColors.TextPrimary,
                )
                GalleryImage(
                    record = record,
                    photoDirectory = photoDirectory,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(JigsawRadii.Small)),
                    targetWidth = 960,
                )
                Text(
                    text = stringResource(
                        R.string.gallery_detail_line,
                        sourceLabel(record.source),
                        record.pieceCount,
                        formatElapsed(record.elapsedMillis),
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = JigsawColors.TextPrimary,
                )
                Text(
                    text = stringResource(R.string.gallery_detail_stars, record.stars),
                    style = MaterialTheme.typography.bodyMedium,
                    color = JigsawColors.Highlight,
                )
                Text(
                    text = stringResource(R.string.gallery_detail_date, dateText),
                    style = MaterialTheme.typography.bodyMedium,
                    color = JigsawColors.TextSecondary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onClose) {
                        Text(text = stringResource(R.string.gallery_close))
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberDailyGalleryImage(
    isoDate: String,
    targetWidth: Int,
): androidx.compose.ui.graphics.ImageBitmap? {
    val image by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(
        initialValue = null,
        isoDate,
        targetWidth,
    ) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            DailyArtworkGenerator.bitmapForIso(
                isoDate,
                targetWidth,
                targetWidth * 3 / 4,
            )?.asImageBitmap()
        }
    }
    return image
}
