package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AspectRatioPreset
import com.example.data.AudioTrackItem
import com.example.data.ColorAdjustments
import com.example.data.EditorToolTab
import com.example.data.ExportResolution
import com.example.data.FilterPreset
import com.example.data.SpeedCurvePreset
import com.example.data.StickerOverlayItem
import com.example.data.TextAnimationPreset
import com.example.data.TextOverlayItem
import com.example.data.TextStylePreset
import com.example.data.TransitionPreset
import com.example.data.VideoClip
import com.example.data.VideoEffectPreset
import com.example.data.VideoProject
import com.example.data.VoiceEffectPreset
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralMagenta
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MintGreen
import com.example.ui.theme.StudioCardBorder
import com.example.ui.theme.StudioElevated
import com.example.ui.theme.VioletGlow

@Composable
fun EditorBottomDock(
    project: VideoProject,
    activeTab: EditorToolTab,
    selectedClip: VideoClip?,
    selectedText: TextOverlayItem?,
    selectedSticker: StickerOverlayItem?,
    selectedAudio: AudioTrackItem?,
    onSelectTab: (EditorToolTab) -> Unit,
    onSplitClip: () -> Unit,
    onDuplicateClip: () -> Unit,
    onDeleteClip: () -> Unit,
    onMoveClip: (Int) -> Unit,
    onUpdateClip: ((VideoClip) -> VideoClip) -> Unit,
    onApplyFilterAll: (FilterPreset) -> Unit,
    onImportAudioClick: () -> Unit,
    onUpdateAudio: (String, (AudioTrackItem) -> AudioTrackItem) -> Unit,
    onDeleteAudio: (String) -> Unit,
    onAddText: (String, TextStylePreset, TextAnimationPreset) -> Unit,
    onUpdateText: (String, (TextOverlayItem) -> TextOverlayItem) -> Unit,
    onDeleteText: (String) -> Unit,
    onAddSticker: (String, String) -> Unit,
    onUpdateSticker: (String, (StickerOverlayItem) -> StickerOverlayItem) -> Unit,
    onDeleteSticker: (String) -> Unit,
    onSetAspectRatio: (AspectRatioPreset) -> Unit,
    onSetResolution: (ExportResolution) -> Unit,
    onSetFps: (Int) -> Unit,
    onSetCanvasBg: (Long) -> Unit,
    onOpenAiSheet: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Contextual Panel for the selected tab
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            when (activeTab) {
                EditorToolTab.EDIT -> EditClipPanel(
                    clip = selectedClip,
                    onSplit = onSplitClip,
                    onDuplicate = onDuplicateClip,
                    onDelete = onDeleteClip,
                    onMove = onMoveClip,
                    onUpdateClip = onUpdateClip
                )
                EditorToolTab.AUDIO -> AudioPanel(
                    clip = selectedClip,
                    selectedAudio = selectedAudio,
                    allAudio = project.audioTracks,
                    onImportAudioClick = onImportAudioClick,
                    onUpdateClip = onUpdateClip,
                    onUpdateAudio = onUpdateAudio,
                    onDeleteAudio = onDeleteAudio
                )
                EditorToolTab.TEXT -> TextPanel(
                    selectedText = selectedText,
                    onAddText = onAddText,
                    onUpdateText = onUpdateText,
                    onDeleteText = onDeleteText,
                    onOpenAutoCaptions = { onOpenAiSheet(0) }
                )
                EditorToolTab.STICKERS -> StickersPanel(
                    selectedSticker = selectedSticker,
                    onAddSticker = onAddSticker,
                    onUpdateSticker = onUpdateSticker,
                    onDeleteSticker = onDeleteSticker,
                    onOpenAiSticker = { onOpenAiSheet(3) }
                )
                EditorToolTab.FILTERS -> FiltersPanel(
                    clip = selectedClip,
                    onUpdateClip = onUpdateClip,
                    onApplyFilterAll = onApplyFilterAll
                )
                EditorToolTab.EFFECTS -> EffectsPanel(
                    clip = selectedClip,
                    onUpdateClip = onUpdateClip
                )
                EditorToolTab.CANVAS -> CanvasPanel(
                    project = project,
                    onSetAspectRatio = onSetAspectRatio,
                    onSetResolution = onSetResolution,
                    onSetFps = onSetFps,
                    onSetCanvasBg = onSetCanvasBg
                )
                EditorToolTab.AI -> AiLauncherPanel(
                    onOpenAiTab = onOpenAiSheet
                )
            }
        }

        // Category Tab Bar
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .background(MaterialTheme.colorScheme.background)
                .border(1.dp, StudioCardBorder),
            contentPadding = PaddingValues(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(EditorToolTab.entries) { tab ->
                val isSelected = tab == activeTab
                val icon = when (tab) {
                    EditorToolTab.EDIT -> Icons.Filled.ContentCut
                    EditorToolTab.AUDIO -> Icons.Filled.MusicNote
                    EditorToolTab.TEXT -> Icons.Filled.Title
                    EditorToolTab.STICKERS -> Icons.Filled.EmojiEmotions
                    EditorToolTab.FILTERS -> Icons.Filled.FilterVintage
                    EditorToolTab.EFFECTS -> Icons.Filled.MovieFilter
                    EditorToolTab.CANVAS -> Icons.Filled.AspectRatio
                    EditorToolTab.AI -> Icons.Filled.AutoAwesome
                }
                Column(
                    modifier = Modifier
                        .height(54.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) StudioElevated else Color.Transparent)
                        .clickable {
                            if (tab == EditorToolTab.AI) {
                                onSelectTab(tab)
                            } else {
                                onSelectTab(tab)
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("tool_tab_${tab.name}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = tab.title,
                        tint = when {
                            tab == EditorToolTab.AI -> CoralMagenta
                            isSelected -> ElectricCyan
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun EditClipPanel(
    clip: VideoClip?,
    onSplit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onMove: (Int) -> Unit,
    onUpdateClip: ((VideoClip) -> VideoClip) -> Unit
) {
    if (clip == null) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                text = "Selecciona o agrega un clip en la linea de tiempo.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                ToolActionPill(Icons.Filled.ContentCut, "Dividir", "tool_split", onClick = onSplit)
            }
            item {
                ToolActionPill(Icons.Filled.RotateRight, "Rotar 90°", "tool_rotate") {
                    onUpdateClip { it.copy(rotationDegrees = (it.rotationDegrees + 90f) % 360f) }
                }
            }
            item {
                ToolActionPill(Icons.Filled.Flip, "Voltear", "tool_flip", active = clip.flipHorizontal) {
                    onUpdateClip { it.copy(flipHorizontal = !it.flipHorizontal) }
                }
            }
            item {
                ToolActionPill(Icons.Filled.ContentCopy, "Duplicar", "tool_duplicate", onClick = onDuplicate)
            }
            item {
                ToolActionPill(Icons.AutoMirrored.Filled.ArrowBack, "Mover Izq", "tool_move_left") { onMove(-1) }
            }
            item {
                ToolActionPill(Icons.AutoMirrored.Filled.ArrowForward, "Mover Der", "tool_move_right") { onMove(1) }
            }
            item {
                ToolActionPill(Icons.Filled.Delete, "Eliminar", "tool_delete", tint = CoralMagenta, onClick = onDelete)
            }
        }

        // Trim Range Slider
        val maxDur = clip.originalDurationMs.coerceAtLeast(1000L).toFloat()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Recorte: ${String.format("%.1f", clip.trimStartMs / 1000f)}s - ${String.format("%.1f", clip.trimEndMs / 1000f)}s",
                style = MaterialTheme.typography.labelMedium,
                color = ElectricCyan
            )
            Text(
                text = "Zoom: ${String.format("%.1f", clip.scaleFactor)}x",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        RangeSlider(
            value = clip.trimStartMs.toFloat().coerceIn(0f, maxDur - 300f)..clip.trimEndMs.toFloat().coerceIn(300f, maxDur),
            onValueChange = { range ->
                val s = range.start.toLong().coerceAtLeast(0L)
                val e = range.endInclusive.toLong().coerceAtLeast(s + 300L)
                onUpdateClip { it.copy(trimStartMs = s, trimEndMs = e) }
            },
            valueRange = 0f..maxDur,
            colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan)
        )

        // Speed Curves & Manual Speed
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Speed, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
            Text("Velocidad ${String.format("%.2f", clip.speed)}x", style = MaterialTheme.typography.labelMedium)
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(SpeedCurvePreset.entries) { curve ->
                FilterChip(
                    selected = clip.speedCurve == curve,
                    onClick = { onUpdateClip { it.copy(speedCurve = curve, speed = curve.speedMultiplier) } },
                    label = { Text("${curve.displayName} (${curve.speedMultiplier}x)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricCyan,
                        selectedLabelColor = Color(0xFF061318)
                    )
                )
            }
        }
        Slider(
            value = clip.scaleFactor,
            onValueChange = { s -> onUpdateClip { it.copy(scaleFactor = s) } },
            valueRange = 1.0f..2.2f,
            colors = SliderDefaults.colors(thumbColor = CoralMagenta, activeTrackColor = CoralMagenta)
        )
    }
}

@Composable
private fun AudioPanel(
    clip: VideoClip?,
    selectedAudio: AudioTrackItem?,
    allAudio: List<AudioTrackItem>,
    onImportAudioClick: () -> Unit,
    onUpdateClip: ((VideoClip) -> VideoClip) -> Unit,
    onUpdateAudio: (String, (AudioTrackItem) -> AudioTrackItem) -> Unit,
    onDeleteAudio: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onImportAudioClick,
                colors = ButtonDefaults.buttonColors(containerColor = MintGreen, contentColor = Color(0xFF061318)),
                modifier = Modifier.height(40.dp).testTag("import_audio_button")
            ) {
                Icon(Icons.Filled.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Importar Audio", fontWeight = FontWeight.Bold)
            }

            if (clip != null) {
                ToolActionPill(
                    icon = if (clip.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    label = if (clip.isMuted) "Activar Audio" else "Silenciar Clip",
                    tag = "toggle_mute_clip",
                    active = clip.isMuted
                ) {
                    onUpdateClip { it.copy(isMuted = !it.isMuted) }
                }
            }
        }

        if (clip != null) {
            Text(
                text = "Volumen Clip: ${(clip.volume * 100).toInt()}% • Efecto de Voz",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Slider(
                value = clip.volume,
                onValueChange = { v -> onUpdateClip { it.copy(volume = v, isMuted = false) } },
                valueRange = 0f..2.0f,
                colors = SliderDefaults.colors(thumbColor = MintGreen, activeTrackColor = MintGreen)
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(VoiceEffectPreset.entries) { voice ->
                    FilterChip(
                        selected = clip.voiceEffect == voice,
                        onClick = { onUpdateClip { it.copy(voiceEffect = voice) } },
                        label = { Text(voice.displayName) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MintGreen,
                            selectedLabelColor = Color(0xFF061318)
                        )
                    )
                }
            }
        }

        val activeAudio = selectedAudio ?: allAudio.firstOrNull()
        if (activeAudio != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Musica: ${activeAudio.title} (${(activeAudio.volume * 100).toInt()}%)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MintGreen
                )
                Text(
                    text = "Quitar",
                    style = MaterialTheme.typography.labelMedium,
                    color = CoralMagenta,
                    modifier = Modifier.clickable { onDeleteAudio(activeAudio.id) }.padding(4.dp)
                )
            }
            Slider(
                value = activeAudio.volume,
                onValueChange = { v -> onUpdateAudio(activeAudio.id) { it.copy(volume = v) } },
                valueRange = 0f..1.5f
            )
        }
    }
}

