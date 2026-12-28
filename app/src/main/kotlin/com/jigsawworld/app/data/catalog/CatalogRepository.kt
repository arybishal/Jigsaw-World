package com.jigsawworld.app.data.catalog

import android.content.res.AssetManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

class CatalogException(message: String) : Exception(message)

/**
 * Loads the bundled classic catalog from `assets/catalog.json`.
 * The manifest is the source of truth for collections and the 100 levels
 * (DATABASE.md section 2). It is validated on load; bad data fails loudly.
 */
class CatalogRepository(private val assets: AssetManager) {

    @Volatile
    private var cached: Catalog? = null

    suspend fun load(): Catalog {
        cached?.let { return it }
        return withContext(Dispatchers.IO) {
            cached ?: parse(readCatalogJson()).also { cached = it }
        }
    }

    private fun readCatalogJson(): String =
        assets.open(CATALOG_FILE).bufferedReader().use { it.readText() }

    companion object {
        const val CATALOG_FILE = "catalog.json"
        const val EXPECTED_COLLECTIONS = 10
        const val EXPECTED_LEVELS = 100

        fun parse(json: String): Catalog {
            val root = try {
                JSONObject(json)
            } catch (error: Exception) {
                throw CatalogException("catalog is not valid JSON")
            }
            val version = root.optInt("catalogVersion", -1)
            if (version != 1) throw CatalogException("unsupported catalog version: $version")

            val collectionsJson = root.optJSONArray("collections")
                ?: throw CatalogException("catalog has no collections")
            val collections = ArrayList<PuzzleCollection>(collectionsJson.length())
            val seenLevelIds = HashSet<String>()
            val seenLevelNumbers = HashSet<Int>()

            for (collectionIndex in 0 until collectionsJson.length()) {
                val item = collectionsJson.getJSONObject(collectionIndex)
                val collectionId = item.optString("id")
                val collectionTitle = item.optString("title")
                if (collectionId.isBlank() || collectionTitle.isBlank()) {
                    throw CatalogException("collection $collectionIndex is missing id or title")
                }
                val levelsJson = item.optJSONArray("levels")
                    ?: throw CatalogException("collection $collectionId has no levels")
                val levels = ArrayList<ClassicLevel>(levelsJson.length())
                for (levelIndex in 0 until levelsJson.length()) {
                    val levelJson = levelsJson.getJSONObject(levelIndex)
                    val level = parseLevel(levelJson, collectionId, collectionTitle, levelIndex)
                    if (!seenLevelIds.add(level.id)) throw CatalogException("duplicate level id: ${level.id}")
                    if (!seenLevelNumbers.add(level.number)) throw CatalogException("duplicate level number: ${level.number}")
                    levels += level
                }
                collections += PuzzleCollection(
                    id = collectionId,
                    title = collectionTitle,
                    description = item.optString("description"),
                    coverPath = item.optString("cover"),
                    sortOrder = item.optInt("sortOrder", collectionIndex),
                    levels = levels,
                )
            }

            val catalog = Catalog(version = version, collections = collections.sortedBy { it.sortOrder })
            if (catalog.collections.size != EXPECTED_COLLECTIONS) {
                throw CatalogException("catalog must have $EXPECTED_COLLECTIONS collections, found ${catalog.collections.size}")
            }
            if (catalog.levels.size != EXPECTED_LEVELS) {
                throw CatalogException("catalog must have $EXPECTED_LEVELS levels, found ${catalog.levels.size}")
            }
            return catalog
        }

        private fun parseLevel(
            json: JSONObject,
            collectionId: String,
            collectionTitle: String,
            indexInCollection: Int,
        ): ClassicLevel {
            val id = json.optString("id")
            val title = json.optString("title")
            val image = json.optString("image")
            val pieceCount = json.optInt("pieceCount", 0)
            val rows = json.optInt("rows", 0)
            val columns = json.optInt("columns", 0)
            if (id.isBlank() || title.isBlank() || image.isBlank()) {
                throw CatalogException("level in $collectionId is missing id, title or image")
            }
            if (rows <= 0 || columns <= 0 || rows * columns != pieceCount) {
                throw CatalogException("level $id has an invalid grid")
            }
            val licenseJson = json.optJSONObject("license")
            val license = LevelLicense(
                title = licenseJson?.optString("title").orEmpty(),
                creator = licenseJson?.optString("creator").orEmpty(),
                license = licenseJson?.optString("license").orEmpty(),
                source = licenseJson?.optString("source").orEmpty(),
            )
            if (license.license.isBlank() || license.source.isBlank()) {
                throw CatalogException("level $id has no license record")
            }
            return ClassicLevel(
                id = id,
                number = json.optInt("number", 0),
                title = title,
                imagePath = image,
                pieceCount = pieceCount,
                rows = rows,
                columns = columns,
                license = license,
                collectionId = collectionId,
                collectionTitle = collectionTitle,
                indexInCollection = indexInCollection,
            )
        }
    }
}
