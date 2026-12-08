package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.MidnightCanvas
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.TextPrimary
import kotlin.math.roundToInt

@Composable
fun BeforeAfterCompareCard(
    originalBitmap: Bitmap?,
    animeBitmap: Bitmap?,
    aspectRatio: Float,
    modifier: Modifier = Modifier,
) {
    var splitFraction by remember { mutableFloatStateOf(0.55f) }
    val safeAspect = aspectRatio.coerceIn(0.56f, 2.2f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MidnightCanvas)
            .border(1.dp, StudioBorder, RoundedCornerShape(20.dp)),
    ) {
        if (originalBitmap == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(safeAspect)
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Extracting preview frame...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                )
            }
        } else {
            val origImage = remember(originalBitmap) { originalBitmap.asImageBitmap() }
            val animeImage = remember(animeBitmap) { (animeBitmap ?: originalBitmap).asImageBitmap() }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(safeAspect)
                    .background(Color.Black)
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val newFrac = (change.position.x / size.width.toFloat()).coerceIn(0.05f, 0.95f)
                            splitFraction = newFrac
                        }
                    },
            ) {
                val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
                val handleX = (widthPx * splitFraction).roundToInt()

                // Base: Original frame
                Image(
                    bitmap = origImage,
                    contentDescription = "Original video frame",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )

                // Clipped right side: Anime frame
                val rightClipShape = remember(splitFraction) {
                    GenericShape { size, _ ->
                        moveTo(size.width * splitFraction, 0f)
                        lineTo(size.width, 0f)
                        lineTo(size.width, size.height)
                        lineTo(size.width * splitFraction, size.height)
                        close()
                    }
                }
                Image(
                    bitmap = animeImage,
                    contentDescription = "Anime stylized video frame",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(rightClipShape),
                )

                // Labels
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.68f),
                    ) {
                        Text(
                            text = "ORIGINAL",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = SakuraPink.copy(alpha = 0.9f),
                    ) {
                        Text(
                            text = "ANIME",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                // Vertical divider line & drag thumb
                Box(
                    modifier = Modifier
                        .offset { IntOffset(handleX - 1, 0) }
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(CyberCyan),
                )
                Box(
                    modifier = Modifier
                        .offset { IntOffset(handleX - 20.dp.roundToPx(), 0) }
                        .align(Alignment.CenterStart)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MidnightCanvas.copy(alpha = 0.92f))
                        .border(2.dp, CyberCyan, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.CompareArrows,
                        contentDescription = "Drag to compare original and anime",
                        tint = CyberCyan,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}
