package com.pixoapp.android.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import java.io.File
import java.util.ArrayDeque
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private enum class PixelTool(val label: String) {
    PENCIL("قلم"),
    ERASER("ممحاة"),
    FILL("تعبئة"),
}

@Composable
fun PixelAnimationScreen() {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var gridSize by remember { mutableIntStateOf(32) }
    val frames = remember(gridSize) {
        mutableStateListOf(List(gridSize * gridSize) { TRANSPARENT })
    }
    var selectedFrame by remember(gridSize) { mutableIntStateOf(0) }
    var previewFrame by remember(gridSize) { mutableIntStateOf(0) }
    var selectedColor by remember { mutableStateOf(Color(0xFF202124)) }
    var selectedTool by remember { mutableStateOf(PixelTool.PENCIL) }
    var mirrorHorizontal by remember { mutableStateOf(false) }
    var mirrorVertical by remember { mutableStateOf(false) }
    var fps by remember { mutableIntStateOf(8) }
    var isPlaying by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val undoStack = remember(gridSize) { mutableStateListOf<Pair<Int, List<Int>>>() }
    val redoStack = remember(gridSize) { mutableStateListOf<Pair<Int, List<Int>>>() }

    fun snapshotForUndo() {
        undoStack.add(selectedFrame to frames[selectedFrame].toList())
        if (undoStack.size > MAX_UNDO_STEPS) undoStack.removeAt(0)
        redoStack.clear()
    }

    fun editPixelAt(positionX: Float, positionY: Float) {
        if (canvasSize.width <= 0 || canvasSize.height <= 0) return
        val x = (positionX / canvasSize.width * gridSize).toInt().coerceIn(0, gridSize - 1)
        val y = (positionY / canvasSize.height * gridSize).toInt().coerceIn(0, gridSize - 1)
        val original = frames[selectedFrame]
        val updated = when (selectedTool) {
            PixelTool.FILL -> floodFill(original, gridSize, x, y, selectedColor.toArgb())
            PixelTool.PENCIL, PixelTool.ERASER -> {
                val color = if (selectedTool == PixelTool.ERASER) {
                    TRANSPARENT
                } else {
                    selectedColor.toArgb()
                }
                original.toMutableList().apply {
                    set(y * gridSize + x, color)
                    if (mirrorHorizontal) set(y * gridSize + (gridSize - 1 - x), color)
                    if (mirrorVertical) set((gridSize - 1 - y) * gridSize + x, color)
                    if (mirrorHorizontal && mirrorVertical) {
                        set((gridSize - 1 - y) * gridSize + (gridSize - 1 - x), color)
                    }
                }
            }
        }
        frames[selectedFrame] = updated
    }

    LaunchedEffect(isPlaying, fps, frames.size) {
        if (isPlaying) {
            while (true) {
                delay(1_000L / fps)
                previewFrame = (previewFrame + 1) % frames.size
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("الرسم والتحريك بالبكسل", style = MaterialTheme.typography.headlineSmall)
        Text("ارسم محلياً على شبكة من 8×8 إلى 64×64، وأنشئ حركة من إطاراتك.")

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(8, 16, 32, 64).forEach { size ->
                FilterChip(
                    selected = gridSize == size,
                    onClick = {
                        gridSize = size
                        status = null
                        error = null
                    },
                    label = { Text("${size}×$size") },
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .onSizeChanged { canvasSize = it }
                .pointerInput(
                    gridSize,
                    selectedFrame,
                    selectedTool,
                    selectedColor,
                    mirrorHorizontal,
                    mirrorVertical,
                    canvasSize,
                ) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        snapshotForUndo()
                        editPixelAt(down.position.x, down.position.y)
                        var pointerStillDown: Boolean
                        do {
                            val event = awaitPointerEvent()
                            event.changes.forEach { change ->
                                if (change.pressed) {
                                    editPixelAt(change.position.x, change.position.y)
                                    change.consume()
                                }
                            }
                            pointerStillDown = event.changes.any { it.pressed }
                        } while (pointerStillDown)
                    }
                },
        ) {
            drawRect(Color.White)
            val cellWidth = size.width / gridSize
            val cellHeight = size.height / gridSize
            frames[selectedFrame].forEachIndexed { index, colorValue ->
                if (colorValue != TRANSPARENT) {
                    val x = index % gridSize
                    val y = index / gridSize
                    drawRect(
                        color = Color(colorValue),
                        topLeft = androidx.compose.ui.geometry.Offset(x * cellWidth, y * cellHeight),
                        size = androidx.compose.ui.geometry.Size(cellWidth, cellHeight),
                    )
                }
            }
            val gridColor = Color.LightGray.copy(alpha = 0.65f)
            for (index in 0..gridSize) {
                val x = index * cellWidth
                val y = index * cellHeight
                drawLine(gridColor, androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Offset(x, size.height), 1f)
                drawLine(gridColor, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y), 1f)
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(PIXEL_COLORS) { color ->
                AssistChip(
                    onClick = { selectedColor = Color(color) },
                    label = { Text("●", color = Color(color)) },
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PixelTool.entries.forEach { tool ->
                FilterChip(
                    selected = selectedTool == tool,
                    onClick = { selectedTool = tool },
                    label = { Text(tool.label) },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = mirrorHorizontal,
                onClick = { mirrorHorizontal = !mirrorHorizontal },
                label = { Text("تناظر أفقي") },
            )
            FilterChip(
                selected = mirrorVertical,
                onClick = { mirrorVertical = !mirrorVertical },
                label = { Text("تناظر عمودي") },
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    if (undoStack.isNotEmpty()) {
                        val (frameIndex, pixels) = undoStack.removeAt(undoStack.lastIndex)
                        redoStack.add(frameIndex to frames[frameIndex].toList())
                        frames[frameIndex] = pixels
                    }
                },
                enabled = undoStack.isNotEmpty(),
            ) { Text("تراجع") }
            Button(
                onClick = {
                    if (redoStack.isNotEmpty()) {
                        val (frameIndex, pixels) = redoStack.removeAt(redoStack.lastIndex)
                        undoStack.add(frameIndex to frames[frameIndex].toList())
                        frames[frameIndex] = pixels
                    }
                },
                enabled = redoStack.isNotEmpty(),
            ) { Text("إعادة") }
            Button(onClick = {
                snapshotForUndo()
                frames[selectedFrame] = List(gridSize * gridSize) { TRANSPARENT }
            }) { Text("مسح الإطار") }
        }

        Text("الإطارات (${frames.size}) · الإطار ${selectedFrame + 1}")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(frames.indices.toList()) { index ->
                FilterChip(
                    selected = selectedFrame == index,
                    onClick = {
                        selectedFrame = index
                        previewFrame = index
                    },
                    label = { Text("${index + 1}") },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                frames.add(frames[selectedFrame].toList())
                selectedFrame = frames.lastIndex
                previewFrame = selectedFrame
            }) { Text("إضافة إطار") }
            Button(
                onClick = {
                    if (frames.size > 1) {
                        frames.removeAt(selectedFrame)
                        selectedFrame = selectedFrame.coerceAtMost(frames.lastIndex)
                        previewFrame = selectedFrame
                        undoStack.clear()
                        redoStack.clear()
                    } else {
                        error = "يجب الاحتفاظ بإطار واحد على الأقل."
                    }
                },
                enabled = frames.size > 1,
            ) { Text("حذف الإطار") }
        }
        Text("سرعة الحركة: $fps FPS")
        Slider(
            value = fps.toFloat(),
            onValueChange = { fps = it.toInt().coerceIn(1, 24) },
            valueRange = 1f..24f,
            steps = 22,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { isPlaying = !isPlaying }) {
                Text(if (isPlaying) "إيقاف المعاينة" else "معاينة الحركة")
            }
            Canvas(
                modifier = Modifier
                    .height(64.dp)
                    .aspectRatio(1f),
            ) {
                drawRect(Color.White)
                val cellWidth = size.width / gridSize
                val cellHeight = size.height / gridSize
                frames[previewFrame].forEachIndexed { index, colorValue ->
                    if (colorValue != TRANSPARENT) {
                        drawRect(
                            Color(colorValue),
                            androidx.compose.ui.geometry.Offset(
                                (index % gridSize) * cellWidth,
                                (index / gridSize) * cellHeight,
                            ),
                            androidx.compose.ui.geometry.Size(cellWidth, cellHeight),
                        )
                    }
                }
            }
            Button(
                onClick = {
                    error = null
                    status = null
                    val framesToExport = frames.map { it.toList() }
                    coroutineScope.launch {
                        try {
                            status = withContext(Dispatchers.IO) {
                                exportSpriteStrip(context.filesDir, gridSize, framesToExport)
                            }
                        } catch (exception: Exception) {
                            error = exception.message ?: "تعذر تصدير PNG."
                        }
                    }
                },
            ) { Text("تصدير شريط PNG") }
        }
        status?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

private fun floodFill(
    source: List<Int>,
    gridSize: Int,
    startX: Int,
    startY: Int,
    replacement: Int,
): List<Int> {
    val result = source.toMutableList()
    val startIndex = startY * gridSize + startX
    val target = result[startIndex]
    if (target == replacement) return result
    val queue = ArrayDeque<Int>()
    queue.add(startIndex)
    while (queue.isNotEmpty()) {
        val index = queue.removeFirst()
        if (result[index] != target) continue
        result[index] = replacement
        val x = index % gridSize
        val y = index / gridSize
        if (x > 0) queue.add(index - 1)
        if (x < gridSize - 1) queue.add(index + 1)
        if (y > 0) queue.add(index - gridSize)
        if (y < gridSize - 1) queue.add(index + gridSize)
    }
    return result
}

private fun exportSpriteStrip(directory: File, gridSize: Int, frames: List<List<Int>>): String {
    val bitmap = Bitmap.createBitmap(gridSize * frames.size, gridSize, Bitmap.Config.ARGB_8888)
    try {
        frames.forEachIndexed { frameIndex, frame ->
            frame.forEachIndexed { pixelIndex, color ->
                bitmap.setPixel(
                    frameIndex * gridSize + pixelIndex % gridSize,
                    pixelIndex / gridSize,
                    color,
                )
            }
        }
        val outputDirectory = File(directory, "pixo/animation").apply {
            if (!exists() && !mkdirs()) throw IllegalStateException("تعذر إنشاء مجلد التصدير.")
        }
        val output = File(outputDirectory, "sprite-${System.currentTimeMillis()}.png")
        output.outputStream().use { stream ->
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                throw IllegalStateException("تعذر إنشاء ملف PNG.")
            }
        }
        return "تم حفظ شريط PNG محلياً: ${output.absolutePath}"
    } finally {
        bitmap.recycle()
    }
}

private const val TRANSPARENT = 0x00000000
private const val MAX_UNDO_STEPS = 30
private val PIXEL_COLORS = listOf(
    0xFF202124.toInt(),
    0xFFE53935.toInt(),
    0xFFFB8C00.toInt(),
    0xFFFDD835.toInt(),
    0xFF43A047.toInt(),
    0xFF1E88E5.toInt(),
    0xFF8E24AA.toInt(),
    0xFFFFFFFF.toInt(),
)