@Composable
private fun TextPanel(
    selectedText: TextOverlayItem?,
    onAddText: (String, TextStylePreset, TextAnimationPreset) -> Unit,
    onUpdateText: (String, (TextOverlayItem) -> TextOverlayItem) -> Unit,
    onDeleteText: (String) -> Unit,
    onOpenAutoCaptions: () -> Unit
) {
    var draftText by remember(selectedText?.id) { mutableStateOf(selectedText?.text ?: "") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = draftText,
                onValueChange = {
                    draftText = it
                    if (selectedText != null) {
                        onUpdateText(selectedText.id) { item -> item.copy(text = it) }
                    }
                },
                placeholder = { Text("Escribe titulo o subtitulo...") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("text_overlay_input")
            )
            Button(
                onClick = {
                    if (draftText.isNotBlank()) {
                        onAddText(draftText.trim(), TextStylePreset.KARAOKE_BOX, TextAnimationPreset.POP)
                        draftText = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = Color(0xFF061318)),
                modifier = Modifier.height(48.dp).testTag("add_text_button")
            ) {
                Text("Agregar", fontWeight = FontWeight.Bold)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onOpenAutoCaptions,
                colors = ButtonDefaults.buttonColors(containerColor = VioletGlow, contentColor = Color.White),
                modifier = Modifier.height(38.dp).testTag("open_ai_captions_button")
            ) {
                Icon(Icons.Filled.ClosedCaption, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Subtitulos IA")
            }
            if (selectedText != null) {
                ToolActionPill(Icons.Filled.Delete, "Borrar Texto", "delete_text_button", tint = CoralMagenta) {
                    onDeleteText(selectedText.id)
                }
            }
        }

        if (selectedText != null) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(TextStylePreset.entries) { style ->
                    FilterChip(
                        selected = selectedText.stylePreset == style,
                        onClick = { onUpdateText(selectedText.id) { it.copy(stylePreset = style) } },
                        label = { Text(style.displayName) }
                    )
                }
            }
            Text("Posicion Vertical & Tamano", style = MaterialTheme.typography.labelMedium)
            Slider(
                value = selectedText.yNorm,
                onValueChange = { y -> onUpdateText(selectedText.id) { it.copy(yNorm = y) } },
                valueRange = 0.12f..0.88f
            )
        }
    }
}

