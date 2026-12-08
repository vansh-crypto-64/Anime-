package com.example.model

import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.GoldenAmber
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.TextPrimary

enum class AnimeStylePreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val modeIndex: Float,
    val defaultInk: Float,
    val defaultSmoothness: Float,
    val defaultVibrance: Float,
    val celBands: Float,
    val accentColor: Color,
    @param:DrawableRes val previewRes: Int,
) {
    SHONEN_CEL(
        id = "shonen_cel",
        title = "Shonen Cel",
        subtitle = "Bold ink & vivid cel layers",
        modeIndex = 0f,
        defaultInk = 0.72f,
        defaultSmoothness = 0.65f,
        defaultVibrance = 0.72f,
        celBands = 5.0f,
        accentColor = SakuraPink,
        previewRes = R.drawable.img_style_shonen_1796696353367,
    ),
    PASTEL_DREAM(
        id = "pastel_dream",
        title = "Pastel Dream",
        subtitle = "Warm watercolor brushwork",
        modeIndex = 1f,
        defaultInk = 0.45f,
        defaultSmoothness = 0.85f,
        defaultVibrance = 0.56f,
        celBands = 6.0f,
        accentColor = GoldenAmber,
        previewRes = R.drawable.img_style_ghibli_1796696353473,
    ),
    NEO_TOKYO(
        id = "neo_tokyo",
        title = "Neo-Tokyo",
        subtitle = "Neon rim glow & deep shadows",
        modeIndex = 2f,
        defaultInk = 0.78f,
        defaultSmoothness = 0.62f,
        defaultVibrance = 0.84f,
        celBands = 5.0f,
        accentColor = CyberCyan,
        previewRes = R.drawable.img_style_cyber_1796696353362,
    ),
    MANGA_INK(
        id = "manga_ink",
        title = "Manga Ink",
        subtitle = "B&W ink with halftone dots",
        modeIndex = 3f,
        defaultInk = 0.86f,
        defaultSmoothness = 0.70f,
        defaultVibrance = 0.50f,
        celBands = 4.0f,
        accentColor = TextPrimary,
        previewRes = R.drawable.img_style_shonen_1796696353367,
    ),
}

enum class ExportResolution(
    val id: String,
    val label: String,
    val targetHeight: Int?,
    val hint: String,
) {
    ORIGINAL("original", "Original", null, "Full source resolution"),
    HD_1080("1080p", "1080p HD", 1080, "High clarity"),
    HD_720("720p", "720p Fast", 720, "Best for multi-minute clips"),
    SD_480("480p", "480p Turbo", 480, "Fastest for 30+ min videos"),
}

data class AnimeFilterConfig(
    val preset: AnimeStylePreset = AnimeStylePreset.SHONEN_CEL,
    val inkStrength: Float = preset.defaultInk,
    val celSmoothness: Float = preset.defaultSmoothness,
    val colorVibrance: Float = preset.defaultVibrance,
    val resolution: ExportResolution = ExportResolution.HD_720,
    val keepAudio: Boolean = true,
    val previewAnimeEnabled: Boolean = true,
)

data class SelectedVideoInfo(
    val uri: Uri,
    val displayName: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val fileSizeBytes: Long,
    val mimeType: String,
)

data class ConvertedVideoItem(
    val id: String,
    val title: String,
    val filePath: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val fileSizeBytes: Long,
    val styleName: String,
    val resolutionLabel: String,
    val createdAtMs: Long,
    val savedToGallery: Boolean = false,
)

sealed interface ExportState {
    data object Idle : ExportState
    data class Preparing(val videoName: String) : ExportState
    data class Processing(
        val videoName: String,
        val progressPercent: Int,
        val elapsedMs: Long,
        val estimatedRemainingMs: Long?,
        val totalDurationMs: Long,
    ) : ExportState

    data class Completed(val item: ConvertedVideoItem) : ExportState
    data class Error(val message: String) : ExportState
}
