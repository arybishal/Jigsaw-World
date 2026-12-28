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
import com.jigsawworld.app.audio.AmbienceTrack
import com.jigsawworld.app.audio.MusicTrack
import com.jigsawworld.app.audio.SoundEffect
import com.jigsawworld.app.audio.SoundPolicy
import com.jigsawworld.app.data.catalog.ClassicLevel
import com.jigsawworld.app.data.progress.CoinStore
import com.jigsawworld.app.data.photo.CustomPuzzle
import com.jigsawworld.app.data.progress.CompletionRecord
import com.jigsawworld.app.data.progress.CompletionSource
import com.jigsawworld.app.data.progress.DailyCompletion
import com.jigsawworld.app.domain.DailyDates
import com.jigsawworld.app.domain.DailyPuzzleSpec
import com.jigsawworld.app.domain.Difficulty
import com.jigsawworld.app.domain.LevelUnlockRules
import com.jigsawworld.app.domain.MonthlyDaily
import com.jigsawworld.app.feature.daily.DailyArtworkGenerator
import com.jigsawworld.app.domain.StarRating
import com.jigsawworld.gameengine.geometry.JigsawGeometryFactory
import com.jigsawworld.gameengine.geometry.PuzzleGeometry
import com.jigsawworld.gameengine.geometry.Vec2
import com.jigsawworld.gameengine.grid.Grid
import com.jigsawworld.gameengine.model.PuzzleConfig
import com.jigsawworld.gameengine.model.PuzzleSourceType
import com.jigsawworld.gameengine.session.PlacementOutcome
import com.jigsawworld.gameengine.session.PuzzleProgress
import com.jigsawworld.gameengine.session.SessionSnapshot
import com.jigsawworld.gameengine.session.SessionStatus
import com.jigsawworld.gameengine.session.SnapTolerance
import java.io.File
import java.io.FileInputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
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
    val lastPlacedPieceId: Int? = null,
    val coinBalance: Int = 0,
    val coinsEarned: Int = 0,
    val showHintConfirm: Boolean = false,
    val showNotEnoughCoins: Boolean = false,
    val isDaily: Boolean = false,
    val showMagnetConfirm: Boolean = false,
    val showMagnetNotEnough: Boolean = false,
    val magnetActive: Boolean = false,
    val magnetFlyingPieceIds: List<Int> = emptyList(),
    val monthlyRewardCoins: Int = 0,
) {
    val pieceCount: Int get() = progress?.config?.grid?.pieceCount ?: 0
    val placedCount: Int get() = progress?.placedPieceIds?.size ?: 0
    val remainingPieceIds: List<Int> get() = progress?.remainingPieceIds ?: emptyList()
    val unplacedCount: Int get() = (pieceCount - placedCount).coerceAtLeast(0)
    val magnetSolveCount: Int get() = minOf(PuzzleProgress.MAGNET_PIECE_COUNT, unplacedCount)
}

