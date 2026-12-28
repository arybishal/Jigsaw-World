package com.jigsawworld.app.feature.gameplay

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.jigsawworld.app.JigsawApplication
import com.jigsawworld.app.R
import com.jigsawworld.app.ui.theme.JigsawColors
import com.jigsawworld.app.ui.theme.JigsawRadii
import com.jigsawworld.app.ui.theme.JigsawSpacing
import com.jigsawworld.gameengine.geometry.PieceGeometry
import com.jigsawworld.gameengine.geometry.Vec2
import com.jigsawworld.gameengine.session.SnapTolerance
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay

private val TrayPieceSize = 92.dp

/** Smallest accepted finger offset from a piece centre, on any board size. */
private val SnapMinPointer = 12.dp

private data class DragState(
    val pieceId: Int,
    val pointer: Offset,
    /** Pointer minus the piece centre when the drag started. */
    val grab: Offset,
)

@Composable
fun GameplayScreen(
    target: PuzzleTarget,
    onBack: () -> Unit,
    onOpenNextLevel: (String) -> Unit,
    onGoHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val application = LocalContext.current.applicationContext as JigsawApplication
    val viewModel: GameplayViewModel = viewModel(
        key = target.key,
        factory = viewModelFactory { initializer { GameplayViewModel(application, target) } },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val density = LocalDensity.current

    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var boardOrigin by remember { mutableStateOf(Offset.Zero) }
    var boardSize by remember { mutableStateOf(IntSize.Zero) }
    var drag by remember { mutableStateOf<DragState?>(null) }
    val geometryForBounds = state.geometry
    val boundsById = remember(geometryForBounds) {
        geometryForBounds?.pieces?.map { it.outlineBounds() }
    }

    val leave = {
        viewModel.onLeave()
        onBack()
    }
    BackHandler(onBack = leave)

    LaunchedEffect(state.feedbackTick) {
        if (state.rejection != null) {
            delay(1800)
            viewModel.clearFeedback()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates -> rootOrigin = coordinates.positionInRoot() },
    ) {
        when {
            state.loading -> LoadingBody()
            state.error != null -> ErrorBody(message = state.error ?: "")
            state.progress != null && state.geometry != null && state.image != null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                ) {
                    GameplayTopBar(
                        state = state,
                        onBack = leave,
                        onPause = viewModel::onPause,
                        onHint = viewModel::onHint,
                        onTogglePreview = viewModel::onTogglePreview,
                    )
                    val rejection = state.rejection
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                            .padding(horizontal = JigsawSpacing.Xl),
                    ) {
                        if (rejection != null) {
                            Text(
                                text = stringResource(R.string.gameplay_wrong_drop),
                                style = MaterialTheme.typography.labelLarge,
                                color = JigsawColors.Error,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = JigsawSpacing.Md),
                        contentAlignment = Alignment.Center,
                    ) {
                        PuzzleBoard(
                            state = state,
                            modifier = Modifier.aspectRatio(4f / 3f),
                            onBoardTap = viewModel::onBoardTap,
                            onPositioned = { origin, size ->
                                boardOrigin = origin
                                boardSize = size
                            },
                        )
                    }
                    PieceTray(
                        state = state,
                        boundsById = boundsById,
                        onDragStart = { pieceId, pointer, grab -> drag = DragState(pieceId, pointer, grab) },
                        onDrag = { amount ->
                            drag = drag?.let { it.copy(pointer = it.pointer + amount) }
                        },
                        onDragEnd = {
                            val current = drag
                            drag = null
                            if (current != null) {
                                val geometry = state.geometry
                                val piece = geometry?.pieces?.getOrNull(current.pieceId)
                                val cellPx = if (state.columns == 0) 0f else boardSize.width.toFloat() / state.columns
                                if (piece != null && cellPx > 0f) {
                                    val bounds = boundsById?.getOrNull(current.pieceId) ?: piece.outlineBounds()
                                    val boxPx = bounds.maxDim.toFloat() * cellPx
                                    val boxLeft = current.pointer.x - rootOrigin.x - current.grab.x - boxPx / 2f
                                    val boxTop = current.pointer.y - rootOrigin.y - current.grab.y - boxPx / 2f
                                    val boardLeft = boardOrigin.x - rootOrigin.x
                                    val boardTop = boardOrigin.y - rootOrigin.y
                                    // The outline is in board cell units, so remove the piece's own
                                    // cell and keep only the tab overhang.
                                    val overhangX = bounds.minX - piece.piece.column
                                    val overhangY = bounds.minY - piece.piece.row
                                    val minPointerPx = with(density) { SnapMinPointer.toPx() }
                                    viewModel.onDrop(
                                        current.pieceId,
                                        Vec2(
                                            (boxLeft - boardLeft) / cellPx - overhangX,
                                            (boxTop - boardTop) / cellPx - overhangY,
                                        ),
                                        SnapTolerance.cellsFor(cellPx, minPointerPx),
                                    )
                                }
                            }
                        },
                        onSelect = viewModel::onSelectPiece,
                    )
                }

                val dragging = drag
                if (dragging != null) {
                    val piece = state.geometry?.pieces?.getOrNull(dragging.pieceId)
                    val image = state.image
                    if (piece != null && image != null) {
                        val dragCellPx =
                            if (state.columns == 0 || boardSize.width == 0) {
                                0f
                            } else {
                                boardSize.width.toFloat() / state.columns
                            }
                        val bounds = boundsById?.getOrNull(dragging.pieceId) ?: piece.outlineBounds()
                        val dragBoxPx = bounds.maxDim.toFloat() * dragCellPx
                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        (dragging.pointer.x - rootOrigin.x - dragging.grab.x - dragBoxPx / 2f).roundToInt(),
                                        (dragging.pointer.y - rootOrigin.y - dragging.grab.y - dragBoxPx / 2f).roundToInt(),
                                    )
                                }
                                .size(with(density) { dragBoxPx.toDp() }),
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawPieceInBox(
                                    image = image,
                                    piece = piece,
                                    bounds = bounds,
                                    rows = state.rows,
                                    columns = state.columns,
                                    boxPx = size.minDimension,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (state.paused) {
            PauseDialog(
                title = state.collectionTitle,
                levelTitle = state.levelTitle,
                elapsed = state.elapsedMillis,
                onResume = viewModel::onResume,
                onRestart = {
                    viewModel.onRestart()
                },
                onExit = leave,
            )
        }

        if (state.completed) {
            CompletionPanel(
                state = state,
                onNextLevel = {
                    val next = state.nextLevelId
                    viewModel.onLeave()
                    if (next != null) onOpenNextLevel(next) else onGoHome()
                },
                onReplay = viewModel::onReplay,
                onHome = {
                    viewModel.onLeave()
                    onGoHome()
                },
            )
        }
    }
}

@Composable
private fun LoadingBody() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(R.string.common_loading),
            style = MaterialTheme.typography.bodyLarge,
            color = JigsawColors.TextSecondary,
        )
    }
}

