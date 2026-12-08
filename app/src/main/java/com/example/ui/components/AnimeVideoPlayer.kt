package com.example.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import com.example.data.VideoMetadataHelper
import com.example.model.AnimeFilterConfig
import com.example.shader.AnimeGlEffects
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.MidnightCanvas
import com.example.ui.theme.MonoSmallStyle
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@UnstableApi
@Composable
fun AnimeVideoPlayer(
    videoUri: Uri,
    aspectRatio: Float,
    filterConfig: AnimeFilterConfig?,
    applyAnimeEffect: Boolean,
    onToggleAnimePreview: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val player = remember(videoUri) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
            playWhenReady = true
        }
    }

    var isPlaying by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var currentPositionMs by remember { mutableLongStateOf(0L) }
    var totalDurationMs by remember { mutableLongStateOf(0L) }
    var isUserScrubbing by remember { mutableStateOf(false) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (player.duration > 0) {
                    totalDurationMs = player.duration
                }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    // Apply or update Media3 2-pass GPU AnimeGlEffects smoothly without losing playback position
    LaunchedEffect(
        videoUri,
        applyAnimeEffect,
        filterConfig?.preset,
        filterConfig?.inkStrength,
        filterConfig?.celSmoothness,
        filterConfig?.colorVibrance,
        filterConfig?.animeIntensity,
    ) {
        val savedPos = player.currentPosition.coerceAtLeast(0L)
        val shouldPlay = player.playWhenReady
        val effects: List<Effect> = if (applyAnimeEffect && filterConfig != null) {
            AnimeGlEffects.create(filterConfig)
        } else {
            emptyList()
        }
        player.setMediaItem(MediaItem.fromUri(videoUri))
        player.setVideoEffects(effects)
        player.prepare()
        if (savedPos > 0L) {
            player.seekTo(savedPos)
        }
        player.playWhenReady = shouldPlay
    }

    LaunchedEffect(player, isUserScrubbing) {
        while (true) {
            if (!isUserScrubbing) {
                currentPositionMs = player.currentPosition.coerceAtLeast(0L)
                if (player.duration > 0L) {
                    totalDurationMs = player.duration
                }
            }
            delay(250L)
        }
    }

    val safeAspect = aspectRatio.coerceIn(0.56f, 2.2f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MidnightCanvas)
            .border(1.dp, StudioBorder, RoundedCornerShape(20.dp)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(safeAspect)
                .background(Color.Black),
        ) {
            ContentFrame(
                player = player,
                modifier = Modifier
                    .fillMaxSize()
                    .clickable {
                        if (player.isPlaying) player.pause() else player.play()
                    },
                surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
                contentScale = ContentScale.Fit,
            )

            // Bottom subtle gradient for readability
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onToggleAnimePreview != null) {
                        Surface(
                            onClick = onToggleAnimePreview,
                            shape = RoundedCornerShape(50),
                            color = if (applyAnimeEffect) SakuraPink else StudioSurfaceElevated,
                            modifier = Modifier.testTag("toggle_live_anime_preview"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = "Toggle Anime Preview",
                                    tint = TextPrimary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = if (applyAnimeEffect) "ANIME LIVE" else "ORIGINAL",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextPrimary,
                                )
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = CyberCyan.copy(alpha = 0.18f),
                        ) {
                            Text(
                                text = "CONVERTED ANIME",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyberCyan,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }

                    Text(
                        text = "${VideoMetadataHelper.formatDuration(currentPositionMs)} / ${
                            VideoMetadataHelper.formatDuration(totalDurationMs)
                        }",
                        style = MonoSmallStyle,
                        color = TextPrimary,
                    )
                }
            }
        }

        // Player transport bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioSurfaceElevated)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(
                onClick = { if (player.isPlaying) player.pause() else player.play() },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("player_play_pause_button"),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(SakuraPink.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause video" else "Play video",
                        tint = SakuraPink,
                    )
                }
            }

            val sliderMax = totalDurationMs.coerceAtLeast(1L).toFloat()
            Slider(
                value = currentPositionMs.toFloat().coerceIn(0f, sliderMax),
                onValueChange = { pos ->
                    isUserScrubbing = true
                    currentPositionMs = pos.toLong()
                },
                onValueChangeFinished = {
                    player.seekTo(currentPositionMs)
                    isUserScrubbing = false
                },
                valueRange = 0f..sliderMax,
                colors = SliderDefaults.colors(
                    thumbColor = CyberCyan,
                    activeTrackColor = SakuraPink,
                    inactiveTrackColor = StudioBorder,
                ),
                modifier = Modifier.weight(1f),
            )

            IconButton(
                onClick = {
                    isMuted = !isMuted
                    player.volume = if (isMuted) 0f else 1f
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("player_mute_button"),
            ) {
                Icon(
                    imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = if (isMuted) "Unmute audio" else "Mute audio",
                    tint = TextSecondary,
                )
            }
        }
    }
}