class GameplayViewModel(
    application: Application,
    private val target: PuzzleTarget,
) : AndroidViewModel(application) {

    private val container = (application as JigsawApplication).container
    private val sound = container.soundManager
    private val _state = MutableStateFlow(GameplayUiState(levelId = target.key))
    val state: StateFlow<GameplayUiState> = _state.asStateFlow()

    private var progress: PuzzleProgress? = null
    private var geometry: PuzzleGeometry? = null
    private var classicLevel: ClassicLevel? = null
    private var customPuzzle: CustomPuzzle? = null
    private var dailySpec: DailyPuzzleSpec? = null
    private var dailyChallengeKey: String? = null
    private var dailyIsoDate: String? = null
    private var nextLevelId: String? = null
    private var ticker: Job? = null
    private var tickerBaseElapsed = 0L
    private var tickerStartedAt = 0L
    private var completionRecorded = false
    private var celebrationJob: Job? = null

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
                        // Monthly daily: generated artwork for this exact
                        // date, hard grid rising through the month. Only
                        // today's puzzle ever unlocks.
                        val spec = MonthlyDaily.specForIso(target.isoDate)
                            ?: throw IllegalStateException("unknown date")
                        if (target.isoDate != DailyDates.isoDate(DailyDates.todayEpochDay())) {
                            throw DailyLockedException()
                        }
                        dailySpec = spec
                        dailyIsoDate = target.isoDate
                        dailyChallengeKey = spec.challengeKey
                        nextLevelId = null
                        config = PuzzleConfig(
                            puzzleId = spec.puzzleId,
                            sourceType = PuzzleSourceType.DAILY,
                            imageRef = "daily:${spec.isoDate}",
                            grid = Grid(rows = spec.rows, columns = spec.columns),
                            seed = spec.seed,
                        )
                        title = getApplication<Application>().getString(R.string.daily_title)
                        subtitle = "${MonthlyDaily.monthName(spec.month)} ${spec.day} - " +
                            "${spec.theme.title} - ${spec.pieceCount} pieces - " +
                            Difficulty.label(spec.pieceCount)
                    }
                }

                val saved = withContext(Dispatchers.IO) { container.progressStore.loadSession() }
                val coins = withContext(Dispatchers.IO) { container.coinStore.balance() }
                val canRestore = saved != null &&
                    saved.puzzleId == config.puzzleId &&
                    saved.status != SessionStatus.COMPLETED &&
                    saved.status != SessionStatus.ABANDONED
                if (saved != null && !canRestore) {
                    withContext(Dispatchers.IO) { container.progressStore.clearSession() }
                }
                // A completed daily is not replayable for rewards.
                val dailyKey = dailyChallengeKey
                if (dailySpec != null && dailyKey != null && !canRestore) {
                    val alreadyDone = withContext(Dispatchers.IO) {
                        container.dailyStore.find(dailyKey) != null
                    }
                    if (alreadyDone) throw DailyLockedException(completed = true)
                }

                val activeConfig = if (canRestore) saved!!.toConfig() else config
                val restored = if (canRestore) saved!!.toProgress() else PuzzleProgress.start(activeConfig)
                val createdGeometry = withContext(Dispatchers.Default) {
                    JigsawGeometryFactory.create(activeConfig)
                }
                val bitmap = withContext(Dispatchers.Default) { decodeImage() }
                    ?: throw IllegalStateException("image missing")

                geometry = createdGeometry
                // Sessions saved before v1.1.2 could park a free piece with a
                // tab past the board edge; pull those back inside on restore.
                progress = restored.copy(
                    freePositions = restored.freePositions.mapValues { (pieceId, position) ->
                        val piece = createdGeometry.pieces.getOrNull(pieceId)
                        if (piece == null) {
                            position
                        } else {
                            piece.outlineBounds().clampFreePosition(
                                piece,
                                activeConfig.grid.columns,
                                activeConfig.grid.rows,
                                position,
                            )
                        }
                    },
                )

                _state.update {
                    it.copy(
                        loading = false,
                        error = null,
                        levelTitle = title,
                        collectionTitle = subtitle,
                        rows = activeConfig.grid.rows,
                        columns = activeConfig.grid.columns,
                        progress = progress,
                        geometry = createdGeometry,
                        image = bitmap,
                        elapsedMillis = restored.elapsedMillis,
                        hintsUsed = restored.hintsUsed,
                        paused = restored.status == SessionStatus.PAUSED,
                        nextLevelId = nextLevelId,
                        coinBalance = coins,
                        isDaily = dailySpec != null,
                    )
                }
                if (restored.status == SessionStatus.ACTIVE) startTicker()
                // Music/ambience for this puzzle: Boss levels get the boss
                // track, daily gets daily music, classic collections get
                // their soft ambience under the gameplay music.
                sound.setMusicTrack(
                    when {
                        dailySpec != null -> MusicTrack.DAILY
                        activeConfig.grid.pieceCount >= 400 -> MusicTrack.BOSS
                        else -> MusicTrack.GAMEPLAY
                    },
                )
                sound.setAmbience(
                    SoundPolicy.ambienceForCollection(classicLevel?.collectionId),
                )
                // A brand-new puzzle shuffles in; a restored session is silent.
                if (!canRestore) {
                    sound.play(SoundEffect.SHUFFLE)
                    if (dailySpec != null) sound.play(SoundEffect.DAILY_UNLOCK)
                }
            } catch (locked: DailyLockedException) {
                _state.update {
                    it.copy(
                        loading = false,
                        error = if (locked.completed) {
                            "Today's daily puzzle is already completed. Come back tomorrow!"
                        } else {
                            "This daily puzzle is locked. Only today's puzzle unlocks."
                        },
                    )
                }
            } catch (error: Exception) {
                _state.update {
                    it.copy(loading = false, error = "This puzzle could not be opened.")
                }
            }
        }
    }

    private fun decodeImage(): ImageBitmap? {
        return try {
            val classic = classicLevel
            val custom = customPuzzle
            val daily = dailySpec
            when {
                daily != null -> DailyArtworkGenerator.bitmap(daily, 1200, 900).asImageBitmap()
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
        if (ui.paused || ui.completed || ui.magnetActive || current.status != SessionStatus.ACTIVE) return
        val piece = geometry?.pieces?.getOrNull(pieceId)
        val clampRange = piece?.outlineBounds()?.freePositionRange(
            piece,
            current.config.grid.columns,
            current.config.grid.rows,
        )
        when (
            val outcome = current.tryPlace(
                pieceId,
                dropTopLeft,
                toleranceCells,
                freeClampMin = clampRange?.first,
                freeClampMax = clampRange?.second,
            )
        ) {
            is PlacementOutcome.Accepted -> {
                sound.play(SoundEffect.SNAP)
                progress = outcome.progress
                _state.update {
                    it.copy(
                        progress = outcome.progress,
                        hintPieceId = null,
                        selectedPieceId = null,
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
            is PlacementOutcome.FreePlaced -> {
                sound.play(SoundEffect.DROP)
                // Dropped anywhere on the board: it stays there, unlocked and
                // not counted, until it is dragged onto its perfect match.
                progress = outcome.progress
                _state.update {
                    it.copy(
                        progress = outcome.progress,
                        selectedPieceId = null,
                        lastPlacedPieceId = null,
                    )
                }
                persist()
            }
            // Internal guard only (paused/complete/unknown/locked): no message.
            is PlacementOutcome.Rejected -> Unit
        }
    }

    /** Dragging a free board piece back down to the tray returns it there. */
    fun onReturnToTray(pieceId: Int) {
        val current = progress ?: return
        if (_state.value.paused || _state.value.completed || _state.value.magnetActive) return
        val updated = current.returnToTray(pieceId)
        if (updated === current) return
        sound.play(SoundEffect.JOIN)
        progress = updated
        _state.update { it.copy(progress = updated, selectedPieceId = null) }
        persist()
    }

    fun onSelectPiece(pieceId: Int) {
        if (_state.value.magnetActive) return
        _state.update { it.copy(selectedPieceId = if (it.selectedPieceId == pieceId) null else pieceId) }
    }

    /** Tap-to-place alternative for switch access and TalkBack (UI_DESIGN.md section 10). */
    fun onBoardTap(row: Int, column: Int) {
        val selected = _state.value.selectedPieceId ?: return
        onDrop(selected, Vec2(column.toDouble(), row.toDouble()), SnapTolerance.BASE_CELLS)
    }

    /** Tapping Hint: confirm popup when affordable, not-enough popup otherwise. */
    fun onHintTap() {
        if (_state.value.paused || _state.value.completed || _state.value.magnetActive) return
        if (progress?.hintTargetPieceId() == null) return
        if (_state.value.coinBalance >= CoinStore.HINT_COST) {
            sound.playButton()
            _state.update { it.copy(showHintConfirm = true) }
        } else if (!_state.value.showNotEnoughCoins) {
            sound.playWrong()
            _state.update { it.copy(showNotEnoughCoins = true) }
        }
    }

    fun onHintCancel() {
        _state.update { it.copy(showHintConfirm = false, showNotEnoughCoins = false) }
    }

    /** Confirming deducts exactly 50 once, then gives the hint. */
    fun onHintConfirm() {
        if (!_state.value.showHintConfirm) return
        _state.update { it.copy(showHintConfirm = false) }
        val current = progress ?: return
        if (_state.value.paused || _state.value.completed) return
        val pieceId = current.hintTargetPieceId() ?: return
        viewModelScope.launch {
            val newBalance = withContext(Dispatchers.IO) {
                container.coinStore.spend(CoinStore.HINT_COST)
            }
            if (newBalance == null) {
                // Balance changed under us: wrong once as the popup opens.
                if (!_state.value.showNotEnoughCoins) sound.playWrong()
                _state.update { it.copy(showNotEnoughCoins = true) }
                return@launch
            }
            sound.play(SoundEffect.HINT)
            val updated = current.withHintUsed()
            progress = updated
            _state.update {
                it.copy(
                    progress = updated,
                    hintPieceId = pieceId,
                    hintsUsed = updated.hintsUsed,
                    coinBalance = newBalance,
                )
            }
            persist()
        }
    }

    /**
     * Magnet power-up: tap opens a confirm popup (200 coins, auto-solves
     * up to 3 pieces) or the not-enough popup. Hint stays separate at 50.
     */
    fun onMagnetTap() {
        val ui = _state.value
        if (ui.paused || ui.completed || ui.magnetActive) return
        val current = progress ?: return
        if (current.magnetTargetPieceIds().isEmpty()) return
        if (ui.coinBalance >= CoinStore.MAGNET_COST) {
            sound.playButton()
            _state.update { it.copy(showMagnetConfirm = true) }
        } else if (!ui.showMagnetNotEnough) {
            sound.playWrong()
            _state.update { it.copy(showMagnetNotEnough = true) }
        }
    }

    fun onMagnetCancel() {
        _state.update { it.copy(showMagnetConfirm = false, showMagnetNotEnough = false) }
    }

    /** Confirming deducts exactly 200 once, then the pieces fly. */
    fun onMagnetConfirm() {
        val ui = _state.value
        if (!ui.showMagnetConfirm || ui.magnetActive) return
        _state.update { it.copy(showMagnetConfirm = false) }
        val current = progress ?: return
        if (ui.paused || ui.completed) return
        if (current.magnetTargetPieceIds().isEmpty()) return
        viewModelScope.launch {
            val newBalance = withContext(Dispatchers.IO) {
                container.coinStore.spend(CoinStore.MAGNET_COST)
            }
            if (newBalance == null) {
                if (!_state.value.showMagnetNotEnough) sound.playWrong()
                _state.update { it.copy(showMagnetNotEnough = true) }
                return@launch
            }
            // Re-select after the spend: tray pieces first, then free board.
            val targets = progress?.magnetTargetPieceIds().orEmpty()
            if (targets.isEmpty()) {
                _state.update { it.copy(coinBalance = newBalance) }
                return@launch
            }
            sound.play(SoundEffect.MAGNET)
            _state.update {
                it.copy(
                    coinBalance = newBalance,
                    magnetActive = true,
                    magnetFlyingPieceIds = targets,
                    selectedPieceId = null,
                    hintPieceId = null,
                )
            }
        }
    }

    /**
     * One flying Magnet piece reached its slot (screen animation): lock it,
     * snap sound, count updates. The last landing may complete the puzzle,
     * which fires the normal completion flow exactly once.
     */
    fun onMagnetPieceLanded(pieceId: Int) {
        val ui = _state.value
        if (!ui.magnetActive || pieceId !in ui.magnetFlyingPieceIds) return
        val current = progress ?: return
        val updated = current.autoPlace(pieceId)
        val remainingFlying = ui.magnetFlyingPieceIds - pieceId
        if (updated === current) {
            _state.update {
                it.copy(
                    magnetFlyingPieceIds = remainingFlying,
                    magnetActive = remainingFlying.isNotEmpty(),
                )
            }
            return
        }
        sound.play(SoundEffect.SNAP)
        progress = updated
        _state.update {
            it.copy(
                progress = updated,
                lastPlacedPieceId = pieceId,
                magnetFlyingPieceIds = remainingFlying,
                magnetActive = remainingFlying.isNotEmpty(),
            )
        }
        persist()
        if (updated.status == SessionStatus.COMPLETED) {
            stopTicker()
            onPuzzleComplete(progress ?: updated)
        }
    }

    fun onTogglePreview() {
        sound.play(SoundEffect.PREVIEW)
        _state.update { it.copy(previewVisible = !it.previewVisible) }
    }

    fun onPause() {
        if (_state.value.magnetActive) return
        val current = progress ?: return
        if (current.status != SessionStatus.ACTIVE) return
        sound.play(SoundEffect.PAUSE)
        stopTicker()
        val paused = progress!!.withStatus(SessionStatus.PAUSED)
        progress = paused
        _state.update { it.copy(paused = true, progress = paused) }
        persist()
    }

    fun onResume() {
        sound.play(SoundEffect.PAUSE)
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
        if (_state.value.magnetActive) return
        // A completed daily cannot be replayed for rewards.
        if (dailySpec != null && (_state.value.completed || completionRecorded)) return
        val config = progress?.config ?: return
        celebrationJob?.cancel()
        celebrationJob = null
        sound.play(SoundEffect.SHUFFLE)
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
                lastPlacedPieceId = null,
                coinsEarned = 0,
                monthlyRewardCoins = 0,
                magnetActive = false,
                magnetFlyingPieceIds = emptyList(),
                showMagnetConfirm = false,
                showMagnetNotEnough = false,
            )
        }
        startTicker()
        persist()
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
        val daily = dailySpec
        val dailyKey = dailyChallengeKey
        val dailyDate = dailyIsoDate
        val recording = viewModelScope.async(Dispatchers.IO) {
            // Snapshot unlock state BEFORE recording, so the celebration can
            // tell whether this completion opened a collection/achievement.
            val catalog = if (classic != null) {
                runCatching { container.catalogRepository.load() }.getOrNull()
            } else {
                null
            }
            val completedBefore = if (catalog != null) {
                container.progressStore.loadLevelProgress().keys
            } else {
                emptySet()
            }
            val unlockedCollectionsBefore = if (catalog != null) {
                catalog.collections
                    .filter { LevelUnlockRules.isCollectionUnlocked(catalog, it, completedBefore) }
                    .map { it.id }
                    .toSet()
            } else {
                emptySet()
            }
            val achievementsBefore = runCatching {
                container.achievementStore.unlockedAt().keys
            }.getOrDefault(emptySet())
            var monthlyReward = 0
            var streakMilestone = false
            run {
                // Daily rewards pay once per date: an already-recorded
                // daily earns no coins again, however it was completed.
                val dailyAlreadyRecorded = if (daily != null && dailyKey != null) {
                    container.dailyStore.find(dailyKey) != null
                } else {
                    false
                }
                when {
                    custom != null -> container.customPuzzleStore.markPlayed(custom.id, recordedAt)
                    daily != null && dailyKey != null && dailyDate != null -> {
                        container.dailyStore.record(
                            DailyCompletion(
                                challengeKey = dailyKey,
                                isoDate = dailyDate,
                                poolLevelId = "monthly:${daily.theme.name}",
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
                val earned = if (dailyAlreadyRecorded) 0 else Difficulty.rewardCoins(finished.config.grid.pieceCount)
                var newBalance = if (earned > 0) {
                    container.coinStore.awardCoins(earned)
                } else {
                    container.coinStore.balance()
                }
                // Completing ALL daily challenges in the month pays +1000
                // once per month, on top of the daily tier reward.
                if (daily != null && !dailyAlreadyRecorded) {
                    val completedDays = container.dailyStore.list()
                        .mapNotNull { DailyDates.fromIso(it.isoDate) }
                        .toSet()
                    if (MonthlyDaily.isMonthComplete(completedDays, daily.year, daily.month) &&
                        container.monthlyRewardStore.claim(daily.monthKey, recordedAt)
                    ) {
                        monthlyReward = MonthlyDaily.MONTHLY_REWARD_COINS
                        newBalance = container.coinStore.awardCoins(monthlyReward)
                    }
                    val streak = DailyDates.streakDays(
                        completedDays,
                        DailyDates.fromIso(daily.isoDate) ?: DailyDates.todayEpochDay(),
                    )
                    streakMilestone = SoundPolicy.isStreakMilestone(streak)
                }
                _state.update {
                    it.copy(
                        coinBalance = newBalance,
                        coinsEarned = earned,
                        monthlyRewardCoins = monthlyReward,
                    )
                }
                if (record != null) container.completionStore.add(record)
                container.achievementRepository.refresh(recordedAt)
            }
            val collectionOpened = if (catalog != null) {
                runCatching {
                    val completedAfter = container.progressStore.loadLevelProgress().keys
                    catalog.collections.any { collection ->
                        collection.id !in unlockedCollectionsBefore &&
                            LevelUnlockRules.isCollectionUnlocked(catalog, collection, completedAfter)
                    }
                }.getOrDefault(false)
            } else {
                false
            }
            val achievementOpened = runCatching {
                container.achievementStore.unlockedAt().keys.any { it !in achievementsBefore }
            }.getOrDefault(false)
            // Whole collection finished by this completion?
            val collectionCompleted = if (catalog != null && classic != null) {
                runCatching {
                    val completedAfter = container.progressStore.loadLevelProgress().keys
                    val collection = catalog.collection(classic.collectionId)
                    collection != null &&
                        collection.levels.all { it.id in completedAfter } &&
                        !collection.levels.all { it.id in completedBefore }
                }.getOrDefault(false)
            } else {
                false
            }
            // Next level steps into a higher difficulty tier?
            val levelUp = if (catalog != null && classic != null) {
                val next = catalog.nextLevel(classic.id)
                next != null &&
                    Difficulty.tier(next.pieceCount).minPieces >
                    Difficulty.tier(classic.pieceCount).minPieces &&
                    classic.id !in completedBefore
            } else {
                false
            }
            CompletionCelebration(
                newlyUnlocked = collectionOpened || achievementOpened,
                monthlyReward = monthlyReward,
                collectionCompleted = collectionCompleted,
                levelUp = levelUp,
                streakMilestone = streakMilestone,
            )
        }
        // Celebration timed from the final snap (already played in onDrop):
        // win, coin, one star chime per earned star, then unlock only if
        // the recording above actually opened something new. Restart or
        // leaving (ViewModel cleared) cancels the remaining sounds; the
        // recording itself is a separate job and always completes.
        celebrationJob?.cancel()
        celebrationJob = viewModelScope.launch {
            var elapsed = 0L
            for (timed in SoundPolicy.completionSequence(stars, newlyUnlocked = false)) {
                delay(timed.delayMillis - elapsed)
                elapsed = timed.delayMillis
                sound.play(timed.effect)
            }
            val celebration = try {
                recording.await()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                CompletionCelebration()
            }
            if (celebration.newlyUnlocked) {
                delay(450L)
                sound.play(SoundEffect.UNLOCK)
            }
            if (celebration.collectionCompleted) {
                delay(550L)
                sound.play(SoundEffect.COLLECTION_COMPLETE)
            }
            if (celebration.levelUp) {
                delay(550L)
                sound.play(SoundEffect.LEVEL_UP)
            }
            if (celebration.streakMilestone) {
                delay(550L)
                sound.play(SoundEffect.STREAK)
            }
            if (celebration.monthlyReward > 0) {
                // Monthly all-complete celebration on top of the sequence.
                delay(550L)
                sound.play(SoundEffect.MONTH_COMPLETE)
                delay(650L)
                sound.play(SoundEffect.COIN)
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
        val daily = dailySpec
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
                title = "Daily Puzzle - ${MonthlyDaily.monthName(daily.month)} ${daily.day}",
                imageRef = "daily:${daily.isoDate}",
                assetImage = false,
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
        sound.setAmbience(AmbienceTrack.NONE)
        super.onCleared()
        val current = progress
        if (current != null && current.status == SessionStatus.ACTIVE) {
            val snapshot = SessionSnapshot.from(current.withStatus(SessionStatus.PAUSED))
            CoroutineScope(Dispatchers.IO).launch { container.progressStore.saveSession(snapshot) }
        }
        ticker?.cancel()
    }
}

/** Extra celebration sounds decided by the completion recording. */
private data class CompletionCelebration(
    val newlyUnlocked: Boolean = false,
    val monthlyReward: Int = 0,
    val collectionCompleted: Boolean = false,
    val levelUp: Boolean = false,
    val streakMilestone: Boolean = false,
)

/** Daily puzzle opened on the wrong date, or already completed today. */
private class DailyLockedException(val completed: Boolean = false) : Exception()
