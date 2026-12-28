package com.jigsawworld.app.feature.gameplay

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.res.painterResource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.jigsawworld.app.JigsawApplication
import com.jigsawworld.app.R
import com.jigsawworld.app.audio.SoundEffect
import com.jigsawworld.app.ui.components.CandyGradient
import com.jigsawworld.app.ui.components.MonthlyRewardDialog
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

private val TrayPieceSize = 72.dp

/**
 * Fixed managed-tray height (v1.1.4 look, restored in v1.1.6): label row
 * plus exactly two rows of uniform pieces, fully visible with safe
 * bottom padding. The tray never grows — extra height goes to the board.
 */
private val TrayHeight = 220.dp

/** Room around a free board piece for its shadow and outline. */
private val FreePiecePad = 6.dp

/** Room around the dragged piece for its stronger lift shadow. */
private val DragPiecePad = 10.dp

/** Smallest accepted finger offset from a piece centre, on any board size. */
private val SnapMinPointer = 12.dp

private data class DragState(
    val pieceId: Int,
    /** Finger position in root coordinates; the piece follows it 1:1. */
    val pointerRoot: Offset,
    /** Grab point relative to the bounds centre, in cell units (scale-proof). */
    val grabCells: Offset,
    val fromTray: Boolean,
)

/** A board piece released over the tray, animating down into the dock. */
private data class SettleState(
    val pieceId: Int,
    /** Bounds centre in root coordinates at release. */
    val fromCentreRoot: Offset,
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
    val soundManager = application.container.soundManager

    // BGM keeps playing at full volume under every SFX and the pause
    // overlay (Bishal's rule) — nothing on this screen ducks or pauses it.

    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var boardOrigin by remember { mutableStateOf(Offset.Zero) }
    var boardSize by remember { mutableStateOf(IntSize.Zero) }
    var trayOrigin by remember { mutableStateOf(Offset.Zero) }
    var traySize by remember { mutableStateOf(IntSize.Zero) }
    val dragState = remember { mutableStateOf<DragState?>(null) }
    val settleState = remember { mutableStateOf<SettleState?>(null) }
    // Board zoom/pan for big puzzles (225/400 pieces). Reset per puzzle.
    var boardZoom by remember(target.key) { mutableStateOf(BoardZoom()) }
    LaunchedEffect(state.rows, state.columns) { boardZoom = BoardZoom() }
    // Piece hidden from board/tray because the overlay is drawing it.
    val overlayPieceId by remember {
        derivedStateOf { dragState.value?.pieceId ?: settleState.value?.pieceId }
    }
    val magnetFlyingIds = state.magnetFlyingPieceIds.toSet()
    // Boolean only: the tray recomposes when highlight flips, not per move.
    val dragOverTray by remember {
        derivedStateOf {
            val drag = dragState.value
            drag != null && !drag.fromTray && traySize.width > 0 &&
                drag.pointerRoot.x >= trayOrigin.x - 24f &&
                drag.pointerRoot.x <= trayOrigin.x + traySize.width + 24f &&
                drag.pointerRoot.y >= trayOrigin.y - 24f &&
                drag.pointerRoot.y <= trayOrigin.y + traySize.height + 24f
        }
    }
    val geometryForBounds = state.geometry
    val boundsById = remember(geometryForBounds) {
        geometryForBounds?.pieces?.map { it.outlineBounds() }
    }

    val leave = {
        viewModel.onLeave()
        onBack()
    }
    BackHandler(onBack = leave)

    // Stable drag callbacks: pointer moves then recompose only the floating
    // overlay, not the board/tray (matters with 144/256 free pieces).
    val latestState by rememberUpdatedState(state)
    val latestRootOrigin by rememberUpdatedState(rootOrigin)
    val latestBoardOrigin by rememberUpdatedState(boardOrigin)
    val latestBoardSize by rememberUpdatedState(boardSize)
    val latestTrayOrigin by rememberUpdatedState(trayOrigin)
    val latestTraySize by rememberUpdatedState(traySize)
    val latestBounds by rememberUpdatedState(boundsById)
    val onPieceDragStart = remember {
        { pieceId: Int, pointerRoot: Offset, grabCells: Offset, fromTray: Boolean ->
            // Pickup on real drag start only; tap-to-select is silent so a
            // tap followed by a drag never plays it twice.
            if (latestState.magnetActive) return@remember
            soundManager.play(SoundEffect.PICKUP)
            dragState.value = DragState(pieceId, pointerRoot, grabCells, fromTray)
        }
    }
    // Absolute finger position, never accumulated deltas: no drift, no lag,
    // the grabbed point of the piece stays exactly under the finger.
    val onPieceDragTo = remember {
        { pointerRoot: Offset ->
            dragState.value = dragState.value?.let { it.copy(pointerRoot = pointerRoot) }
        }
    }
    val onPieceDragCancel = remember {
        { dragState.value = null }
    }
    val onPieceDragEnd = remember {
        {
            val current = dragState.value
            dragState.value = null
            val currentState = latestState
            if (current != null) {
                val piece = currentState.geometry?.pieces?.getOrNull(current.pieceId)
                val cellPx =
                    if (currentState.columns == 0) 0f
                    else latestBoardSize.width.toFloat() / currentState.columns
                if (piece != null && cellPx > 0f) {
                    val overTray = latestTraySize.width > 0 &&
                        current.pointerRoot.x >= latestTrayOrigin.x - 24f &&
                        current.pointerRoot.x <= latestTrayOrigin.x + latestTraySize.width + 24f &&
                        current.pointerRoot.y >= latestTrayOrigin.y - 24f &&
                        current.pointerRoot.y <= latestTrayOrigin.y + latestTraySize.height + 24f
                    when {
                        // Released over the dock: settle into the tray smoothly
                        // (overlay animation), then it lands in its tray cell.
                        overTray && !current.fromTray -> {
                            val centreRoot = Offset(
                                current.pointerRoot.x - current.grabCells.x * cellPx,
                                current.pointerRoot.y - current.grabCells.y * cellPx,
                            )
                            settleState.value = SettleState(current.pieceId, centreRoot)
                        }
                        // Picked from the tray and released back over it: it
                        // simply stays in the tray, nothing to do.
                        overTray -> Unit
                        else -> {
                            val bounds =
                                latestBounds?.getOrNull(current.pieceId) ?: piece.outlineBounds()
                            // Bounds centre in board cell space, from the finger
                            // minus the grab point (cell units, so tray->board
                            // scale change cannot shift the piece).
                            val centreCells = Vec2(
                                ((current.pointerRoot.x - latestBoardOrigin.x -
                                    current.grabCells.x * cellPx) / cellPx).toDouble(),
                                ((current.pointerRoot.y - latestBoardOrigin.y -
                                    current.grabCells.y * cellPx) / cellPx).toDouble(),
                            )
                            val minPointerPx = with(density) { SnapMinPointer.toPx() }
                            viewModel.onDrop(
                                current.pieceId,
                                bounds.dropPositionForCentre(piece, centreCells),
                                SnapTolerance.cellsFor(cellPx, minPointerPx),
                            )
                        }
                    }
                }
            }
        }
    }
    val onSettleFinished = remember {
        { pieceId: Int ->
            settleState.value = null
            viewModel.onReturnToTray(pieceId)
        }
    }
    val onBoardTap = remember { { row: Int, column: Int -> viewModel.onBoardTap(row, column) } }
    val onSelectPiece = remember { { pieceId: Int -> viewModel.onSelectPiece(pieceId) } }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CandyGradient)
            .onGloballyPositioned { coordinates -> rootOrigin = coordinates.positionInRoot() },
    ) {
        when {
            state.loading -> LoadingBody()
            state.error != null -> ErrorBody(message = state.error ?: "")
            state.progress != null && state.geometry != null && state.image != null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                ) {
                    GameplayTopBar(
                        state = state,
                        onBack = {
                            soundManager.playButton()
                            leave()
                        },
                        onPause = viewModel::onPause,
                        onHint = viewModel::onHintTap,
                        onMagnet = viewModel::onMagnetTap,
                        onTogglePreview = viewModel::onTogglePreview,
                    )
                    // v1.1.6 (Bishal): tray reverted to the v1.1.4 managed
                    // tray — fixed height, exactly two rows. Only the
                    // board gets bigger: it takes the full width and as
                    // much height as possible in the area above the tray.
                    // Classic/Daily grids are square or near-square
                    // (rows >= columns), so the board is a tall square
                    // instead of the old landscape strip.
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                    ) {
                        val aspect = if (state.rows > 0 && state.columns > 0) {
                            state.columns.toFloat() / state.rows.toFloat()
                        } else {
                            4f / 3f
                        }
                        val trayHeight = TrayHeight
                        val boardAreaHeight =
                            (maxHeight - trayHeight).coerceAtLeast(120.dp)
                        val boardWidth = minOf(
                            maxWidth,
                            boardAreaHeight * aspect,
                        ).coerceAtLeast(120.dp)
                        val boardHeight = boardWidth / aspect
                        val containerPx = with(density) {
                            Size(maxWidth.toPx(), boardAreaHeight.toPx())
                        }
                        val baseBoardPx = with(density) {
                            Size(boardWidth.toPx(), boardHeight.toPx())
                        }
                        // Board-local point -> container point, for zoom maths.
                        fun toContainer(local: Offset): Offset = Offset(
                            containerPx.width / 2f + boardZoom.pan.x +
                                (local.x - baseBoardPx.width * boardZoom.scale / 2f),
                            containerPx.height / 2f + boardZoom.pan.y +
                                (local.y - baseBoardPx.height * boardZoom.scale / 2f),
                        )
                        Column(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .clip(androidx.compose.ui.graphics.RectangleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                PuzzleBoard(
                                    state = state,
                                    boundsById = boundsById,
                                    overlayPieceId = overlayPieceId,
                                    hiddenPieceIds = magnetFlyingIds,
                                    modifier = Modifier
                                        .offset {
                                            IntOffset(
                                                boardZoom.pan.x.roundToInt(),
                                                boardZoom.pan.y.roundToInt(),
                                            )
                                        }
                                        .size(
                                            boardWidth * boardZoom.scale,
                                            boardHeight * boardZoom.scale,
                                        ),
                                    onBoardTap = onBoardTap,
                                    onDragStart = { pieceId, pointer, grab ->
                                        onPieceDragStart(pieceId, pointer, grab, false)
                                    },
                                    onDragTo = onPieceDragTo,
                                    onDragEnd = onPieceDragEnd,
                                    onDragCancel = onPieceDragCancel,
                                    onSelect = onSelectPiece,
                                    onTransform = { centroid, panChange, zoomChange ->
                                        if (zoomChange != 1f) {
                                            soundManager.play(SoundEffect.ZOOM)
                                        }
                                        boardZoom = boardZoom.transformed(
                                            centroid = toContainer(centroid),
                                            panChange = panChange,
                                            zoomChange = zoomChange,
                                            container = containerPx,
                                            baseBoard = baseBoardPx,
                                        )
                                    },
                                    onDoubleTap = { local ->
                                        soundManager.play(SoundEffect.ZOOM)
                                        boardZoom = boardZoom.doubleTapToggle(
                                            tap = toContainer(local),
                                            container = containerPx,
                                            baseBoard = baseBoardPx,
                                        )
                                    },
                                    onPositioned = { origin, size ->
                                        boardOrigin = origin
                                        boardSize = size
                                    },
                                )
                                if (state.pieceCount >= 144) {
                                    Text(
                                        text = if (boardZoom.isZoomed) {
                                            "Zoom ${(boardZoom.scale * 100).roundToInt()}% · double-tap to reset"
                                        } else {
                                            "Pinch to zoom"
                                        },
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(8.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(Color.Black.copy(alpha = 0.35f))
                                            .padding(horizontal = 9.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            PieceTray(
                                state = state,
                                boundsById = boundsById,
                                overlayPieceId = overlayPieceId,
                                hiddenPieceIds = magnetFlyingIds,
                                highlighted = dragOverTray,
                                trayHeight = trayHeight,
                                onDragStart = { pieceId, pointer, grab ->
                                    onPieceDragStart(pieceId, pointer, grab, true)
                                },
                                onDragTo = onPieceDragTo,
                                onDragEnd = onPieceDragEnd,
                                onDragCancel = onPieceDragCancel,
                                onSelect = onSelectPiece,
                                onPositioned = { origin, size ->
                                    trayOrigin = origin
                                    traySize = size
                                },
                            )
                        }
                    }
                }

                DragOverlay(
                    dragState = dragState,
                    settleState = settleState,
                    state = state,
                    boundsById = boundsById,
                    rootOrigin = rootOrigin,
                    boardSize = boardSize,
                    trayOrigin = trayOrigin,
                    traySize = traySize,
                    onSettleFinished = onSettleFinished,
                )

                if (state.magnetActive) {
                    MagnetOverlay(
                        flyingPieceIds = state.magnetFlyingPieceIds,
                        state = state,
                        boundsById = boundsById,
                        rootOrigin = rootOrigin,
                        boardOrigin = boardOrigin,
                        boardSize = boardSize,
                        trayOrigin = trayOrigin,
                        traySize = traySize,
                        onPieceLanded = viewModel::onMagnetPieceLanded,
                    )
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
                onExit = {
                    soundManager.playButton()
                    leave()
                },
            )
        }

        if (state.showHintConfirm) {
            HintDialog(
                title = stringResource(R.string.hint_confirm_title),
                body = stringResource(R.string.hint_confirm_body, state.coinBalance),
                confirmLabel = stringResource(R.string.hint_use),
                onConfirm = viewModel::onHintConfirm,
                onCancel = {
                    soundManager.playButton()
                    viewModel.onHintCancel()
                },
            )
        }
        if (state.showNotEnoughCoins) {
            HintDialog(
                title = stringResource(R.string.hint_not_enough_title),
                body = stringResource(R.string.hint_not_enough_body, state.coinBalance),
                confirmLabel = stringResource(R.string.hint_ok),
                onConfirm = {
                    soundManager.playButton()
                    viewModel.onHintCancel()
                },
                onCancel = {
                    soundManager.playButton()
                    viewModel.onHintCancel()
                },
            )
        }

        if (state.showMagnetConfirm) {
            HintDialog(
                title = stringResource(R.string.magnet_confirm_title),
                body = stringResource(
                    R.string.magnet_confirm_body,
                    state.coinBalance,
                    state.magnetSolveCount,
                ),
                confirmLabel = stringResource(R.string.magnet_use),
                // Confirm plays the Magnet launch sound in the ViewModel.
                onConfirm = viewModel::onMagnetConfirm,
                onCancel = {
                    soundManager.playButton()
                    viewModel.onMagnetCancel()
                },
                iconRes = R.drawable.ic_magnet,
            )
        }
        if (state.showMagnetNotEnough) {
            HintDialog(
                title = stringResource(R.string.hint_not_enough_title),
                body = stringResource(R.string.magnet_not_enough_body, state.coinBalance),
                confirmLabel = stringResource(R.string.hint_ok),
                onConfirm = {
                    soundManager.playButton()
                    viewModel.onMagnetCancel()
                },
                onCancel = {
                    soundManager.playButton()
                    viewModel.onMagnetCancel()
                },
                iconRes = R.drawable.ic_magnet,
            )
        }

        if (state.completed) {
            CompletionPanel(
                state = state,
                onNextLevel = {
                    soundManager.playButton()
                    val next = state.nextLevelId
                    viewModel.onLeave()
                    if (next != null) onOpenNextLevel(next) else onGoHome()
                },
                onReplay = viewModel::onReplay,
                onHome = {
                    soundManager.playButton()
                    viewModel.onLeave()
                    onGoHome()
                },
            )
        }

        if (state.monthlyRewardCoins > 0) {
            MonthlyRewardDialog(
                coins = state.monthlyRewardCoins,
                balance = state.coinBalance,
                onDismiss = { soundManager.playButton() },
            )
        }
    }
}


/**
 * Floating piece under the finger, plus the settle-into-tray animation.
 * Reads drag/settle state itself so pointer moves recompose only this
 * overlay, never the board or tray — smooth even at 256 pieces.
 * The piece is drawn at exactly board cell size, same as a locked piece.
 */
@Composable
private fun DragOverlay(
    dragState: State<DragState?>,
    settleState: State<SettleState?>,
    state: GameplayUiState,
    boundsById: List<PieceBounds>?,
    rootOrigin: Offset,
    boardSize: IntSize,
    trayOrigin: Offset,
    traySize: IntSize,
    onSettleFinished: (Int) -> Unit,
) {
    val density = LocalDensity.current
    val boardCellPx =
        if (state.columns == 0 || boardSize.width == 0) 0f
        else boardSize.width.toFloat() / state.columns
    if (boardCellPx <= 0f) return
    val image = state.image ?: return

    val dragging = dragState.value
    if (dragging != null) {
        val piece = state.geometry?.pieces?.getOrNull(dragging.pieceId) ?: return
        val bounds = boundsById?.getOrNull(dragging.pieceId) ?: piece.outlineBounds()
        val padPx = with(density) { DragPiecePad.toPx() }
        val canvasWidthPx = bounds.width.toFloat() * boardCellPx + padPx * 2f
        val canvasHeightPx = bounds.height.toFloat() * boardCellPx + padPx * 2f
        val centreRoot = Offset(
            dragging.pointerRoot.x - dragging.grabCells.x * boardCellPx,
            dragging.pointerRoot.y - dragging.grabCells.y * boardCellPx,
        )
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        (centreRoot.x - rootOrigin.x - canvasWidthPx / 2f).roundToInt(),
                        (centreRoot.y - rootOrigin.y - canvasHeightPx / 2f).roundToInt(),
                    )
                }
                .size(with(density) { DpSize(canvasWidthPx.toDp(), canvasHeightPx.toDp()) }),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawPieceInBox(
                    image = image,
                    piece = piece,
                    bounds = bounds,
                    rows = state.rows,
                    columns = state.columns,
                    cellPx = boardCellPx,
                    insetPx = padPx,
                    shadowOffsetPx = 6.dp.toPx(),
                    shadowAlpha = 0.30f,
                    outlineWidthPx = 1.4.dp.toPx(),
                )
            }
        }
        return
    }

    val settling = settleState.value ?: return
    val piece = state.geometry?.pieces?.getOrNull(settling.pieceId) ?: return
    val bounds = boundsById?.getOrNull(settling.pieceId) ?: piece.outlineBounds()
    val progress = remember(settling) { Animatable(0f) }
    LaunchedEffect(settling) {
        progress.animateTo(1f, tween(durationMillis = 240, easing = FastOutSlowInEasing))
        onSettleFinished(settling.pieceId)
    }
    val t = progress.value
    // Glide from the release point to the dock centre, shrinking from board
    // cell size to tray piece size — no teleport, no shape flash.
    val trayCentreRoot = Offset(
        trayOrigin.x + traySize.width / 2f,
        trayOrigin.y + traySize.height / 2f,
    )
    val centreRoot = Offset(
        settling.fromCentreRoot.x + (trayCentreRoot.x - settling.fromCentreRoot.x) * t,
        settling.fromCentreRoot.y + (trayCentreRoot.y - settling.fromCentreRoot.y) * t,
    )
    val trayCellPx = with(density) {
        (TrayPieceSize - 4.dp).toPx() / bounds.maxDim.toFloat().coerceAtLeast(0.1f)
    }
    val cellPx = boardCellPx + (trayCellPx - boardCellPx) * t
    val padPx = with(density) { DragPiecePad.toPx() }
    val canvasWidthPx = bounds.width.toFloat() * cellPx + padPx * 2f
    val canvasHeightPx = bounds.height.toFloat() * cellPx + padPx * 2f
    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    (centreRoot.x - rootOrigin.x - canvasWidthPx / 2f).roundToInt(),
                    (centreRoot.y - rootOrigin.y - canvasHeightPx / 2f).roundToInt(),
                )
            }
            .size(with(density) { DpSize(canvasWidthPx.toDp(), canvasHeightPx.toDp()) }),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawPieceInBox(
                image = image,
                piece = piece,
                bounds = bounds,
                rows = state.rows,
                columns = state.columns,
                cellPx = cellPx,
                insetPx = padPx,
                shadowOffsetPx = 4.dp.toPx(),
                shadowAlpha = 0.25f,
                outlineWidthPx = 1.2.dp.toPx(),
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
    onMagnet: () -> Unit,
    onTogglePreview: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = JigsawSpacing.Sm, vertical = 2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(42.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.gameplay_back_description),
                    tint = Color.White,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.collectionTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 1,
                )
                Text(
                    text = state.levelTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                )
            }
            Text(
                text = formatElapsed(state.elapsedMillis),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                modifier = Modifier
                    .padding(horizontal = JigsawSpacing.Sm)
                    .semantics { contentDescription = "Elapsed time" },
            )
            // Live coin balance, always visible next to the costs below.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFFFFF3C4))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .semantics { contentDescription = "Coin balance ${state.coinBalance}" },
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_coin),
                    contentDescription = null,
                    tint = Color.Unspecified,
                    modifier = Modifier.size(19.dp),
                )
                Text(
                    text = state.coinBalance.toString(),
                    color = Color(0xFF92400E),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                )
            }
            TextButton(
                onClick = onPause,
                colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
            ) {
                Text(text = stringResource(R.string.gameplay_pause))
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = JigsawSpacing.Sm, end = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(
                    R.string.gameplay_progress,
                    state.placedCount,
                    state.pieceCount,
                ),
                style = MaterialTheme.typography.labelLarge,
                color = Color.White.copy(alpha = 0.95f),
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            // Hint (50) only shows placement; Magnet (200) auto-solves 3.
            PowerPill(
                label = if (state.hintsUsed == 0) {
                    stringResource(R.string.gameplay_hint)
                } else {
                    stringResource(R.string.gameplay_hint_used, state.hintsUsed)
                },
                cost = stringResource(R.string.gameplay_hint_cost),
                iconRes = null,
                onClick = onHint,
            )
            PowerPill(
                label = stringResource(R.string.gameplay_magnet),
                cost = stringResource(R.string.gameplay_magnet_cost),
                iconRes = R.drawable.ic_magnet,
                iconSize = 34.dp,
                highlighted = true,
                onClick = onMagnet,
            )
            PreviewEyeButton(
                previewVisible = state.previewVisible,
                onClick = onTogglePreview,
            )
        }
    }
}

