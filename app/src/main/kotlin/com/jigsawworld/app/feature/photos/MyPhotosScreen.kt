package com.jigsawworld.app.feature.photos

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.jigsawworld.app.JigsawApplication
import com.jigsawworld.app.R
import com.jigsawworld.app.data.photo.CustomPuzzle
import com.jigsawworld.app.ui.components.rememberFileImage
import com.jigsawworld.app.ui.theme.JigsawColors
import com.jigsawworld.app.ui.theme.JigsawRadii
import com.jigsawworld.app.ui.theme.JigsawSpacing
import java.io.File
import java.text.DateFormat
import java.util.Date

@Composable
fun MyPhotosScreen(
    onOpenPuzzle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val application = LocalContext.current.applicationContext as JigsawApplication
    val viewModel: MyPhotosViewModel = viewModel(
        factory = viewModelFactory { initializer { MyPhotosViewModel(application) } },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val soundManager = application.container.soundManager

    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.onPhotoPicked(uri)
    }

    LaunchedEffect(state.createdPuzzleId) {
        val createdId = state.createdPuzzleId
        if (createdId != null) {
            viewModel.consumeCreatedPuzzle()
            onOpenPuzzle(createdId)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = JigsawSpacing.Xl, end = JigsawSpacing.Xl, top = JigsawSpacing.Xxl, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Lg),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Xs)) {
                Text(
                    text = stringResource(R.string.my_photos_title),
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = stringResource(R.string.photos_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            Button(
                onClick = {
                    soundManager.playButton()
                    picker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = stringResource(R.string.photos_add))
            }
        }

        val error = state.error
        if (error != null) {
            item {
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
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
        } else if (state.items.isEmpty() && error == null) {
            item {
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
                            text = stringResource(R.string.photos_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = JigsawColors.TextPrimary,
                        )
                        Text(
                            text = stringResource(R.string.photos_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = JigsawColors.TextSecondary,
                        )
                    }
                }
            }
        }

        items(state.items, key = { it.id }) { puzzle ->
            CustomPuzzleCard(
                puzzle = puzzle,
                thumbnail = File(application.container.photoDirectory, puzzle.thumbnailFileName),
                onPlay = {
                    soundManager.playButton()
                    onOpenPuzzle(puzzle.id)
                },
                onDelete = {
                    soundManager.playButton()
                    viewModel.onRequestDelete(puzzle)
                },
            )
        }
    }

    val preview = state.preview
    if (state.creating && preview != null) {
        CreatePuzzleDialog(
            preview = preview,
            pieceCounts = state.pieceCounts,
            maxPieceCount = state.maxPieceCount,
            selectedCount = state.selectedPieceCount,
            importing = state.importing,
            error = state.createError,
            onSelectCount = { count ->
                soundManager.playButton()
                viewModel.onPieceCountSelected(count)
            },
            onCreate = {
                soundManager.playButton()
                viewModel.onCreatePuzzle()
            },
            onDismiss = {
                soundManager.playButton()
                viewModel.onDismissCreate()
            },
        )
    }

    val deleteTarget = state.deleteTarget
    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = viewModel::onCancelDelete,
            title = { Text(text = stringResource(R.string.photos_delete_title)) },
            text = { Text(text = stringResource(R.string.photos_delete_message)) },
            confirmButton = {
                TextButton(onClick = {
                    soundManager.playButton()
                    viewModel.onConfirmDelete()
                }) {
                    Text(text = stringResource(R.string.common_delete), color = JigsawColors.Error)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    soundManager.playButton()
                    viewModel.onCancelDelete()
                }) {
                    Text(text = stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

@Composable
private fun CustomPuzzleCard(
    puzzle: CustomPuzzle,
    thumbnail: File,
    onPlay: () -> Unit,
    onDelete: () -> Unit,
) {
    val image = rememberFileImage(thumbnail, targetWidth = 320)
    val dateText = remember(puzzle.createdAtEpochMillis) {
        DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(puzzle.createdAtEpochMillis))
    }
    Card(
        onClick = onPlay,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = JigsawColors.Surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Row(
            modifier = Modifier.padding(JigsawSpacing.Md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(JigsawSpacing.Md),
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(JigsawRadii.Small)),
            ) {
                if (image != null) {
                    Image(
                        bitmap = image,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Xs),
            ) {
                Text(
                    text = puzzle.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = JigsawColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.photos_pieces_and_date, puzzle.pieceCount, dateText),
                    style = MaterialTheme.typography.bodyMedium,
                    color = JigsawColors.TextSecondary,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = stringResource(R.string.photos_delete_description, puzzle.displayName),
                    tint = JigsawColors.TextSecondary,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreatePuzzleDialog(
    preview: ImageBitmap,
    pieceCounts: List<Int>,
    maxPieceCount: Int,
    selectedCount: Int,
    importing: Boolean,
    error: String?,
    onSelectCount: (Int) -> Unit,
    onCreate: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = { if (!importing) onDismiss() }) {
        Card(shape = MaterialTheme.shapes.large) {
            Column(
                modifier = Modifier.padding(JigsawSpacing.Xl),
                verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Md),
            ) {
                Text(
                    text = stringResource(R.string.photos_create_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = JigsawColors.TextPrimary,
                )
                Image(
                    bitmap = preview,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(JigsawRadii.Small)),
                )
                Text(
                    text = stringResource(R.string.photos_crop_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = JigsawColors.TextSecondary,
                )
                Text(
                    text = stringResource(R.string.photos_piece_count_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = JigsawColors.TextPrimary,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(JigsawSpacing.Sm),
                    verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Xs),
                ) {
                    pieceCounts.forEach { count ->
                        FilterChip(
                            selected = count == selectedCount,
                            onClick = { onSelectCount(count) },
                            label = { Text(text = "$count · +${com.jigsawworld.app.domain.Difficulty.rewardCoins(count)}") },
                            enabled = !importing,
                        )
                    }
                }
                if (maxPieceCount < 256) {
                    Text(
                        text = stringResource(R.string.photos_limit_note, maxPieceCount),
                        style = MaterialTheme.typography.bodyMedium,
                        color = JigsawColors.TextSecondary,
                    )
                }
                if (error != null) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (importing) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(JigsawSpacing.Sm),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(
                            text = stringResource(R.string.photos_creating),
                            style = MaterialTheme.typography.bodyMedium,
                            color = JigsawColors.TextSecondary,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(JigsawSpacing.Sm),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !importing,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(text = stringResource(R.string.common_cancel))
                    }
                    Button(
                        onClick = onCreate,
                        enabled = !importing,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(text = stringResource(R.string.photos_create_button))
                    }
                }
            }
        }
    }
}
