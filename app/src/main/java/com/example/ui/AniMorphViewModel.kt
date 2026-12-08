package com.example.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.example.data.ExportLibraryRepository
import com.example.data.VideoMetadataHelper
import com.example.export.AnimeExportCoordinator
import com.example.export.AnimeExportService
import com.example.model.AnimeFilterConfig
import com.example.model.AnimeStylePreset
import com.example.model.ConvertedVideoItem
import com.example.model.ExportResolution
import com.example.model.ExportState
import com.example.model.SelectedVideoInfo
import com.example.shader.AnimeBitmapPreview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@UnstableApi
class AniMorphViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = ExportLibraryRepository(appContext)

    private val _selectedVideo = MutableStateFlow<SelectedVideoInfo?>(null)
    val selectedVideo: StateFlow<SelectedVideoInfo?> = _selectedVideo.asStateFlow()

    private val _filterConfig = MutableStateFlow(AnimeFilterConfig())
    val filterConfig: StateFlow<AnimeFilterConfig> = _filterConfig.asStateFlow()

    private val _isInspectingVideo = MutableStateFlow(false)
    val isInspectingVideo: StateFlow<Boolean> = _isInspectingVideo.asStateFlow()

    private val _sampleFrameOriginal = MutableStateFlow<Bitmap?>(null)
    val sampleFrameOriginal: StateFlow<Bitmap?> = _sampleFrameOriginal.asStateFlow()

    private val _sampleFrameAnime = MutableStateFlow<Bitmap?>(null)
    val sampleFrameAnime: StateFlow<Bitmap?> = _sampleFrameAnime.asStateFlow()

    private val _uiMessage = MutableStateFlow<String?>(null)
    val uiMessage: StateFlow<String?> = _uiMessage.asStateFlow()

    private val _activePlayerItem = MutableStateFlow<ConvertedVideoItem?>(null)
    val activePlayerItem: StateFlow<ConvertedVideoItem?> = _activePlayerItem.asStateFlow()

    private val _pendingLegacySaveItem = MutableStateFlow<ConvertedVideoItem?>(null)
    val pendingLegacySaveItem: StateFlow<ConvertedVideoItem?> = _pendingLegacySaveItem.asStateFlow()

    val exportState: StateFlow<ExportState> = AnimeExportCoordinator.exportState

    val libraryVideos: StateFlow<List<ConvertedVideoItem>> = repository.convertedVideos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var previewRenderJob: Job? = null

    fun onVideoPicked(uri: Uri) {
        viewModelScope.launch {
            _isInspectingVideo.value = true
            runCatching {
                appContext.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val info = VideoMetadataHelper.inspectVideo(appContext, uri)
            if (info == null || info.durationMs <= 0L) {
                _isInspectingVideo.value = false
                _uiMessage.value = "Could not read this video file. Please try another MP4/MOV video."
                return@launch
            }
            _selectedVideo.value = info

            // Auto-suggest 720p Fast for videos longer than 3 minutes for balanced speed
            if (info.durationMs >= 180_000L && _filterConfig.value.resolution == ExportResolution.ORIGINAL) {
                _filterConfig.update { it.copy(resolution = ExportResolution.HD_720) }
            }

            val frame = VideoMetadataHelper.extractSampleFrame(appContext, uri, info.durationMs)
            _sampleFrameOriginal.value = frame
            _isInspectingVideo.value = false
            scheduleSamplePreviewRender(immediate = true)
        }
    }

    fun selectPreset(preset: AnimeStylePreset) {
        _filterConfig.update {
            it.copy(
                preset = preset,
                inkStrength = preset.defaultInk,
                celSmoothness = preset.defaultSmoothness,
                colorVibrance = preset.defaultVibrance,
                animeIntensity = preset.defaultIntensity,
                previewAnimeEnabled = true,
            )
        }
        scheduleSamplePreviewRender(immediate = true)
    }

    fun updateAnimeIntensity(value: Float) {
        _filterConfig.update { it.copy(animeIntensity = value.coerceIn(0f, 1f)) }
        scheduleSamplePreviewRender(immediate = false)
    }

    fun updateInkStrength(value: Float) {
        _filterConfig.update { it.copy(inkStrength = value.coerceIn(0f, 1f)) }
        scheduleSamplePreviewRender(immediate = false)
    }

    fun updateCelSmoothness(value: Float) {
        _filterConfig.update { it.copy(celSmoothness = value.coerceIn(0f, 1f)) }
        scheduleSamplePreviewRender(immediate = false)
    }

    fun updateColorVibrance(value: Float) {
        _filterConfig.update { it.copy(colorVibrance = value.coerceIn(0f, 1f)) }
        scheduleSamplePreviewRender(immediate = false)
    }

    fun selectResolution(resolution: ExportResolution) {
        _filterConfig.update { it.copy(resolution = resolution) }
    }

    fun setKeepAudio(keep: Boolean) {
        _filterConfig.update { it.copy(keepAudio = keep) }
    }

    fun setPreviewAnimeEnabled(enabled: Boolean) {
        _filterConfig.update { it.copy(previewAnimeEnabled = enabled) }
    }

    fun startConversion() {
        val video = _selectedVideo.value ?: run {
            _uiMessage.value = "Upload a video first to convert it to Anime."
            return
        }
        AnimeExportService.start(appContext, video, _filterConfig.value)
    }

    fun cancelConversion() {
        AnimeExportService.cancel(appContext)
    }

    fun dismissExportOverlay() {
        AnimeExportCoordinator.resetState()
    }

    fun clearSelectedVideo() {
        _selectedVideo.value = null
        _sampleFrameOriginal.value = null
        _sampleFrameAnime.value = null
    }

    fun openVideoPlayer(item: ConvertedVideoItem) {
        _activePlayerItem.value = item
    }

    fun closeVideoPlayer() {
        _activePlayerItem.value = null
    }

    fun saveToGallery(item: ConvertedVideoItem) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            _pendingLegacySaveItem.value = item
            return
        }
        viewModelScope.launch {
            val result = repository.saveToGallery(item)
            result.onSuccess {
                _uiMessage.value = "Saved to Movies/AniMorph in your Gallery!"
                val active = _activePlayerItem.value
                if (active?.id == item.id) {
                    _activePlayerItem.value = active.copy(savedToGallery = true)
                }
            }.onFailure { err ->
                _uiMessage.value = err.localizedMessage ?: "Failed to save video to Gallery."
            }
        }
    }

    fun onLegacyDocumentPicked(uri: Uri?) {
        val item = _pendingLegacySaveItem.value
        _pendingLegacySaveItem.value = null
        if (uri == null || item == null) return
        viewModelScope.launch {
            repository.copyToUri(item, uri)
                .onSuccess { _uiMessage.value = "Video saved successfully!" }
                .onFailure { err ->
                    _uiMessage.value = err.localizedMessage ?: "Failed to save video."
                }
        }
    }

    fun createShareIntent(item: ConvertedVideoItem): Intent? {
        return runCatching { repository.createShareIntent(item) }.getOrNull()
    }

    fun deleteConvertedVideo(item: ConvertedVideoItem) {
        viewModelScope.launch {
            repository.deleteVideo(item)
            if (_activePlayerItem.value?.id == item.id) {
                _activePlayerItem.value = null
            }
            _uiMessage.value = "Deleted ${item.title}"
        }
    }

    fun consumeMessage() {
        _uiMessage.value = null
    }

    private fun scheduleSamplePreviewRender(immediate: Boolean) {
        val original = _sampleFrameOriginal.value ?: return
        val cfg = _filterConfig.value
        previewRenderJob?.cancel()
        previewRenderJob = viewModelScope.launch(Dispatchers.Default) {
            if (!immediate) delay(90L)
            val stylized = AnimeBitmapPreview.stylizeSampleFrame(original, cfg)
            _sampleFrameAnime.value = stylized
        }
    }
}