/** Eye toggle for the puzzle picture: tap to show, tap again to hide. */
@Composable
private fun PreviewEyeButton(previewVisible: Boolean, onClick: () -> Unit) {
    val description = stringResource(
        if (previewVisible) R.string.gameplay_preview_hide
        else R.string.gameplay_preview_show,
    )
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(50))
            .background(
                if (previewVisible) JigsawColors.CandyYellow
                else Color.White.copy(alpha = 0.20f),
            )
            .border(
                if (previewVisible) 2.dp else 1.dp,
                if (previewVisible) Color.White else Color.White.copy(alpha = 0.45f),
                RoundedCornerShape(50),
            )
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(
                if (previewVisible) R.drawable.ic_eye_off else R.drawable.ic_eye,
            ),
            contentDescription = null,
            tint = if (previewVisible) JigsawColors.CandyInk else Color.White,
            modifier = Modifier.size(27.dp),
        )
    }
}

/** Compact candy pill button for Hint / Magnet in the top bar. */
@Composable
private fun PowerPill(
    label: String,
    cost: String?,
    iconRes: Int?,
    iconSize: Dp = 21.dp,
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (highlighted) JigsawColors.CandyYellow
                else Color.White.copy(alpha = 0.20f),
            )
            .border(
                if (highlighted) 2.dp else 1.dp,
                if (highlighted) Color.White else Color.White.copy(alpha = 0.45f),
                RoundedCornerShape(50),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = if (highlighted) 3.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = label,
                tint = Color.Unspecified,
                modifier = Modifier.size(iconSize),
            )
        }
        Text(
            text = label,
            color = if (highlighted) JigsawColors.CandyInk else Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
        )
        if (cost != null) {
            Icon(
                painter = painterResource(R.drawable.ic_coin),
                contentDescription = null,
                tint = Color.Unspecified,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = cost,
                color = if (highlighted) JigsawColors.CandyInk else Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PuzzleBoard(
    state: GameplayUiState,
    boundsById: List<PieceBounds>?,
    overlayPieceId: Int?,
    hiddenPieceIds: Set<Int> = emptySet(),
    onBoardTap: (row: Int, column: Int) -> Unit,
    onDragStart: (pieceId: Int, pointerRoot: Offset, grabCells: Offset) -> Unit,
    onDragTo: (pointerRoot: Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onSelect: (Int) -> Unit,
    onTransform: (centroid: Offset, panChange: Offset, zoomChange: Float) -> Unit,
    onDoubleTap: (Offset) -> Unit,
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
    var boardPx by remember { mutableStateOf(IntSize.Zero) }
    var boardRootOrigin by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    val latestFreePositions by rememberUpdatedState(state.progress?.freePositions ?: emptyMap())
    val latestBoundsById by rememberUpdatedState(boundsById)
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
            .shadow(14.dp, RoundedCornerShape(JigsawRadii.Card))
            .clip(RoundedCornerShape(JigsawRadii.Card))
            .semantics {
                contentDescription = "Puzzle board, $rows rows, $columns columns"
            }
            .onGloballyPositioned { coordinates ->
                boardPx = coordinates.size
                boardRootOrigin = coordinates.positionInRoot()
                onPositioned(coordinates.positionInRoot(), coordinates.size)
            }
            // One detector for the whole board. Pickup is immediate on touch:
            // the topmost free piece whose silhouette (not its rectangle) is
            // under the finger wins, so overlapping pieces never block each
            // other. The finger is tracked absolutely in root coordinates,
            // so the piece follows 1:1 with no drift, all the way down into
            // the tray dock. A tap with no piece hit places the selection.
            .pointerInput(columns, rows) {
                if (columns <= 0 || rows <= 0) return@pointerInput
                val slop = viewConfiguration.touchSlop
                var lastTapTime = 0L
                var lastTapPosition = Offset.Zero
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val cellPx = size.width.toFloat() / columns
                    val downCells = Vec2(
                        (down.position.x / cellPx).toDouble(),
                        (down.position.y / cellPx).toDouble(),
                    )
                    // Topmost first: later entries draw on top.
                    val free = latestFreePositions.entries.toList().asReversed()
                    var hitId: Int? = null
                    var hitCentrePx = Offset.Zero
                    for ((pieceId, position) in free) {
                        val piece = geometry.pieces.getOrNull(pieceId) ?: continue
                        val local = Vec2(
                            downCells.x - position.x + piece.piece.column,
                            downCells.y - position.y + piece.piece.row,
                        )
                        if (piece.containsCellPoint(local)) {
                            hitId = pieceId
                            val bounds = latestBoundsById?.getOrNull(pieceId)
                                ?: piece.outlineBounds()
                            hitCentrePx = Offset(
                                ((position.x + (bounds.minX - piece.piece.column) +
                                    bounds.width / 2.0) * cellPx).toFloat(),
                                ((position.y + (bounds.minY - piece.piece.row) +
                                    bounds.height / 2.0) * cellPx).toFloat(),
                            )
                            break
                        }
                    }
                    if (hitId == null) {
                        // Forgiving fallback for small pieces: topmost piece
                        // whose outline bounds contain the touch.
                        for ((pieceId, position) in free) {
                            val piece = geometry.pieces.getOrNull(pieceId) ?: continue
                            val bounds = latestBoundsById?.getOrNull(pieceId)
                                ?: piece.outlineBounds()
                            val left = position.x + (bounds.minX - piece.piece.column)
                            val top = position.y + (bounds.minY - piece.piece.row)
                            if (downCells.x >= left && downCells.x <= left + bounds.width &&
                                downCells.y >= top && downCells.y <= top + bounds.height
                            ) {
                                hitId = pieceId
                                hitCentrePx = Offset(
                                    ((left + bounds.width / 2.0) * cellPx).toFloat(),
                                    ((top + bounds.height / 2.0) * cellPx).toFloat(),
                                )
                                break
                            }
                        }
                    }
                    val originAtDown = boardRootOrigin
                    var total = Offset.Zero
                    var released = false
                    var pinched = false
                    var prevCentroid: Offset? = null
                    var prevDistance = 0f
                    if (hitId != null) {
                        down.consume()
                        onDragStart(
                            hitId,
                            originAtDown + down.position,
                            grabOffsetCells(down.position, hitCentrePx, cellPx),
                        )
                    }
                    while (!released) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.size >= 2) {
                            // Two fingers: pinch zoom + pan. Cancel any
                            // piece drag first so the piece never jumps.
                            if (!pinched) {
                                pinched = true
                                if (hitId != null) onDragCancel()
                            }
                            val centroid = Offset(
                                pressed.map { it.position.x }.average().toFloat(),
                                pressed.map { it.position.y }.average().toFloat(),
                            )
                            val distance = (pressed[0].position - pressed[1].position)
                                .getDistance()
                            val prev = prevCentroid
                            if (prev != null && prevDistance > 0f && distance > 0f) {
                                onTransform(
                                    centroid,
                                    centroid - prev,
                                    distance / prevDistance,
                                )
                            }
                            prevCentroid = centroid
                            prevDistance = distance
                            pressed.forEach { it.consume() }
                            continue
                        }
                        if (pinched) {
                            // Wait for all fingers up; never resume a
                            // piece drag mid-pinch.
                            if (pressed.isEmpty()) released = true
                            continue
                        }
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        total = change.position - down.position
                        if (!change.pressed) {
                            released = true
                        } else if (hitId != null) {
                            change.consume()
                            onDragTo(originAtDown + change.position)
                        }
                    }
                    when {
                        pinched -> Unit
                        hitId == null -> {
                            if (total.getDistance() <= slop) {
                                val now = down.uptimeMillis
                                if (now - lastTapTime <= 320L &&
                                    (down.position - lastTapPosition).getDistance() <= slop * 4f
                                ) {
                                    lastTapTime = 0L
                                    onDoubleTap(down.position)
                                } else {
                                    lastTapTime = now
                                    lastTapPosition = down.position
                                    val column = (down.position.x / cellPx).toInt()
                                    val row = (down.position.y / cellPx).toInt()
                                    if (row in 0 until rows && column in 0 until columns) {
                                        onBoardTap(row, column)
                                    }
                                }
                            }
                        }
                        // A tap on a piece selects it instead of dropping it.
                        total.getDistance() <= slop -> {
                            onDragCancel()
                            onSelect(hitId)
                        }
                        else -> onDragEnd()
                    }
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cellPx = size.width / columns
            drawRoundRect(
                color = JigsawColors.Surface,
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                    JigsawRadii.Card.toPx(),
                    JigsawRadii.Card.toPx(),
                ),
            )
            // No ghost picture (Bishal asked for it off): clean board with
            // only the subtle grid. The full picture shows only while
            // Preview is on. Centre-crop matches piece mapping.
            val crop = centerCrop(
                image.width, image.height, columns.toFloat() / rows.toFloat(),
            )
            if (state.previewVisible) {
                drawImage(
                    image = image,
                    alpha = 0.85f,
                    srcOffset = crop.srcOffset,
                    srcSize = crop.srcSize,
                    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                    filterQuality = FilterQuality.Medium,
                )
            }
            val gridColor = Color(0xFF263238).copy(alpha = 0.16f)
            for (column in 1 until columns) {
                drawLine(
                    gridColor,
                    Offset(column * cellPx, 0f),
                    Offset(column * cellPx, size.height),
                    strokeWidth = 1f,
                )
            }
            for (row in 1 until rows) {
                drawLine(
                    gridColor,
                    Offset(0f, row * cellPx),
                    Offset(size.width, row * cellPx),
                    strokeWidth = 1f,
                )
            }
            if (placed.isNotEmpty()) {
                // One image draw for every placed piece keeps big boards
                // cheap: the cost does not grow with the number placed.
                clipPath(placedPaths.pathFor(geometry, placed, cellPx)) {
                    drawImage(
                        image = image,
                        srcOffset = crop.srcOffset,
                        srcSize = crop.srcSize,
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
                color = Color.White.copy(alpha = 0.85f),
                style = Stroke(width = 3.dp.toPx()),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                    JigsawRadii.Card.toPx(),
                    JigsawRadii.Card.toPx(),
                ),
            )
        }
        // Free pieces: dropped anywhere on the board, not locked, not counted.
        // Map order is draw order, so the last moved piece is on top. Each is
        // its own composable so re-dragging one does not redraw the others.
        val freePositions = state.progress?.freePositions ?: emptyMap()
        if (boardPx.width > 0 && columns > 0) {
            val cellPx = boardPx.width.toFloat() / columns
            for ((pieceId, position) in freePositions) {
                if (pieceId == overlayPieceId || pieceId in hiddenPieceIds) continue
                val piece = geometry.pieces.getOrNull(pieceId) ?: continue
                val bounds = boundsById?.getOrNull(pieceId) ?: piece.outlineBounds()
                val padPx = with(density) { FreePiecePad.toPx() }
                val overhangX = bounds.minX - piece.piece.column
                val overhangY = bounds.minY - piece.piece.row
                Box(
                    modifier = Modifier.offset {
                        IntOffset(
                            ((position.x + overhangX) * cellPx - padPx).roundToInt(),
                            ((position.y + overhangY) * cellPx - padPx).roundToInt(),
                        )
                    },
                ) {
                    PieceCanvas(
                        piece = piece,
                        bounds = bounds,
                        image = image,
                        rows = rows,
                        columns = columns,
                        cellPx = cellPx,
                        pad = FreePiecePad,
                        shadowOffset = 3.dp,
                        shadowAlpha = 0.28f,
                        outlineWidth = 1.2.dp,
                        highlighted = hintPieceId == pieceId,
                        selected = state.selectedPieceId == pieceId,
                    )
                }
            }
        }
    }
}

