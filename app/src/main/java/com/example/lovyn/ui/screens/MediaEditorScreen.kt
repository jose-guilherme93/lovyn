package com.example.lovyn.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.lovyn.ui.components.QualitySelectionDialog
import com.example.lovyn.ui.components.VideoPlayer
import com.example.lovyn.util.MediaUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

// ─────────────────────────────────────────────────────────────
//  MODELO DE DADOS DO EDITOR
// ─────────────────────────────────────────────────────────────

enum class EditorMode { NONE, DRAW, TEXT, EMOJI, CROP }

enum class MediaQuality { STANDARD, HD }

enum class CropRatio(val label: String, val w: Float, val h: Float) {
    FREE("Livre", 0f, 0f),
    SQUARE("1:1", 1f, 1f),
    RATIO_4_3("4:3", 4f, 3f),
    RATIO_16_9("16:9", 16f, 9f),
    ORIGINAL("Original", 0f, 0f)
}

data class DrawPath(val points: List<Offset>, val color: Color, val strokeWidth: Float)
data class TextAnnotation(val text: String, var position: Offset, val color: Color, val fontSize: Float)

data class MediaEditorState(
    val rotation: Float = 0f,
    val isFlippedH: Boolean = false,
    val isFlippedV: Boolean = false,
    val isHD: Boolean = false, // Deprecated, use hdQuality
    val hdQuality: MediaQuality = MediaQuality.STANDARD,
    val activeMode: EditorMode = EditorMode.NONE,
    val drawPaths: List<DrawPath> = emptyList(),
    val currentPath: List<Offset> = emptyList(),
    val textAnnotations: List<TextAnnotation> = emptyList(),
    val selectedColor: Color = Color.White,
    val strokeWidth: Float = 8f,
    val fontSize: Float = 36f,
    val currentCropRatio: CropRatio = CropRatio.FREE,
    // Crop handles em fração do canvas (0..1)
    val cropLeft: Float = 0.05f,
    val cropTop: Float = 0.05f,
    val cropRight: Float = 0.95f,
    val cropBottom: Float = 0.95f,
    val cropConfirmed: Boolean = false
)

// ─────────────────────────────────────────────────────────────
//  FUNÇÃO DE EXPORTAÇÃO (IO)
// ─────────────────────────────────────────────────────────────

