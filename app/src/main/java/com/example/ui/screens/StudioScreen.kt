package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import com.example.R
import com.example.data.VideoMetadataHelper
import com.example.model.AnimeFilterConfig
import com.example.model.AnimeStylePreset
import com.example.model.ExportResolution
import com.example.model.SelectedVideoInfo
import com.example.ui.components.AnimeVideoPlayer
import com.example.ui.components.BeforeAfterCompareCard
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.GoldenAmber
import com.example.ui.theme.MidnightCanvas
import com.example.ui.theme.MonoSmallStyle
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceHighest
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@UnstableApi
@Composable
fun StudioScreen(
    selectedVideo: SelectedVideoInfo?,
    filterConfig: AnimeFilterConfig,
    sampleFrameOriginal: Bitmap?,
    sampleFrameAnime: Bitmap?,
    isInspecting: Boolean,
    onPickFromGallery: () -> Unit,
    onPickFromFiles: () -> Unit,
    onSelectPreset: (AnimeStylePreset) -> Unit,
    onIntensityChange: (Float) -> Unit,
    onInkChange: (Float) -> Unit,
    onSmoothChange: (Float) -> Unit,
    onVibranceChange: (Float) -> Unit,
    onResolutionSelect: (ExportResolution) -> Unit,
    onKeepAudioChange: (Boolean) -> Unit,
    onTogglePreviewAnime: () -> Unit,
    onStartConversion: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MidnightCanvas),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (selectedVideo == null) {
                EmptyStudioHero(
                    isInspecting = isInspecting,
                    onPickFromGallery = onPickFromGallery,
                    onPickFromFiles = onPickFromFiles,
                    selectedPreset = filterConfig.preset,
                    onSelectPreset = onSelectPreset,
                )
            } else {
                ActiveVideoStudio(
                    video = selectedVideo,
                    filterConfig = filterConfig,
                    sampleFrameOriginal = sampleFrameOriginal,
                    sampleFrameAnime = sampleFrameAnime,
                    isInspecting = isInspecting,
                    onChangeVideo = onPickFromGallery,
                    onSelectPreset = onSelectPreset,
                    onIntensityChange = onIntensityChange,
                    onInkChange = onInkChange,
                    onSmoothChange = onSmoothChange,
                    onVibranceChange = onVibranceChange,
                    onResolutionSelect = onResolutionSelect,
                    onKeepAudioChange = onKeepAudioChange,
                    onTogglePreviewAnime = onTogglePreviewAnime,
                    onStartConversion = onStartConversion,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun EmptyStudioHero(
    isInspecting: Boolean,
    onPickFromGallery: () -> Unit,
    onPickFromFiles: () -> Unit,
    selectedPreset: AnimeStylePreset,
    onSelectPreset: (AnimeStylePreset) -> Unit,
) {
    // Hero Banner Card
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(StudioSurface)
            .border(1.dp, StudioBorder, RoundedCornerShape(24.dp)),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_studio_hero_1796696353745),
                    contentDescription = "Live video transforming into cel-shaded anime",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    MidnightCanvas.copy(alpha = 0.45f),
                                    StudioSurface,
                                )
                            )
                        ),
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MidnightCanvas.copy(alpha = 0.85f),
                    modifier = Modifier
                        .padding(14.dp)
                        .align(Alignment.TopStart)
                        .border(1.dp, CyberCyan.copy(alpha = 0.45f), RoundedCornerShape(50)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = CyberCyan,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "GPU ANIME ENGINE",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyberCyan,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Turn Any Video Into Pure Anime",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                )
                Text(
                    text = "Upload clips of any duration—from 10 seconds to 30+ minutes. Rendered on-device with Kuwahara cel shading, crisp ink outlines, and full audio.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FeaturePill(label = "Any Length", accent = SakuraPink, modifier = Modifier.weight(1f))
                    FeaturePill(label = "Audio Kept", accent = CyberCyan, modifier = Modifier.weight(1f))
                    FeaturePill(label = "Live Preview", accent = GoldenAmber, modifier = Modifier.weight(1f))
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onPickFromGallery,
                    enabled = !isInspecting,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SakuraPink,
                        contentColor = TextPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("upload_video_button"),
                ) {
                    if (isInspecting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = TextPrimary,
                            strokeWidth = 2.5.dp,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Loading Video...", style = MaterialTheme.typography.titleMedium)
                    } else {
                        Icon(
                            imageVector = Icons.Filled.VideoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Upload Video from Gallery", style = MaterialTheme.typography.titleMedium)
                    }
                }

                OutlinedButton(
                    onClick = onPickFromFiles,
                    enabled = !isInspecting,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("browse_files_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.FolderOpen,
                        contentDescription = null,
                        tint = CyberCyan,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Browse Device Files (MP4 / MOV / MKV)",
                        style = MaterialTheme.typography.labelLarge,
                        color = CyberCyan,
                    )
                }
            }
        }
    }

    // Style Showcase Preview
    Text(
        text = "Anime Style Presets",
        style = MaterialTheme.typography.titleLarge,
        color = TextPrimary,
        modifier = Modifier.padding(top = 4.dp),
    )
    AnimePresetCarousel(
        selectedPreset = selectedPreset,
        onSelectPreset = onSelectPreset,
    )
}