@Composable
private fun StickersPanel(
    selectedSticker: StickerOverlayItem?,
    onAddSticker: (String, String) -> Unit,
    onUpdateSticker: (String, (StickerOverlayItem) -> StickerOverlayItem) -> Unit,
    onDeleteSticker: (String) -> Unit,
    onOpenAiSticker: () -> Unit
) {
    val emojis = listOf(
        "🔥" to "Fuego", "⚡" to "Rayo", "✨" to "Brillo", "🎬" to "Claqueta",
        "💯" to "100%", "🚀" to "Cohete", "❤️" to "Corazon", "🎯" to "Diana",
        "👑" to "Corona", "💥" to "Boom", "🎵" to "Nota", "⭐" to "Estrella"
    )
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = onOpenAiSticker,
                colors = ButtonDefaults.buttonColors(containerColor = CoralMagenta, contentColor = Color.White),
                modifier = Modifier.height(38.dp).testTag("generate_ai_sticker_btn")
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Crear Sticker IA")
            }
            if (selectedSticker != null) {
                ToolActionPill(Icons.Filled.Delete, "Borrar", "delete_sticker_btn", tint = CoralMagenta) {
                    onDeleteSticker(selectedSticker.id)
                }
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(emojis) { (glyph, label) ->
                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onAddSticker(label, glyph) },
                    color = StudioElevated,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(text = glyph, fontSize = 24.sp)
                    }
                }
            }
        }

        if (selectedSticker != null) {
            Text("Escala & Posicion Y", style = MaterialTheme.typography.labelMedium, color = AmberGold)
            Slider(
                value = selectedSticker.scale,
                onValueChange = { s -> onUpdateSticker(selectedSticker.id) { it.copy(scale = s) } },
                valueRange = 0.5f..2.4f
            )
        }
    }
}

