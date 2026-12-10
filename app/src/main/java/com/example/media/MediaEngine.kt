package com.example.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.content.FileProvider
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.MatrixTransformation
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.data.AudioTrackItem
import com.example.data.FilterPreset
import com.example.data.StickerOverlayItem
import com.example.data.TextOverlayItem
import com.example.data.TextStylePreset
import com.example.data.VideoClip
import com.example.data.VideoEffectPreset
import com.example.data.VideoProject
import com.example.data.VoiceEffectPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

private const val TAG = "MediaEngine"

data class ExtractedMediaInfo(
    val displayName: String,
    val isImage: Boolean,
    val durationMs: Long,
    val thumbnails: List<Bitmap>
)

@OptIn(UnstableApi::class)
object MediaEngine {

    suspend fun extractMediaInfo(context: Context, uri: Uri): ExtractedMediaInfo =
        withContext(Dispatchers.IO) {
            val mimeType = context.contentResolver.getType(uri).orEmpty()
            val isImage = mimeType.startsWith("image/")
            val displayName = resolveDisplayName(context, uri)

            if (isImage) {
                val bmp = decodeSampledBitmap(context, uri, 160, 160)
                val thumbs = if (bmp != null) listOf(bmp) else emptyList()
                return@withContext ExtractedMediaInfo(
                    displayName = displayName,
                    isImage = true,
                    durationMs = 4000L,
                    thumbnails = thumbs
                )
            }

            val retriever = MediaMetadataRetriever()
            var durationMs = 5000L
            val thumbs = mutableListOf<Bitmap>()
            try {
                retriever.setDataSource(context, uri)
                val durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                durationMs = (durStr?.toLongOrNull() ?: 5000L).coerceAtLeast(1000L)

                val thumbCount = 6
                val stepUs = (durationMs * 1000L) / thumbCount
                for (i in 0 until thumbCount) {
                    val timeUs = (i * stepUs + stepUs / 2).coerceAtMost(durationMs * 1000L - 1000L)
                    val frame = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    if (frame != null) {
                        thumbs.add(scaleBitmapToHeight(frame, 96))
                        if (frame != thumbs.last()) frame.recycle()
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed extracting video metadata for $uri", e)
            } finally {
                runCatching { retriever.release() }
            }

            ExtractedMediaInfo(
                displayName = displayName,
                isImage = false,
                durationMs = durationMs,
                thumbnails = thumbs
            )
        }

    suspend fun extractAudioInfo(context: Context, uri: Uri): Pair<String, Long> =
        withContext(Dispatchers.IO) {
            val name = resolveDisplayName(context, uri)
            var durationMs = 15_000L
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                durationMs = (durStr?.toLongOrNull() ?: 15_000L).coerceAtLeast(1000L)
            } catch (e: Exception) {
                Log.w(TAG, "Failed extracting audio metadata for $uri", e)
            } finally {
                runCatching { retriever.release() }
            }
            name to durationMs
        }

    suspend fun captureFramesForAi(
        context: Context,
        clips: List<VideoClip>,
        maxFrames: Int = 4
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        val result = mutableListOf<Bitmap>()
        if (clips.isEmpty()) return@withContext result

        for (clip in clips.take(maxFrames)) {
            val uri = Uri.parse(clip.uri)
            if (clip.isImage) {
                decodeSampledBitmap(context, uri, 640, 640)?.let { result.add(it) }
            } else {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, uri)
                    val midUs = ((clip.trimStartMs + clip.trimEndMs) / 2L) * 1000L
                    val frame = retriever.getFrameAtTime(midUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    if (frame != null) {
                        result.add(scaleBitmapMaxDim(frame, 640))
                        frame.recycle()
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "AI frame capture failed for ${clip.uri}", e)
                } finally {
                    runCatching { retriever.release() }
                }
            }
        }
        result
    }

