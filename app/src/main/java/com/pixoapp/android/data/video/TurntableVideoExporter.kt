package com.pixoapp.android.data.video

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

class TurntableVideoExporter(
    private val context: Context,
    private val videoRepository: VideoEditorRepository,
) {
    @UnstableApi
    suspend fun export(frames: List<File>, aspectRatio: String): Uri {
        require(frames.size >= MIN_FRAME_COUNT) { "التقط عدداً كافياً من إطارات النموذج." }
        require(frames.all { it.isFile && it.length() > 0L }) {
            "بعض إطارات مشهد 3D غير صالحة."
        }
        val (width, height) = when (aspectRatio) {
            "9:16" -> 720 to 1_280
            "16:9" -> 1_280 to 720
            else -> throw IllegalArgumentException("اختر نسبة فيديو مدعومة.")
        }
        val sequenceItems = frames.map { frame ->
            val mediaItem = MediaItem.Builder()
                .setUri(Uri.fromFile(frame))
                .setImageDurationMs(FRAME_DURATION_MS)
                .build()
            EditedMediaItem.Builder(mediaItem).build()
        }
        val composition = Composition.Builder(
            listOf(EditedMediaItemSequence.Builder(sequenceItems).build()),
        )
            .setEffects(
                Effects(
                    emptyList<AudioProcessor>(),
                    listOf(
                        Presentation.createForWidthAndHeight(
                            width,
                            height,
                            Presentation.LAYOUT_SCALE_TO_FIT,
                        ),
                    ),
                ),
            )
            .build()
        val output = withContext(Dispatchers.IO) {
            File.createTempFile("pixo-3d-turntable-", ".mp4", context.cacheDir)
        }
        try {
            withContext(Dispatchers.Main.immediate) {
                suspendCancellableCoroutine { continuation ->
                    val transformer = Transformer.Builder(context)
                        .addListener(
                            object : Transformer.Listener {
                                override fun onCompleted(
                                    composition: Composition,
                                    exportResult: ExportResult,
                                ) {
                                    if (continuation.isActive) continuation.resume(Unit)
                                }

                                override fun onError(
                                    composition: Composition,
                                    exportResult: ExportResult,
                                    exportException: ExportException,
                                ) {
                                    if (continuation.isActive) {
                                        continuation.resumeWithException(exportException)
                                    }
                                }
                            },
                        )
                        .build()
                    continuation.invokeOnCancellation { transformer.cancel() }
                    transformer.start(composition, output.absolutePath)
                }
            }
            return withContext(Dispatchers.IO) { videoRepository.saveToLibrary(output) }
        } finally {
            output.delete()
        }
    }

    companion object {
        private const val MIN_FRAME_COUNT = 12
        private const val FRAME_DURATION_MS = 100L
    }
}
