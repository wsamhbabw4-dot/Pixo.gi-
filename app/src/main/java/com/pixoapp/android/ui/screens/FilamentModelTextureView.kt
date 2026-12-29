package com.pixoapp.android.ui.screens

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.opengl.Matrix
import android.view.Choreographer
import android.view.TextureView
import com.google.android.filament.utils.ModelViewer
import java.io.File
import java.io.FileInputStream
import java.nio.channels.FileChannel
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

class FilamentModelTextureView(
    context: Context,
    private val modelFile: File,
) : TextureView(context) {
    var onLoadError: ((String) -> Unit)? = null
    private var modelViewer: ModelViewer? = null
    private var loadingError: String? = null
    private var renderScheduled = false
    private val renderCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            renderScheduled = false
            modelViewer?.render(frameTimeNanos)
            scheduleRender()
        }
    }

    init {
        isOpaque = false
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        createViewer()
        scheduleRender()
    }

    override fun onDetachedFromWindow() {
        stopRendering()
        modelViewer = null
        super.onDetachedFromWindow()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE && isAttachedToWindow) {
            scheduleRender()
        } else {
            stopRendering()
        }
    }

    suspend fun captureTurntableFrames(directory: File, frameCount: Int = 48): List<File> =
        withContext(Dispatchers.Main.immediate) {
            val viewer = modelViewer ?: throw IllegalStateException(
                loadingError ?: "عارض النموذج ثلاثي الأبعاد غير جاهز.",
            )
            val asset = viewer.asset
                ?: throw IllegalStateException("لم يتم تحميل مجسم GLB.")
            if (width <= 0 || height <= 0) {
                throw IllegalStateException("أبعاد معاينة النموذج غير صالحة.")
            }
            if (!directory.exists() && !directory.mkdirs()) {
                throw IllegalStateException("تعذر إنشاء مجلد إطارات الفيديو.")
            }

            val transforms = viewer.engine.transformManager
            val instance = transforms.getInstance(asset.root)
            val originalTransform = transforms.getTransform(instance, FloatArray(16))
            val rotation = FloatArray(16)
            val transformed = FloatArray(16)
            val frames = mutableListOf<File>()
            try {
                repeat(frameCount) { index ->
                    Matrix.setRotateM(rotation, 0, index * (360f / frameCount), 0f, 1f, 0f)
                    Matrix.multiplyMM(transformed, 0, originalTransform, 0, rotation, 0)
                    transforms.setTransform(instance, transformed)
                    awaitRenderFrame()
                    val bitmap = getBitmap() ?: throw IllegalStateException(
                        "تعذر التقاط إطار من معاينة النموذج.",
                    )
                    val file = File(directory, "frame-${index.toString().padStart(3, '0')}.png")
                    withContext(Dispatchers.IO) {
                        file.outputStream().use { output ->
                            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                                throw IllegalStateException("تعذر حفظ إطار الفيديو.")
                            }
                        }
                    }
                    bitmap.recycle()
                    frames += file
                }
                frames
            } finally {
                transforms.setTransform(instance, originalTransform)
            }
        }

    private fun createViewer() {
        if (modelViewer != null) return
        try {
            val activityManager =
                context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val requiredGlEsVersion = 0x00030000
            if (activityManager.deviceConfigurationInfo.reqGlEsVersion < requiredGlEsVersion) {
                throw IllegalStateException("معاينة 3D تحتاج جهازًا يدعم OpenGL ES 3.0.")
            }
            modelViewer = ModelViewer(this).also { viewer ->
                setOnTouchListener(viewer)
                FileInputStream(modelFile).use { input ->
                    val buffer = input.channel.map(
                        FileChannel.MapMode.READ_ONLY,
                        0,
                        modelFile.length(),
                    )
                    viewer.loadModelGlb(buffer)
                }
                if (viewer.asset == null) {
                    throw IllegalArgumentException("تعذر قراءة مجسم GLB.")
                }
                viewer.transformToUnitCube()
            }
            loadingError = null
        } catch (exception: Exception) {
            loadingError = exception.message ?: "تعذر فتح النموذج ثلاثي الأبعاد."
            onLoadError?.invoke(loadingError.orEmpty())
        }
    }

    private suspend fun awaitRenderFrame() {
        suspendCancellableCoroutine { continuation ->
            Choreographer.getInstance().postFrameCallback { frameTimeNanos ->
                modelViewer?.render(frameTimeNanos)
                if (continuation.isActive) continuation.resume(Unit)
            }
        }
    }

    private fun scheduleRender() {
        if (!renderScheduled && isAttachedToWindow && windowVisibility == VISIBLE) {
            renderScheduled = true
            Choreographer.getInstance().postFrameCallback(renderCallback)
        }
    }

    private fun stopRendering() {
        renderScheduled = false
        Choreographer.getInstance().removeFrameCallback(renderCallback)
    }
}
