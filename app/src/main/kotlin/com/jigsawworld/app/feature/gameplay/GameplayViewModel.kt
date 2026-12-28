package com.jigsawworld.app.feature.gameplay

import android.app.Application
import android.graphics.BitmapFactory
import android.os.SystemClock
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jigsawworld.app.JigsawApplication
import com.jigsawworld.app.R
import com.jigsawworld.app.data.catalog.ClassicLevel
import com.jigsawworld.app.data.photo.CustomPuzzle
import com.jigsawworld.app.data.progress.CompletionRecord
import com.jigsawworld.app.data.progress.CompletionSource
import com.jigsawworld.app.data.progress.DailyCompletion
import com.jigsawworld.app.domain.DailyChallenge
import com.jigsawworld.app.domain.DailyDates
import com.jigsawworld.app.domain.StarRating
import com.jigsawworld.gameengine.geometry.JigsawGeometryFactory
import com.jigsawworld.gameengine.geometry.PuzzleGeometry
import com.jigsawworld.gameengine.geometry.Vec2
import com.jigsawworld.gameengine.grid.Grid
import com.jigsawworld.gameengine.model.PuzzleConfig
import com.jigsawworld.gameengine.model.PuzzleSourceType
import com.jigsawworld.gameengine.session.DropRejection
import com.jigsawworld.gameengine.session.PlacementOutcome
import com.jigsawworld.gameengine.session.PuzzleProgress
import com.jigsawworld.gameengine.session.SessionSnapshot
import com.jigsawworld.gameengine.session.SessionStatus
import com.jigsawworld.gameengine.session.SnapTolerance
import java.io.File
import java.io.FileInputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class GameplayUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val levelId: String = "",
    val levelTitle: String = "",
    val collectionTitle: String = "",
    val rows: Int = 0,
    val columns: Int = 0,
    val progress: PuzzleProgress? = null,
    val geometry: PuzzleGeometry? = null,
    val image: ImageBitmap? = null,
    val elapsedMillis: Long = 0L,
    val hintsUsed: Int = 0,
    val paused: Boolean = false,
    val previewVisible: Boolean = false,
    val hintPieceId: Int? = null,
    val selectedPieceId: Int? = null,
    val completed: Boolean = false,
    val stars: Int = 0,
    val nextLevelId: String? = null,
    val rejection: DropRejection? = null,
    val feedbackTick: Int = 0,
    val lastPlacedPieceId: Int? = null,
) {
    val pieceCount: Int get() = progress?.config?.grid?.pieceCount ?: 0
    val placedCount: Int get() = progress?.placedPieceIds?.size ?: 0
    val remainingPieceIds: List<Int> get() = progress?.remainingPieceIds ?: emptyList()
}

