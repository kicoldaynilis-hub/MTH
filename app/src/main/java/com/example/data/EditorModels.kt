package com.example.data

import com.squareup.moshi.JsonClass
import java.util.UUID

enum class AspectRatioPreset(val label: String, val widthRatio: Int, val heightRatio: Int, val exportWidth: Int, val exportHeight: Int) {
    RATIO_9_16("9:16", 9, 16, 1080, 1920),
    RATIO_16_9("16:9", 16, 9, 1920, 1080),
    RATIO_1_1("1:1", 1, 1, 1080, 1080),
    RATIO_4_5("4:5", 4, 5, 1080, 1350),
    ORIGINAL("Original", 16, 9, 1280, 720)
}

enum class ExportResolution(val label: String, val shortSidePx: Int) {
    HD_720("720p", 720),
    FHD_1080("1080p", 1080),
    UHD_4K("4K", 2160)
}

enum class FilterPreset(
    val displayName: String,
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val redShift: Float = 0f,
    val blueShift: Float = 0f,
    val grayscale: Boolean = false
) {
    ORIGINAL("Original"),
    WARM_SUN("Calido", brightness = 0.06f, contrast = 0.08f, saturation = 0.22f, redShift = 0.14f, blueShift = -0.10f),
    CYBERPUNK("Cyberpunk", brightness = 0.02f, contrast = 0.24f, saturation = 0.38f, redShift = 0.12f, blueShift = 0.22f),
    NOIR("Cine Noir", brightness = -0.04f, contrast = 0.30f, saturation = -1.0f, grayscale = true),
    VHS_RETRO("Retro VHS", brightness = 0.04f, contrast = -0.06f, saturation = -0.18f, redShift = 0.10f, blueShift = 0.08f),
    GOLDEN_HOUR("Dorado", brightness = 0.08f, contrast = 0.12f, saturation = 0.28f, redShift = 0.18f, blueShift = -0.14f),
    FRESH_AIR("Fresco", brightness = 0.06f, contrast = 0.05f, saturation = 0.15f, redShift = -0.08f, blueShift = 0.14f),
    VIVID("Vivido", brightness = 0.04f, contrast = 0.18f, saturation = 0.45f)
}

@JsonClass(generateAdapter = true)
data class ColorAdjustments(
    val brightness: Float = 0f,   // -0.5 .. 0.5
    val contrast: Float = 0f,     // -0.5 .. 0.5
    val saturation: Float = 0f,   // -1.0 .. 1.0
    val temperature: Float = 0f,  // -0.4 .. 0.4
    val vignette: Float = 0f,     // 0.0 .. 1.0
    val sharpen: Float = 0f       // 0.0 .. 1.0
)

enum class VideoEffectPreset(val displayName: String) {
    NONE("Ninguno"),
    ZOOM_IN("Zoom Lento"),
    PULSE_BEAT("Pulso Beat"),
    SHAKE_CAM("Temblor"),
    GLITCH_RGB("RGB Split"),
    FLASH_WHITE("Flash"),
    MIRROR_SPLIT("Espejo")
}

enum class TransitionPreset(val displayName: String) {
    NONE("Corte"),
    CROSS_FADE("Disolver"),
    SLIDE_LEFT("Deslizar"),
    ZOOM_ZOOM("Zoom"),
    FLASH_CUT("Destello")
}

enum class SpeedCurvePreset(val displayName: String, val speedMultiplier: Float) {
    NORMAL("Normal", 1.0f),
    MONTAGE("Montaje", 1.35f),
    HERO("Heroico", 0.7f),
    BULLET("Camara Lenta", 0.45f),
    FLASH_IN("Turbo", 2.0f),
    HYPER("Hiper 3x", 3.0f)
}

enum class VoiceEffectPreset(val displayName: String, val pitch: Float) {
    NORMAL("Natural", 1.0f),
    CHIPMUNK("Ardilla", 1.45f),
    DEEP("Grave", 0.72f),
    HIGH("Agudo", 1.22f),
    CINEMA("Narrador", 0.88f)
}

enum class TextStylePreset(val displayName: String) {
    CLASSIC("Clasico"),
    NEON_GLOW("Neon"),
    KARAOKE_BOX("Subtitulo Pro"),
    BOLD_HOOK("Hook Viral"),
    MINIMAL_TAG("Minimal")
}

enum class TextAnimationPreset(val displayName: String) {
    NONE("Fijo"),
    POP("Pop"),
    FADE("Desvanecer"),
    TYPEWRITER("Maquina")
}

