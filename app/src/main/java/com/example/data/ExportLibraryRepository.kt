package com.example.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ConvertedVideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private val Context.aniMorphDataStore by preferencesDataStore(name = "animorph_library")

class ExportLibraryRepository(private val context: Context) {

    private val libraryKey = stringPreferencesKey("converted_videos_json")

    val convertedVideos: Flow<List<ConvertedVideoItem>> = context.aniMorphDataStore.data.map { prefs ->
        val raw = prefs[libraryKey] ?: "[]"
        parseList(raw).filter { File(it.filePath).exists() }
            .sortedByDescending { it.createdAtMs }
    }

    fun createOutputFile(sourceName: String, styleId: String): File {
        val dir = File(context.filesDir, "anime_exports").apply { mkdirs() }
        val cleanBase = sourceName.substringBeforeLast('.')
            .replace(Regex("[^A-Za-z0-9_-]"), "_")
            .take(32)
            .ifBlank { "video" }
        val fileName = "${cleanBase}_${styleId}_${System.currentTimeMillis()}.mp4"
        return File(dir, fileName)
    }

    suspend fun addConvertedVideo(item: ConvertedVideoItem) {
        context.aniMorphDataStore.edit { prefs ->
            val current = parseList(prefs[libraryKey] ?: "[]")
                .filter { File(it.filePath).exists() && it.id != item.id }
                .toMutableList()
            current.add(0, item)
            prefs[libraryKey] = serializeList(current)
        }
    }

    suspend fun markSavedToGallery(id: String) {
        context.aniMorphDataStore.edit { prefs ->
            val updated = parseList(prefs[libraryKey] ?: "[]").map { item ->
                if (item.id == id) item.copy(savedToGallery = true) else item
            }
            prefs[libraryKey] = serializeList(updated)
        }
    }

    suspend fun deleteVideo(item: ConvertedVideoItem) = withContext(Dispatchers.IO) {
        runCatching { File(item.filePath).delete() }
        context.aniMorphDataStore.edit { prefs ->
            val remaining = parseList(prefs[libraryKey] ?: "[]").filter { it.id != item.id }
            prefs[libraryKey] = serializeList(remaining)
        }
    }

    suspend fun saveToGallery(item: ConvertedVideoItem): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val sourceFile = File(item.filePath)
            require(sourceFile.exists()) { "Converted video file no longer exists." }

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                throw UnsupportedOperationException("LEGACY_DOCUMENT_PICKER_REQUIRED")
            }

            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, "${item.title}.mp4")
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/AniMorph")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }

            val resolver = context.contentResolver
            val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val destUri = resolver.insert(collection, values)
                ?: error("Could not create MediaStore entry")

            try {
                resolver.openOutputStream(destUri)?.use { output ->
                    sourceFile.inputStream().use { input ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                    }
                } ?: error("Failed to open output stream")

                val readyValues = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                }
                resolver.update(destUri, readyValues, null, null)
                markSavedToGallery(item.id)
                destUri
            } catch (t: Throwable) {
                resolver.delete(destUri, null, null)
                throw t
            }
        }
    }

    suspend fun copyToUri(item: ConvertedVideoItem, destinationUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val sourceFile = File(item.filePath)
                require(sourceFile.exists()) { "Converted video file no longer exists." }
                context.contentResolver.openOutputStream(destinationUri)?.use { output ->
                    sourceFile.inputStream().use { input ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                    }
                } ?: error("Failed to open destination file")
                markSavedToGallery(item.id)
            }
        }

    fun createShareIntent(item: ConvertedVideoItem): Intent {
        val file = File(item.filePath)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, item.title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun parseList(raw: String): List<ConvertedVideoItem> {
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        ConvertedVideoItem(
                            id = obj.getString("id"),
                            title = obj.getString("title"),
                            filePath = obj.getString("filePath"),
                            durationMs = obj.getLong("durationMs"),
                            width = obj.optInt("width", 0),
                            height = obj.optInt("height", 0),
                            fileSizeBytes = obj.optLong("fileSizeBytes", 0L),
                            styleName = obj.optString("styleName", "Anime"),
                            resolutionLabel = obj.optString("resolutionLabel", "HD"),
                            createdAtMs = obj.optLong("createdAtMs", 0L),
                            savedToGallery = obj.optBoolean("savedToGallery", false),
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun serializeList(items: List<ConvertedVideoItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("filePath", item.filePath)
                    put("durationMs", item.durationMs)
                    put("width", item.width)
                    put("height", item.height)
                    put("fileSizeBytes", item.fileSizeBytes)
                    put("styleName", item.styleName)
                    put("resolutionLabel", item.resolutionLabel)
                    put("createdAtMs", item.createdAtMs)
                    put("savedToGallery", item.savedToGallery)
                }
            )
        }
        return arr.toString()
    }
}