@UnstableApi
@Composable
private fun ActiveVideoStudio(
    video: SelectedVideoInfo,
    filterConfig: AnimeFilterConfig,
    sampleFrameOriginal: Bitmap?,
    sampleFrameAnime: Bitmap?,
    isInspecting: Boolean,
    onChangeVideo: () -> Unit,
    onSelectPreset: (AnimeStylePreset) -> Unit,
    onIntensityChange: (Float) -> Unit,
    onInkChange: (Float) -> Unit,
    onSmoothChange: (Float) -> Unit,
    onVibranceChange: (Float) -> Unit,
    onResolutionSelect: (ExportResolution) -> Unit,
    onKeepAudioChange: (Boolean) -> Unit,
    onTogglePreviewAnime: () -> Unit,
    onStartConversion: () -> Unit,
) {
    var compareMode by remember { mutableStateOf(false) }

    // Video Metadata Header Card
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = StudioSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StudioBorder, RoundedCornerShape(18.dp)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = video.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = VideoMetadataHelper.formatDuration(video.durationMs),
                        style = MonoSmallStyle,
                        color = CyberCyan,
                    )
                    if (video.width > 0 && video.height > 0) {
                        Text(
                            text = "${video.width}×${video.height}",
                            style = MonoSmallStyle,
                            color = TextSecondary,
                        )
                    }
                    if (video.fileSizeBytes > 0L) {
                        Text(
                            text = VideoMetadataHelper.formatFileSize(video.fileSizeBytes),
                            style = MonoSmallStyle,
                            color = TextMuted,
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onChangeVideo,
                enabled = !isInspecting,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("change_video_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.SwapHoriz,
                    contentDescription = "Change video",
                    tint = SakuraPink,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Change", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
            }
        }
    }

    // Preview Mode Switcher (Live Video vs Before/After Split)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FilterChip(
            selected = !compareMode,
            onClick = { compareMode = false },
            label = { Text("Live Video Preview") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.PlayCircleFilled,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = SakuraPink.copy(alpha = 0.22f),
                selectedLabelColor = TextPrimary,
                selectedLeadingIconColor = SakuraPink,
            ),
            modifier = Modifier
                .weight(1f)
                .testTag("mode_live_preview_chip"),
        )
        FilterChip(
            selected = compareMode,
            onClick = { compareMode = true },
            label = { Text("Split Compare") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Compare,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = CyberCyan.copy(alpha = 0.2f),
                selectedLabelColor = TextPrimary,
                selectedLeadingIconColor = CyberCyan,
            ),
            modifier = Modifier
                .weight(1f)
                .testTag("mode_split_compare_chip"),
        )
    }

    val aspect = if (video.width > 0 && video.height > 0) {
        video.width.toFloat() / video.height.toFloat()
    } else {
        16f / 9f
    }

    if (!compareMode) {
        AnimeVideoPlayer(
            videoUri = video.uri,
            aspectRatio = aspect,
            filterConfig = filterConfig,
            applyAnimeEffect = filterConfig.previewAnimeEnabled,
            onToggleAnimePreview = onTogglePreviewAnime,
        )
    } else {
        BeforeAfterCompareCard(
            originalBitmap = sampleFrameOriginal,
            animeBitmap = sampleFrameAnime,
            aspectRatio = aspect,
        )
    }

    // Style Presets
    Text(
        text = "Choose Anime Style",
        style = MaterialTheme.typography.titleLarge,
        color = TextPrimary,
    )
    AnimePresetCarousel(
        selectedPreset = filterConfig.preset,
        onSelectPreset = onSelectPreset,
    )

    // Fine-Tune Controls Card
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = StudioSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StudioBorder, RoundedCornerShape(20.dp)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Fine-Tune Cel Shader",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
            )

            StudioSliderRow(
                label = "Anime Style Strength",
                value = filterConfig.animeIntensity,
                onValueChange = onIntensityChange,
                accentColor = SakuraPink,
                tag = "slider_anime_intensity",
            )
            StudioSliderRow(
                label = "Ink Linework",
                value = filterConfig.inkStrength,
                onValueChange = onInkChange,
                accentColor = CyberCyan,
                tag = "slider_ink_strength",
            )
            StudioSliderRow(
                label = "Cel Paint Smoothness",
                value = filterConfig.celSmoothness,
                onValueChange = onSmoothChange,
                accentColor = CyberCyan,
                tag = "slider_cel_smoothness",
            )
            StudioSliderRow(
                label = "Anime Color Vibrance",
                value = filterConfig.colorVibrance,
                onValueChange = onVibranceChange,
                accentColor = GoldenAmber,
                tag = "slider_color_vibrance",
            )
        }
    }

    // Export Settings Card (Quality + Audio for any duration)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = StudioSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StudioBorder, RoundedCornerShape(20.dp)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.HighQuality,
                    contentDescription = null,
                    tint = CyberCyan,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Export Quality & Duration",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ExportResolution.entries) { res ->
                    val selected = res == filterConfig.resolution
                    FilterChip(
                        selected = selected,
                        onClick = { onResolutionSelect(res) },
                        label = { Text(res.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyberCyan.copy(alpha = 0.22f),
                            selectedLabelColor = CyberCyan,
                        ),
                        modifier = Modifier.testTag("resolution_chip_${res.id}"),
                    )
                }
            }

            Text(
                text = filterConfig.resolution.hint,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(StudioSurfaceElevated)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        tint = SakuraPink,
                    )
                    Column {
                        Text(
                            text = "Keep Original Audio",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                        )
                        Text(
                            text = "Preserves voice & music across full length",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                        )
                    }
                }
                Switch(
                    checked = filterConfig.keepAudio,
                    onCheckedChange = onKeepAudioChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MidnightCanvas,
                        checkedTrackColor = CyberCyan,
                    ),
                    modifier = Modifier.testTag("keep_audio_switch"),
                )
            }
        }
    }

    // Primary Convert CTA
    Button(
        onClick = onStartConversion,
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = SakuraPink,
            contentColor = TextPrimary,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .testTag("convert_to_anime_button"),
    ) {
        Icon(
            imageVector = Icons.Filled.MovieFilter,
            contentDescription = null,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "Convert Full Video (${VideoMetadataHelper.formatDuration(video.durationMs)})",
            style = MaterialTheme.typography.titleMedium,
        )
    }

    AnimatedVisibility(visible = video.durationMs >= 180_000L) {
        Text(
            text = "Long video detected: rendering runs in a protected background service so you can lock your screen or switch apps safely.",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun AnimePresetCarousel(
    selectedPreset: AnimeStylePreset,
    onSelectPreset: (AnimeStylePreset) -> Unit,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(AnimeStylePreset.entries) { preset ->
            val isSelected = preset == selectedPreset
            val borderColor = if (isSelected) preset.accentColor else StudioBorder
            Column(
                modifier = Modifier
                    .width(156.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (isSelected) StudioSurfaceHighest else StudioSurface)
                    .border(if (isSelected) 2.dp else 1.dp, borderColor, RoundedCornerShape(18.dp))
                    .clickable { onSelectPreset(preset) }
                    .testTag("preset_card_${preset.id}"),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(98.dp),
                ) {
                    Image(
                        painter = painterResource(id = preset.previewRes),
                        contentDescription = preset.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (preset == AnimeStylePreset.MANGA_INK) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.35f)),
                        )
                    }
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .padding(8.dp)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(MidnightCanvas.copy(alpha = 0.85f))
                                .align(Alignment.TopEnd),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Selected",
                                tint = preset.accentColor,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = preset.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isSelected) preset.accentColor else TextPrimary,
                    )
                    Text(
                        text = preset.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioSliderRow(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    accentColor: Color,
    tag: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            Text(
                text = "${(value * 100).toInt()}%",
                style = MonoSmallStyle,
                color = accentColor,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = StudioSurfaceHighest,
            ),
            modifier = Modifier.testTag(tag),
        )
    }
}

@Composable
private fun FeaturePill(
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = StudioSurfaceElevated,
        modifier = modifier.border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
    ) {
        Box(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1,
            )
        }
    }
}