/**
 * Managed piece tray: a clear candy card with a label, two neat rows of
 * uniform pieces, snap scrolling and edge fades. Horizontal swipe scrolls;
 * dragging a piece upward picks it up (see TrayPiece).
 */
@Composable
private fun PieceTray(
    state: GameplayUiState,
    boundsById: List<PieceBounds>?,
    overlayPieceId: Int?,
    hiddenPieceIds: Set<Int> = emptySet(),
    highlighted: Boolean,
    trayHeight: Dp = 220.dp,
    onDragStart: (pieceId: Int, pointerRoot: Offset, grabCells: Offset) -> Unit,
    onDragTo: (pointerRoot: Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onSelect: (Int) -> Unit,
    onPositioned: (Offset, IntSize) -> Unit,
) {
    val geometry = state.geometry ?: return
    val image = state.image ?: return
    val remaining = state.remainingPieceIds
    val gridState = rememberLazyGridState()
    val density = LocalDensity.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(trayHeight)
            .padding(horizontal = JigsawSpacing.Sm)
            .padding(bottom = JigsawSpacing.Md)
            .shadow(if (highlighted) 18.dp else 10.dp, RoundedCornerShape(28.dp))
            .clip(RoundedCornerShape(28.dp))
            .background(
                if (highlighted) Color(0xFFFFF3C4) else Color.White.copy(alpha = 0.97f),
            )
            .border(
                width = if (highlighted) 3.dp else 0.dp,
                color = if (highlighted) JigsawColors.CandyYellow else Color.Transparent,
                shape = RoundedCornerShape(28.dp),
            )
            .onGloballyPositioned { coordinates ->
                onPositioned(coordinates.positionInRoot(), coordinates.size)
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = JigsawSpacing.Lg, end = JigsawSpacing.Md, top = JigsawSpacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.gameplay_tray_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = JigsawColors.CandyInk,
            )
            Box(
                modifier = Modifier
                    .padding(start = JigsawSpacing.Sm)
                    .clip(RoundedCornerShape(50))
                    .background(JigsawColors.CandyYellow)
                    .padding(horizontal = 10.dp, vertical = 3.dp),
            ) {
                Text(
                    text = stringResource(R.string.gameplay_tray_left, remaining.size),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = JigsawColors.CandyInk,
                )
            }
            Text(
                text = stringResource(
                    if (highlighted) R.string.gameplay_tray_release
                    else R.string.gameplay_tray_hint,
                ),
                style = MaterialTheme.typography.labelMedium,
                color = JigsawColors.TextSecondary,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = JigsawSpacing.Sm),
            )
        }
        // Exactly two neat rows, as in v1.1.4 — never adaptive. The
        // fixed tray height fits label + two rows + padding, so no row
        // is cut off at the screen edge.
        val trayRows = 2
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            if (remaining.isEmpty()) {
                Text(
                    text = stringResource(R.string.gameplay_tray_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = JigsawColors.TextSecondary,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                LazyHorizontalGrid(
                    rows = GridCells.Fixed(trayRows),
                    state = gridState,
                    flingBehavior = rememberSnapFlingBehavior(gridState),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = JigsawSpacing.Lg,
                        end = JigsawSpacing.Lg,
                        top = JigsawSpacing.Sm,
                        bottom = JigsawSpacing.Md,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(JigsawSpacing.Sm),
                    verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Sm),
                ) {
                    itemsIndexed(remaining, key = { _, pieceId -> pieceId }) { index, pieceId ->
                        val piece = geometry.pieces.getOrNull(pieceId) ?: return@itemsIndexed
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    if (index % 2 == 0) JigsawColors.CandyCream
                                    else Color(0xFFF1E9FF),
                                )
                                .alpha(
                                    when {
                                        pieceId in hiddenPieceIds -> 0f
                                        pieceId == overlayPieceId -> 0.25f
                                        else -> 1f
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            val trayBounds =
                                boundsById?.getOrNull(pieceId) ?: piece.outlineBounds()
                            TrayPiece(
                                pieceId = pieceId,
                                piece = piece,
                                bounds = trayBounds,
                                image = image,
                                rows = state.rows,
                                columns = state.columns,
                                highlighted = state.hintPieceId == pieceId,
                                selected = state.selectedPieceId == pieceId,
                                onDragStart = { pointer, grab ->
                                    onDragStart(pieceId, pointer, grab)
                                },
                                onDragTo = onDragTo,
                                onDragEnd = onDragEnd,
                                onDragCancel = onDragCancel,
                                onSelect = { onSelect(pieceId) },
                            )
                        }
                    }
                }
                // Edge fades: a peek of the next piece plus fade says "scroll me".
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(28.dp)
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.White, Color.Transparent),
                            ),
                        ),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(28.dp)
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, Color.White),
                            ),
                        ),
                )
            }
        }
    }
}

