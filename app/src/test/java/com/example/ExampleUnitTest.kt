package com.example

import com.example.data.VideoMetadataHelper
import com.example.model.AnimeFilterConfig
import com.example.model.AnimeStylePreset
import com.example.model.ExportResolution
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun formatDurationSupportsMinutesAndHours() {
        assertEquals("00:45", VideoMetadataHelper.formatDuration(45_000L))
        assertEquals("12:08", VideoMetadataHelper.formatDuration(728_000L))
        assertEquals("1:05:30", VideoMetadataHelper.formatDuration(3_930_000L))
    }

    @Test
    fun formatFileSizeFormatsMbAndGb() {
        assertEquals("24.0 MB", VideoMetadataHelper.formatFileSize(24L * 1024L * 1024L))
        assertEquals("1.50 GB", VideoMetadataHelper.formatFileSize((1.5 * 1024 * 1024 * 1024).toLong()))
    }

    @Test
    fun allAnimePresetsHaveValidShaderRanges() {
        AnimeStylePreset.entries.forEach { preset ->
            val cfg = AnimeFilterConfig(preset = preset)
            assertTrue(cfg.inkStrength in 0f..1f)
            assertTrue(cfg.celSmoothness in 0f..1f)
            assertTrue(cfg.colorVibrance in 0f..1f)
            assertTrue(cfg.animeIntensity in 0f..1f)
            assertTrue(preset.celBands >= 3f)
        }
        assertTrue(ExportResolution.entries.any { it.targetHeight == null })
    }
}
