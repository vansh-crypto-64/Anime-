package com.example.export

import android.content.Context
import android.media.MediaMetadataRetriever
import android.os.Handler
import android.os.Looper
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.data.ExportLibraryRepository
import com.example.model.AnimeFilterConfig
import com.example.model.ConvertedVideoItem
import com.example.model.ExportState
import com.example.model.SelectedVideoInfo
import com.example.shader.AnimeGlEffects
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import kotlin.math.min

/**
 * Coordinates hardware-accelerated Media3 Transformer exports for videos of any duration.
 * Runs on main looper thread per Media3 Transformer threading contract while MediaCodec & OpenGL
 * work asynchronously on internal background threads.
 */
@UnstableApi
object AnimeExportCoordinator {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _exportState = MutableStateFlow<ExportState>(ExportState.Idle)
    val exportState: StateFlow<ExportState> = _exportState.asStateFlow()

    private var activeTransformer: Transformer? = null
    private var activeOutputFile: File? = null
    private var progressRunnable: Runnable? = null
    private var onProgressCallback: ((Int, String) -> Unit)? = null
    private var onFinishedCallback: (() -> Unit)? = null

    fun startExport(
        context: Context,
        videoInfo: SelectedVideoInfo,
        config: AnimeFilterConfig,
        onProgressNotification: (Int, String) -> Unit,
        onServiceFinished: () -> Unit,
    ) {
        val appContext = context.applicationContext
        val repository = ExportLibraryRepository(appContext)

        cancelInternal(deleteOutput = true)

        onProgressCallback = onProgressNotification
        onFinishedCallback = onServiceFinished

        val outputFile = repository.createOutputFile(videoInfo.displayName, config.preset.id)
        activeOutputFile = outputFile

        _exportState.value = ExportState.Preparing(videoInfo.displayName)
        onProgressNotification(0, "Preparing ${videoInfo.displayName}...")

        val videoEffects = buildList<Effect> {
            val targetH = config.resolution.targetHeight
            val minSourceSide = min(videoInfo.width, videoInfo.height)
            if (targetH != null && (minSourceSide <= 0 || minSourceSide > targetH)) {
                add(Presentation.createForHeight(targetH))
            }
            addAll(AnimeGlEffects.create(config))
        }

        val mediaItem = MediaItem.fromUri(videoInfo.uri)
        val editedMediaItem = EditedMediaItem.Builder(mediaItem)
            .setRemoveAudio(!config.keepAudio)
            .setEffects(Effects(emptyList(), videoEffects))
            .build()

        val startTimeMs = System.currentTimeMillis()
        val progressHolder = ProgressHolder()

        val transformer = Transformer.Builder(appContext)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .addListener(
                object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        stopProgressPolling()
                        activeTransformer = null
                        val finalFile = outputFile
                        val sizeBytes = finalFile.length()
                        val (outW, outH, outDuration) = probeExportedDimensions(finalFile, videoInfo)
                        val title = "${videoInfo.displayName.substringBeforeLast('.')} (${config.preset.title})"
                        val item = ConvertedVideoItem(
                            id = UUID.randomUUID().toString(),
                            title = title,
                            filePath = finalFile.absolutePath,
                            durationMs = outDuration,
                            width = outW,
                            height = outH,
                            fileSizeBytes = sizeBytes,
                            styleName = config.preset.title,
                            resolutionLabel = config.resolution.label,
                            createdAtMs = System.currentTimeMillis(),
                            savedToGallery = false,
                        )
                        scope.launch {
                            repository.addConvertedVideo(item)
                            _exportState.value = ExportState.Completed(item)
                            onFinishedCallback?.invoke()
                        }
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException,
                    ) {
                        stopProgressPolling()
                        activeTransformer = null
                        runCatching { outputFile.delete() }
                        val reason = exportException.localizedMessage ?: "Video conversion failed"
                        _exportState.value = ExportState.Error(reason)
                        onFinishedCallback?.invoke()
                    }
                }
            )
            .build()

        activeTransformer = transformer
        try {
            transformer.start(editedMediaItem, outputFile.absolutePath)
        } catch (t: Throwable) {
            runCatching { outputFile.delete() }
            activeTransformer = null
            _exportState.value = ExportState.Error(t.localizedMessage ?: "Unable to start conversion")
            onServiceFinished()
            return
        }

        val poller = object : Runnable {
            override fun run() {
                val currentTransformer = activeTransformer ?: return
                val state = currentTransformer.getProgress(progressHolder)
                val elapsed = (System.currentTimeMillis() - startTimeMs).coerceAtLeast(1L)
                when (state) {
                    Transformer.PROGRESS_STATE_AVAILABLE -> {
                        val pct = progressHolder.progress.coerceIn(0, 99)
                        val eta = if (pct >= 2) {
                            (elapsed * (100 - pct)) / pct
                        } else {
                            null
                        }
                        _exportState.value = ExportState.Processing(
                            videoName = videoInfo.displayName,
                            progressPercent = pct,
                            elapsedMs = elapsed,
                            estimatedRemainingMs = eta,
                            totalDurationMs = videoInfo.durationMs,
                        )
                        onProgressCallback?.invoke(pct, "Rendering Anime ($pct%)")
                    }
                    Transformer.PROGRESS_STATE_WAITING_FOR_AVAILABILITY -> {
                        _exportState.value = ExportState.Preparing(videoInfo.displayName)
                    }
                    else -> Unit
                }
                if (state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                    mainHandler.postDelayed(this, 300L)
                }
            }
        }
        progressRunnable = poller
        mainHandler.postDelayed(poller, 300L)
    }

    fun cancelExport() {
        cancelInternal(deleteOutput = true)
        _exportState.value = ExportState.Idle
        onFinishedCallback?.invoke()
    }

    fun resetState() {
        if (_exportState.value !is ExportState.Processing && _exportState.value !is ExportState.Preparing) {
            _exportState.value = ExportState.Idle
        }
    }

    private fun cancelInternal(deleteOutput: Boolean) {
        stopProgressPolling()
        runCatching { activeTransformer?.cancel() }
        activeTransformer = null
        if (deleteOutput) {
            runCatching { activeOutputFile?.delete() }
        }
        activeOutputFile = null
    }

    private fun stopProgressPolling() {
        progressRunnable?.let { mainHandler.removeCallbacks(it) }
        progressRunnable = null
    }

    private fun probeExportedDimensions(file: File, fallback: SelectedVideoInfo): Triple<Int, Int, Long> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: fallback.width
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: fallback.height
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            val dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: fallback.durationMs
            if (rot == 90 || rot == 270) Triple(h, w, dur) else Triple(w, h, dur)
        } catch (_: Exception) {
            Triple(fallback.width, fallback.height, fallback.durationMs)
        } finally {
            runCatching { retriever.release() }
        }
    }
}