/**
 * One tray piece. Pickup is easy: any upward or mostly-vertical drag takes
 * the piece (diagonals included — see trayGestureDecision), only a clearly
 * horizontal swipe yields to tray scrolling, and a tap selects. There is no
 * competing click handler. Once picked up, the finger is tracked absolutely
 * in root coordinates, so tray -> board is one continuous smooth drag and
 * the grabbed point stays under the finger when the piece grows from tray
 * size to board cell size (grab is stored in cell units).
 */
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
    onDragStart: (pointerRoot: Offset, grabCells: Offset) -> Unit,
    onDragTo: (pointerRoot: Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onSelect: () -> Unit,
) {
    var positionInRoot by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    val trayCellPx = with(density) {
        (TrayPieceSize - 4.dp).toPx() / bounds.maxDim.toFloat().coerceAtLeast(0.1f)
    }
    val description = stringResource(
        R.string.gameplay_piece_description,
        piece.piece.row + 1,
        piece.piece.column + 1,
    )
    Box(
        modifier = Modifier
            .size(TrayPieceSize)
            .onGloballyPositioned { coordinates ->
                positionInRoot = coordinates.positionInRoot()
            }
            .pointerInput(pieceId) {
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val originAtDown = positionInRoot
                    val centre = Offset(size.width / 2f, size.height / 2f)
                    var dragging = false
                    var scrolling = false
                    var total = Offset.Zero
                    while (!scrolling) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        total = change.position - down.position
                        if (!change.pressed) break
                        if (!dragging) {
                            when (trayGestureDecision(total, slop)) {
                                TrayGesture.PICK_UP -> {
                                    dragging = true
                                    change.consume()
                                    onDragStart(
                                        originAtDown + change.position,
                                        grabOffsetCells(down.position, centre, trayCellPx),
                                    )
                                }
                                TrayGesture.SCROLL -> scrolling = true
                                TrayGesture.UNDECIDED -> Unit
                            }
                        } else {
                            change.consume()
                            onDragTo(originAtDown + change.position)
                        }
                    }
                    when {
                        dragging && total.getDistance() > slop -> onDragEnd()
                        dragging -> {
                            onDragCancel()
                            onSelect()
                        }
                        !scrolling && total.getDistance() <= slop -> onSelect()
                        else -> Unit
                    }
                }
            }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        PieceCanvas(
            piece = piece,
            bounds = bounds,
            image = image,
            rows = rows,
            columns = columns,
            cellPx = trayCellPx,
            pad = 2.dp,
            shadowOffset = 1.5.dp,
            shadowAlpha = 0.22f,
            outlineWidth = 1.dp,
            highlighted = highlighted,
            selected = selected,
        )
    }
}

