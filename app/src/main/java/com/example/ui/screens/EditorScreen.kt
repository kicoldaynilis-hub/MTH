package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.EditorToolTab
import com.example.data.TransitionPreset
import com.example.media.MediaEngine
import com.example.ui.components.AiStudioSheet
import com.example.ui.components.EditorBottomDock
import com.example.ui.components.MultiTrackTimeline
import com.example.ui.components.VideoPreviewStage
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MintGreen
import com.example.ui.theme.StudioElevated
import com.example.viewmodel.CineCutViewModel
import com.example.viewmodel.ExportUiState

@Composable
fun EditorScreen(
    viewModel: CineCutViewModel,
    initialAiSheetOpen: Boolean = false,
    initialAiSheetTab: Int = 0,
    onBackToStudio: () -> Unit
) {
    val context = LocalContext.current
    val project by viewModel.currentProject.collectAsStateWithLifecycle()
    val selectedClipId by viewModel.selectedClipId.collectAsStateWithLifecycle()
    val selectedTextId by viewModel.selectedTextId.collectAsStateWithLifecycle()
    val selectedStickerId by viewModel.selectedStickerId.collectAsStateWithLifecycle()
    val selectedAudioId by viewModel.selectedAudioId.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeToolTab.collectAsStateWithLifecycle()
    val playheadMs by viewModel.playheadMs.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val clipThumbnails by viewModel.clipThumbnails.collectAsStateWithLifecycle()
    val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by viewModel.canRedo.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()

    val captionsState by viewModel.captionsState.collectAsStateWithLifecycle()
    val sceneState by viewModel.sceneAnalysisState.collectAsStateWithLifecycle()
    val scriptState by viewModel.scriptState.collectAsStateWithLifecycle()
    val aiImageState by viewModel.aiImageState.collectAsStateWithLifecycle()
    val copilotMessages by viewModel.copilotMessages.collectAsStateWithLifecycle()
    val isCopilotStreaming by viewModel.isCopilotStreaming.collectAsStateWithLifecycle()

    var showAiSheet by remember { mutableStateOf(initialAiSheetOpen) }
    var aiSheetTab by remember { mutableIntStateOf(initialAiSheetTab) }
    var isFullscreen by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }

    BackHandler {
        if (isFullscreen) {
            isFullscreen = false
        } else if (showAiSheet) {
            showAiSheet = false
        } else {
            viewModel.setPlaying(false)
            onBackToStudio()
        }
    }

    val addClipsPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.addMediaClips(uris)
    }

    val addAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.addAudioTrack(uri)
    }

    val selectedClip = remember(project.clips, selectedClipId) {
        project.clips.firstOrNull { it.id == selectedClipId } ?: project.clips.firstOrNull()
    }
    val selectedText = remember(project.textOverlays, selectedTextId) {
        project.textOverlays.firstOrNull { it.id == selectedTextId }
    }
    val selectedSticker = remember(project.stickers, selectedStickerId) {
        project.stickers.firstOrNull { it.id == selectedStickerId }
    }
    val selectedAudio = remember(project.audioTracks, selectedAudioId) {
        project.audioTracks.firstOrNull { it.id == selectedAudioId }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        // Editor Top Bar
        if (!isFullscreen) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = {
                            viewModel.setPlaying(false)
                            onBackToStudio()
                        },
                        modifier = Modifier.size(48.dp).testTag("editor_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = Color.White
                        )
                    }
                    Text(
                        text = project.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clickable { showRenameDialog = true }
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                            .testTag("editor_title_button")
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = StudioElevated,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { viewModel.selectToolTab(EditorToolTab.CANVAS) }
                    ) {
                        Text(
                            text = "${project.exportResolution.label} • ${project.aspectRatio.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }

                    Button(
                        onClick = {
                            viewModel.setPlaying(false)
                            viewModel.startVideoExport()
                        },
                        enabled = project.clips.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricCyan,
                            contentColor = Color(0xFF061318)
                        ),
                        modifier = Modifier.height(38.dp).testTag("export_video_button")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Exportar", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(onClick = { isFullscreen = false }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Salir pantalla completa", tint = Color.White)
                }
            }
        }

        // Video Stage
        VideoPreviewStage(
            project = project,
            selectedClip = selectedClip,
            playheadMs = playheadMs,
            isPlaying = isPlaying,
            canUndo = canUndo,
            canRedo = canRedo,
            onTogglePlay = { viewModel.setPlaying(!isPlaying) },
            onSeekMs = { viewModel.setPlayhead(it) },
            onPlaybackTick = { viewModel.setPlayhead(it) },
            onPlaybackEnded = {
                viewModel.setPlaying(false)
                viewModel.setPlayhead(0L)
            },
            onUndo = { viewModel.undo() },
            onRedo = { viewModel.redo() },
            onSelectText = { viewModel.selectText(it) },
            onSelectSticker = { viewModel.selectSticker(it) },
            onAddMediaClick = {
                addClipsPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                )
            },
            onFullscreenToggle = { isFullscreen = !isFullscreen },
            modifier = Modifier
                .fillMaxWidth()
                .weight(if (isFullscreen) 1f else 0.44f)
        )

        if (!isFullscreen) {
            // Multi-track Timeline
            MultiTrackTimeline(
                project = project,
                clipThumbnails = clipThumbnails,
                selectedClipId = selectedClip?.id,
                selectedTextId = selectedTextId,
                selectedStickerId = selectedStickerId,
                selectedAudioId = selectedAudioId,
                playheadMs = playheadMs,
                isPlaying = isPlaying,
                onSeekMs = {
                    viewModel.setPlaying(false)
                    viewModel.setPlayhead(it)
                },
                onSelectClip = { viewModel.selectClip(it) },
                onSelectText = { viewModel.selectText(it) },
                onSelectSticker = { viewModel.selectSticker(it) },
                onSelectAudio = { viewModel.selectAudio(it) },
                onAddMediaClick = {
                    addClipsPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
                },
                onAddAudioClick = {
                    addAudioPicker.launch(arrayOf("audio/*"))
                },
                onCycleTransition = { clipId ->
                    viewModel.selectClip(clipId)
                    viewModel.updateSelectedClip { clip ->
                        val values = TransitionPreset.entries
                        val nextIdx = (values.indexOf(clip.transitionToNext) + 1) % values.size
                        clip.copy(transitionToNext = values[nextIdx])
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.28f)
            )

            // Bottom CapCut Tool Dock
            EditorBottomDock(
                project = project,
                activeTab = activeTab,
                selectedClip = selectedClip,
                selectedText = selectedText,
                selectedSticker = selectedSticker,
                selectedAudio = selectedAudio,
                onSelectTab = { tab ->
                    viewModel.selectToolTab(tab)
                },
                onSplitClip = { viewModel.splitSelectedClipAtPlayhead() },
                onDuplicateClip = { viewModel.duplicateSelectedClip() },
                onDeleteClip = { viewModel.deleteSelectedClip() },
                onMoveClip = { delta -> viewModel.moveSelectedClip(delta) },
                onUpdateClip = { transform -> viewModel.updateSelectedClip(transform) },
                onApplyFilterAll = { viewModel.applyFilterToAllClips(it) },
                onImportAudioClick = { addAudioPicker.launch(arrayOf("audio/*")) },
                onUpdateAudio = { id, tr -> viewModel.updateAudioTrack(id, tr) },
                onDeleteAudio = { viewModel.deleteAudioTrack(it) },
                onAddText = { txt, style, anim -> viewModel.addTextOverlay(txt, style, anim) },
                onUpdateText = { id, tr -> viewModel.updateTextOverlay(id, tr) },
                onDeleteText = { viewModel.deleteTextOverlay(it) },
                onAddSticker = { label, glyph -> viewModel.addStickerOverlay(label, glyph, false) },
                onUpdateSticker = { id, tr -> viewModel.updateStickerOverlay(id, tr) },
                onDeleteSticker = { viewModel.deleteStickerOverlay(it) },
                onSetAspectRatio = { viewModel.setAspectRatio(it) },
                onSetResolution = { viewModel.setExportResolution(it) },
                onSetFps = { viewModel.setExportFps(it) },
                onSetCanvasBg = { viewModel.setCanvasBgColor(it) },
                onOpenAiSheet = { tabIdx ->
                    aiSheetTab = tabIdx
                    showAiSheet = true
                }
            )
        }
    }

    if (showAiSheet) {
        AiStudioSheet(
            initialTab = aiSheetTab,
            hasClips = project.clips.isNotEmpty(),
            captionsState = captionsState,
            sceneState = sceneState,
            scriptState = scriptState,
            imageState = aiImageState,
            copilotMessages = copilotMessages,
            isCopilotStreaming = isCopilotStreaming,
            onDismiss = { showAiSheet = false },
            onGenerateCaptions = { viewModel.generateAutoCaptions(it) },
            onApplyCaptions = { viewModel.applyCaptionsToTimeline(it) },
            onAnalyzeScenes = { viewModel.analyzeCurrentVideoWithAi() },
            onApplySceneSuggestion = { viewModel.applySceneSuggestion(it) },
            onGenerateScript = { topic, style -> viewModel.generateViralScript(topic, style) },
            onApplyScript = { viewModel.applyScriptAsOverlays(it) },
            onGenerateAiImage = { prompt, asSticker -> viewModel.generateAiImageAsset(prompt, asSticker) },
            onInsertAiAsset = { uri, asSticker, label -> viewModel.insertAiAssetIntoTimeline(uri, asSticker, label) },
            onSendCopilot = { viewModel.sendCopilotMessage(it) }
        )
    }

    if (showRenameDialog) {
        var titleInput by remember(project.title) { mutableStateOf(project.title) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Nombre del Proyecto") },
            text = {
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (titleInput.isNotBlank()) viewModel.updateTitle(titleInput.trim())
                    showRenameDialog = false
                }) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancelar") }
            }
        )
    }

    ExportDialog(
        exportState = exportState,
        onCancelExport = { viewModel.cancelVideoExport() },
        onDismiss = { viewModel.dismissExportDialog() },
        onShareFile = { file ->
            val shareUri = MediaEngine.getShareUri(context, file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, shareUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Compartir video CromoPro"))
        }
    )
}