@Composable
private fun ErrorBody(message: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(JigsawSpacing.Xl),
        )
    }
}

@Composable
private fun GameplayTopBar(
    state: GameplayUiState,
    onBack: () -> Unit,
    onPause: () -> Unit,
    onHint: () -> Unit,
    onTogglePreview: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = JigsawSpacing.Sm, vertical = JigsawSpacing.Xs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.gameplay_back_description),
                    tint = JigsawColors.TextPrimary,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.collectionTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = JigsawColors.TextSecondary,
                    maxLines = 1,
                )
                Text(
                    text = state.levelTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = JigsawColors.TextPrimary,
                    maxLines = 1,
                )
            }
            Text(
                text = formatElapsed(state.elapsedMillis),
                style = MaterialTheme.typography.titleMedium,
                color = JigsawColors.TextPrimary,
                modifier = Modifier
                    .padding(horizontal = JigsawSpacing.Sm)
                    .semantics { contentDescription = "Elapsed time" },
            )
            TextButton(onClick = onPause) {
                Text(text = stringResource(R.string.gameplay_pause))
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = JigsawSpacing.Md, end = JigsawSpacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(
                    R.string.gameplay_progress,
                    state.placedCount,
                    state.pieceCount,
                ),
                style = MaterialTheme.typography.labelLarge,
                color = JigsawColors.TextSecondary,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onHint) {
                Text(
                    text = if (state.hintsUsed == 0) {
                        stringResource(R.string.gameplay_hint)
                    } else {
                        stringResource(R.string.gameplay_hint_used, state.hintsUsed)
                    },
                )
            }
            TextButton(onClick = onTogglePreview) {
                Text(
                    text = if (state.previewVisible) {
                        stringResource(R.string.gameplay_preview_hide)
                    } else {
                        stringResource(R.string.gameplay_preview)
                    },
                )
            }
        }
    }
}