/** Draws one piece silhouette; no gestures of its own. */
@Composable
private fun PieceCanvas(
    piece: PieceGeometry,
    bounds: PieceBounds,
    image: ImageBitmap,
    rows: Int,
    columns: Int,
    cellPx: Float,
    pad: Dp,
    shadowOffset: Dp = 0.dp,
    shadowAlpha: Float = 0f,
    outlineWidth: Dp = 1.2.dp,
    highlighted: Boolean = false,
    selected: Boolean = false,
) {
    val density = LocalDensity.current
    val canvasSize = with(density) {
        DpSize(
            (bounds.width.toFloat() * cellPx).toDp() + pad * 2,
            (bounds.height.toFloat() * cellPx).toDp() + pad * 2,
        )
    }
    Canvas(modifier = Modifier.size(canvasSize)) {
        drawPieceInBox(
            image = image,
            piece = piece,
            bounds = bounds,
            rows = rows,
            columns = columns,
            cellPx = cellPx,
            insetPx = pad.toPx(),
            shadowOffsetPx = shadowOffset.toPx(),
            shadowAlpha = shadowAlpha,
            outlineWidthPx = outlineWidth.toPx(),
            accentColor = when {
                selected -> JigsawColors.Primary
                highlighted -> JigsawColors.Highlight
                else -> null
            },
        )
    }
}