    fun buildComposition(
        context: Context,
        project: VideoProject,
        includeOverlaysForExport: Boolean
    ): Composition? {
        if (project.clips.isEmpty()) return null

        val aspectRatioFloat = project.aspectRatio.widthRatio.toFloat() / project.aspectRatio.heightRatio.toFloat()
        val exportHeight = project.exportResolution.shortSidePx
        val exportWidth = (exportHeight * aspectRatioFloat).toInt().coerceAtLeast(360)
        // Ensure even dimensions for hardware video encoders
        val safeW = if (exportWidth % 2 == 0) exportWidth else exportWidth + 1
        val safeH = if (exportHeight % 2 == 0) exportHeight else exportHeight + 1

        var accumulatedTimelineMs = 0L
        val editedClips = project.clips.map { clip ->
            val clipStartOnTimelineMs = accumulatedTimelineMs
            accumulatedTimelineMs += clip.effectiveDurationMs

            val uri = Uri.parse(clip.uri)
            val mediaItemBuilder = MediaItem.Builder().setUri(uri)
            if (clip.isImage) {
                mediaItemBuilder.setImageDurationMs(clip.trimmedSourceDurationMs)
            } else {
                mediaItemBuilder.setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(clip.trimStartMs.coerceAtLeast(0L))
                        .setEndPositionMs(clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 300L))
                        .build()
                )
            }

            val videoEffects = buildVideoEffectsForClip(
                context = context,
                clip = clip,
                project = project,
                clipStartOnTimelineMs = clipStartOnTimelineMs,
                targetWidth = safeW,
                targetHeight = safeH,
                includeOverlays = includeOverlaysForExport
            )
            val audioProcessors = buildAudioProcessorsForClip(clip)

            val builder = EditedMediaItem.Builder(mediaItemBuilder.build())
                .setRemoveAudio(clip.isMuted || clip.isImage)
                .setDurationUs(clip.trimmedSourceDurationMs * 1000L)
                .setEffects(Effects(audioProcessors, videoEffects))