class GameplayViewModel(
    application: Application,
    private val target: PuzzleTarget,
) : AndroidViewModel(application) {

    private val container = (application as JigsawApplication).container
    private val _state = MutableStateFlow(GameplayUiState(levelId = target.key))
    val state: StateFlow<GameplayUiState> = _state.asStateFlow()

    private var progress: PuzzleProgress? = null
    private var geometry: PuzzleGeometry? = null
    private var classicLevel: ClassicLevel? = null
    private var customPuzzle: CustomPuzzle? = null
    private var dailyLevel: ClassicLevel? = null
    private var dailyChallengeKey: String? = null
    private var dailyIsoDate: String? = null
    private var nextLevelId: String? = null
    private var ticker: Job? = null
    private var tickerBaseElapsed = 0L
    private var tickerStartedAt = 0L
    private var completionRecorded = false

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            try {
                val config: PuzzleConfig
                val title: String
                val subtitle: String
                when (target) {
                    is PuzzleTarget.Classic -> {
                        val catalog = container.catalogRepository.load()
                        val level = catalog.level(target.levelId)
                            ?: throw IllegalStateException("unknown level")
                        classicLevel = level
                        nextLevelId = catalog.nextLevel(level.id)?.id
                        config = level.toConfig()
                        title = level.title
                        subtitle = level.collectionTitle
                    }
                    is PuzzleTarget.Custom -> {
                        val puzzle = withContext(Dispatchers.IO) {
                            container.customPuzzleStore.record(target.customPuzzleId)
                        } ?: throw IllegalStateException("unknown custom puzzle")
                        customPuzzle = puzzle
                        nextLevelId = null
                        config = PuzzleConfig(
                            puzzleId = "custom-${puzzle.id}",
                            sourceType = PuzzleSourceType.CUSTOM,
                            imageRef = puzzle.imageFileName,
                            grid = Grid(rows = puzzle.rows, columns = puzzle.columns),
                            seed = puzzle.createdAtEpochMillis * 31 + puzzle.id.hashCode(),
                        )
                        title = puzzle.displayName
                        subtitle = getApplication<Application>().getString(R.string.nav_my_photos)
                    }
                    is PuzzleTarget.Daily -> {
                        val catalog = container.catalogRepository.load()
                        val epochDay = DailyDates.fromIso(target.isoDate)
                            ?: throw IllegalStateException("unknown date")
                        val level = DailyChallenge.levelFor(catalog, epochDay)
                        dailyLevel = level
                        dailyIsoDate = target.isoDate
                        dailyChallengeKey = DailyChallenge.challengeKey(catalog, epochDay)
                        nextLevelId = null
                        config = PuzzleConfig(
                            puzzleId = DailyChallenge.puzzleId(catalog, epochDay),
                            sourceType = PuzzleSourceType.DAILY,
                            imageRef = level.imagePath,
                            grid = Grid(rows = level.rows, columns = level.columns),
                            seed = ClassicLevel.seedFor("daily:${target.isoDate}"),
                        )
                        title = getApplication<Application>().getString(R.string.daily_title)
                        subtitle = "${level.collectionTitle} - ${level.title}"
                    }
                }

                val saved = withContext(Dispatchers.IO) { container.progressStore.loadSession() }
                val canRestore = saved != null &&
                    saved.puzzleId == config.puzzleId &&
                    saved.status != SessionStatus.COMPLETED &&
                    saved.status != SessionStatus.ABANDONED
                if (saved != null && !canRestore) {
                    withContext(Dispatchers.IO) { container.progressStore.clearSession() }
                }

                val activeConfig = if (canRestore) saved!!.toConfig() else config
                val restored = if (canRestore) saved!!.toProgress() else PuzzleProgress.start(activeConfig)
                val createdGeometry = withContext(Dispatchers.Default) {
                    JigsawGeometryFactory.create(activeConfig)
                }
                val bitmap = withContext(Dispatchers.IO) { decodeImage() }
                    ?: throw IllegalStateException("image missing")

                geometry = createdGeometry
                progress = restored

                _state.update {
                    it.copy(
                        loading = false,
                        error = null,
                        levelTitle = title,
                        collectionTitle = subtitle,
                        rows = activeConfig.grid.rows,
                        columns = activeConfig.grid.columns,
                        progress = restored,
                        geometry = createdGeometry,
                        image = bitmap,
                        elapsedMillis = restored.elapsedMillis,
                        hintsUsed = restored.hintsUsed,
                        paused = restored.status == SessionStatus.PAUSED,
                        nextLevelId = nextLevelId,
                    )
                }
                if (restored.status == SessionStatus.ACTIVE) startTicker()
            } catch (error: Exception) {
                _state.update {
                    it.copy(loading = false, error = "This puzzle could not be opened.")
                }
            }
        }
    }

    private fun decodeImage(): ImageBitmap? {
        return try {
            val classic = classicLevel ?: dailyLevel
            val custom = customPuzzle
            when {
                classic != null -> getApplication<Application>().assets.open(classic.imagePath).use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
                custom != null -> {
                    val file = File(container.photoDirectory, custom.imageFileName)
                    FileInputStream(file).use { stream ->
                        BitmapFactory.decodeStream(stream)?.asImageBitmap()
                    }
                }
                else -> null
            }
        } catch (error: Exception) {
            null
        }
    }

    private fun startTicker() {
        ticker?.cancel()
        tickerBaseElapsed = progress?.elapsedMillis ?: 0L
        tickerStartedAt = SystemClock.elapsedRealtime()
        ticker = viewModelScope.launch {
            while (isActive) {
                val elapsed = tickerBaseElapsed + (SystemClock.elapsedRealtime() - tickerStartedAt)
                _state.update { it.copy(elapsedMillis = elapsed) }
                delay(250)
            }
        }
    }

    private fun stopTicker() {
        ticker?.cancel()
        ticker = null
        val current = progress ?: return
        val elapsed = tickerBaseElapsed + (SystemClock.elapsedRealtime() - tickerStartedAt)
        progress = current.withElapsed(maxOf(elapsed, current.elapsedMillis))
        _state.update { it.copy(elapsedMillis = progress!!.elapsedMillis, progress = progress) }
    }

    fun onDrop(pieceId: Int, dropTopLeft: Vec2, toleranceCells: Double) {
        val current = progress ?: return
        val ui = _state.value
        if (ui.paused || ui.completed || current.status != SessionStatus.ACTIVE) return
        when (val outcome = current.tryPlace(pieceId, dropTopLeft, toleranceCells)) {
            is PlacementOutcome.Accepted -> {
                progress = outcome.progress
                _state.update {
                    it.copy(
                        progress = outcome.progress,
                        hintPieceId = null,
                        selectedPieceId = null,
                        rejection = null,
                        lastPlacedPieceId = pieceId,
                    )
                }
                persist()
                if (outcome.progress.status == SessionStatus.COMPLETED) {
                    // Store the real elapsed time before the final result is built.
                    stopTicker()
                    onPuzzleComplete(progress ?: outcome.progress)
                }
            }
            is PlacementOutcome.Rejected -> _state.update {
                it.copy(rejection = outcome.reason, feedbackTick = it.feedbackTick + 1)
            }
        }
    }

    fun onSelectPiece(pieceId: Int) {
        _state.update { it.copy(selectedPieceId = if (it.selectedPieceId == pieceId) null else pieceId) }
    }

    /** Tap-to-place alternative for switch access and TalkBack (UI_DESIGN.md section 10). */
    fun onBoardTap(row: Int, column: Int) {
        val selected = _state.value.selectedPieceId ?: return
        onDrop(selected, Vec2(column.toDouble(), row.toDouble()), SnapTolerance.BASE_CELLS)
    }

    fun onHint() {
        val current = progress ?: return
        if (_state.value.paused || _state.value.completed) return
        val pieceId = current.hintTargetPieceId() ?: return
        val updated = current.withHintUsed()
        progress = updated
        _state.update { it.copy(progress = updated, hintPieceId = pieceId, hintsUsed = updated.hintsUsed) }
        persist()
    }

    fun onTogglePreview() {
        _state.update { it.copy(previewVisible = !it.previewVisible) }
    }

    fun onPause() {
        val current = progress ?: return
        if (current.status != SessionStatus.ACTIVE) return
        stopTicker()
        val paused = progress!!.withStatus(SessionStatus.PAUSED)
        progress = paused
        _state.update { it.copy(paused = true, progress = paused) }
        persist()
    }

    fun onResume() {
        val current = progress ?: return
        if (current.status != SessionStatus.PAUSED) {
            _state.update { it.copy(paused = false) }
            return
        }
        val resumed = current.withStatus(SessionStatus.ACTIVE)
        progress = resumed
        _state.update { it.copy(paused = false, progress = resumed) }
        startTicker()
        persist()
    }

    fun onRestart() {
        val config = progress?.config ?: return
        stopTicker()
        val freshConfig = config.copy(seed = config.seed xor System.nanoTime())
        val fresh = PuzzleProgress.start(freshConfig)
        progress = fresh
        completionRecorded = false
        geometry = JigsawGeometryFactory.create(freshConfig)
        _state.update {
            it.copy(
                progress = fresh,
                geometry = geometry,
                elapsedMillis = 0L,
                hintsUsed = 0,
                paused = false,
                completed = false,
                stars = 0,
                hintPieceId = null,
                selectedPieceId = null,
                rejection = null,
                lastPlacedPieceId = null,
            )
        }
        startTicker()
        persist()
    }

    fun clearFeedback() {
        _state.update { it.copy(rejection = null) }
    }

    private fun onPuzzleComplete(finished: PuzzleProgress) {
        ticker?.cancel()
        ticker = null
        if (completionRecorded) return
        completionRecorded = true
        val stars = StarRating.starsFor(finished.elapsedMillis, finished.config.grid.pieceCount)
        _state.update { it.copy(completed = true, stars = stars, elapsedMillis = finished.elapsedMillis) }
        val recordedAt = System.currentTimeMillis()
        val record = buildCompletionRecord(finished, stars, recordedAt)
        val custom = customPuzzle
        val classic = classicLevel
        val daily = dailyLevel
        val dailyKey = dailyChallengeKey
        val dailyDate = dailyIsoDate
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                when {
                    custom != null -> container.customPuzzleStore.markPlayed(custom.id, recordedAt)
                    daily != null && dailyKey != null && dailyDate != null -> {
                        container.dailyStore.record(
                            DailyCompletion(
                                challengeKey = dailyKey,
                                isoDate = dailyDate,
                                poolLevelId = daily.id,
                                elapsedMillis = finished.elapsedMillis,
                                stars = stars,
                                completedAtEpochMillis = recordedAt,
                            ),
                        )
                    }
                    classic != null -> container.progressStore.recordCompletion(
                        levelId = finished.config.puzzleId,
                        elapsedMillis = finished.elapsedMillis,
                        stars = stars,
                        completedAtEpochMillis = recordedAt,
                    )
                }
                if (record != null) container.completionStore.add(record)
                container.achievementRepository.refresh(recordedAt)
            }
        }
    }

    private fun buildCompletionRecord(
        finished: PuzzleProgress,
        stars: Int,
        recordedAt: Long,
    ): CompletionRecord? {
        val pieceCount = finished.config.grid.pieceCount
        val classic = classicLevel
        val custom = customPuzzle
        val daily = dailyLevel
        val dailyKey = dailyChallengeKey
        return when {
            custom != null -> CompletionRecord(
                completionId = "${CompletionSource.CUSTOM}:${custom.id}:$recordedAt",
                source = CompletionSource.CUSTOM,
                sourceId = custom.id,
                title = custom.displayName,
                imageRef = custom.imageFileName,
                assetImage = false,
                pieceCount = pieceCount,
                elapsedMillis = finished.elapsedMillis,
                stars = stars,
                completedAtEpochMillis = recordedAt,
            )
            daily != null && dailyKey != null -> CompletionRecord(
                // One daily result per date, so a replay does not add a second gallery item.
                completionId = "${CompletionSource.DAILY}:$dailyKey",
                source = CompletionSource.DAILY,
                sourceId = dailyKey,
                title = "${daily.collectionTitle} - L${daily.number}",
                imageRef = daily.imagePath,
                assetImage = true,
                pieceCount = pieceCount,
                elapsedMillis = finished.elapsedMillis,
                stars = stars,
                completedAtEpochMillis = recordedAt,
            )
            classic != null -> CompletionRecord(
                completionId = "${CompletionSource.CLASSIC}:${classic.id}:$recordedAt",
                source = CompletionSource.CLASSIC,
                sourceId = classic.id,
                title = classic.title,
                imageRef = classic.imagePath,
                assetImage = true,
                pieceCount = pieceCount,
                elapsedMillis = finished.elapsedMillis,
                stars = stars,
                completedAtEpochMillis = recordedAt,
            )
            else -> null
        }
    }

    private fun persist() {
        val snapshot = progress?.let { SessionSnapshot.from(it) } ?: return
        viewModelScope.launch(Dispatchers.IO) { container.progressStore.saveSession(snapshot) }
    }

    /** Called before leaving the screen. Completed sessions are not kept as "continue". */
    fun onLeave() {
        val current = progress ?: return
        if (current.status == SessionStatus.ACTIVE) stopTicker()
        val finished = progress ?: current
        if (finished.status == SessionStatus.ACTIVE) {
            progress = finished.withStatus(SessionStatus.PAUSED)
        }
        persist()
        if (_state.value.completed) {
            viewModelScope.launch(Dispatchers.IO) { container.progressStore.clearSession() }
        }
    }

    fun onReplay() {
        onRestart()
    }

    override fun onCleared() {
        super.onCleared()
        val current = progress
        if (current != null && current.status == SessionStatus.ACTIVE) {
            val snapshot = SessionSnapshot.from(current.withStatus(SessionStatus.PAUSED))
            CoroutineScope(Dispatchers.IO).launch { container.progressStore.saveSession(snapshot) }
        }
        ticker?.cancel()
    }
}
