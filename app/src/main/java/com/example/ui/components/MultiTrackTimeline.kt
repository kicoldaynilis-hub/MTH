package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Title
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.TransitionPreset
import com.example.data.VideoProject
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralMagenta
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MintGreen
import com.example.ui.theme.StudioCardBorder
import com.example.ui.theme.StudioElevated
import com.example.ui.theme.TimelineAudioTrack
import com.example.ui.theme.TimelineStickerTrack
import com.example.ui.theme.TimelineTextTrack
import com.example.ui.theme.TimelineVideoTrack
import com.example.ui.theme.VioletGlow
import kotlin.math.roundToInt
import kotlin.math.sin

private val DP_PER_SECOND = 68.dp

@Composable
fun MultiTrackTimeline(
    project: VideoProject,
    clipThumbnails: Map<String, List<Bitmap>>,
    selectedClipId: String?,
    selectedTextId: String?,
    selectedStickerId: String?,
    selectedAudioId: String?,
    playheadMs: Long,
    isPlaying: Boolean,
    onSeekMs: (Long) -> Unit,
    onSelectClip: (String) -> Unit,
    onSelectText: (String) -> Unit,
    onSelectSticker: (String) -> Unit,
    onSelectAudio: (String) -> Unit,
    onAddMediaClick: () -> Unit,
    onAddAudioClick: () -> Unit,
    onCycleTransition: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val totalMs = project.totalDurationMs.coerceAtLeast(1000L)
    val density = LocalDensity.current
    val pxPerMs = with(density) { DP_PER_SECOND.toPx() / 1000f }
    val scrollState = rememberScrollState()

    // Auto-scroll timeline during playback
    LaunchedEffect(playheadMs, isPlaying) {
        if (isPlaying) {
            val targetPx = (playheadMs * pxPerMs).roundToInt()
            scrollState.scrollTo(targetPx)
        }
    }

    // Update playhead when user drags scroll bar while paused
    LaunchedEffect(scrollState.value, isPlaying) {
        if (!isPlaying && scrollState.isScrollInProgress) {
            val ms = (scrollState.value / pxPerMs).toLong().coerceIn(0L, totalMs)
            onSeekMs(ms)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, StudioCardBorder)
    ) {
        // Precision Scrubber Slider
        Slider(
            value = playheadMs.toFloat().coerceIn(0f, totalMs.toFloat()),
            onValueChange = { onSeekMs(it.toLong()) },
            valueRange = 0f..totalMs.toFloat(),
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .padding(horizontal = 12.dp)
                .testTag("timeline_scrubber"),
            colors = SliderDefaults.colors(
                thumbColor = ElectricCyan,
                activeTrackColor = ElectricCyan,
                inactiveTrackColor = StudioElevated
            )
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val halfWidth = maxWidth / 2
            val timelineContentWidth: Dp = (DP_PER_SECOND * (totalMs / 1000f)).coerceAtLeast(180.dp)

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(scrollState)
                    .padding(horizontal = halfWidth),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier
                        .width(timelineContentWidth + 90.dp)
                        .fillMaxHeight()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    // Time Ruler
                    TimeRulerRow(totalMs = totalMs, dpPerSecond = DP_PER_SECOND)

                    // Track 1: Video Clips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        project.clips.forEachIndexed { idx, clip ->
                            val clipWidth = (DP_PER_SECOND * (clip.effectiveDurationMs / 1000f))
                                .coerceAtLeast(48.dp)
                            val isSelected = clip.id == selectedClipId
                            val thumbs = clipThumbnails[clip.id].orEmpty()

                            Box(
                                modifier = Modifier
                                    .width(clipWidth)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(TimelineVideoTrack)
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) ElectricCyan else StudioCardBorder,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { onSelectClip(clip.id) }
                                    .testTag("timeline_clip_${clip.id}")
                            ) {
                                if (thumbs.isNotEmpty()) {
                                    Row(modifier = Modifier.fillMaxSize()) {
                                        thumbs.forEach { bmp ->
                                            Image(
                                                bitmap = bmp.asImageBitmap(),
                                                contentDescription = clip.displayName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight()
                                            )
                                        }
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color(0x44000000))
                                )
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(horizontal = 5.dp, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${String.format("%.1f", clip.effectiveDurationMs / 1000f)}s",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                    if (clip.speed != 1.0f) {
                                        Text(
                                            text = "${clip.speed}x",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ElectricCyan
                                        )
                                    }
                                }
                            }

                            if (idx < project.clips.lastIndex) {
                                val hasTransition = clip.transitionToNext != TransitionPreset.NONE
                                Surface(
                                    modifier = Modifier
                                        .padding(horizontal = 2.dp)
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .clickable { onCycleTransition(clip.id) }
                                        .testTag("transition_chip_${clip.id}"),
                                    color = if (hasTransition) ElectricCyan else StudioElevated,
                                    shape = CircleShape
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.SwapHoriz,
                                            contentDescription = "Transicion",
                                            tint = if (hasTransition) Color(0xFF061318) else Color.White,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.width(6.dp))
                        Surface(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onAddMediaClick)
                                .testTag("timeline_add_clip_button"),
                            color = StudioElevated,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "Agregar clip",
                                    tint = ElectricCyan
                                )
                            }
                        }
                    }

                    // Track 2: Text & AI Captions
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                    ) {
                        if (project.textOverlays.isEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(start = 4.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Title,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Pista Texto / Subtitulos IA",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            project.textOverlays.forEach { txt ->
                                val offsetDp = DP_PER_SECOND * (txt.startMs / 1000f)
                                val widthDp = (DP_PER_SECOND * ((txt.endMs - txt.startMs) / 1000f))
                                    .coerceAtLeast(52.dp)
                                val isSelected = txt.id == selectedTextId
                                Surface(
                                    modifier = Modifier
                                        .offset { IntOffset(offsetDp.roundToPx(), 0) }
                                        .width(widthDp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(6.dp))
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) Color.White else Color.Transparent,
                                            shape = RoundedCornerShape(6.dp)
                                        )
                                        .clickable { onSelectText(txt.id) }
                                        .testTag("timeline_text_${txt.id}"),
                                    color = if (txt.isAiCaption) VioletGlow.copy(alpha = 0.85f) else TimelineTextTrack,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        if (txt.isAiCaption) {
                                            Icon(
                                                Icons.Filled.AutoAwesome,
                                                contentDescription = null,
                                                tint = ElectricCyan,
                                                modifier = Modifier.size(11.dp)
                                            )
                                        }
                                        Text(
                                            text = txt.text,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Track 3: Stickers & Overlays
                    if (project.stickers.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(26.dp)
                        ) {
                            project.stickers.forEach { st ->
                                val offsetDp = DP_PER_SECOND * (st.startMs / 1000f)
                                val widthDp = (DP_PER_SECOND * ((st.endMs - st.startMs) / 1000f))
                                    .coerceAtLeast(48.dp)
                                val isSelected = st.id == selectedStickerId
                                Surface(
                                    modifier = Modifier
                                        .offset { IntOffset(offsetDp.roundToPx(), 0) }
                                        .width(widthDp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(6.dp))
                                        .border(
                                            width = if (isSelected) 1.5.dp else 0.dp,
                                            color = if (isSelected) AmberGold else Color.Transparent,
                                            shape = RoundedCornerShape(6.dp)
                                        )
                                        .clickable { onSelectSticker(st.id) },
                                    color = TimelineStickerTrack,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.EmojiEmotions,
                                            contentDescription = null,
                                            tint = AmberGold,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = st.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Track 4: Audio / Music
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                    ) {
                        if (project.audioTracks.isEmpty()) {
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onAddAudioClick)
                                    .testTag("timeline_add_audio_pill"),
                                color = StudioElevated,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.MusicNote,
                                        contentDescription = null,
                                        tint = MintGreen,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "+ Agregar Audio / Musica",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MintGreen
                                    )
                                }
                            }
                        } else {
                            project.audioTracks.forEach { audio ->
                                val widthDp = (DP_PER_SECOND * (audio.durationMs.coerceAtMost(totalMs) / 1000f))
                                    .coerceAtLeast(80.dp)
                                val isSelected = audio.id == selectedAudioId
                                Surface(
                                    modifier = Modifier
                                        .width(widthDp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(6.dp))
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) MintGreen else Color.Transparent,
                                            shape = RoundedCornerShape(6.dp)
                                        )
                                        .clickable { onSelectAudio(audio.id) },
                                    color = TimelineAudioTrack,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        WaveformCanvas(modifier = Modifier.fillMaxSize())
                                        Row(
                                            modifier = Modifier
                                                .align(Alignment.CenterStart)
                                                .padding(horizontal = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                Icons.Filled.MusicNote,
                                                contentDescription = null,
                                                tint = MintGreen,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = audio.title,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Center Playhead Needle
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(ElectricCyan)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(CoralMagenta)
            )
        }
    }
}

@Composable
private fun TimeRulerRow(totalMs: Long, dpPerSecond: Dp) {
    val totalSec = ((totalMs / 1000L) + 1).coerceAtLeast(2L)
    Row(modifier = Modifier.height(16.dp), verticalAlignment = Alignment.CenterVertically) {
        for (s in 0..totalSec) {
            Box(modifier = Modifier.width(dpPerSecond)) {
                Text(
                    text = "${s}s",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun WaveformCanvas(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val barCount = (size.width / 6f).toInt().coerceAtLeast(10)
        val midY = size.height / 2f
        for (i in 0 until barCount) {
            val x = i * 6f + 2f
            val h = (0.25f + 0.65f * kotlin.math.abs(sin(i * 0.55f))) * (size.height * 0.7f)
            drawLine(
                color = Color(0x5500E676),
                start = Offset(x, midY - h / 2f),
                end = Offset(x, midY + h / 2f),
                strokeWidth = 2.5f
            )
        }
    }
}