suspend fun applyEditsAndExport(
    context: Context,
    uri: Uri,
    state: MediaEditorState,
    canvasSize: IntSize
): File = withContext(Dispatchers.IO) {
    val inputStream = context.contentResolver.openInputStream(uri)
    val options = BitmapFactory.Options()
    var bitmap = BitmapFactory.decodeStream(inputStream, null, options)?.copy(Bitmap.Config.ARGB_8888, true)
        ?: error("Não foi possível decodificar a imagem")
    inputStream?.close()

    // 0. Redimensionamento inicial baseado na qualidade (Downscaling)
    if (state.hdQuality == MediaQuality.STANDARD) {
        val maxDim = 1600
        if (bitmap.width > maxDim || bitmap.height > maxDim) {
            val scale = if (bitmap.width > bitmap.height) {
                maxDim.toFloat() / bitmap.width
            } else {
                maxDim.toFloat() / bitmap.height
            }
            val newW = (bitmap.width * scale).toInt()
            val newH = (bitmap.height * scale).toInt()
            bitmap = Bitmap.createScaledBitmap(bitmap, newW, newH, true)
        }
    }

    // 1. Rotação + Flip
    val matrix = Matrix()
    matrix.postRotate(state.rotation)
    if (state.isFlippedH) matrix.postScale(-1f, 1f, bitmap.width / 2f, bitmap.height / 2f)
    if (state.isFlippedV) matrix.postScale(1f, -1f, bitmap.width / 2f, bitmap.height / 2f)
    bitmap = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)

    // 2. Crop
    if (state.cropConfirmed) {
        val scaleX = bitmap.width.toFloat() / canvasSize.width
        val scaleY = bitmap.height.toFloat() / canvasSize.height
        val left = (state.cropLeft * canvasSize.width * scaleX).toInt().coerceIn(0, bitmap.width - 1)
        val top = (state.cropTop * canvasSize.height * scaleY).toInt().coerceIn(0, bitmap.height - 1)
        val right = (state.cropRight * canvasSize.width * scaleX).toInt().coerceIn(left + 1, bitmap.width)
        val bottom = (state.cropBottom * canvasSize.height * scaleY).toInt().coerceIn(top + 1, bitmap.height)
        bitmap = Bitmap.createBitmap(bitmap, left, top, right - left, bottom - top)
    }

    // 3. Desenhar traços e textos sobre o bitmap
    val mutableBitmap = bitmap.copy(Bitmap.Config.ARGB_8888, true)
    val androidCanvas = android.graphics.Canvas(mutableBitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    // Paths
    val scaleX = mutableBitmap.width.toFloat() / canvasSize.width
    val scaleY = mutableBitmap.height.toFloat() / canvasSize.height

    for (drawPath in state.drawPaths) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = drawPath.strokeWidth * scaleX
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        paint.color = drawPath.color.toArgb()
        val androidPath = android.graphics.Path()
        drawPath.points.forEachIndexed { i, point ->
            val px = point.x * scaleX
            val py = point.y * scaleY
            if (i == 0) androidPath.moveTo(px, py) else androidPath.lineTo(px, py)
        }
        androidCanvas.drawPath(androidPath, paint)
    }

    // Textos/Emojis
    paint.style = Paint.Style.FILL
    for (annotation in state.textAnnotations) {
        paint.textSize = annotation.fontSize * scaleX
        paint.color = annotation.color.toArgb()
        paint.typeface = Typeface.DEFAULT_BOLD
        androidCanvas.drawText(
            annotation.text,
            annotation.position.x * scaleX,
            annotation.position.y * scaleY,
            paint
        )
    }

    // 4. Compressão
    val quality = if (state.hdQuality == MediaQuality.HD) 92 else 80
    val outputStream = ByteArrayOutputStream()
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
        mutableBitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, quality, outputStream)
    } else {
        @Suppress("DEPRECATION")
        mutableBitmap.compress(Bitmap.CompressFormat.WEBP, quality, outputStream)
    }
    mutableBitmap.recycle()

    val fileName = "edited_${System.currentTimeMillis()}.webp"
    val outFile = File(context.filesDir, fileName)
    
    val bytes = outputStream.toByteArray()
    outFile.writeBytes(bytes)
    
    // Garantir flush para o sistema de arquivos antes de retornar
    try {
        outFile.setLastModified(System.currentTimeMillis())
    } catch (e: Exception) {}

    outFile
}