/**
 * Draws one piece exactly like a locked piece: the full image at board cell
 * scale, clipped to the true outline (tabs carry their part of the image,
 * blanks are cut out), at full opacity. The canvas is the outline bounds
 * plus [insetPx] on every side, which holds the drop shadow and outline so
 * overlapping and pale pieces stay readable instead of looking faded.
 * [accentColor] (selected/hint) strokes the outline itself.
 */
private fun DrawScope.drawPieceInBox(
    image: ImageBitmap,
    piece: PieceGeometry,
    bounds: PieceBounds,
    rows: Int,
    columns: Int,
    cellPx: Float,
    insetPx: Float,
    shadowOffsetPx: Float = 0f,
    shadowAlpha: Float = 0f,
    outlineWidthPx: Float = 0f,
    accentColor: Color? = null,
) {
    val shiftX = (-bounds.minX).toFloat() * cellPx + insetPx
    val shiftY = (-bounds.minY).toFloat() * cellPx + insetPx
    val path = piece.outline.toComposePath(cellPx).shiftedBy(shiftX, shiftY)
    if (shadowAlpha > 0f) {
        drawPath(
            path = path.shiftedBy(0f, shadowOffsetPx),
            color = Color.Black.copy(alpha = shadowAlpha),
        )
    }
    val crop = centerCrop(image.width, image.height, columns.toFloat() / rows.toFloat())
    clipPath(path) {
        drawImage(
            image = image,
            alpha = 1f,
            srcOffset = crop.srcOffset,
            srcSize = crop.srcSize,
            dstOffset = IntOffset(shiftX.roundToInt(), shiftY.roundToInt()),
            dstSize = IntSize((columns * cellPx).roundToInt(), (rows * cellPx).roundToInt()),
            filterQuality = FilterQuality.Medium,
        )
    }
    if (outlineWidthPx > 0f) {
        // One thin outline following the silhouette only. The v1.1.2 white
        // halo plus thick dark stroke read as a rectangular border around a
        // square body; the silhouette itself (with the bigger tabs) is the
        // shape cue now, helped by the soft shadow above.
        drawPath(
            path = path,
            color = Color(0xFF263238).copy(alpha = 0.55f),
            style = Stroke(width = outlineWidthPx),
        )
    }
    if (accentColor != null) {
        drawPath(
            path = path,
            color = accentColor,
            style = Stroke(width = 3.dp.toPx()),
        )
    }
}

