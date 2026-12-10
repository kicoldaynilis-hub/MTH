package com.example.ui.components

import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.CompositionPlayer
import androidx.media3.ui.PlayerView
import coil.compose.rememberAsyncImagePainter
import com.example.data.TextStylePreset
import com.example.data.VideoClip
import com.example.data.VideoProject
import com.example.media.MediaEngine
import com.example.ui.screens.formatDurationMs
import com.example.ui.theme.CoralMagenta
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.StudioCardBorder
import com.example.ui.theme.StudioElevated
import kotlinx.coroutines.delay

private const val TAG = "VideoPreviewStage"

@OptIn(UnstableApi::class)
@Composable
fun VideoPreviewStage(
    project: VideoProject,
    selectedClip: VideoClip?,
    playheadMs: Long,
    isPlaying: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    onTogglePlay: () -> Unit,
    onSeekMs: (Long) -> Unit,
    onPlaybackTick: (Long) -> Unit,
    onPlaybackEnded: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSelectText: (String) -> Unit,
    onSelectSticker: (String) -> Unit,
    onAddMediaClick: () -> Unit,
    onFullscreenToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val aspectFloat = (project.aspectRatio.widthRatio.toFloat() / project.aspectRatio.heightRatio.toFloat())
        .coerceIn(0.45f, 2.2f)

    // Build CompositionPlayer for real multi-clip + GL effects + audio preview
    var playerError by remember { mutableStateOf<String?>(null) }
    val compositionPlayer = remember {
        CompositionPlayer.Builder(context).build()
    }

    DisposableEffect(compositionPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    onPlaybackEnded()
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                Log.w(TAG, "CompositionPlayer error", error)
                playerError = error.localizedMessage
            }
        }
        compositionPlayer.addListener(listener)
        onDispose {
            compositionPlayer.removeListener(listener)
            compositionPlayer.release()
        }
    }

    // Rebuild Composition when structural clip/audio/filter/effect parameters change (debounced slightly)
    val compositionKey = remember(
        project.clips,
        project.audioTracks,
        project.aspectRatio,
        project.exportResolution,
        project.exportFps
    ) { project.hashCode() }

    LaunchedEffect(compositionKey) {
        if (project.clips.isEmpty()) {
            compositionPlayer.stop()
            return@LaunchedEffect
        }
        delay(180L)
        playerError = null
        val comp = MediaEngine.buildComposition(
            context = context,
            project = project,
            includeOverlaysForExport = false
        )
        if (comp != null) {
            runCatching {
                compositionPlayer.setComposition(comp)
                compositionPlayer.prepare()
                compositionPlayer.seekTo(playheadMs.coerceAtLeast(0L))
                if (isPlaying) compositionPlayer.play() else compositionPlayer.pause()
            }.onFailure { e ->
                Log.e(TAG, "Failed setting CompositionPlayer composition", e)
                playerError = e.localizedMessage
            }
        }
    }

    LaunchedEffect(isPlaying) {
        if (project.clips.isEmpty()) return@LaunchedEffect
        if (isPlaying) {
            if (playheadMs >= project.totalDurationMs - 100L) {
                compositionPlayer.seekTo(0L)
            }
            compositionPlayer.play()
        } else {
            compositionPlayer.pause()
        }
    }

    // Sync external scrubber seeks while paused
    LaunchedEffect(playheadMs, isPlaying) {
        if (!isPlaying && project.clips.isNotEmpty()) {
            val diff = kotlin.math.abs(compositionPlayer.currentPosition - playheadMs)
            if (diff > 120L) {
                compositionPlayer.seekTo(playheadMs.coerceAtLeast(0L))
            }
        }
    }

    // Poll playhead position smoothly while playing
    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            val pos = compositionPlayer.currentPosition.coerceIn(0L, project.totalDurationMs.coerceAtLeast(1L))
            onPlaybackTick(pos)
            delay(50L)
        }
    }

    val activeClip = remember(project.clips, playheadMs) {
        findClipAtTime(project.clips, playheadMs) ?: selectedClip
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Video Stage Viewport
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            if (project.clips.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(aspectFloat, matchHeightConstraintsFirst = true)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(project.canvasBgHex))
                        .border(1.dp, StudioCardBorder, RoundedCornerShape(14.dp))
                        .clickable(onClick = onAddMediaClick)
                        .testTag("empty_preview_add_media"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddPhotoAlternate,
                            contentDescription = "Agregar media",
                            tint = ElectricCyan,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Toca para agregar video o foto",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(aspectFloat, matchHeightConstraintsFirst = true)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(project.canvasBgHex))
                        .border(1.dp, StudioCardBorder, RoundedCornerShape(12.dp))
                ) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                useController = false
                                player = compositionPlayer
                            }
                        },
                        update = { view ->
                            if (view.player !== compositionPlayer) {
                                view.player = compositionPlayer
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Fallback visual frame when device emulator codec lags or encounters an error
                    if (playerError != null && activeClip != null) {
                        val cm = remember(activeClip.filterPreset, activeClip.adjustments) {
                            ColorMatrix().apply {
                                setToSaturation((1f + activeClip.filterPreset.saturation + activeClip.adjustments.saturation).coerceIn(0f, 2f))
                            }
                        }
                        Image(
                            painter = rememberAsyncImagePainter(Uri.parse(activeClip.uri)),
                            contentDescription = activeClip.displayName,
                            contentScale = ContentScale.Fit,
                            colorFilter = ColorFilter.colorMatrix(cm),
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    rotationZ = activeClip.rotationDegrees
                                    scaleX = if (activeClip.flipHorizontal) -activeClip.scaleFactor else activeClip.scaleFactor
                                    scaleY = activeClip.scaleFactor
                                }
                        )
                    }

                    // Active Stickers at current playhead
                    val activeStickers = project.stickers.filter {
                        playheadMs in it.startMs..it.endMs
                    }
                    activeStickers.forEach { sticker ->
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .graphicsLayer {
                                    translationX = (sticker.xNorm - 0.5f) * 260f
                                    translationY = (sticker.yNorm - 0.5f) * 320f
                                    scaleX = sticker.scale
                                    scaleY = sticker.scale
                                    rotationZ = sticker.rotationDeg
                                }
                                .clickable { onSelectSticker(sticker.id) }
                                .testTag("preview_sticker_${sticker.id}")
                        ) {
                            if (sticker.isImageUri) {
                                Image(
                                    painter = rememberAsyncImagePainter(Uri.parse(sticker.content)),
                                    contentDescription = sticker.label,
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Text(
                                    text = sticker.content,
                                    fontSize = 38.sp
                                )
                            }
                        }
                    }

                    // Active Text & AI Caption Overlays at current playhead
                    val activeTexts = project.textOverlays.filter {
                        playheadMs in it.startMs..it.endMs
                    }
                    activeTexts.forEach { overlay ->
                        val bgColor = when (overlay.stylePreset) {
                            TextStylePreset.BOLD_HOOK -> ElectricCyan
                            TextStylePreset.KARAOKE_BOX -> Color(overlay.bgColorHex)
                            else -> Color.Transparent
                        }
                        val fgColor = when (overlay.stylePreset) {
                            TextStylePreset.BOLD_HOOK -> Color(0xFF061318)
                            TextStylePreset.NEON_GLOW -> ElectricCyan
                            else -> Color(overlay.colorHex)
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .graphicsLayer {
                                    translationX = (overlay.xNorm - 0.5f) * 220f
                                    translationY = (overlay.yNorm - 0.5f) * 320f
                                }
                                .clip(RoundedCornerShape(8.dp))
                                .background(bgColor)
                                .clickable { onSelectText(overlay.id) }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .testTag("preview_text_${overlay.id}")
                        ) {
                            Text(
                                text = overlay.text,
                                color = fgColor,
                                fontSize = (overlay.fontSizeSp * 0.72f).sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        // Transport Controls Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onUndo,
                    enabled = canUndo,
                    modifier = Modifier.size(48.dp).testTag("undo_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = "Deshacer",
                        tint = if (canUndo) Color.White else Color.Gray
                    )
                }
                IconButton(
                    onClick = onRedo,
                    enabled = canRedo,
                    modifier = Modifier.size(48.dp).testTag("redo_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Redo,
                        contentDescription = "Rehacer",
                        tint = if (canRedo) Color.White else Color.Gray
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(enabled = project.clips.isNotEmpty(), onClick = onTogglePlay)
                        .testTag("play_pause_button"),
                    color = if (isPlaying) CoralMagenta else ElectricCyan,
                    shape = CircleShape
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pausar" else "Reproducir",
                            tint = Color(0xFF061318),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Text(
                    text = "${formatDurationMs(playheadMs)} / ${formatDurationMs(project.totalDurationMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            IconButton(
                onClick = onFullscreenToggle,
                modifier = Modifier.size(48.dp).testTag("fullscreen_preview_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Fullscreen,
                    contentDescription = "Pantalla completa",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun findClipAtTime(clips: List<VideoClip>, timeMs: Long): VideoClip? {
    var cursor = 0L
    for (clip in clips) {
        val end = cursor + clip.effectiveDurationMs
        if (timeMs in cursor..end) return clip
        cursor = end
    }
    return clips.firstOrNull()
}