@Composable
private fun FiltersPanel(
    clip: VideoClip?,
    onUpdateClip: ((VideoClip) -> VideoClip) -> Unit,
    onApplyFilterAll: (FilterPreset) -> Unit
) {
    if (clip == null) return
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Filtros de Color", style = MaterialTheme.typography.labelLarge)
            Text(
                text = "Aplicar a todos",
                style = MaterialTheme.typography.labelMedium,
                color = ElectricCyan,
                modifier = Modifier.clickable { onApplyFilterAll(clip.filterPreset) }.padding(4.dp)
            )
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(FilterPreset.entries) { filter ->
                FilterChip(
                    selected = clip.filterPreset == filter,
                    onClick = { onUpdateClip { it.copy(filterPreset = filter) } },
                    label = { Text(filter.displayName) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricCyan,
                        selectedLabelColor = Color(0xFF061318)
                    )
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Filled.Tune, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
            Text("Brillo / Contraste / Saturacion", style = MaterialTheme.typography.labelMedium)
        }
        val adj = clip.adjustments
        AdjustmentSlider("Brillo", adj.brightness, -0.4f..0.4f) { v ->
            onUpdateClip { it.copy(adjustments = adj.copy(brightness = v)) }
        }
        AdjustmentSlider("Contraste", adj.contrast, -0.4f..0.4f) { v ->
            onUpdateClip { it.copy(adjustments = adj.copy(contrast = v)) }
        }
        AdjustmentSlider("Saturacion", adj.saturation, -0.8f..0.8f) { v ->
            onUpdateClip { it.copy(adjustments = adj.copy(saturation = v)) }
        }
    }
}