/**
 * Magnet power-up animation: the chosen pieces fly from the tray below
 * (or from their free board spots) in a slight arc to their exact slots,
 * staggered, at true board-cell size with their real silhouette. Each
 * landing locks the piece through the ViewModel (snap sound + count).
 * Input is locked by the ViewModel while this runs.
 */
@Composable
private fun MagnetOverlay(
    flyingPieceIds: List<Int>,
    state: GameplayUiState,
    boundsById: List<PieceBounds>?,
    rootOrigin: Offset,
    boardOrigin: Offset,
    boardSize: IntSize,
    trayOrigin: Offset,
    traySize: IntSize,
    onPieceLanded: (Int) -> Unit,
) {
    val boardCellPx =
        if (state.columns == 0 || boardSize.width == 0) 0f
        else boardSize.width.toFloat() / state.columns
    if (boardCellPx <= 0f) return
    val image = state.image ?: return
    val density = LocalDensity.current
    val freePositions = state.progress?.freePositions ?: emptyMap()

    flyingPieceIds.forEachIndexed { listIndex, pieceId ->
        val index = remember(pieceId) { listIndex }
        val piece = state.geometry?.pieces?.getOrNull(pieceId) ?: return@forEachIndexed
        val bounds = boundsById?.getOrNull(pieceId) ?: piece.outlineBounds()
        // Exact slot centre in root coordinates.
        val endCentre = Offset(
            boardOrigin.x + ((bounds.minX + bounds.maxX) / 2.0 * boardCellPx).toFloat(),
            boardOrigin.y + ((bounds.minY + bounds.maxY) / 2.0 * boardCellPx).toFloat(),
        )
        val freePosition = freePositions[pieceId]
        val fromTray = freePosition == null
        val startCentre = if (freePosition != null) {
            Offset(
                boardOrigin.x + ((freePosition.x + (bounds.minX - piece.piece.column) +
                    bounds.width / 2.0) * boardCellPx).toFloat(),
                boardOrigin.y + ((freePosition.y + (bounds.minY - piece.piece.row) +
                    bounds.height / 2.0) * boardCellPx).toFloat(),
            )
        } else {
            // Spread across the tray dock, as if lifted from below.
            Offset(
                trayOrigin.x + traySize.width * (0.30f + 0.20f * index),
                trayOrigin.y + traySize.height / 2f,
            )
        }
        val progress = remember(pieceId) { Animatable(0f) }
        LaunchedEffect(pieceId) {
            delay(index * 230L)
            progress.animateTo(1f, tween(durationMillis = 680, easing = FastOutSlowInEasing))
            onPieceLanded(pieceId)
        }
        val t = progress.value
        val arcLift = with(density) { 72.dp.toPx() } * sin(t * PI.toFloat())
        val centreRoot = Offset(
            startCentre.x + (endCentre.x - startCentre.x) * t,
            startCentre.y + (endCentre.y - startCentre.y) * t - arcLift,
        )
        val trayCellPx = with(density) {
            (TrayPieceSize - 4.dp).toPx() / bounds.maxDim.toFloat().coerceAtLeast(0.1f)
        }
        val cellPx = if (fromTray) trayCellPx + (boardCellPx - trayCellPx) * t else boardCellPx
        val padPx = with(density) { DragPiecePad.toPx() }
        val canvasWidthPx = bounds.width.toFloat() * cellPx + padPx * 2f
        val canvasHeightPx = bounds.height.toFloat() * cellPx + padPx * 2f
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        (centreRoot.x - rootOrigin.x - canvasWidthPx / 2f).roundToInt(),
                        (centreRoot.y - rootOrigin.y - canvasHeightPx / 2f).roundToInt(),
                    )
                }
                .size(with(density) { DpSize(canvasWidthPx.toDp(), canvasHeightPx.toDp()) }),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawPieceInBox(
                    image = image,
                    piece = piece,
                    bounds = bounds,
                    rows = state.rows,
                    columns = state.columns,
                    cellPx = cellPx,
                    insetPx = padPx,
                    shadowOffsetPx = 7.dp.toPx(),
                    shadowAlpha = 0.32f,
                    outlineWidthPx = 1.4.dp.toPx(),
                )
            }
        }
    }
}

