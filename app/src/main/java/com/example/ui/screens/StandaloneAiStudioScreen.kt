package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.AiStudioSheet
import com.example.ui.theme.ElectricCyan
import com.example.viewmodel.CineCutViewModel

@Composable
fun StandaloneAiStudioScreen(
    viewModel: CineCutViewModel,
    initialTab: Int,
    onBack: () -> Unit,
    onOpenEditorWithAiAsset: () -> Unit
) {
    val project by viewModel.currentProject.collectAsStateWithLifecycle()
    val captionsState by viewModel.captionsState.collectAsStateWithLifecycle()
    val sceneState by viewModel.sceneAnalysisState.collectAsStateWithLifecycle()
    val scriptState by viewModel.scriptState.collectAsStateWithLifecycle()
    val aiImageState by viewModel.aiImageState.collectAsStateWithLifecycle()
    val copilotMessages by viewModel.copilotMessages.collectAsStateWithLifecycle()
    val isCopilotStreaming by viewModel.isCopilotStreaming.collectAsStateWithLifecycle()

    BackHandler { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp).testTag("ai_hub_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
            }
            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(20.dp))
            Text(
                text = "Estudio IA Gemini",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        Box(modifier = Modifier.fillMaxSize()) {
            AiStudioSheet(
                initialTab = initialTab,
                hasClips = project.clips.isNotEmpty(),
                captionsState = captionsState,
                sceneState = sceneState,
                scriptState = scriptState,
                imageState = aiImageState,
                copilotMessages = copilotMessages,
                isCopilotStreaming = isCopilotStreaming,
                onDismiss = onBack,
                onGenerateCaptions = { viewModel.generateAutoCaptions(it) },
                onApplyCaptions = {
                    viewModel.applyCaptionsToTimeline(it)
                    onOpenEditorWithAiAsset()
                },
                onAnalyzeScenes = { viewModel.analyzeCurrentVideoWithAi() },
                onApplySceneSuggestion = {
                    viewModel.applySceneSuggestion(it)
                    onOpenEditorWithAiAsset()
                },
                onGenerateScript = { topic, style -> viewModel.generateViralScript(topic, style) },
                onApplyScript = {
                    viewModel.applyScriptAsOverlays(it)
                    onOpenEditorWithAiAsset()
                },
                onGenerateAiImage = { prompt, asSticker -> viewModel.generateAiImageAsset(prompt, asSticker) },
                onInsertAiAsset = { uri: Uri, asSticker: Boolean, label: String ->
                    viewModel.insertAiAssetIntoTimeline(uri, asSticker, label)
                    onOpenEditorWithAiAsset()
                },
                onSendCopilot = { viewModel.sendCopilotMessage(it) }
            )
        }
    }
}