@Composable
private fun AdjustmentSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(74.dp))
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.weight(1f).height(26.dp)
        )
    }
}

@Composable
private fun EffectsPanel(
    clip: VideoClip?,
    onUpdateClip: ((VideoClip) -> VideoClip) -> Unit
) {
    if (clip == null) return
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Efectos de Movimiento", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(VideoEffectPreset.entries) { eff ->
                FilterChip(
                    selected = clip.effectPreset == eff,
                    onClick = { onUpdateClip { it.copy(effectPreset = eff) } },
                    label = { Text(eff.displayName) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CoralMagenta,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }
        Text("Transicion al Siguiente Clip", style = MaterialTheme.typography.labelLarge, color = AmberGold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(TransitionPreset.entries) { tr ->
                FilterChip(
                    selected = clip.transitionToNext == tr,
                    onClick = { onUpdateClip { it.copy(transitionToNext = tr) } },
                    label = { Text(tr.displayName) }
                )
            }
        }
    }
}

@Composable
private fun CanvasPanel(
    project: VideoProject,
    onSetAspectRatio: (AspectRatioPreset) -> Unit,
    onSetResolution: (ExportResolution) -> Unit,
    onSetFps: (Int) -> Unit,
    onSetCanvasBg: (Long) -> Unit
) {
    val bgColors = listOf(0xFF0B0D12, 0xFF000000, 0xFF1A1025, 0xFF0D2129, 0xFFFFFFFF)
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Relacion de Aspecto", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(AspectRatioPreset.entries) { ratio ->
                FilterChip(
                    selected = project.aspectRatio == ratio,
                    onClick = { onSetAspectRatio(ratio) },
                    label = { Text(ratio.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricCyan,
                        selectedLabelColor = Color(0xFF061318)
                    )
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Calidad:", style = MaterialTheme.typography.labelMedium)
            ExportResolution.entries.forEach { res ->
                FilterChip(
                    selected = project.exportResolution == res,
                    onClick = { onSetResolution(res) },
                    label = { Text(res.label) }
                )
            }
            FilterChip(
                selected = project.exportFps == 60,
                onClick = { onSetFps(if (project.exportFps == 60) 30 else 60) },
                label = { Text("${project.exportFps}fps") }
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Fondo:", style = MaterialTheme.typography.labelMedium)
            bgColors.forEach { hex ->
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(hex))
                        .border(
                            width = if (project.canvasBgHex == hex) 2.dp else 1.dp,
                            color = if (project.canvasBgHex == hex) ElectricCyan else StudioCardBorder,
                            shape = CircleShape
                        )
                        .clickable { onSetCanvasBg(hex) }
                )
            }
        }
    }
}

@Composable
private fun AiLauncherPanel(onOpenAiTab: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Suite Inteligente Gemini",
            style = MaterialTheme.typography.titleMedium,
            color = ElectricCyan
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                ToolActionPill(Icons.Filled.ClosedCaption, "Subtitulos IA", "panel_ai_captions", active = true) { onOpenAiTab(0) }
            }
            item {
                ToolActionPill(Icons.Filled.AutoAwesome, "Director Escenas", "panel_ai_director", tint = VioletGlow) { onOpenAiTab(1) }
            }
            item {
                ToolActionPill(Icons.Filled.Title, "Guion Viral", "panel_ai_script", tint = CoralMagenta) { onOpenAiTab(2) }
            }
            item {
                ToolActionPill(Icons.Filled.EmojiEmotions, "Imagen/Sticker IA", "panel_ai_image", tint = AmberGold) { onOpenAiTab(3) }
            }
            item {
                ToolActionPill(Icons.Filled.AutoAwesome, "Copiloto Chat", "panel_ai_chat") { onOpenAiTab(4) }
            }
        }
    }
}

@Composable
private fun ToolActionPill(
    icon: ImageVector,
    label: String,
    tag: String,
    active: Boolean = false,
    tint: Color = ElectricCyan,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .border(
                width = 1.dp,
                color = if (active) tint else StudioCardBorder,
                shape = RoundedCornerShape(12.dp)
            )
            .testTag(tag),
        color = if (active) tint.copy(alpha = 0.18f) else StudioElevated,
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White)
        }
    }
}