@JsonClass(generateAdapter = true)
data class VideoClip(
    val id: String = UUID.randomUUID().toString(),
    val uri: String,
    val displayName: String = "Clip",
    val isImage: Boolean = false,
    val originalDurationMs: Long = 5000L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 5000L,
    val speed: Float = 1.0f,
    val speedCurve: SpeedCurvePreset = SpeedCurvePreset.NORMAL,
    val volume: Float = 1.0f,
    val isMuted: Boolean = false,
    val rotationDegrees: Float = 0f,
    val flipHorizontal: Boolean = false,
    val scaleFactor: Float = 1.0f,
    val filterPreset: FilterPreset = FilterPreset.ORIGINAL,
    val adjustments: ColorAdjustments = ColorAdjustments(),
    val effectPreset: VideoEffectPreset = VideoEffectPreset.NONE,
    val transitionToNext: TransitionPreset = TransitionPreset.NONE,
    val voiceEffect: VoiceEffectPreset = VoiceEffectPreset.NORMAL,
    val audioFadeInMs: Long = 0L,
    val audioFadeOutMs: Long = 0L
) {
    val trimmedSourceDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(300L)

    val effectiveDurationMs: Long
        get() = (trimmedSourceDurationMs / speed.coerceIn(0.25f, 4.0f)).toLong().coerceAtLeast(300L)
}

@JsonClass(generateAdapter = true)
data class AudioTrackItem(
    val id: String = UUID.randomUUID().toString(),
    val uri: String,
    val title: String,
    val startMs: Long = 0L,
    val durationMs: Long = 15000L,
    val volume: Float = 0.8f,
    val fadeInMs: Long = 300L,
    val fadeOutMs: Long = 500L,
    val isLooping: Boolean = true
)

@JsonClass(generateAdapter = true)
data class TextOverlayItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val startMs: Long = 0L,
    val endMs: Long = 3000L,
    val xNorm: Float = 0.5f,
    val yNorm: Float = 0.78f,
    val fontSizeSp: Float = 24f,
    val colorHex: Long = 0xFFFFFFFF,
    val bgColorHex: Long = 0x99000000,
    val stylePreset: TextStylePreset = TextStylePreset.KARAOKE_BOX,
    val animation: TextAnimationPreset = TextAnimationPreset.POP,
    val isAiCaption: Boolean = false
)

@JsonClass(generateAdapter = true)
data class StickerOverlayItem(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val content: String, // Emoji/glyph or local URI for AI sticker
    val isImageUri: Boolean = false,
    val startMs: Long = 0L,
    val endMs: Long = 3000L,
    val xNorm: Float = 0.5f,
    val yNorm: Float = 0.35f,
    val scale: Float = 1.0f,
    val rotationDeg: Float = 0f
)

@JsonClass(generateAdapter = true)
data class VideoProject(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Proyecto CromoPro",
    val aspectRatio: AspectRatioPreset = AspectRatioPreset.RATIO_9_16,
    val exportResolution: ExportResolution = ExportResolution.FHD_1080,
    val exportFps: Int = 30,
    val canvasBgHex: Long = 0xFF0B0D12,
    val clips: List<VideoClip> = emptyList(),
    val audioTracks: List<AudioTrackItem> = emptyList(),
    val textOverlays: List<TextOverlayItem> = emptyList(),
    val stickers: List<StickerOverlayItem> = emptyList(),
    val coverImageUri: String? = null,
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    val totalDurationMs: Long
        get() = clips.sumOf { it.effectiveDurationMs }.coerceAtLeast(0L)
}

enum class EditorToolTab(val title: String) {
    EDIT("Editar"),
    AUDIO("Audio"),
    TEXT("Texto"),
    STICKERS("Stickers"),
    FILTERS("Filtros"),
    EFFECTS("Efectos"),
    CANVAS("Lienzo"),
    AI("IA Studio")
}

data class TemplatePreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val aspectRatio: AspectRatioPreset,
    val filterPreset: FilterPreset,
    val effectPreset: VideoEffectPreset,
    val speedCurve: SpeedCurvePreset,
    val transitionPreset: TransitionPreset,
    val hookText: String,
    val drawableResName: String
)

@JsonClass(generateAdapter = true)
data class AiCaptionSegment(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val highlight: String = ""
)

@JsonClass(generateAdapter = true)
data class AiSceneSuggestion(
    val viralTitle: String,
    val recommendedHook: String,
    val suggestedFilter: String,
    val suggestedEffect: String,
    val suggestedPacing: String,
    val musicMood: String,
    val editingTips: List<String>
)

@JsonClass(generateAdapter = true)
data class AiScriptResult(
    val hook: String,
    val bodyLines: List<String>,
    val callToAction: String,
    val estimatedSeconds: Int
)