@Composable
private fun PuzzleBoard(
    state: GameplayUiState,
    onBoardTap: (row: Int, column: Int) -> Unit,
    onPositioned: (Offset, IntSize) -> Unit,
    modifier: Modifier = Modifier,
) {
    val geometry = state.geometry ?: return
    val image = state.image ?: return
    val rows = state.rows
    val columns = state.columns
    val placed = state.progress?.placedPieceIds ?: emptySet()
    val hintPieceId = state.hintPieceId
    val hintAlpha = if (hintPieceId != null) 0.9f else 0f
    val placedPaths = remember { PlacedPathCache() }
    val flash = remember { Animatable(0f) }
    val lastPlacedPieceId = state.lastPlacedPieceId
    LaunchedEffect(lastPlacedPieceId) {
        if (lastPlacedPieceId != null) {
            flash.snapTo(1f)
            flash.animateTo(0f, tween(durationMillis = 260))
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(JigsawRadii.Card))
            .semantics {
                contentDescription = "Puzzle board, $rows rows, $columns columns"
            }
            .onGloballyPositioned { coordinates -> onPositioned(coordinates.positionInRoot(), coordinates.size) },
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(columns) {
                    detectTapGestures { offset ->
                        if (columns <= 0) return@detectTapGestures
                        val cellPx = size.width.toFloat() / columns
                        val column = (offset.x / cellPx).toInt()
                        val row = (offset.y / (size.height.toFloat() / rows)).toInt()
                        if (row in 0 until rows && column in 0 until columns) {
                            onBoardTap(row, column)
                        }
                    }
                },
        ) {
            val cellPx = size.width / columns
            drawRoundRect(
                color = JigsawColors.Surface,
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                    JigsawRadii.Card.toPx(),
                    JigsawRadii.Card.toPx(),
                ),
            )
            if (state.previewVisible) {
                drawImage(
                    image = image,
                    alpha = 0.25f,
                    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                    filterQuality = FilterQuality.Medium,
                )
            }
            if (placed.isNotEmpty()) {
                // One image draw for every placed piece keeps 144/256-piece boards
                // cheap: the cost does not grow with the number of placed pieces.
                clipPath(placedPaths.pathFor(geometry, placed, cellPx)) {
                    drawImage(
                        image = image,
                        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                        filterQuality = FilterQuality.Medium,
                    )
                }
            }
            if (lastPlacedPieceId != null && flash.value > 0f) {
                val placedPiece = geometry.pieces.getOrNull(lastPlacedPieceId)
                if (placedPiece != null) {
                    drawPath(
                        path = placedPiece.outline.toComposePath(cellPx),
                        color = JigsawColors.Success.copy(alpha = 0.6f * flash.value),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
            }
            if (hintPieceId != null) {
                val piece = geometry.pieces.getOrNull(hintPieceId)
                if (piece != null && hintPieceId !in placed) {
                    drawPath(
                        path = piece.outline.toComposePath(cellPx),
                        color = JigsawColors.Highlight.copy(alpha = hintAlpha),
                        style = Stroke(width = 3.dp.toPx()),
                    )
                }
            }
            // No target cell is shown for a piece that is touched or dragged:
            // the placement hint appears only after the player uses the Hint button.
            drawRoundRect(
                color = JigsawColors.Divider,
                style = Stroke(width = 2.dp.toPx()),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                    JigsawRadii.Card.toPx(),
                    JigsawRadii.Card.toPx(),
                ),
            )
        }
    }
}

