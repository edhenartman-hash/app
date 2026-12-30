package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.player.AudioSpectrumSnapshot
import com.example.player.CoverArtwork
import com.example.player.RadioPlaybackStatus
import com.example.ui.theme.BroadcastAmber
import com.example.ui.theme.BroadcastError
import com.example.ui.theme.ChromeWhite
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.VoidBackground
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Floating square station tag with multi-layered neon lights around its entire contour
 * reacting in real time to decoded audio spectrum bands (bass, mid, treble).
 */
@Composable
fun NeonFloatingTag(
    spectrum: AudioSpectrumSnapshot,
    playbackStatus: RadioPlaybackStatus,
    liveTrackTitle: String?,
    parsedArtist: String?,
    parsedSongTitle: String?,
    coverArtwork: CoverArtwork,
    modifier: Modifier = Modifier,
) {
    val isPlaying = playbackStatus == RadioPlaybackStatus.PLAYING
    val isBuffering = playbackStatus == RadioPlaybackStatus.BUFFERING
    val isError = playbackStatus == RadioPlaybackStatus.ERROR

    val infiniteTransition = rememberInfiniteTransition(label = "neon_float_transition")

    // Gentle levitation loop so the square tag floats suspended in mid-air
    val floatPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "float_phase",
    )

    // Continuous neon gradient sweep around the square contour
    val rotationDeg by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isPlaying) 4800 else 11000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "neon_rotation",
    )

    // Idle breathing glow when paused / ready
    val idleBreath by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.62f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "idle_breath",
    )

    val effectiveBass = if (isPlaying && spectrum.isActive) spectrum.bass else 0f
    val effectiveMid = if (isPlaying && spectrum.isActive) spectrum.mid else 0f
    val effectiveTreble = if (isPlaying && spectrum.isActive) spectrum.treble else 0f

    val bassPulse by animateFloatAsState(
        targetValue = effectiveBass,
        animationSpec = spring(stiffness = 380f, dampingRatio = 0.72f),
        label = "bass_pulse",
    )
    val midPulse by animateFloatAsState(
        targetValue = effectiveMid,
        animationSpec = spring(stiffness = 320f, dampingRatio = 0.75f),
        label = "mid_pulse",
    )

    val floatOffsetPx = sin(floatPhase) * if (isPlaying) 14f else 8f
    val beatScale = 1f + (bassPulse * 0.032f)
    val tiltX = cos(floatPhase * 0.8f) * if (isPlaying) 1.6f else 0.7f
    val tiltY = sin(floatPhase * 0.6f) * if (isPlaying) 1.8f else 0.8f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("neon_floating_tag"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Floating square artwork + reactive neon border contour
        Box(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .aspectRatio(1f)
                .graphicsLayer {
                    translationY = floatOffsetPx
                    scaleX = beatScale
                    scaleY = beatScale
                    rotationX = tiltX
                    rotationY = tiltY
                    cameraDistance = 12f * density
                },
            contentAlignment = Alignment.Center,
        ) {
            // Reactive neon aura, perimeter equalizer rays & luminous sweep contour
            Canvas(modifier = Modifier.fillMaxSize()) {
                val inset = 22.dp.toPx()
                val rectTopLeft = Offset(inset, inset)
                val rectSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                val cornerPx = 28.dp.toPx()
                val cornerRadius = CornerRadius(cornerPx, cornerPx)

                val glowIntensity = when {
                    isError -> 0.45f
                    isPlaying && spectrum.isActive -> (0.48f + bassPulse * 0.52f).coerceIn(0f, 1f)
                    isPlaying -> idleBreath + 0.15f
                    isBuffering -> idleBreath + 0.10f
                    else -> idleBreath * 0.55f
                }

                val primaryAccent = if (isError) BroadcastError else NeonCyan
                val secondaryAccent = if (isError) BroadcastAmber else NeonMagenta
                val tertiaryAccent = if (isError) BroadcastError else NeonViolet

                // 1. Soft wide outer neon bloom halo (multi-layer strokes for universal smoothness)
                val bloomLayers = listOf(
                    Triple(26.dp.toPx(), 0.08f * glowIntensity, primaryAccent),
                    Triple(18.dp.toPx(), 0.14f * glowIntensity, secondaryAccent),
                    Triple(11.dp.toPx(), 0.24f * glowIntensity, primaryAccent),
                )
                bloomLayers.forEach { (strokeW, alpha, color) ->
                    drawRoundRect(
                        color = color.copy(alpha = alpha),
                        topLeft = rectTopLeft,
                        size = rectSize,
                        cornerRadius = cornerRadius,
                        style = Stroke(width = strokeW),
                    )
                }

                // 2. Reactive equalizer rays along all four sides of the square tag contour
                val bands = spectrum.bands
                val barsPerSide = 8
                val maxBarLen = 17.dp.toPx()
                val barThickness = 3.2.dp.toPx()
                val straightPad = cornerPx * 0.85f
                val usableW = (rectSize.width - straightPad * 2f).coerceAtLeast(1f)
                val usableH = (rectSize.height - straightPad * 2f).coerceAtLeast(1f)
                val barGap = 4.dp.toPx()

                for (i in 0 until barsPerSide) {
                    val t = if (barsPerSide > 1) i.toFloat() / (barsPerSide - 1) else 0.5f

                    val topAmp = if (isPlaying && spectrum.isActive) {
                        bands.getOrElse(i) { 0f }
                    } else if (isBuffering) {
                        0.12f + 0.18f * (sin(floatPhase * 2f + i * 0.65f) * 0.5f + 0.5f)
                    } else {
                        0.06f * idleBreath
                    }

                    val rightAmp = if (isPlaying && spectrum.isActive) {
                        bands.getOrElse(i + 8) { 0f }
                    } else if (isBuffering) {
                        0.12f + 0.18f * (sin(floatPhase * 2f + (i + 8) * 0.65f) * 0.5f + 0.5f)
                    } else {
                        0.06f * idleBreath
                    }

                    val bottomAmp = if (isPlaying && spectrum.isActive) {
                        bands.getOrElse(i + 16) { 0f }
                    } else if (isBuffering) {
                        0.12f + 0.18f * (sin(floatPhase * 2f + (i + 16) * 0.65f) * 0.5f + 0.5f)
                    } else {
                        0.06f * idleBreath
                    }

                    val leftAmp = if (isPlaying && spectrum.isActive) {
                        bands.getOrElse(i + 24) { 0f }
                    } else if (isBuffering) {
                        0.12f + 0.18f * (sin(floatPhase * 2f + (i + 24) * 0.65f) * 0.5f + 0.5f)
                    } else {
                        0.06f * idleBreath
                    }

                    // Top edge (cyan -> violet)
                    val topX = rectTopLeft.x + straightPad + usableW * t
                    val topLen = 3.dp.toPx() + topAmp * maxBarLen
                    val topColor = if (i % 2 == 0) primaryAccent else tertiaryAccent
                    drawLine(
                        color = topColor.copy(alpha = (0.35f + topAmp * 0.65f).coerceIn(0f, 1f)),
                        start = Offset(topX, rectTopLeft.y - barGap),
                        end = Offset(topX, rectTopLeft.y - barGap - topLen),
                        strokeWidth = barThickness,
                        cap = StrokeCap.Round,
                    )

                    // Right edge (violet -> magenta)
                    val rightY = rectTopLeft.y + straightPad + usableH * t
                    val rightLen = 3.dp.toPx() + rightAmp * maxBarLen
                    val rightColor = if (i % 2 == 0) secondaryAccent else primaryAccent
                    drawLine(
                        color = rightColor.copy(alpha = (0.35f + rightAmp * 0.65f).coerceIn(0f, 1f)),
                        start = Offset(rectTopLeft.x + rectSize.width + barGap, rightY),
                        end = Offset(rectTopLeft.x + rectSize.width + barGap + rightLen, rightY),
                        strokeWidth = barThickness,
                        cap = StrokeCap.Round,
                    )

                    // Bottom edge (magenta -> cyan)
                    val bottomX = rectTopLeft.x + rectSize.width - straightPad - usableW * t
                    val bottomLen = 3.dp.toPx() + bottomAmp * maxBarLen
                    val bottomColor = if (i % 2 == 0) secondaryAccent else tertiaryAccent
                    drawLine(
                        color = bottomColor.copy(alpha = (0.35f + bottomAmp * 0.65f).coerceIn(0f, 1f)),
                        start = Offset(bottomX, rectTopLeft.y + rectSize.height + barGap),
                        end = Offset(bottomX, rectTopLeft.y + rectSize.height + barGap + bottomLen),
                        strokeWidth = barThickness,
                        cap = StrokeCap.Round,
                    )

                    // Left edge (cyan -> magenta)
                    val leftY = rectTopLeft.y + rectSize.height - straightPad - usableH * t
                    val leftLen = 3.dp.toPx() + leftAmp * maxBarLen
                    val leftColor = if (i % 2 == 0) primaryAccent else secondaryAccent
                    drawLine(
                        color = leftColor.copy(alpha = (0.35f + leftAmp * 0.65f).coerceIn(0f, 1f)),
                        start = Offset(rectTopLeft.x - barGap, leftY),
                        end = Offset(rectTopLeft.x - barGap - leftLen, leftY),
                        strokeWidth = barThickness,
                        cap = StrokeCap.Round,
                    )
                }

                // 3. Rotating sweep-gradient crisp neon border tube
                val sweepBrush = Brush.sweepGradient(
                    colors = listOf(
                        primaryAccent,
                        tertiaryAccent,
                        secondaryAccent,
                        ChromeWhite.copy(alpha = 0.72f + effectiveTreble * 0.28f),
                        primaryAccent,
                    ),
                    center = Offset(size.width / 2f, size.height / 2f),
                )

                rotate(degrees = rotationDeg, pivot = Offset(size.width / 2f, size.height / 2f)) {
                    drawRoundRect(
                        brush = sweepBrush,
                        topLeft = rectTopLeft,
                        size = rectSize,
                        cornerRadius = cornerRadius,
                        style = Stroke(width = (3.4f + bassPulse * 2.4f + midPulse * 0.8f).dp.toPx()),
                    )
                }

                // 4. Crisp inner core highlight filament
                drawRoundRect(
                    color = ChromeWhite.copy(alpha = 0.35f + glowIntensity * 0.45f),
                    topLeft = Offset(rectTopLeft.x + 1.dp.toPx(), rectTopLeft.y + 1.dp.toPx()),
                    size = Size(rectSize.width - 2.dp.toPx(), rectSize.height - 2.dp.toPx()),
                    cornerRadius = CornerRadius(cornerPx - 1.dp.toPx(), cornerPx - 1.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }

            // Inner square tag content (cover artwork + subtle live overlay pill)
            val cardShape = RoundedCornerShape(24.dp)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
                    .clip(cardShape)
                    .background(VoidBackground),
            ) {
                val context = LocalContext.current
                val isPreview = LocalInspectionMode.current
                val previewPainter = if (isPreview) {
                    painterResource(R.drawable.img_retro_sigma_cover)
                } else {
                    null
                }

                val imageRequest = remember(context, coverArtwork) {
                    val builder = ImageRequest.Builder(context)
                        .crossfade(500)
                        .placeholder(R.drawable.img_retro_sigma_cover)
                        .error(R.drawable.img_retro_sigma_cover)
                        .fallback(R.drawable.img_retro_sigma_cover)

                    when (coverArtwork) {
                        is CoverArtwork.RemoteUrl -> builder.data(coverArtwork.url)
                        is CoverArtwork.EmbeddedBytes -> builder.data(coverArtwork.bytes)
                        CoverArtwork.Default -> builder.data(R.drawable.img_retro_sigma_cover)
                    }.build()
                }

                AsyncImage(
                    model = if (isPreview) R.drawable.img_retro_sigma_cover else imageRequest,
                    contentDescription = when {
                        !parsedArtist.isNullOrBlank() && !parsedSongTitle.isNullOrBlank() ->
                            "Capa de $parsedArtist - $parsedSongTitle"
                        !liveTrackTitle.isNullOrBlank() -> "Capa de $liveTrackTitle"
                        else -> stringResource(R.string.cover_art_cd)
                    },
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )

                // Compact bottom scrim inside the floating tag keeping artist cover prominently visible
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    VoidBackground.copy(alpha = 0.68f),
                                    VoidBackground.copy(alpha = 0.90f),
                                ),
                            )
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            when {
                                isBuffering -> CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    strokeWidth = 2.dp,
                                    color = NeonCyan,
                                )
                                else -> Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isError -> BroadcastError
                                                isPlaying -> NeonMagenta
                                                else -> NeonCyan.copy(alpha = 0.55f)
                                            }
                                        ),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                if (!parsedArtist.isNullOrBlank()) {
                                    Text(
                                        text = parsedArtist.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NeonCyan,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = when {
                                        !parsedSongTitle.isNullOrBlank() -> parsedSongTitle
                                        !liveTrackTitle.isNullOrBlank() -> liveTrackTitle
                                        isPlaying -> stringResource(R.string.status_live)
                                        isBuffering -> stringResource(R.string.status_buffering)
                                        isError -> stringResource(R.string.status_error)
                                        else -> stringResource(R.string.station_name)
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ChromeWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        if (isPlaying) {
                            Text(
                                text = stringResource(R.string.neon_badge_on),
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // Floating ambient floor shadow / reflection reacting under the square tag
        Canvas(
            modifier = Modifier
                .fillMaxWidth(0.62f)
                .padding(top = 6.dp)
                .aspectRatio(6.5f),
        ) {
            val intensity = if (isPlaying && spectrum.isActive) {
                0.28f + bassPulse * 0.42f
            } else {
                0.18f * idleBreath
            }
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        NeonMagenta.copy(alpha = intensity),
                        NeonCyan.copy(alpha = intensity * 0.55f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = size.width * 0.5f,
                ),
            )
        }
    }
}
