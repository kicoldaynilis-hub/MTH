package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Transformer
import com.example.ai.AiVideoRepository
import com.example.data.AiCaptionSegment
import com.example.data.AiSceneSuggestion
import com.example.data.AiScriptResult
import com.example.data.AspectRatioPreset
import com.example.data.AudioTrackItem
import com.example.data.CineCutDatabase
import com.example.data.ColorAdjustments
import com.example.data.EditorToolTab
import com.example.data.ExportResolution
import com.example.data.FilterPreset
import com.example.data.ProjectRepository
import com.example.data.SpeedCurvePreset
import com.example.data.StickerOverlayItem
import com.example.data.TemplatePreset
import com.example.data.TextAnimationPreset
import com.example.data.TextOverlayItem
import com.example.data.TextStylePreset
import com.example.data.TransitionPreset
import com.example.data.VideoClip
import com.example.data.VideoEffectPreset
import com.example.data.VideoProject
import com.example.data.VoiceEffectPreset
import com.example.media.MediaEngine
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

private const val TAG = "CineCutViewModel"

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data class Exporting(val progressPercent: Int) : ExportUiState
    data class Success(val file: File, val galleryUri: Uri?) : ExportUiState
    data class Error(val message: String) : ExportUiState
}

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data object Loading : AiTaskState<Nothing>
    data class Success<T>(val data: T) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}

data class CopilotMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String
)

class CineCutViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application.applicationContext
    private val repository = ProjectRepository(CineCutDatabase.getInstance(context).projectDao())
    private val aiRepository = AiVideoRepository()

    val projects: StateFlow<List<VideoProject>> = repository.projects.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _currentProject = MutableStateFlow(VideoProject())
    val currentProject: StateFlow<VideoProject> = _currentProject.asStateFlow()

    private val _selectedClipId = MutableStateFlow<String?>(null)
    val selectedClipId: StateFlow<String?> = _selectedClipId.asStateFlow()

    private val _selectedTextId = MutableStateFlow<String?>(null)
    val selectedTextId: StateFlow<String?> = _selectedTextId.asStateFlow()

    private val _selectedStickerId = MutableStateFlow<String?>(null)
    val selectedStickerId: StateFlow<String?> = _selectedStickerId.asStateFlow()

    private val _selectedAudioId = MutableStateFlow<String?>(null)
    val selectedAudioId: StateFlow<String?> = _selectedAudioId.asStateFlow()

    private val _activeToolTab = MutableStateFlow(EditorToolTab.EDIT)
    val activeToolTab: StateFlow<EditorToolTab> = _activeToolTab.asStateFlow()

    private val _playheadMs = MutableStateFlow(0L)
    val playheadMs: StateFlow<Long> = _playheadMs.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _clipThumbnails = MutableStateFlow<Map<String, List<Bitmap>>>(emptyMap())
    val clipThumbnails: StateFlow<Map<String, List<Bitmap>>> = _clipThumbnails.asStateFlow()

    private val undoStack = ArrayDeque<VideoProject>()
    private val redoStack = ArrayDeque<VideoProject>()
    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()
    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private val _exportState = MutableStateFlow<ExportUiState>(ExportUiState.Idle)
    val exportState: StateFlow<ExportUiState> = _exportState.asStateFlow()
    @OptIn(UnstableApi::class)
    private var activeTransformer: Transformer? = null

    // AI States
    private val _captionsState = MutableStateFlow<AiTaskState<List<AiCaptionSegment>>>(AiTaskState.Idle)
    val captionsState: StateFlow<AiTaskState<List<AiCaptionSegment>>> = _captionsState.asStateFlow()

    private val _sceneAnalysisState = MutableStateFlow<AiTaskState<AiSceneSuggestion>>(AiTaskState.Idle)
    val sceneAnalysisState: StateFlow<AiTaskState<AiSceneSuggestion>> = _sceneAnalysisState.asStateFlow()

    private val _scriptState = MutableStateFlow<AiTaskState<AiScriptResult>>(AiTaskState.Idle)
    val scriptState: StateFlow<AiTaskState<AiScriptResult>> = _scriptState.asStateFlow()

    private val _aiImageState = MutableStateFlow<AiTaskState<Pair<Bitmap, Uri>>>(AiTaskState.Idle)
    val aiImageState: StateFlow<AiTaskState<Pair<Bitmap, Uri>>> = _aiImageState.asStateFlow()

    private val _copilotMessages = MutableStateFlow<List<CopilotMessage>>(
        listOf(
            CopilotMessage(
                isUser = false,
                text = "Hola, soy tu director de edicion CromoPro IA. Preguntame sobre ritmo, transiciones, hooks virales o como mejorar tu video."
            )
        )
    )
    val copilotMessages: StateFlow<List<CopilotMessage>> = _copilotMessages.asStateFlow()

    private val _isCopilotStreaming = MutableStateFlow(false)
    val isCopilotStreaming: StateFlow<Boolean> = _isCopilotStreaming.asStateFlow()

    private val copilotHistory = mutableListOf<Content>()

    val templates: List<TemplatePreset> = listOf(
        TemplatePreset(
            id = "tpl_vlog",
            title = "Vlog Dorado",
            subtitle = "9:16 • Calido • Disolver",
            aspectRatio = AspectRatioPreset.RATIO_9_16,
            filterPreset = FilterPreset.GOLDEN_HOUR,
            effectPreset = VideoEffectPreset.ZOOM_IN,
            speedCurve = SpeedCurvePreset.MONTAGE,
            transitionPreset = TransitionPreset.CROSS_FADE,
            hookText = "Un dia inolvidable",
            drawableResName = "img_template_vlog"
        ),
        TemplatePreset(
            id = "tpl_cyber",
            title = "Cyber Beat",
            subtitle = "16:9 • Neon • Pulso",
            aspectRatio = AspectRatioPreset.RATIO_16_9,
            filterPreset = FilterPreset.CYBERPUNK,
            effectPreset = VideoEffectPreset.PULSE_BEAT,
            speedCurve = SpeedCurvePreset.FLASH_IN,
            transitionPreset = TransitionPreset.FLASH_CUT,
            hookText = "NIGHT CITY VIBES",
            drawableResName = "img_template_neon"
        ),
        TemplatePreset(
            id = "tpl_noir",
            title = "Cine Noir",
            subtitle = "4:5 • B&N • Heroico",
            aspectRatio = AspectRatioPreset.RATIO_4_5,
            filterPreset = FilterPreset.NOIR,
            effectPreset = VideoEffectPreset.ZOOM_IN,
            speedCurve = SpeedCurvePreset.HERO,
            transitionPreset = TransitionPreset.CROSS_FADE,
            hookText = "CAPITULO 01",
            drawableResName = "img_studio_hero"
        )
    )

    fun createNewProject(
        uris: List<Uri>,
        template: TemplatePreset? = null,
        initialTab: EditorToolTab = EditorToolTab.EDIT,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val projectId = UUID.randomUUID().toString()
            val clips = buildClipsFromUris(uris, template)
            val texts = if (template != null && clips.isNotEmpty()) {
                listOf(
                    TextOverlayItem(
                        text = template.hookText,
                        startMs = 0L,
                        endMs = 2800L.coerceAtMost(clips.first().effectiveDurationMs),
                        stylePreset = TextStylePreset.BOLD_HOOK,
                        animation = TextAnimationPreset.POP
                    )
                )
            } else emptyList()

            val project = VideoProject(
                id = projectId,
                title = template?.title ?: "Proyecto ${(projects.value.size + 1)}",
                aspectRatio = template?.aspectRatio ?: AspectRatioPreset.RATIO_9_16,
                clips = clips,
                textOverlays = texts,
                coverImageUri = clips.firstOrNull()?.uri
            )
            resetProjectState(project, initialTab)
            if (clips.isNotEmpty()) {
                repository.saveProject(project)
            }
            onCreated(projectId)
        }
    }

    fun openProject(projectId: String, initialTab: EditorToolTab = EditorToolTab.EDIT) {
        viewModelScope.launch {
            val loaded = repository.getProject(projectId) ?: return@launch
            resetProjectState(loaded, initialTab)
            loaded.clips.forEach { clip ->
                loadThumbnailsForClip(clip)
            }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(projectId)
        }
    }

    private fun resetProjectState(project: VideoProject, initialTab: EditorToolTab) {
        undoStack.clear()
        redoStack.clear()
        _canUndo.value = false
        _canRedo.value = false
        _currentProject.value = project
        _selectedClipId.value = project.clips.firstOrNull()?.id
        _selectedTextId.value = null
        _selectedStickerId.value = null
        _selectedAudioId.value = null
        _activeToolTab.value = initialTab
        _playheadMs.value = 0L
        _isPlaying.value = false
    }

    private suspend fun buildClipsFromUris(uris: List<Uri>, template: TemplatePreset?): List<VideoClip> {
        val result = mutableListOf<VideoClip>()
        for (uri in uris) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val info = MediaEngine.extractMediaInfo(context, uri)
            val clip = VideoClip(
                uri = uri.toString(),
                displayName = info.displayName,
                isImage = info.isImage,
                originalDurationMs = info.durationMs,
                trimStartMs = 0L,
                trimEndMs = info.durationMs,
                speed = template?.speedCurve?.speedMultiplier ?: 1.0f,
                speedCurve = template?.speedCurve ?: SpeedCurvePreset.NORMAL,
                filterPreset = template?.filterPreset ?: FilterPreset.ORIGINAL,
                effectPreset = template?.effectPreset ?: VideoEffectPreset.NONE,
                transitionToNext = template?.transitionPreset ?: TransitionPreset.NONE
            )
            if (info.thumbnails.isNotEmpty()) {
                _clipThumbnails.value = _clipThumbnails.value + (clip.id to info.thumbnails)
            }
            result.add(clip)
        }
        return result
    }

    private fun loadThumbnailsForClip(clip: VideoClip) {
        if (_clipThumbnails.value.containsKey(clip.id)) return
        viewModelScope.launch {
            val info = MediaEngine.extractMediaInfo(context, Uri.parse(clip.uri))
            if (info.thumbnails.isNotEmpty()) {
                _clipThumbnails.value = _clipThumbnails.value + (clip.id to info.thumbnails)
            }
        }
    }

    fun addMediaClips(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val newClips = buildClipsFromUris(uris, null)
            mutateProject { proj ->
                proj.copy(
                    clips = proj.clips + newClips,
                    coverImageUri = proj.coverImageUri ?: newClips.firstOrNull()?.uri
                )
            }
            _selectedClipId.value = newClips.firstOrNull()?.id ?: _selectedClipId.value
        }
    }

    fun addAudioTrack(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val (name, durationMs) = MediaEngine.extractAudioInfo(context, uri)
            val track = AudioTrackItem(
                uri = uri.toString(),
                title = name,
                durationMs = durationMs
            )
            mutateProject { proj ->
                proj.copy(audioTracks = proj.audioTracks + track)
            }
            _selectedAudioId.value = track.id
        }
    }

    fun selectToolTab(tab: EditorToolTab) {
        _activeToolTab.value = tab
    }

    fun selectClip(id: String) {
        _selectedClipId.value = id
        _selectedTextId.value = null
        _selectedStickerId.value = null
    }

    fun selectText(id: String?) {
        _selectedTextId.value = id
        if (id != null) _activeToolTab.value = EditorToolTab.TEXT
    }

    fun selectSticker(id: String?) {
        _selectedStickerId.value = id
        if (id != null) _activeToolTab.value = EditorToolTab.STICKERS
    }

    fun selectAudio(id: String?) {
        _selectedAudioId.value = id
    }

    fun setPlayhead(ms: Long) {
        val max = _currentProject.value.totalDurationMs
        _playheadMs.value = ms.coerceIn(0L, max)
    }

    fun setPlaying(playing: Boolean) {
        _isPlaying.value = playing
    }

    fun updateTitle(newTitle: String) {
        mutateProject { it.copy(title = newTitle) }
    }

    fun setAspectRatio(ratio: AspectRatioPreset) {
        mutateProject { it.copy(aspectRatio = ratio) }
    }

    fun setExportResolution(res: ExportResolution) {
        mutateProject { it.copy(exportResolution = res) }
    }

    fun setExportFps(fps: Int) {
        mutateProject { it.copy(exportFps = fps) }
    }

    fun setCanvasBgColor(hex: Long) {
        mutateProject { it.copy(canvasBgHex = hex) }
    }

    // Clip Editing Actions
    fun splitSelectedClipAtPlayhead() {
        val project = _currentProject.value
        val playhead = _playheadMs.value
        var cursor = 0L
        var targetIndex = -1
        var offsetInClipMs = 0L

        for ((idx, clip) in project.clips.withIndex()) {
            val clipEnd = cursor + clip.effectiveDurationMs
            if (playhead > cursor + 350L && playhead < clipEnd - 350L) {
                targetIndex = idx
                offsetInClipMs = ((playhead - cursor) * clip.speed).toLong()
                break
            }
            cursor = clipEnd
        }
        if (targetIndex == -1) return

        val orig = project.clips[targetIndex]
        val splitPoint = (orig.trimStartMs + offsetInClipMs).coerceIn(orig.trimStartMs + 300L, orig.trimEndMs - 300L)
        val firstHalf = orig.copy(id = UUID.randomUUID().toString(), trimEndMs = splitPoint)
        val secondHalf = orig.copy(id = UUID.randomUUID().toString(), trimStartMs = splitPoint)

        _clipThumbnails.value[orig.id]?.let { thumbs ->
            _clipThumbnails.value = _clipThumbnails.value + (firstHalf.id to thumbs) + (secondHalf.id to thumbs)
        }

        val updatedClips = project.clips.toMutableList().apply {
            removeAt(targetIndex)
            add(targetIndex, secondHalf)
            add(targetIndex, firstHalf)
        }
        mutateProject { it.copy(clips = updatedClips) }
        _selectedClipId.value = secondHalf.id
    }

    fun duplicateSelectedClip() {
        val clipId = _selectedClipId.value ?: return
        val idx = _currentProject.value.clips.indexOfFirst { it.id == clipId }
        if (idx == -1) return
        val copyClip = _currentProject.value.clips[idx].copy(id = UUID.randomUUID().toString())
        _clipThumbnails.value[clipId]?.let { thumbs ->
            _clipThumbnails.value = _clipThumbnails.value + (copyClip.id to thumbs)
        }
        mutateProject { proj ->
            val list = proj.clips.toMutableList().apply { add(idx + 1, copyClip) }
            proj.copy(clips = list)
        }
        _selectedClipId.value = copyClip.id
    }

    fun deleteSelectedClip() {
        val clipId = _selectedClipId.value ?: return
        mutateProject { proj ->
            proj.copy(clips = proj.clips.filterNot { it.id == clipId })
        }
        _selectedClipId.value = _currentProject.value.clips.firstOrNull()?.id
    }

    fun moveSelectedClip(delta: Int) {
        val clipId = _selectedClipId.value ?: return
        val list = _currentProject.value.clips.toMutableList()
        val idx = list.indexOfFirst { it.id == clipId }
        val newIdx = (idx + delta).coerceIn(0, list.lastIndex)
        if (idx == -1 || idx == newIdx) return
        val item = list.removeAt(idx)
        list.add(newIdx, item)
        mutateProject { it.copy(clips = list) }
    }

    fun updateSelectedClip(transform: (VideoClip) -> VideoClip) {
        val clipId = _selectedClipId.value ?: _currentProject.value.clips.firstOrNull()?.id ?: return
        mutateProject { proj ->
            proj.copy(
                clips = proj.clips.map { if (it.id == clipId) transform(it) else it }
            )
        }
    }

    fun applyFilterToAllClips(filter: FilterPreset) {
        mutateProject { proj ->
            proj.copy(clips = proj.clips.map { it.copy(filterPreset = filter) })
        }
    }

    fun updateSelectedClipAdjustments(adjustments: ColorAdjustments) {
        updateSelectedClip { it.copy(adjustments = adjustments) }
    }

    // Audio Track Actions
    fun updateAudioTrack(id: String, transform: (AudioTrackItem) -> AudioTrackItem) {
        mutateProject { proj ->
            proj.copy(audioTracks = proj.audioTracks.map { if (it.id == id) transform(it) else it })
        }
    }

    fun deleteAudioTrack(id: String) {
        mutateProject { proj ->
            proj.copy(audioTracks = proj.audioTracks.filterNot { it.id == id })
        }
        if (_selectedAudioId.value == id) _selectedAudioId.value = null
    }

    // Text & Captions Actions
    fun addTextOverlay(
        text: String,
        style: TextStylePreset = TextStylePreset.KARAOKE_BOX,
        animation: TextAnimationPreset = TextAnimationPreset.POP
    ) {
        val start = _playheadMs.value
        val maxEnd = _currentProject.value.totalDurationMs.coerceAtLeast(3000L)
        val end = (start + 3000L).coerceAtMost(maxEnd).coerceAtLeast(start + 500L)
        val item = TextOverlayItem(
            text = text,
            startMs = start,
            endMs = end,
            stylePreset = style,
            animation = animation
        )
        mutateProject { it.copy(textOverlays = it.textOverlays + item) }
        _selectedTextId.value = item.id
    }

    fun updateTextOverlay(id: String, transform: (TextOverlayItem) -> TextOverlayItem) {
        mutateProject { proj ->
            proj.copy(textOverlays = proj.textOverlays.map { if (it.id == id) transform(it) else it })
        }
    }

    fun deleteTextOverlay(id: String) {
        mutateProject { proj ->
            proj.copy(textOverlays = proj.textOverlays.filterNot { it.id == id })
        }
        if (_selectedTextId.value == id) _selectedTextId.value = null
    }

    // Sticker & Overlay Actions
    fun addStickerOverlay(label: String, content: String, isImageUri: Boolean = false) {
        val start = _playheadMs.value
        val maxEnd = _currentProject.value.totalDurationMs.coerceAtLeast(3000L)
        val end = (start + 3000L).coerceAtMost(maxEnd).coerceAtLeast(start + 500L)
        val item = StickerOverlayItem(
            label = label,
            content = content,
            isImageUri = isImageUri,
            startMs = start,
            endMs = end
        )
        mutateProject { it.copy(stickers = it.stickers + item) }
        _selectedStickerId.value = item.id
    }

    fun updateStickerOverlay(id: String, transform: (StickerOverlayItem) -> StickerOverlayItem) {
        mutateProject { proj ->
            proj.copy(stickers = proj.stickers.map { if (it.id == id) transform(it) else it })
        }
    }

    fun deleteStickerOverlay(id: String) {
        mutateProject { proj ->
            proj.copy(stickers = proj.stickers.filterNot { it.id == id })
        }
        if (_selectedStickerId.value == id) _selectedStickerId.value = null
    }

    // Undo / Redo
    fun undo() {
        if (undoStack.isEmpty()) return
        redoStack.addLast(_currentProject.value)
        val prev = undoStack.removeLast()
        _currentProject.value = prev
        syncUndoRedoFlags()
        saveCurrentProject()
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        undoStack.addLast(_currentProject.value)
        val next = redoStack.removeLast()
        _currentProject.value = next
        syncUndoRedoFlags()
        saveCurrentProject()
    }

    private fun mutateProject(block: (VideoProject) -> VideoProject) {
        val current = _currentProject.value
        val next = block(current)
        if (next == current) return
        if (undoStack.size >= 25) undoStack.removeFirst()
        undoStack.addLast(current)
        redoStack.clear()
        _currentProject.value = next
        syncUndoRedoFlags()
        saveCurrentProject()
    }

    private fun syncUndoRedoFlags() {
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
    }

    private fun saveCurrentProject() {
        val proj = _currentProject.value
        if (proj.clips.isEmpty()) return
        viewModelScope.launch {
            repository.saveProject(proj)
        }
    }

    // Real Media3 Export
    @OptIn(UnstableApi::class)
    fun startVideoExport() {
        _exportState.value = ExportUiState.Exporting(0)
        activeTransformer = MediaEngine.startExport(
            context = context,
            project = _currentProject.value,
            onProgress = { pct ->
                _exportState.value = ExportUiState.Exporting(pct)
            },
            onCompleted = { file, galleryUri ->
                activeTransformer = null
                _exportState.value = ExportUiState.Success(file, galleryUri)
            },
            onError = { msg ->
                activeTransformer = null
                _exportState.value = ExportUiState.Error(msg)
            }
        )
    }

    @OptIn(UnstableApi::class)
    fun cancelVideoExport() {
        activeTransformer?.cancel()
        activeTransformer = null
        _exportState.value = ExportUiState.Idle
    }

    fun dismissExportDialog() {
        _exportState.value = ExportUiState.Idle
    }

    // ==================== GEMINI AI FEATURES ====================

    fun generateAutoCaptions(topicOrLanguage: String) {
        viewModelScope.launch {
            _captionsState.value = AiTaskState.Loading
            try {
                val project = _currentProject.value
                val frames = MediaEngine.captureFramesForAi(context, project.clips, maxFrames = 4)
                val segments = aiRepository.generateAutoCaptions(
                    frames = frames,
                    totalDurationMs = project.totalDurationMs.coerceAtLeast(6000L),
                    spokenNotesOrLanguage = topicOrLanguage.ifBlank { "Espanol dinamico estilo TikTok/Reels" }
                )
                frames.forEach { it.recycle() }
                _captionsState.value = AiTaskState.Success(segments)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Auto captions timed out", e)
                _captionsState.value = AiTaskState.Error("Tiempo de espera agotado al generar subtitulos.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Auto captions failed", e)
                _captionsState.value = AiTaskState.Error(e.localizedMessage ?: "Error al generar subtitulos IA.")
            }
        }
    }

    fun applyCaptionsToTimeline(segments: List<AiCaptionSegment>) {
        val overlays = segments.map { seg ->
            TextOverlayItem(
                text = seg.text,
                startMs = seg.startMs,
                endMs = seg.endMs,
                yNorm = 0.78f,
                fontSizeSp = 22f,
                stylePreset = TextStylePreset.KARAOKE_BOX,
                animation = TextAnimationPreset.POP,
                isAiCaption = true
            )
        }
        mutateProject { proj ->
            proj.copy(textOverlays = proj.textOverlays.filterNot { it.isAiCaption } + overlays)
        }
        _activeToolTab.value = EditorToolTab.TEXT
    }

    fun analyzeCurrentVideoWithAi() {
        viewModelScope.launch {
            _sceneAnalysisState.value = AiTaskState.Loading
            try {
                val project = _currentProject.value
                val frames = MediaEngine.captureFramesForAi(context, project.clips, maxFrames = 4)
                if (frames.isEmpty()) {
                    _sceneAnalysisState.value = AiTaskState.Error("Agrega al menos un video o foto para analizar con IA.")
                    return@launch
                }
                val result = aiRepository.analyzeSceneFrames(
                    frames = frames,
                    projectTitle = project.title,
                    totalDurationMs = project.totalDurationMs
                )
                frames.forEach { it.recycle() }
                _sceneAnalysisState.value = AiTaskState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Scene analysis timed out", e)
                _sceneAnalysisState.value = AiTaskState.Error("Tiempo de espera agotado al analizar escenas.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Scene analysis failed", e)
                _sceneAnalysisState.value = AiTaskState.Error(e.localizedMessage ?: "Error al analizar video con IA.")
            }
        }
    }

    fun applySceneSuggestion(suggestion: AiSceneSuggestion) {
        val filter = FilterPreset.entries.firstOrNull { it.name == suggestion.suggestedFilter } ?: FilterPreset.VIVID
        val effect = VideoEffectPreset.entries.firstOrNull { it.name == suggestion.suggestedEffect } ?: VideoEffectPreset.ZOOM_IN
        val curve = SpeedCurvePreset.entries.firstOrNull { it.name == suggestion.suggestedPacing } ?: SpeedCurvePreset.MONTAGE

        val hookOverlay = TextOverlayItem(
            text = suggestion.recommendedHook,
            startMs = 0L,
            endMs = 3000L.coerceAtMost(_currentProject.value.totalDurationMs.coerceAtLeast(1500L)),
            yNorm = 0.25f,
            fontSizeSp = 26f,
            stylePreset = TextStylePreset.BOLD_HOOK,
            animation = TextAnimationPreset.POP
        )

        mutateProject { proj ->
            proj.copy(
                title = suggestion.viralTitle,
                clips = proj.clips.map {
                    it.copy(
                        filterPreset = filter,
                        effectPreset = effect,
                        speedCurve = curve,
                        speed = curve.speedMultiplier
                    )
                },
                textOverlays = proj.textOverlays + hookOverlay
            )
        }
    }

    fun generateViralScript(topic: String, style: String) {
        viewModelScope.launch {
            _scriptState.value = AiTaskState.Loading
            try {
                val res = aiRepository.generateViralScript(topic, style)
                _scriptState.value = AiTaskState.Success(res)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Script generation timed out", e)
                _scriptState.value = AiTaskState.Error("Tiempo de espera agotado al crear guion.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Script generation failed", e)
                _scriptState.value = AiTaskState.Error(e.localizedMessage ?: "Error al generar guion IA.")
            }
        }
    }

    fun applyScriptAsOverlays(script: AiScriptResult) {
        val allLines = listOf(script.hook) + script.bodyLines + listOf(script.callToAction)
        val totalMs = _currentProject.value.totalDurationMs.coerceAtLeast(allLines.size * 2000L)
        val step = (totalMs / allLines.size).coerceAtLeast(1200L)

        val overlays = allLines.mapIndexed { idx, line ->
            val start = idx * step
            val end = ((idx + 1) * step).coerceAtMost(totalMs)
            TextOverlayItem(
                text = line,
                startMs = start,
                endMs = end,
                yNorm = if (idx == 0) 0.25f else 0.78f,
                stylePreset = if (idx == 0) TextStylePreset.BOLD_HOOK else TextStylePreset.KARAOKE_BOX,
                animation = TextAnimationPreset.POP,
                isAiCaption = true
            )
        }
        mutateProject { proj ->
            proj.copy(textOverlays = proj.textOverlays + overlays)
        }
    }

    fun generateAiImageAsset(prompt: String, asSticker: Boolean) {
        viewModelScope.launch {
            _aiImageState.value = AiTaskState.Loading
            try {
                val prefix = if (asSticker) "ai_sticker" else "ai_cover"
                val pair = aiRepository.generateAiVisualAsset(context, prompt, prefix)
                _aiImageState.value = AiTaskState.Success(pair)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI image generation timed out", e)
                _aiImageState.value = AiTaskState.Error("La generacion de imagen supero los 60s. Intenta con un prompt mas corto.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI image generation failed", e)
                _aiImageState.value = AiTaskState.Error(e.localizedMessage ?: "Error al generar imagen IA.")
            }
        }
    }

    fun insertAiAssetIntoTimeline(uri: Uri, asSticker: Boolean, label: String) {
        if (asSticker) {
            addStickerOverlay(label = label.take(16), content = uri.toString(), isImageUri = true)
        } else {
            val clip = VideoClip(
                uri = uri.toString(),
                displayName = label.take(20).ifBlank { "Arte IA" },
                isImage = true,
                originalDurationMs = 4000L,
                trimStartMs = 0L,
                trimEndMs = 4000L
            )
            mutateProject { proj ->
                proj.copy(
                    clips = proj.clips + clip,
                    coverImageUri = proj.coverImageUri ?: uri.toString()
                )
            }
            loadThumbnailsForClip(clip)
        }
    }

    fun sendCopilotMessage(userPrompt: String) {
        if (userPrompt.isBlank() || _isCopilotStreaming.value) return
        val proj = _currentProject.value
        val contextualPrompt = "Proyecto actual '${proj.title}' (${proj.clips.size} clips, " +
            "${proj.totalDurationMs / 1000}s, formato ${proj.aspectRatio.label}). Pregunta: $userPrompt"

        val userMsg = CopilotMessage(isUser = true, text = userPrompt)
        val assistantMsgId = UUID.randomUUID().toString()
        _copilotMessages.value = _copilotMessages.value + userMsg + CopilotMessage(
            id = assistantMsgId,
            isUser = false,
            text = ""
        )
        _isCopilotStreaming.value = true

        viewModelScope.launch {
            try {
                val reply = aiRepository.streamCopilotReply(
                    history = copilotHistory.toList(),
                    userMessage = contextualPrompt
                ) { partial ->
                    _copilotMessages.value = _copilotMessages.value.map {
                        if (it.id == assistantMsgId) it.copy(text = partial) else it
                    }
                }
                if (reply.isNotBlank()) {
                    copilotHistory.add(content("user") { text(contextualPrompt) })
                    copilotHistory.add(content("model") { text(reply) })
                } else {
                    _copilotMessages.value = _copilotMessages.value.map {
                        if (it.id == assistantMsgId) it.copy(text = "No se recibio respuesta del modelo.") else it
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Copilot timed out", e)
                _copilotMessages.value = _copilotMessages.value.map {
                    if (it.id == assistantMsgId) it.copy(text = "Error: Tiempo de espera agotado. Intenta nuevamente.") else it
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Copilot failed", e)
                _copilotMessages.value = _copilotMessages.value.map {
                    if (it.id == assistantMsgId) {
                        it.copy(text = "Error IA: ${e.localizedMessage ?: "No se pudo conectar con Gemini."}")
                    } else it
                }
            } finally {
                _isCopilotStreaming.value = false
            }
        }
    }
}