@Composable
private fun HintDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    iconRes: Int = R.drawable.ic_coin,
) {
    Dialog(onDismissRequest = onCancel) {
        Card(shape = RoundedCornerShape(28.dp)) {
            Column(
                modifier = Modifier.padding(JigsawSpacing.Xl),
                verticalArrangement = Arrangement.spacedBy(JigsawSpacing.Sm),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = Color.Unspecified,
                    modifier = Modifier.size(58.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = JigsawColors.TextPrimary,
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = JigsawColors.TextSecondary,
                )
                Button(onClick = onConfirm, modifier = Modifier.fillMaxWidth()) {
                    Text(text = confirmLabel)
                }
                if (confirmLabel != stringResource(R.string.hint_ok)) {
                    TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                        Text(text = stringResource(R.string.hint_cancel))
                    }
                }
            }
        }
    }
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
                    // Full picture, never cropped: Fit inside a box shaped
                    // like the bitmap itself (coerced so a portrait custom
                    // photo cannot overflow the card; any letterbox area
                    // shows the soft background, not a cut-off image).
                    val imageAspect = (image.width.toFloat() / image.height.toFloat())
                        .coerceIn(0.75f, 1.6f)
                    Image(
                        bitmap = image,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(imageAspect)
                            .clip(RoundedCornerShape(JigsawRadii.Small))
                            .background(JigsawColors.CandyCream),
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
                if (state.coinsEarned > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFFFFF3C4))
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_coin),
                            contentDescription = null,
                            tint = Color.Unspecified,
                            modifier = Modifier.size(26.dp),
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.coins_earned, state.coinsEarned),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF92400E),
                            )
                            Text(
                                text = stringResource(R.string.coins_balance, state.coinBalance),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF92400E),
                            )
                        }
                    }
                }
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
                    if (!state.isDaily) {
                        OutlinedButton(onClick = onReplay, modifier = Modifier.weight(1f)) {
                            Text(text = stringResource(R.string.gameplay_replay))
                        }
                    }
                    OutlinedButton(onClick = onHome, modifier = Modifier.weight(1f)) {
                        Text(text = stringResource(R.string.gameplay_home))
                    }
                }
            }
        }
    }
}