@Composable
private fun PieceTray(
    state: GameplayUiState,
    boundsById: List<PieceBounds>?,
    onDragStart: (pieceId: Int, pointer: Offset, grab: Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    val geometry = state.geometry ?: return
    val image = state.image ?: return
    val remaining = state.remainingPieceIds
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .height(118.dp)
            .background(JigsawColors.Surface),
        contentPadding = PaddingValues(horizontal = JigsawSpacing.Lg, vertical = JigsawSpacing.Md),
        horizontalArrangement = Arrangement.spacedBy(JigsawSpacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(remaining, key = { it }) { pieceId ->
            val piece = geometry.pieces.getOrNull(pieceId) ?: return@items
            TrayPiece(
                pieceId = pieceId,
                piece = piece,
                bounds = boundsById?.getOrNull(pieceId) ?: piece.outlineBounds(),
                image = image,
                rows = state.rows,
                columns = state.columns,
                highlighted = state.hintPieceId == pieceId,
                selected = state.selectedPieceId == pieceId,
                onDragStart = { pointer, grab -> onDragStart(pieceId, pointer, grab) },
                onDrag = onDrag,
                onDragEnd = onDragEnd,
                onSelect = { onSelect(pieceId) },
            )
        }
    }
}

@Composable
private fun TrayPiece(
    pieceId: Int,
    piece: PieceGeometry,
    bounds: PieceBounds,
    image: ImageBitmap,
    rows: Int,
    columns: Int,
    highlighted: Boolean,
    selected: Boolean,
    onDragStart: (pointer: Offset, grab: Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onSelect: () -> Unit,
) {
    var positionInRoot by remember { mutableStateOf(Offset.Zero) }
    val description = stringResource(R.string.gameplay_piece_description, piece.piece.row + 1, piece.piece.column + 1)
    Box(
        modifier = Modifier
            .size(TrayPieceSize)
            .onGloballyPositioned { coordinates -> positionInRoot = coordinates.positionInRoot() }
            .pointerInput(pieceId) {
                // A vertical drag takes the piece. A horizontal drag stays with the
                // LazyRow, so the tray still scrolls when the finger starts on a piece.
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val center = Offset(size.width / 2f, size.height / 2f)
                    var total = Offset.Zero
                    var dragging = false
                    var scrolling = false
                    while (!scrolling) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val delta = change.position - change.previousPosition
                        total += delta
                        if (!dragging) {
                            if (total.getDistance() > slop) {
                                if (abs(total.y) > abs(total.x)) {
                                    dragging = true
                                    onDragStart(
                                        positionInRoot + change.position,
                                        down.position - center,
                                    )
                                } else {
                                    scrolling = true
                                }
                            }
                        } else {
                            change.consume()
                            onDrag(delta)
                        }
                    }
                    if (dragging) onDragEnd()
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onSelect,
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawPieceInBox(
                image = image,
                piece = piece,
                bounds = bounds,
                rows = rows,
                columns = columns,
                boxPx = size.minDimension,
            )
        }
        if (highlighted || selected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = 2.dp,
                        color = if (selected) JigsawColors.Primary else JigsawColors.Highlight,
                        shape = RoundedCornerShape(JigsawRadii.Small),
                    ),
            )
        }
    }
}

