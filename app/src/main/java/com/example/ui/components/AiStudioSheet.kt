package com.example.ui.components

import android.graphics.Bitmap
import android.net.Uri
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AiCaptionSegment
import com.example.data.AiSceneSuggestion
import com.example.data.AiScriptResult
import com.example.ui.screens.formatDurationMs
import com.example.ui.theme.CoralMagenta
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MintGreen
import com.example.ui.theme.StudioCardBorder
import com.example.ui.theme.StudioElevated
import com.example.ui.theme.VioletGlow
import com.example.viewmodel.AiTaskState
import com.example.viewmodel.CopilotMessage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiStudioSheet(
    initialTab: Int,
    hasClips: Boolean,
    captionsState: AiTaskState<List<AiCaptionSegment>>,
    sceneState: AiTaskState<AiSceneSuggestion>,
    scriptState: AiTaskState<AiScriptResult>,
    imageState: AiTaskState<Pair<Bitmap, Uri>>,
    copilotMessages: List<CopilotMessage>,
    isCopilotStreaming: Boolean,
    onDismiss: () -> Unit,
    onGenerateCaptions: (String) -> Unit,
    onApplyCaptions: (List<AiCaptionSegment>) -> Unit,
    onAnalyzeScenes: () -> Unit,
    onApplySceneSuggestion: (AiSceneSuggestion) -> Unit,
    onGenerateScript: (String, String) -> Unit,
    onApplyScript: (AiScriptResult) -> Unit,
    onGenerateAiImage: (String, Boolean) -> Unit,
    onInsertAiAsset: (Uri, Boolean, String) -> Unit,
    onSendCopilot: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 4)) }
    val tabs = listOf("Subtitulos", "Director IA", "Guion", "Imagen IA", "Copiloto")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 420.dp, max = 640.dp)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = ElectricCyan)
                    Text("Estudio IA CromoPro", style = MaterialTheme.typography.titleLarge)
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Cerrar")
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(tabs) { idx, label ->
                    FilterChip(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricCyan,
                            selectedLabelColor = Color(0xFF061318)
                        ),
                        modifier = Modifier.testTag("ai_sheet_tab_$idx")
                    )
                }
            }

            when (selectedTab) {
                0 -> AutoCaptionsTab(
                    state = captionsState,
                    onGenerate = onGenerateCaptions,
                    onApply = {
                        onApplyCaptions(it)
                        onDismiss()
                    }
                )
                1 -> SceneDirectorTab(
                    hasClips = hasClips,
                    state = sceneState,
                    onAnalyze = onAnalyzeScenes,
                    onApply = {
                        onApplySceneSuggestion(it)
                        onDismiss()
                    }
                )
                2 -> ScriptTab(
                    state = scriptState,
                    onGenerate = onGenerateScript,
                    onApply = {
                        onApplyScript(it)
                        onDismiss()
                    }
                )
                3 -> AiImageTab(
                    state = imageState,
                    onGenerate = onGenerateAiImage,
                    onInsert = { uri, asSticker, label ->
                        onInsertAiAsset(uri, asSticker, label)
                        onDismiss()
                    }
                )
                4 -> CopilotChatTab(
                    messages = copilotMessages,
                    isStreaming = isCopilotStreaming,
                    onSend = onSendCopilot
                )
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun AutoCaptionsTab(
    state: AiTaskState<List<AiCaptionSegment>>,
    onGenerate: (String) -> Unit,
    onApply: (List<AiCaptionSegment>) -> Unit
) {
    var contextInput by remember { mutableStateOf("") }
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Genera subtitulos dinamicos sincronizados con la duracion y escenas de tu video.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = contextInput,
            onValueChange = { contextInput = it },
            label = { Text("Tema, idioma o guion hablado (opcional)") },
            placeholder = { Text("Ej: Tutorial rapido en espanol energetico") },
            modifier = Modifier.fillMaxWidth().testTag("ai_captions_input")
        )
        Button(
            onClick = { onGenerate(contextInput) },
            enabled = state !is AiTaskState.Loading,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ai_captions_generate"),
            colors = ButtonDefaults.buttonColors(containerColor = VioletGlow, contentColor = Color.White)
        ) {
            Text("Generar Subtitulos IA", fontWeight = FontWeight.Bold)
        }

        when (state) {
            is AiTaskState.Loading -> LoadingRow("Analizando fotogramas y sincronizando subtitulos...")
            is AiTaskState.Error -> ErrorBanner(state.message)
            is AiTaskState.Success -> {
                Button(
                    onClick = { onApply(state.data) },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ai_captions_apply"),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = Color(0xFF061318))
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Insertar ${state.data.size} subtitulos al Timeline", fontWeight = FontWeight.Bold)
                }
                state.data.forEach { seg ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = StudioElevated),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${formatDurationMs(seg.startMs)} - ${formatDurationMs(seg.endMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan
                            )
                            Text(text = seg.text, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            AiTaskState.Idle -> Unit
        }
    }
}

@Composable
private fun SceneDirectorTab(
    hasClips: Boolean,
    state: AiTaskState<AiSceneSuggestion>,
    onAnalyze: () -> Unit,
    onApply: (AiSceneSuggestion) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Gemini analiza fotogramas reales de tu video y recomienda filtro, efecto, ritmo y hook viral.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(
            onClick = onAnalyze,
            enabled = hasClips && state !is AiTaskState.Loading,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ai_director_analyze"),
            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = Color(0xFF061318))
        ) {
            Text(
                text = if (hasClips) "Analizar Escenas con Gemini" else "Agrega un clip primero",
                fontWeight = FontWeight.Bold
            )
        }

        when (state) {
            is AiTaskState.Loading -> LoadingRow("Inspeccionando composicion, color y ritmo...")
            is AiTaskState.Error -> ErrorBanner(state.message)
            is AiTaskState.Success -> {
                val s = state.data
                Card(
                    colors = CardDefaults.cardColors(containerColor = StudioElevated),
                    modifier = Modifier.fillMaxWidth().border(1.dp, StudioCardBorder, RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(s.viralTitle, style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                        Text("Hook: \"${s.recommendedHook}\"", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                        Text(
                            "Filtro: ${s.suggestedFilter} • Efecto: ${s.suggestedEffect} • Ritmo: ${s.suggestedPacing}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MintGreen
                        )
                        Text("Musica ideal: ${s.musicMood}", style = MaterialTheme.typography.labelMedium, color = CoralMagenta)
                        s.editingTips.forEach { tip ->
                            Text("• $tip", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                if (hasClips) {
                    Button(
                        onClick = { onApply(s) },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ai_director_apply"),
                        colors = ButtonDefaults.buttonColors(containerColor = CoralMagenta, contentColor = Color.White)
                    ) {
                        Text("Aplicar Estilo y Hook al Proyecto", fontWeight = FontWeight.Bold)
                    }
                }
            }
            AiTaskState.Idle -> Unit
        }
    }
}

@Composable
private fun ScriptTab(
    state: AiTaskState<AiScriptResult>,
    onGenerate: (String, String) -> Unit,
    onApply: (AiScriptResult) -> Unit
) {
    var topic by remember { mutableStateOf("") }
    var style by remember { mutableStateOf("TikTok / Reels") }
    val styles = listOf("TikTok / Reels", "Educativo", "Storytelling", "Producto")

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = topic,
            onValueChange = { topic = it },
            label = { Text("Sobre que trata tu video?") },
            placeholder = { Text("Ej: 3 trucos para grabar mejor de noche") },
            modifier = Modifier.fillMaxWidth().testTag("ai_script_topic")
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(styles) { s ->
                FilterChip(
                    selected = style == s,
                    onClick = { style = s },
                    label = { Text(s) }
                )
            }
        }
        Button(
            onClick = { if (topic.isNotBlank()) onGenerate(topic.trim(), style) },
            enabled = topic.isNotBlank() && state !is AiTaskState.Loading,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ai_script_generate"),
            colors = ButtonDefaults.buttonColors(containerColor = CoralMagenta, contentColor = Color.White)
        ) {
            Text("Generar Guion Viral", fontWeight = FontWeight.Bold)
        }

        when (state) {
            is AiTaskState.Loading -> LoadingRow("Escribiendo hook de retencion y guion...")
            is AiTaskState.Error -> ErrorBanner(state.message)
            is AiTaskState.Success -> {
                val res = state.data
                Card(
                    colors = CardDefaults.cardColors(containerColor = StudioElevated),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("HOOK: ${res.hook}", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                        res.bodyLines.forEachIndexed { idx, line ->
                            Text("${idx + 1}. $line", style = MaterialTheme.typography.bodyMedium)
                        }
                        Text("CTA: ${res.callToAction}", style = MaterialTheme.typography.labelLarge, color = MintGreen)
                    }
                }
                Button(
                    onClick = { onApply(res) },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ai_script_apply"),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = Color(0xFF061318))
                ) {
                    Text("Convertir Guion en Textos del Timeline", fontWeight = FontWeight.Bold)
                }
            }
            AiTaskState.Idle -> Unit
        }
    }
}

@Composable
private fun AiImageTab(
    state: AiTaskState<Pair<Bitmap, Uri>>,
    onGenerate: (String, Boolean) -> Unit,
    onInsert: (Uri, Boolean, String) -> Unit
) {
    var prompt by remember { mutableStateOf("") }
    var asSticker by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            label = { Text("Describe la portada, fondo B-Roll o sticker") },
            placeholder = { Text("Ej: Astronauta neon flotando sobre ciudad futurista") },
            modifier = Modifier.fillMaxWidth().testTag("ai_image_prompt")
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !asSticker,
                onClick = { asSticker = false },
                label = { Text("Portada / Clip B-Roll") }
            )
            FilterChip(
                selected = asSticker,
                onClick = { asSticker = true },
                label = { Text("Sticker Superpuesto") }
            )
        }
        Button(
            onClick = { if (prompt.isNotBlank()) onGenerate(prompt.trim(), asSticker) },
            enabled = prompt.isNotBlank() && state !is AiTaskState.Loading,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ai_image_generate"),
            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = Color(0xFF061318))
        ) {
            Text("Generar con Gemini Nano Banana 2.1", fontWeight = FontWeight.Bold)
        }

        when (state) {
            is AiTaskState.Loading -> LoadingRow("Sintetizando imagen IA (puede tardar 30-60s)...")
            is AiTaskState.Error -> ErrorBanner(state.message)
            is AiTaskState.Success -> {
                val (bmp, uri) = state.data
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Imagen generada con IA",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(14.dp)),
                    contentScale = ContentScale.Crop
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onInsert(uri, false, prompt) },
                        modifier = Modifier.weight(1f).height(44.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = Color(0xFF061318))
                    ) {
                        Text("Insertar Clip", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { onInsert(uri, true, prompt) },
                        modifier = Modifier.weight(1f).height(44.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CoralMagenta, contentColor = Color.White)
                    ) {
                        Text("Insertar Sticker", fontWeight = FontWeight.Bold)
                    }
                }
            }
            AiTaskState.Idle -> Unit
        }
    }
}

@Composable
private fun CopilotChatTab(
    messages: List<CopilotMessage>,
    isStreaming: Boolean,
    onSend: (String) -> Unit
) {
    var input by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxWidth().height(380.dp)) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                val bg = if (msg.isUser) ElectricCyan else StudioElevated
                val fg = if (msg.isUser) Color(0xFF061318) else Color.White
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = if (msg.isUser) Alignment.CenterEnd else Alignment.CenterStart
                ) {
                    Surface(
                        color = bg,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = msg.text.ifBlank { "..." },
                            color = fg,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Pregunta sobre transiciones, ritmo...") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("copilot_input")
            )
            IconButton(
                onClick = {
                    val q = input.trim()
                    if (q.isNotEmpty() && !isStreaming) {
                        onSend(q)
                        input = ""
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ElectricCyan)
                    .testTag("copilot_send")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar", tint = Color(0xFF061318))
            }
        }
    }
}

@Composable
private fun LoadingRow(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioElevated)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = ElectricCyan, strokeWidth = 2.5.dp)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.error, RoundedCornerShape(12.dp))
    ) {
        Text(
            text = message,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(12.dp)
        )
    }
}
