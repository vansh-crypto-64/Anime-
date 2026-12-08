package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.VideoMetadataHelper
import com.example.model.ConvertedVideoItem
import com.example.model.ExportState
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.MidnightCanvas
import com.example.ui.theme.MonoLargeStyle
import com.example.ui.theme.MonoSmallStyle
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ExportStatusOverlay(
    exportState: ExportState,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    onPlayResult: (ConvertedVideoItem) -> Unit,
    onSaveToGallery: (ConvertedVideoItem) -> Unit,
    onShareResult: (ConvertedVideoItem) -> Unit,
    onOpenLibrary: () -> Unit,
) {
    if (exportState is ExportState.Idle) return

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightCanvas.copy(alpha = 0.88f))
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = StudioSurface,
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .border(1.dp, StudioBorder, RoundedCornerShape(26.dp)),
        ) {
            when (exportState) {
                is ExportState.Preparing -> {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        CircularProgressIndicator(
                            color = CyberCyan,
                            strokeWidth = 4.dp,
                            modifier = Modifier.size(64.dp),
                        )
                        Text(
                            text = "Initializing Anime Shader...",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                        )
                        Text(
                            text = exportState.videoName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        OutlinedButton(
                            onClick = onCancel,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("cancel_export_button"),
                        ) {
                            Text("Cancel Export", color = ErrorCoral)
                        }
                    }
                }

                is ExportState.Processing -> {
                    val animatedProgress by animateFloatAsState(
                        targetValue = exportState.progressPercent / 100f,
                        label = "exportProgress",
                    )
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(128.dp)) {
                            CircularProgressIndicator(
                                progress = { 1f },
                                color = StudioSurfaceElevated,
                                strokeWidth = 10.dp,
                                modifier = Modifier.fillMaxSize(),
                            )
                            CircularProgressIndicator(
                                progress = { animatedProgress },
                                color = SakuraPink,
                                strokeWidth = 10.dp,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${exportState.progressPercent}%",
                                    style = MonoLargeStyle,
                                    color = TextPrimary,
                                )
                                Text(
                                    text = "ANIME",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyberCyan,
                                )
                            }
                        }

                        Text(
                            text = "Converting Video to Anime",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                        )
                        Text(
                            text = exportState.videoName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(StudioSurfaceElevated)
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            MetricColumn(
                                label = "Video Length",
                                value = VideoMetadataHelper.formatDuration(exportState.totalDurationMs),
                                color = TextPrimary,
                            )
                            MetricColumn(
                                label = "Elapsed",
                                value = VideoMetadataHelper.formatDuration(exportState.elapsedMs),
                                color = CyberCyan,
                            )
                            MetricColumn(
                                label = "ETA",
                                value = exportState.estimatedRemainingMs?.let {
                                    VideoMetadataHelper.formatDuration(it)
                                } ?: "--:--",
                                color = SakuraPink,
                            )
                        }

                        Text(
                            text = "Running in foreground service—your progress stays safe even for long multi-minute videos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                            textAlign = TextAlign.Center,
                        )

                        OutlinedButton(
                            onClick = onCancel,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("cancel_export_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = null,
                                tint = ErrorCoral,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Cancel Conversion", color = ErrorCoral)
                        }
                    }
                }

                is ExportState.Completed -> {
                    val item = exportState.item
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(SuccessEmerald.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Conversion Complete",
                                tint = SuccessEmerald,
                                modifier = Modifier.size(38.dp),
                            )
                        }

                        Text(
                            text = "Anime Video Ready!",
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary,
                        )
                        Text(
                            text = "${item.styleName} • ${VideoMetadataHelper.formatDuration(item.durationMs)} • ${
                                VideoMetadataHelper.formatFileSize(item.fileSizeBytes)
                            }",
                            style = MonoSmallStyle,
                            color = CyberCyan,
                            textAlign = TextAlign.Center,
                        )

                        Button(
                            onClick = { onPlayResult(item) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SakuraPink,
                                contentColor = TextPrimary,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("play_converted_button"),
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Watch Anime Video", style = MaterialTheme.typography.titleSmall)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = { onSaveToGallery(item) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("save_gallery_result_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Download,
                                    contentDescription = null,
                                    tint = CyberCyan,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save", color = CyberCyan)
                            }
                            OutlinedButton(
                                onClick = { onShareResult(item) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("share_result_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Share,
                                    contentDescription = null,
                                    tint = TextPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share", color = TextPrimary)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            TextButton(onClick = {
                                onDismiss()
                                onOpenLibrary()
                            }) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = CyberCyan,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Open Library", color = CyberCyan)
                            }
                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("done_export_button"),
                            ) {
                                Text("Done", color = TextSecondary)
                            }
                        }
                    }
                }

                is ExportState.Error -> {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = "Error",
                            tint = ErrorCoral,
                            modifier = Modifier.size(48.dp),
                        )
                        Text(
                            text = "Conversion Interrupted",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                        )
                        Text(
                            text = exportState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center,
                        )
                        Button(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SakuraPink),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                        ) {
                            Text("Back to Studio", color = TextPrimary)
                        }
                    }
                }

                ExportState.Idle -> Unit
            }
        }
    }
}

@Composable
private fun MetricColumn(
    label: String,
    value: String,
    color: Color,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = value, style = MonoSmallStyle, color = color)
    }
}