/** Draws a piece bitmap, fitted to the drawing box, including tab overhang. */
private fun DrawScope.drawPieceInBox(
    image: ImageBitmap,
    piece: PieceGeometry,
    bounds: PieceBounds,
    rows: Int,
    columns: Int,
    boxPx: Float,
) {
    val maxDim = bounds.maxDim.toFloat().coerceAtLeast(0.1f)
    val cellPx = boxPx / maxDim
    // Centre the outline bounds in the box, so the box centre is the piece
    // centre. Drag grab offsets and the floating piece use the same centre.
    val padX = (boxPx - bounds.width.toFloat() * cellPx) / 2f
    val padY = (boxPx - bounds.height.toFloat() * cellPx) / 2f
    val shiftX = (-bounds.minX).toFloat() * cellPx + padX
    val shiftY = (-bounds.minY).toFloat() * cellPx + padY
    val path = piece.outline.toComposePath(cellPx).shiftedBy(shiftX, shiftY)
    clipPath(path) {
        drawImage(
            image = image,
            dstOffset = IntOffset(shiftX.roundToInt(), shiftY.roundToInt()),
            dstSize = IntSize((columns * cellPx).roundToInt(), (rows * cellPx).roundToInt()),
            filterQuality = FilterQuality.Medium,
        )
    }
    drawPath(path, color = Color(0x33000000), style = Stroke(width = 1f))
}

@Composable
private fun PauseDialog(
    title: String,
    levelTitle: String,
    elapsed: Long,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onExit: () -> Unit,
) {
    Dialog(onDismissRequest = onResume) {
        Card(shape = MaterialTheme.shapes.large) {
            Column(
                modifier = Modifier.padding(JigsawSpacing.Xl),
                verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Sm),
            ) {
                Text(
                    text = stringResource(R.string.gameplay_paused),
                    style = MaterialTheme.typography.headlineMedium,
                    color = JigsawColors.TextPrimary,
                )
                Text(
                    text = "$title - $levelTitle",
                    style = MaterialTheme.typography.bodyMedium,
                    color = JigsawColors.TextSecondary,
                )
                Text(
                    text = formatElapsed(elapsed),
                    style = MaterialTheme.typography.titleMedium,
                    color = JigsawColors.TextPrimary,
                )
                Button(
                    onClick = onResume,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = JigsawSpacing.Sm),
                ) {
                    Text(text = stringResource(R.string.gameplay_resume))
                }
                OutlinedButton(onClick = onRestart, modifier = Modifier.fillMaxWidth()) {
                    Text(text = stringResource(R.string.gameplay_restart))
                }
                TextButton(onClick = onExit, modifier = Modifier.fillMaxWidth()) {
                    Text(text = stringResource(R.string.gameplay_exit))
                }
            }
        }
    }
}

private data class ConfettiPiece(
    val x: Float,
    val delay: Float,
    val speed: Float,
    val sway: Float,
    val phase: Float,
    val spin: Float,
    val widthDp: Float,
    val heightDp: Float,
    val color: Color,
)

private val ConfettiPieces: List<ConfettiPiece> = run {
    val random = Random(20261228)
    val palette = listOf(
        JigsawColors.Primary,
        JigsawColors.Secondary,
        JigsawColors.Highlight,
        JigsawColors.Success,
        JigsawColors.Error,
    )
    List(80) {
        ConfettiPiece(
            x = random.nextFloat(),
            delay = -random.nextFloat(),
            speed = 0.6f + random.nextFloat() * 0.8f,
            sway = 0.5f + random.nextFloat(),
            phase = random.nextFloat() * (2f * PI.toFloat()),
            spin = if (random.nextBoolean()) 1f else -1f,
            widthDp = 6f + random.nextFloat() * 6f,
            heightDp = 10f + random.nextFloat() * 8f,
            color = palette[random.nextInt(palette.size)],
        )
    }
}