// ─────────────────────────────────────────────────────────────
//  TELA PRINCIPAL DO EDITOR
// ─────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaEditorScreen(
    data: MediaPreviewData,
    onDismiss: () -> Unit,
    onSend: (List<Pair<File?, Uri>>, String, Boolean) -> Unit
) {
    val context = LocalContext.current
    val allUris = remember(data) {
        if (data.uriList.isNotEmpty()) data.uriList else listOf(data.uri)
    }

    // State per-item
    var currentIndex by remember { mutableIntStateOf(0) }
    val stateMap = remember { mutableStateMapOf<Int, MediaEditorState>() }
    val exportedFiles = remember { mutableStateMapOf<Int, File?>() }

    fun currentState() = stateMap.getOrPut(currentIndex) { MediaEditorState() }
    fun updateState(block: MediaEditorState.() -> MediaEditorState) {
        stateMap[currentIndex] = currentState().block()
    }

    var caption by remember { mutableStateOf("") }
    var showColorPalette by remember { mutableStateOf(false) }
    var showCropRatioMenu by remember { mutableStateOf(false) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var pendingTextPosition by remember { mutableStateOf<Offset?>(null) }
    var textInputValue by remember { mutableStateOf("") }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var isSending by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()

    val state = stateMap.getOrPut(currentIndex) { MediaEditorState() }
    val currentUri = allUris[currentIndex]
    val isVideo = !data.isImage || allUris.size > 1 && currentIndex != 0 &&
            currentUri.toString().let { it.contains(".mp4") || it.contains("video") }
    val isCurrentImage = data.isImage && !isVideo

    // Quality selection dialog
    if (showQualityDialog) {
        val currentUri = allUris[currentIndex]
        val res = MediaUtils.getMediaResolution(context, currentUri) ?: (0 to 0)
        val size = MediaUtils.getFileSize(context, currentUri)
        
        val hdRes = "${res.first} x ${res.second}"
        val hdSize = MediaUtils.formatFileSize(size)
        
        // Estimar tamanho padrão (geralmente ~1600px e quality 80, reduçao agressiva)
        val stdRes = if (res.first > 1600 || res.second > 1600) {
            if (res.first > res.second) "1600 x ${(res.second * 1600 / res.first)}"
            else "${(res.first * 1600 / res.second)} x 1600"
        } else hdRes
        val stdSize = MediaUtils.formatFileSize((size * 0.4).toLong()) // Estimativa conservadora de 60% de redução

        QualitySelectionDialog(
            currentQuality = state.hdQuality,
            standardResolution = stdRes,
            standardSize = stdSize,
            hdResolution = hdRes,
            hdSize = hdSize,
            onQualitySelected = { q -> updateState { copy(hdQuality = q) } },
            onDismiss = { showQualityDialog = false }
        )
    }

    // Text input dialog
    if (pendingTextPosition != null) {
        AlertDialog(
            onDismissRequest = { pendingTextPosition = null; textInputValue = "" },
            title = { Text("Adicionar texto") },
            text = {
                TextField(
                    value = textInputValue,
                    onValueChange = { textInputValue = it },
                    placeholder = { Text("Digite aqui...") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val pos = pendingTextPosition!!
                    if (textInputValue.isNotBlank()) {
                        updateState {
                            copy(
                                textAnnotations = textAnnotations + TextAnnotation(
                                    text = textInputValue,
                                    position = pos,
                                    color = selectedColor,
                                    fontSize = fontSize
                                ),
                                activeMode = EditorMode.NONE
                            )
                        }
                    }
                    pendingTextPosition = null
                    textInputValue = ""
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { pendingTextPosition = null; textInputValue = "" }) {
                    Text("Cancelar")
                }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(enabled = true, onClick = {})
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── TOP BAR ──────────────────────────────────────────────
            MediaEditorTopBar(
                isVideo = !isCurrentImage,
                state = state,
                onClose = onDismiss,
                onToggleHD = { showQualityDialog = true },
                onDraw = {
                    updateState {
                        copy(activeMode = if (activeMode == EditorMode.DRAW) EditorMode.NONE else EditorMode.DRAW)
                    }
                    showColorPalette = state.activeMode != EditorMode.DRAW
                },
                onText = {
                    updateState {
                        copy(activeMode = if (activeMode == EditorMode.TEXT) EditorMode.NONE else EditorMode.TEXT)
                    }
                },
                onEmoji = {
                    updateState {
                        copy(activeMode = if (activeMode == EditorMode.EMOJI) EditorMode.NONE else EditorMode.EMOJI)
                    }
                }
            )

            // ── COLOR PALETTE (when in draw/text mode) ───────────────
            AnimatedVisibility(
                visible = showColorPalette && (state.activeMode == EditorMode.DRAW || state.activeMode == EditorMode.TEXT),
                enter = fadeIn(), exit = fadeOut()
            ) {
                ColorPalette(
                    selectedColor = state.selectedColor,
                    onColorSelected = { updateState { copy(selectedColor = it) } }
                )
            }

            // ── CANVAS / VIDEO ────────────────────────────────────────
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                if (isCurrentImage) {
                    MediaEditorCanvas(
                        uri = currentUri,
                        state = state,
                        onCanvasSize = { canvasSize = it },
                        onDragStart = { offset ->
                            when (state.activeMode) {
                                EditorMode.DRAW -> updateState { copy(currentPath = listOf(offset)) }
                                EditorMode.TEXT, EditorMode.EMOJI -> pendingTextPosition = offset
                                else -> {}
                            }
                        },
                        onDrag = { offset ->
                            if (state.activeMode == EditorMode.DRAW && state.currentPath.isNotEmpty()) {
                                updateState { copy(currentPath = currentPath + offset) }
                            }
                        },
                        onDragEnd = {
                            if (state.activeMode == EditorMode.DRAW && state.currentPath.size > 1) {
                                updateState {
                                    copy(
                                        drawPaths = drawPaths + DrawPath(currentPath, selectedColor, strokeWidth),
                                        currentPath = emptyList()
                                    )
                                }
                            }
                        },
                        onCropHandleDrag = { handle, delta ->
                            updateState {
                                when (handle) {
                                    CropHandle.TOP_LEFT -> copy(
                                        cropLeft = (cropLeft + delta.x / canvasSize.width).coerceIn(0f, cropRight - 0.1f),
                                        cropTop = (cropTop + delta.y / canvasSize.height).coerceIn(0f, cropBottom - 0.1f)
                                    )
                                    CropHandle.TOP_RIGHT -> copy(
                                        cropRight = (cropRight + delta.x / canvasSize.width).coerceIn(cropLeft + 0.1f, 1f),
                                        cropTop = (cropTop + delta.y / canvasSize.height).coerceIn(0f, cropBottom - 0.1f)
                                    )
                                    CropHandle.BOTTOM_LEFT -> copy(
                                        cropLeft = (cropLeft + delta.x / canvasSize.width).coerceIn(0f, cropRight - 0.1f),
                                        cropBottom = (cropBottom + delta.y / canvasSize.height).coerceIn(cropTop + 0.1f, 1f)
                                    )
                                    CropHandle.BOTTOM_RIGHT -> copy(
                                        cropRight = (cropRight + delta.x / canvasSize.width).coerceIn(cropLeft + 0.1f, 1f),
                                        cropBottom = (cropBottom + delta.y / canvasSize.height).coerceIn(cropTop + 0.1f, 1f)
                                    )
                                }
                            }
                        }
                    )
                } else {
                    // Video player — sem edição de frame
                    androidx.compose.runtime.key(currentUri) {
                        VideoPlayer(uri = currentUri, mute = false)
                    }
                }
            }

            // ── ACTION BAR (girar, inverter, crop) ───────────────────
            MediaEditorActionBar(
                isVideo = !isCurrentImage,
                state = state,
                showCropRatioMenu = showCropRatioMenu,
                onFlipH = { updateState { copy(isFlippedH = !isFlippedH) } },
                onRotate = { updateState { copy(rotation = (rotation + 90f) % 360f) } },
                onCrop = {
                    updateState {
                        copy(activeMode = if (activeMode == EditorMode.CROP) EditorMode.NONE else EditorMode.CROP)
                    }
                },
                onConfirmCrop = {
                    updateState {
                        copy(activeMode = EditorMode.NONE, cropConfirmed = true)
                    }
                },
                onResetCrop = {
                    updateState {
                        copy(cropLeft = 0.05f, cropTop = 0.05f, cropRight = 0.95f, cropBottom = 0.95f, cropConfirmed = false)
                    }
                },
                onCropRatioMenuToggle = { showCropRatioMenu = !showCropRatioMenu },
                onCropRatioSelected = { ratio ->
                    showCropRatioMenu = false
                    when (ratio) {
                        CropRatio.SQUARE -> updateState {
                            val canvasRatio = canvasSize.width.toFloat() / canvasSize.height.toFloat()
                            val w = (cropRight - cropLeft).coerceIn(0.1f, 1f)
                            val h = (w * canvasRatio).coerceAtMost(1f)
                            val finalW = h / canvasRatio
                            val cx = (cropLeft + cropRight) / 2f
                            val cy = (cropTop + cropBottom) / 2f
                            copy(
                                cropLeft = (cx - finalW / 2).coerceAtLeast(0f),
                                cropTop = (cy - h / 2).coerceAtLeast(0f),
                                cropRight = (cx + finalW / 2).coerceAtMost(1f),
                                cropBottom = (cy + h / 2).coerceAtMost(1f),
                                currentCropRatio = ratio
                            )
                        }
                        CropRatio.RATIO_4_3 -> updateState {
                            val canvasRatio = canvasSize.width.toFloat() / canvasSize.height.toFloat()
                            val w = (cropRight - cropLeft).coerceIn(0.1f, 1f)
                            val h = (w * canvasRatio * 3f / 4f).coerceAtMost(1f)
                            val finalW = h / (canvasRatio * 0.75f)
                            val cx = (cropLeft + cropRight) / 2f
                            val cy = (cropTop + cropBottom) / 2f
                            copy(
                                cropLeft = (cx - finalW / 2).coerceAtLeast(0f),
                                cropTop = (cy - h / 2).coerceAtLeast(0f),
                                cropRight = (cx + finalW / 2).coerceAtMost(1f),
                                cropBottom = (cy + h / 2).coerceAtMost(1f),
                                currentCropRatio = ratio
                            )
                        }
                        CropRatio.RATIO_16_9 -> updateState {
                            val canvasRatio = canvasSize.width.toFloat() / canvasSize.height.toFloat()
                            val w = (cropRight - cropLeft).coerceIn(0.1f, 1f)
                            val h = (w * canvasRatio * 9f / 16f).coerceAtMost(1f)
                            val finalW = h / (canvasRatio * 9f / 16f)
                            val cx = (cropLeft + cropRight) / 2f
                            val cy = (cropTop + cropBottom) / 2f
                            copy(
                                cropLeft = (cx - finalW / 2).coerceAtLeast(0f),
                                cropTop = (cy - h / 2).coerceAtLeast(0f),
                                cropRight = (cx + finalW / 2).coerceAtMost(1f),
                                cropBottom = (cy + h / 2).coerceAtMost(1f),
                                currentCropRatio = ratio
                            )
                        }
                        CropRatio.FREE, CropRatio.ORIGINAL -> updateState {
                            copy(cropLeft = 0.05f, cropTop = 0.05f, cropRight = 0.95f, cropBottom = 0.95f, currentCropRatio = ratio)
                        }
                    }
                }
            )

            // ── MINI GALERIA (múltiplas fotos) ────────────────────────
            if (allUris.size > 1) {
                MediaThumbnailBar(
                    uris = allUris,
                    currentIndex = currentIndex,
                    onSelect = { currentIndex = it }
                )
            }

            // ── LEGENDA + BOTÃO ENVIAR ────────────────────────────────
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 8.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextField(
                        value = caption,
                        onValueChange = { caption = it },
                        placeholder = { Text("Adicione uma legenda...", color = Color.LightGray) },
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(28.dp)),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Send
                        ),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFF202020),
                            unfocusedContainerColor = Color(0xFF202020),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            cursorColor = Color.White
                        ),
                        maxLines = 4,
                        leadingIcon = {
                            Icon(Icons.Default.AddPhotoAlternate, null, tint = Color.Gray, modifier = Modifier.padding(start = 8.dp))
                        }
                    )
                    
                    Spacer(Modifier.width(8.dp))
                    
                    if (isSending) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(50.dp),
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 3.dp
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape)
                                .clickable {
                                    isSending = true
                                    coroutineScope.launch {
                                        val results = allUris.mapIndexed { idx, uri ->
                                            val s = stateMap[idx] ?: MediaEditorState()
                                            val isActuallyVideo = uri.toString().let { it.contains(".mp4") || it.contains("video") }
                                            val isImg = data.isImage && !isActuallyVideo
                                            val exported = if (isImg && canvasSize != IntSize.Zero) {
                                                withContext(Dispatchers.IO) {
                                                    runCatching {
                                                        applyEditsAndExport(context, uri, s, canvasSize)
                                                    }.getOrNull()
                                                }
                                            } else null
                                            Pair(exported, uri)
                                        }
                                        val finalHD = stateMap.values.any { it.hdQuality == MediaQuality.HD }
                                        onSend(results, caption, finalHD)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, "Enviar", tint = Color.White)
                        }
                    }
                }
            }
        }

        // ── EMOJI PICKER (flutuante) ───────────────────────────────
        if (state.activeMode == EditorMode.EMOJI) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .align(Alignment.BottomCenter)
                    .background(Color(0xFF1A1A1A))
                    .padding(8.dp)
            ) {
                val editorEmojis = listOf(
                    "❤️","😍","😂","🥺","😭","🥰","😘","😊","🔥","✨","🎉","💕",
                    "💯","👏","🙏","💪","😎","🤩","😋","🤣","💀","😅","🤔","😴",
                    "👀","🌹","🌸","🌙","⭐","🦋","🎶","💌","🏆","🎁","💎","🌈"
                )
                LazyVerticalGridEmojis(
                    emojis = editorEmojis,
                    onSelected = { emoji ->
                        updateState { copy(activeMode = EditorMode.TEXT) }
                        pendingTextPosition = Offset(canvasSize.width / 2f, canvasSize.height / 2f)
                        textInputValue = emoji
                    }
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────
//  TOP BAR
// ─────────────────────────────────────────────────────────────

@Composable
private fun MediaEditorTopBar(
    isVideo: Boolean,
    state: MediaEditorState,
    onClose: () -> Unit,
    onToggleHD: () -> Unit,
    onDraw: () -> Unit,
    onText: () -> Unit,
    onEmoji: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onClose) {
            Icon(Icons.Default.Close, "Fechar", tint = Color.White)
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            // HD Icon
            IconButton(onClick = onToggleHD) {
                Icon(
                    imageVector = if (state.hdQuality == MediaQuality.HD) Icons.Default.Hd else Icons.Default.HighQuality,
                    contentDescription = "Qualidade HD",
                    tint = if (state.hdQuality == MediaQuality.HD) MaterialTheme.colorScheme.primary else Color.White
                )
            }

            if (!isVideo) {
                // Crop
                IconButton(onClick = {}) { // Action handled below in action bar, but WhatsApp puts it here too
                    Icon(Icons.Default.Crop, "Recortar", tint = Color.White)
                }
                // Emoji
                IconButton(onClick = onEmoji) {
                    Icon(
                        Icons.Default.EmojiEmotions,
                        "Emoji",
                        tint = if (state.activeMode == EditorMode.EMOJI) MaterialTheme.colorScheme.primary else Color.White
                    )
                }
                // Texto
                IconButton(onClick = onText) {
                    Icon(
                        Icons.Default.TextFields,
                        "Texto",
                        tint = if (state.activeMode == EditorMode.TEXT) MaterialTheme.colorScheme.primary else Color.White
                    )
                }
                // Desenho
                IconButton(onClick = onDraw) {
                    Icon(
                        Icons.Default.Brush,
                        "Desenho",
                        tint = if (state.activeMode == EditorMode.DRAW) MaterialTheme.colorScheme.primary else Color.White
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────
//  CANVAS INTERATIVO
// ─────────────────────────────────────────────────────────────

enum class CropHandle { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT }

@Composable
private fun MediaEditorCanvas(
    uri: Uri,
    state: MediaEditorState,
    onCanvasSize: (IntSize) -> Unit,
    onDragStart: (Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onCropHandleDrag: (CropHandle, Offset) -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current
    val handleSize = with(density) { 24.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned {
                val newSize = IntSize(it.size.width, it.size.height)
                if (newSize != size) {
                    size = newSize
                    onCanvasSize(newSize)
                }
            }
    ) {
        // Imagem base com transformações
        AsyncImage(
            model = uri,
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationZ = state.rotation
                    scaleX = (if (state.isFlippedH) -1f else 1f) * scale
                    scaleY = (if (state.isFlippedV) -1f else 1f) * scale
                    translationX = offset.x
                    translationY = offset.y
                }
                .then(
                    if (state.activeMode == EditorMode.NONE || state.activeMode == EditorMode.DRAW ||
                        state.activeMode == EditorMode.TEXT || state.activeMode == EditorMode.EMOJI
                    ) {
                        Modifier.pointerInput(state.activeMode) {
                            if (state.activeMode == EditorMode.DRAW) {
                                detectDragGestures(
                                    onDragStart = { onDragStart(it) },
                                    onDrag = { _, delta ->
                                        val lastPoint = (state.currentPath.lastOrNull() ?: Offset.Zero)
                                        onDrag(lastPoint + delta)
                                    },
                                    onDragEnd = onDragEnd
                                )
                            }
                        }.pointerInput(state.activeMode) {
                            if (state.activeMode == EditorMode.TEXT || state.activeMode == EditorMode.EMOJI) {
                                detectTapGestures { onDragStart(it) }
                            }
                        }.pointerInput(state.activeMode) {
                            if (state.activeMode == EditorMode.NONE) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    scale = (scale * zoom).coerceIn(0.5f, 5f)
                                    offset += pan
                                }
                            }
                        }
                    } else Modifier
                ),
            contentScale = ContentScale.Fit
        )

        // Overlay de anotações (Canvas Compose)
        if (state.drawPaths.isNotEmpty() || state.currentPath.isNotEmpty() || state.textAnnotations.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Traços salvos
                for (drawPath in state.drawPaths) {
                    if (drawPath.points.size < 2) continue
                    val path = Path()
                    drawPath.points.forEachIndexed { i, pt ->
                        if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                    }
                    drawPath(path, drawPath.color, style = Stroke(width = drawPath.strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                // Traço atual (em tempo real)
                if (state.currentPath.size >= 2) {
                    val path = Path()
                    state.currentPath.forEachIndexed { i, pt ->
                        if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                    }
                    drawPath(path, state.selectedColor, style = Stroke(width = state.strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                // Textos
                for (annotation in state.textAnnotations) {
                    drawContext.canvas.nativeCanvas.drawText(
                        annotation.text,
                        annotation.position.x,
                        annotation.position.y,
                        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            textSize = annotation.fontSize
                            color = annotation.color.toArgb()
                            typeface = android.graphics.Typeface.DEFAULT_BOLD
                            setShadowLayer(3f, 2f, 2f, android.graphics.Color.BLACK)
                        }
                    )
                }
            }
        }

        // Overlay de Crop
        if (state.activeMode == EditorMode.CROP && size != IntSize.Zero) {
            CropOverlay(
                state = state,
                canvasSize = size,
                handleSize = handleSize,
                onHandleDrag = onCropHandleDrag
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────
//  CROP OVERLAY
// ─────────────────────────────────────────────────────────────

@Composable
private fun CropOverlay(
    state: MediaEditorState,
    canvasSize: IntSize,
    handleSize: Float,
    onHandleDrag: (CropHandle, Offset) -> Unit
) {
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    ) {
        val left = state.cropLeft * canvasSize.width
        val top = state.cropTop * canvasSize.height
        val right = state.cropRight * canvasSize.width
        val bottom = state.cropBottom * canvasSize.height

        // Fundo escurecido fora do crop
        drawRect(Color.Black.copy(alpha = 0.55f))
        // Limpa área do crop
        drawRect(
            color = Color.Transparent,
            topLeft = Offset(left, top),
            size = Size(right - left, bottom - top),
            blendMode = BlendMode.Clear
        )
        // Borda branca
        drawRect(
            color = Color.White,
            topLeft = Offset(left, top),
            size = Size(right - left, bottom - top),
            style = Stroke(width = 2f)
        )
        // Grade "regra dos terços"
        val thirdW = (right - left) / 3f
        val thirdH = (bottom - top) / 3f
        for (i in 1..2) {
            drawLine(Color.White.copy(alpha = 0.4f), Offset(left + thirdW * i, top), Offset(left + thirdW * i, bottom), strokeWidth = 1f)
            drawLine(Color.White.copy(alpha = 0.4f), Offset(left, top + thirdH * i), Offset(right, top + thirdH * i), strokeWidth = 1f)
        }
        // Alças nos cantos
        val hs = handleSize
        val corners = listOf(
            Offset(left - hs / 2, top - hs / 2),
            Offset(right - hs / 2, top - hs / 2),
            Offset(left - hs / 2, bottom - hs / 2),
            Offset(right - hs / 2, bottom - hs / 2)
        )
        corners.forEach { corner ->
            drawRect(color = Color.White, topLeft = corner, size = Size(hs, hs))
        }
    }

    // Drag gesture detectors para cada alça
    val hs = with(LocalDensity.current) { 40.dp.toPx() }
    CropHandle.entries.forEachIndexed { i, handle ->
        val xFrac = if (handle == CropHandle.TOP_LEFT || handle == CropHandle.BOTTOM_LEFT) state.cropLeft else state.cropRight
        val yFrac = if (handle == CropHandle.TOP_LEFT || handle == CropHandle.TOP_RIGHT) state.cropTop else state.cropBottom
        Box(
            modifier = Modifier
                .offset(
                    x = with(LocalDensity.current) { (xFrac * canvasSize.width - hs / 2).toDp() },
                    y = with(LocalDensity.current) { (yFrac * canvasSize.height - hs / 2).toDp() }
                )
                .size(with(LocalDensity.current) { hs.toDp() })
                .pointerInput(handle, state.cropLeft, state.cropTop, state.cropRight, state.cropBottom) {
                    detectDragGestures { _, dragAmount ->
                        onHandleDrag(handle, dragAmount)
                    }
                }
        )
    }
}

// ─────────────────────────────────────────────────────────────
//  ACTION BAR (girar, inverter, crop)
// ─────────────────────────────────────────────────────────────

@Composable
private fun MediaEditorActionBar(
    isVideo: Boolean,
    state: MediaEditorState,
    showCropRatioMenu: Boolean,
    onFlipH: () -> Unit,
    onRotate: () -> Unit,
    onCrop: () -> Unit,
    onConfirmCrop: () -> Unit,
    onResetCrop: () -> Unit,
    onCropRatioMenuToggle: () -> Unit,
    onCropRatioSelected: (CropRatio) -> Unit
) {
    val alpha = if (isVideo) 0.35f else 1f

    if (state.activeMode == EditorMode.CROP) {
        // Barra de confirmação do crop
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF1A1A1A))
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onResetCrop) { Text("Resetar", color = Color.White) }

            // Ratio menu
            Box {
                TextButton(onClick = onCropRatioMenuToggle) {
                    Text(state.currentCropRatio.label, color = Color.White)
                    Icon(Icons.Default.ArrowDropDown, null, tint = Color.White)
                }
                DropdownMenu(expanded = showCropRatioMenu, onDismissRequest = onCropRatioMenuToggle) {
                    CropRatio.entries.forEach { ratio ->
                        DropdownMenuItem(
                            text = { Text(ratio.label) },
                            onClick = { onCropRatioSelected(ratio) }
                        )
                    }
                }
            }

            TextButton(onClick = onConfirmCrop) { Text("✓ Confirmar", color = MaterialTheme.colorScheme.primary) }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF1A1A1A))
                .padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Inverter horizontal
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onFlipH, enabled = !isVideo) {
                    Icon(Icons.Default.Flip, "Inverter", tint = Color.White.copy(alpha = alpha), modifier = Modifier.size(26.dp))
                }
                Text("Inverter", color = Color.White.copy(alpha = alpha), fontSize = 11.sp)
            }

            // Girar
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onRotate, enabled = !isVideo) {
                    Icon(Icons.Default.RotateRight, "Girar", tint = Color.White.copy(alpha = alpha), modifier = Modifier.size(26.dp))
                }
                Text("Girar", color = Color.White.copy(alpha = alpha), fontSize = 11.sp)
            }

            // Crop
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onCrop, enabled = !isVideo) {
                    Icon(
                        Icons.Default.Crop,
                        "Crop",
                        tint = if (state.activeMode == EditorMode.CROP) MaterialTheme.colorScheme.primary
                        else Color.White.copy(alpha = alpha),
                        modifier = Modifier.size(26.dp)
                    )
                }
                Text("Crop", color = Color.White.copy(alpha = alpha), fontSize = 11.sp)
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────
//  PALETA DE CORES
// ─────────────────────────────────────────────────────────────

@Composable
private fun ColorPalette(
    selectedColor: Color,
    onColorSelected: (Color) -> Unit
) {
    val colors = listOf(
        Color.White, Color.Black, Color.Red, Color(0xFFFF6B35),
        Color.Yellow, Color(0xFF4CAF50), Color.Cyan, Color(0xFF2196F3),
        Color(0xFF9C27B0), Color(0xFFE91E63), Color(0xFF795548), Color(0xFF607D8B)
    )
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF1A1A1A))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(colors.size) { i ->
            val c = colors[i]
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(c)
                    .then(
                        if (c == selectedColor) Modifier.border(3.dp, Color.White, CircleShape)
                        else Modifier
                    )
                    .clickable { onColorSelected(c) }
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────
//  MINI GALERIA
// ─────────────────────────────────────────────────────────────

@Composable
private fun MediaThumbnailBar(
    uris: List<Uri>,
    currentIndex: Int,
    onSelect: (Int) -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0D0D0D))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        itemsIndexed(uris) { idx, uri ->
            val isSelected = idx == currentIndex
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(
                        width = if (isSelected) 2.dp else 0.dp,
                        color = if (isSelected) Color.White else Color.Transparent,
                        shape = RoundedCornerShape(8.dp)
                    )
                    .clickable { onSelect(idx) }
            ) {
                AsyncImage(
                    model = uri,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                if (isSelected) {
                    Box(modifier = Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.15f)))
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────
//  EMOJI GRID (para o editor)
// ─────────────────────────────────────────────────────────────

@Composable
private fun LazyVerticalGridEmojis(
    emojis: List<String>,
    onSelected: (String) -> Unit
) {
    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
        columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(6),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(emojis.size) { i ->
            Box(
                modifier = Modifier
                    .aspectRatio(1f)
                    .clickable { onSelected(emojis[i]) },
                contentAlignment = Alignment.Center
            ) {
                Text(emojis[i], fontSize = 26.sp)
            }
        }
    }
}