            if (clip.isImage) {
                builder.setFrameRate(project.exportFps)
            }
            builder.build()
        }

        val videoSequence = EditedMediaItemSequence.withAudioAndVideoFrom(editedClips)

        val sequences = mutableListOf(videoSequence)

        if (project.audioTracks.isNotEmpty()) {
            val audioItems = project.audioTracks.map { track ->
                buildEditedAudioTrack(track)
            }
            val audioSeq = EditedMediaItemSequence.withAudioFrom(audioItems)
                .buildUpon()
                .setIsLooping(project.audioTracks.any { it.isLooping })
                .build()
            sequences.add(audioSeq)
        }

        val compositionEffects = Effects(
            emptyList(),
            listOf(
                Presentation.createForWidthAndHeight(
                    safeW,
                    safeH,
                    Presentation.LAYOUT_SCALE_TO_FIT
                )
            )
        )

        return Composition.Builder(sequences)
            .setEffects(compositionEffects)
            .build()
    }

    private fun buildEditedAudioTrack(track: AudioTrackItem): EditedMediaItem {
        val mediaItem = MediaItem.fromUri(Uri.parse(track.uri))
        val gainProcessor = ChannelMixingAudioProcessor().apply {
            val gain = track.volume.coerceIn(0f, 1.5f)
            putChannelMixingMatrix(ChannelMixingMatrix.createForConstantGain(2, 2).scaleBy(gain))
            putChannelMixingMatrix(ChannelMixingMatrix.createForConstantGain(1, 2).scaleBy(gain))
        }
        return EditedMediaItem.Builder(mediaItem)
            .setRemoveVideo(true)
            .setDurationUs(track.durationMs.coerceAtLeast(1000L) * 1000L)
            .setEffects(Effects(listOf(gainProcessor), emptyList()))
            .build()
    }

    private fun buildAudioProcessorsForClip(clip: VideoClip): List<AudioProcessor> {
        val processors = mutableListOf<AudioProcessor>()
        val speed = clip.speed.coerceIn(0.25f, 4.0f)
        val pitch = clip.voiceEffect.pitch
        if (abs(speed - 1.0f) > 0.02f || abs(pitch - 1.0f) > 0.02f) {
            val sonic = SonicAudioProcessor()
            sonic.setSpeed(speed)
            sonic.setPitch(pitch)
            processors.add(sonic)
        }
        if (abs(clip.volume - 1.0f) > 0.02f && !clip.isMuted) {
            val gain = clip.volume.coerceIn(0f, 2.0f)
            val mixing = ChannelMixingAudioProcessor()
            mixing.putChannelMixingMatrix(ChannelMixingMatrix.createForConstantGain(2, 2).scaleBy(gain))
            mixing.putChannelMixingMatrix(ChannelMixingMatrix.createForConstantGain(1, 2).scaleBy(gain))
            processors.add(mixing)
        }
        return processors
    }

    private fun buildVideoEffectsForClip(
        context: Context,
        clip: VideoClip,
        project: VideoProject,
        clipStartOnTimelineMs: Long,
        targetWidth: Int,
        targetHeight: Int,
        includeOverlays: Boolean
    ): List<Effect> {
        val effects = mutableListOf<Effect>()

        // 1. Scale, Rotation & Mirror
        val scaleX = if (clip.flipHorizontal) -clip.scaleFactor else clip.scaleFactor
        val scaleY = clip.scaleFactor
        if (clip.rotationDegrees != 0f || clip.flipHorizontal || abs(clip.scaleFactor - 1f) > 0.01f) {
            effects.add(
                ScaleAndRotateTransformation.Builder()
                    .setRotationDegrees(clip.rotationDegrees)
                    .setScale(scaleX, scaleY)
                    .build()
            )
        }

        // 2. Dynamic Motion / Video Effects
        when (clip.effectPreset) {
            VideoEffectPreset.ZOOM_IN -> {
                val durUs = (clip.effectiveDurationMs * 1000L).coerceAtLeast(1_000_000L)
                effects.add(MatrixTransformation { timeUs ->
                    val progress = (timeUs.toFloat() / durUs).coerceIn(0f, 1f)
                    val s = 1.0f + 0.18f * progress
                    Matrix().apply { postScale(s, s) }
                })
            }
            VideoEffectPreset.PULSE_BEAT -> {
                effects.add(MatrixTransformation { timeUs ->
                    val sec = timeUs / 1_000_000f
                    val s = 1.0f + 0.07f * abs(sin(sec * Math.PI * 2.0).toFloat())
                    Matrix().apply { postScale(s, s) }
                })
            }
            VideoEffectPreset.SHAKE_CAM -> {
                effects.add(MatrixTransformation { timeUs ->
                    val sec = timeUs / 1_000_000f
                    val tx = 0.03f * sin(sec * 28f)
                    val ty = 0.02f * sin(sec * 35f + 1.2f)
                    Matrix().apply {
                        postScale(1.08f, 1.08f)
                        postTranslate(tx, ty)
                    }
                })
            }
            VideoEffectPreset.GLITCH_RGB -> {
                effects.add(
                    RgbAdjustment.Builder()
                        .setRedScale(1.22f)
                        .setGreenScale(0.92f)
                        .setBlueScale(1.25f)
                        .build()
                )
            }
            VideoEffectPreset.FLASH_WHITE -> {
                effects.add(Brightness(0.18f))
                effects.add(Contrast(0.16f))
            }
            VideoEffectPreset.MIRROR_SPLIT -> {
                effects.add(
                    ScaleAndRotateTransformation.Builder()
                        .setScale(-1f, 1f)
                        .build()
                )
            }
            VideoEffectPreset.NONE -> Unit
        }

        // 3. Filter Preset + Manual Color Grading
        val filter = clip.filterPreset
        val adj = clip.adjustments

        if (filter.grayscale) {
            effects.add(RgbFilter.createGrayscaleFilter())
        }

        val totalBrightness = (filter.brightness + adj.brightness).coerceIn(-0.8f, 0.8f)
        if (abs(totalBrightness) > 0.01f) {
            effects.add(Brightness(totalBrightness))
        }

        val totalContrast = (filter.contrast + adj.contrast).coerceIn(-0.8f, 0.8f)
        if (abs(totalContrast) > 0.01f) {
            effects.add(Contrast(totalContrast))
        }

        val totalSaturation = ((filter.saturation + adj.saturation) * 100f).coerceIn(-100f, 100f)
        if (abs(totalSaturation) > 1f && !filter.grayscale) {
            effects.add(
                HslAdjustment.Builder()
                    .adjustSaturation(totalSaturation)
                    .build()
            )
        }

        val rShift = filter.redShift + adj.temperature
        val bShift = filter.blueShift - adj.temperature
        if (abs(rShift) > 0.01f || abs(bShift) > 0.01f) {
            effects.add(
                RgbAdjustment.Builder()
                    .setRedScale((1f + rShift).coerceIn(0.5f, 1.6f))
                    .setBlueScale((1f + bShift).coerceIn(0.5f, 1.6f))
                    .build()
            )
        }

        // 4. Burn in Text/Subtitles & Stickers during Export
        if (includeOverlays) {
            val clipEndOnTimelineMs = clipStartOnTimelineMs + clip.effectiveDurationMs
            val activeTexts = project.textOverlays.filter {
                it.endMs > clipStartOnTimelineMs && it.startMs < clipEndOnTimelineMs
            }
            val activeStickers = project.stickers.filter {
                it.endMs > clipStartOnTimelineMs && it.startMs < clipEndOnTimelineMs
            }
            if (activeTexts.isNotEmpty() || activeStickers.isNotEmpty()) {
                val overlayBitmap = renderOverlaysToBitmap(
                    context = context,
                    width = targetWidth,
                    height = targetHeight,
                    texts = activeTexts,
                    stickers = activeStickers
                )
                effects.add(OverlayEffect(listOf(BitmapOverlay.createStaticBitmapOverlay(overlayBitmap))))
            }
        }

        return effects
    }

    private fun renderOverlaysToBitmap(
        context: Context,
        width: Int,
        height: Int,
        texts: List<TextOverlayItem>,
        stickers: List<StickerOverlayItem>
    ): Bitmap {
        val safeW = width.coerceIn(360, 1080)
        val safeH = (safeW * (height.toFloat() / width.toFloat())).toInt().coerceIn(360, 1920)
        val bitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)

        for (sticker in stickers) {
            val cx = sticker.xNorm.coerceIn(0.1f, 0.9f) * safeW
            val cy = sticker.yNorm.coerceIn(0.1f, 0.9f) * safeH
            if (sticker.isImageUri) {
                val bmp = decodeSampledBitmap(context, Uri.parse(sticker.content), 240, 240)
                if (bmp != null) {
                    val drawSize = (safeW * 0.24f * sticker.scale).coerceIn(48f, safeW * 0.6f)
                    val dst = RectF(cx - drawSize / 2f, cy - drawSize / 2f, cx + drawSize / 2f, cy + drawSize / 2f)
                    canvas.save()
                    canvas.rotate(sticker.rotationDeg, cx, cy)
                    canvas.drawBitmap(bmp, null, dst, null)
                    canvas.restore()
                    bmp.recycle()
                }
            } else {
                textPaint.textSize = (safeW * 0.11f * sticker.scale).coerceIn(28f, 180f)
                textPaint.color = Color.WHITE
                canvas.save()
                canvas.rotate(sticker.rotationDeg, cx, cy)
                canvas.drawText(sticker.content, cx, cy, textPaint)
                canvas.restore()
            }
        }

        for (item in texts) {
            val cx = item.xNorm.coerceIn(0.1f, 0.9f) * safeW
            val cy = item.yNorm.coerceIn(0.1f, 0.92f) * safeH
            val pxSize = (item.fontSizeSp * (safeW / 360f)).coerceIn(22f, 96f)
            textPaint.textSize = pxSize

            val lines = item.text.split("\n").ifEmpty { listOf(item.text) }
            val lineHeight = pxSize * 1.25f
            val maxLineWidth = lines.maxOf { textPaint.measureText(it) }
            val boxPadH = pxSize * 0.55f
            val boxPadV = pxSize * 0.35f
            val totalH = lines.size * lineHeight

            if (item.stylePreset == TextStylePreset.KARAOKE_BOX || item.stylePreset == TextStylePreset.BOLD_HOOK) {
                bgPaint.color = if (item.stylePreset == TextStylePreset.BOLD_HOOK) {
                    Color.argb(230, 0, 229, 255)
                } else {
                    item.bgColorHex.toInt()
                }
                val rect = RectF(
                    cx - maxLineWidth / 2f - boxPadH,
                    cy - totalH / 2f - boxPadV,
                    cx + maxLineWidth / 2f + boxPadH,
                    cy + totalH / 2f + boxPadV
                )
                canvas.drawRoundRect(rect, 18f, 18f, bgPaint)
            }

            textPaint.color = if (item.stylePreset == TextStylePreset.BOLD_HOOK) {
                Color.BLACK
            } else {
                item.colorHex.toInt()
            }
            if (item.stylePreset == TextStylePreset.NEON_GLOW) {
                textPaint.setShadowLayer(16f, 0f, 0f, Color.CYAN)
            } else {
                textPaint.setShadowLayer(6f, 2f, 2f, Color.argb(180, 0, 0, 0))
            }

            var yCursor = cy - totalH / 2f + pxSize * 0.85f
            for (line in lines) {
                canvas.drawText(line, cx, yCursor, textPaint)
                yCursor += lineHeight
            }
        }
        return bitmap
    }

    fun startExport(
        context: Context,
        project: VideoProject,
        onProgress: (Int) -> Unit,
        onCompleted: (File, Uri?) -> Unit,
        onError: (String) -> Unit
    ): Transformer? {
        val composition = buildComposition(context, project, includeOverlaysForExport = true)
        if (composition == null) {
            onError("Agrega al menos un clip de video o foto antes de exportar.")
            return null
        }

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val sanitizedTitle = project.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "cinecut" }
        val outputFile = File(exportDir, "${sanitizedTitle}_${System.currentTimeMillis()}.mp4")

        val mainHandler = android.os.Handler(context.mainLooper)
        val progressHolder = ProgressHolder()
        var isFinished = false

        val transformer = Transformer.Builder(context)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    isFinished = true
                    val galleryUri = saveMp4ToGallery(context, outputFile, "${sanitizedTitle}.mp4")
                    onCompleted(outputFile, galleryUri)
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exception: ExportException
                ) {
                    isFinished = true
                    Log.e(TAG, "Transformer export failed", exception)
                    onError(exception.localizedMessage ?: "Error al exportar video.")
                }
            })
            .build()

        transformer.start(composition, outputFile.absolutePath)

        mainHandler.post(object : Runnable {
            override fun run() {
                if (isFinished) return
                val state = transformer.getProgress(progressHolder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    onProgress(progressHolder.progress.coerceIn(0, 99))
                }
                if (state != Transformer.PROGRESS_STATE_NOT_STARTED && !isFinished) {
                    mainHandler.postDelayed(this, 250L)
                }
            }
        })

        return transformer
    }

    fun getShareUri(context: Context, file: File): Uri {
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun saveMp4ToGallery(context: Context, file: File, displayName: String): Uri? {
        return try {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/CromoPro")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(file).use { input ->
                    input.copyTo(out)
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val doneValues = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                }
                resolver.update(uri, doneValues, null, null)
            }
            uri
        } catch (e: Exception) {
            Log.w(TAG, "Could not copy export to MediaStore gallery", e)
            null
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    return cursor.getString(idx) ?: "Media"
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "Media"
    }

    private fun decodeSampledBitmap(context: Context, uri: Uri, reqW: Int, reqH: Int): Bitmap? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, boundsOpts)
            }
            var inSampleSize = 1
            val h = boundsOpts.outHeight
            val w = boundsOpts.outWidth
            if (h > reqH || w > reqW) {
                val halfH = h / 2
                val halfW = w / 2
                while ((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) {
                    inSampleSize *= 2
                }
            }
            val decodeOpts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed decoding sampled bitmap for $uri", e)
            null
        }
    }

    private fun scaleBitmapToHeight(src: Bitmap, targetH: Int): Bitmap {
        val ratio = targetH.toFloat() / src.height.coerceAtLeast(1)
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, targetH, true)
    }

    private fun scaleBitmapMaxDim(src: Bitmap, maxDim: Int): Bitmap {
        val scale = min(maxDim.toFloat() / src.width.coerceAtLeast(1), maxDim.toFloat() / src.height.coerceAtLeast(1))
        if (scale >= 1f) return src.copy(Bitmap.Config.ARGB_8888, false)
        val w = (src.width * scale).toInt().coerceAtLeast(1)
        val h = (src.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }
}
