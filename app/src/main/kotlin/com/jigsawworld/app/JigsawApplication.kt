package com.jigsawworld.app

import android.app.ActivityManager
import android.app.Application
import com.jigsawworld.app.data.catalog.CatalogRepository
import com.jigsawworld.app.data.photo.CustomPuzzleStore
import com.jigsawworld.app.data.photo.PhotoImporter
import com.jigsawworld.app.data.progress.AchievementRepository
import com.jigsawworld.app.data.progress.AchievementStore
import com.jigsawworld.app.data.progress.CompletionStore
import com.jigsawworld.app.data.progress.DailyStore
import com.jigsawworld.app.data.progress.ProgressStore
import com.jigsawworld.app.domain.DeviceCapability
import java.io.File

/** Manual dependency container (ARCHITECTURE.md: no Hilt in this project). */
class AppContainer(application: Application) {
    val catalogRepository: CatalogRepository = CatalogRepository(application.assets)
    private val progressDirectory: File = File(application.filesDir, "progress")
    val progressStore: ProgressStore = ProgressStore(progressDirectory)
    val completionStore: CompletionStore = CompletionStore(progressDirectory)
    val dailyStore: DailyStore = DailyStore(progressDirectory)
    private val achievementStore: AchievementStore = AchievementStore(progressDirectory)
    val achievementRepository: AchievementRepository = AchievementRepository(
        achievementStore = achievementStore,
        completionStore = completionStore,
        dailyStore = dailyStore,
    )
    val photoDirectory: File = File(application.filesDir, "custom")
    val customPuzzleStore: CustomPuzzleStore = CustomPuzzleStore(photoDirectory)
    val photoImporter: PhotoImporter = PhotoImporter(photoDirectory)

    private val memoryClassMb: Int =
        (application.getSystemService(ActivityManager::class.java))?.memoryClass ?: 192

    val maxPieceCount: Int = DeviceCapability.maxPieceCount(memoryClassMb)
    val customPieceCounts: List<Int> = DeviceCapability.presets(memoryClassMb)
}

class JigsawApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