/** Falling confetti for the finish celebration. Decorative only. */
@Composable
private fun Confetti(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "confetti")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 5000, easing = LinearEasing)),
        label = "confettiProgress",
    )
    Canvas(modifier = modifier) {
        val travel = size.height + 80f
        for (piece in ConfettiPieces) {
            val t = ((progress * piece.speed + piece.delay) % 1f + 1f) % 1f
            val y = t * travel - 40f
            val x = piece.x * size.width +
                sin(t * 2f * PI.toFloat() * piece.sway + piece.phase) * (size.width * 0.06f)
            val w = piece.widthDp.dp.toPx()
            val h = piece.heightDp.dp.toPx()
            rotate(degrees = t * 720f * piece.spin, pivot = Offset(x, y)) {
                drawRect(
                    color = piece.color,
                    topLeft = Offset(x - w / 2f, y - h / 2f),
                    size = Size(w, h),
                )
            }
        }
    }
}

@Composable
private fun CompletionStars(stars: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(JigsawSpacing.Sm)) {
        repeat(3) { index ->
            val appear = remember { Animatable(0f) }
            LaunchedEffect(Unit) {
                delay(400L + index * 170L)
                appear.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow))
            }
            Icon(
                imageVector = Icons.Filled.Star,
                contentDescription = null,
                tint = if (index < stars) JigsawColors.Highlight else JigsawColors.Divider,
                modifier = Modifier
                    .size(44.dp)
                    .graphicsLayer {
                        scaleX = appear.value
                        scaleY = appear.value
                        alpha = appear.value.coerceIn(0f, 1f)
                    },
            )
        }
    }
}

@Composable
private fun CompletionPanel(
    state: GameplayUiState,
    onNextLevel: () -> Unit,
    onReplay: () -> Unit,
    onHome: () -> Unit,
) {
    val image = state.image
    val appear = remember { Animatable(0f) }
    var showConfetti by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        appear.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow))
    }
    LaunchedEffect(Unit) {
        delay(9000)
        showConfetti = false
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(JigsawColors.Background.copy(alpha = 0.96f)),
        contentAlignment = Alignment.Center,
    ) {
        if (showConfetti) {
            Confetti(modifier = Modifier.fillMaxSize())
        }
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = JigsawColors.Surface),
            modifier = Modifier
                .padding(JigsawSpacing.Xl)
                .width(360.dp)
                .graphicsLayer {
                    val s = 0.86f + 0.14f * appear.value
                    scaleX = s
                    scaleY = s
                    alpha = appear.value.coerceIn(0f, 1f)
                },
        ) {
            Column(
                modifier = Modifier.padding(JigsawSpacing.Lg),
                verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Sm),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (image != null) {
                    Image(
                        bitmap = image,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(4f / 3f)
                            .clip(RoundedCornerShape(JigsawRadii.Small)),
                    )
                }
                CompletionStars(stars = state.stars)
                Text(
                    text = stringResource(R.string.gameplay_complete_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = JigsawColors.TextPrimary,
                )
                Text(
                    text = "${state.collectionTitle} - ${state.levelTitle}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = JigsawColors.TextSecondary,
                )
                Text(
                    text = pluralStringResource(
                        R.plurals.gameplay_complete_summary,
                        state.stars,
                        state.pieceCount,
                        formatElapsed(state.elapsedMillis),
                        state.stars,
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = JigsawColors.TextPrimary,
                )
                if (state.nextLevelId != null) {
                    Button(onClick = onNextLevel, modifier = Modifier.fillMaxWidth()) {
                        Text(text = stringResource(R.string.gameplay_next_level))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(JigsawSpacing.Sm),
                ) {
                    OutlinedButton(onClick = onReplay, modifier = Modifier.weight(1f)) {
                        Text(text = stringResource(R.string.gameplay_replay))
                    }
                    OutlinedButton(onClick = onHome, modifier = Modifier.weight(1f)) {
                        Text(text = stringResource(R.string.gameplay_home))
                    }
                }
            }
        }
    }
}