@Composable
private fun ExportDialog(
    exportState: ExportUiState,
    onCancelExport: () -> Unit,
    onDismiss: () -> Unit,
    onShareFile: (java.io.File) -> Unit
) {
    when (exportState) {
        ExportUiState.Idle -> Unit
        is ExportUiState.Exporting -> {
            AlertDialog(
                onDismissRequest = {},
                title = { Text("Renderizando MP4...") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LinearProgressIndicator(
                            progress = { exportState.progressPercent / 100f },
                            modifier = Modifier.fillMaxWidth(),
                            color = ElectricCyan
                        )
                        Text(
                            text = "${exportState.progressPercent}% completado",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = onCancelExport) { Text("Cancelar") }
                }
            )
        }
        is ExportUiState.Success -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                icon = {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MintGreen, modifier = Modifier.size(36.dp))
                },
                title = { Text("Video Exportado") },
                text = {
                    Text(
                        text = "Tu video MP4 se guardo en Peliculas/CromoPro y esta listo para compartir."
                    )
                },
                confirmButton = {
                    Button(
                        onClick = { onShareFile(exportState.file) },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = Color(0xFF061318))
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Compartir", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) { Text("Listo") }
                }
            )
        }
        is ExportUiState.Error -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Error de Exportacion") },
                text = { Text(exportState.message) },
                confirmButton = {
                    TextButton(onClick = onDismiss) { Text("Entendido") }
                }
            )
        }
    }
}
