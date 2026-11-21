package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.viewmodel.StreamixUiState
import java.io.ByteArrayOutputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private enum class LogoBadgeShape(val label: String) {
    TRANSPARENT("Transparente"),
    ROUNDED_SQUARE("Cuadrado"),
    CIRCLE("Círculo"),
    PILL("Cápsula")
}

private data class LogoStroke(
    val points: List<Offset>,
    val colorArgb: Int,
    val widthRatio: Float,
    val isEraser: Boolean = false
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LogoDesignerScreen(
    uiState: StreamixUiState,
    onBack: () -> Unit,
    onSaveDrawnLogo: (pngBytes: ByteArray, brandName: String, brandNameColorHex: Long?) -> Unit,
    onImportLogoImage: (uri: Uri, brandName: String, brandNameColorHex: Long?) -> Unit,
    onResetLogo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val modAccent = Color(uiState.preferences.modSettings.modAccentHex)
    val modAccentArgb = modAccent.toArgb()

    var brandName by remember(uiState.preferences.customBrandName) {
        mutableStateOf(uiState.preferences.customBrandName)
    }
    var brandNameColorHex by remember(uiState.preferences.customBrandNameColorHex) {
        mutableStateOf(uiState.preferences.customBrandNameColorHex)
    }
    var badgeShape by remember { mutableStateOf(LogoBadgeShape.ROUNDED_SQUARE) }
    var badgeFillArgb by remember { mutableIntStateOf(modAccentArgb) }
    var brushColorArgb by remember { mutableIntStateOf(Color.White.toArgb()) }
    var brushWidthRatio by remember { mutableFloatStateOf(0.055f) }
    var isEraser by remember { mutableStateOf(false) }

    val strokes = remember {
        mutableStateListOf<LogoStroke>().apply {
            addAll(buildPlayTemplateStrokes(Color.White.toArgb()))
        }
    }
    var activePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImportLogoImage(uri, brandName, brandNameColorHex)
            onBack()
        }
    }

    val paletteColors = remember(modAccentArgb) {
        listOf(
            Color.White.toArgb(),
            0xFF101018.toInt(),
            modAccentArgb,
            0xFF00E5FF.toInt(),
            0xFFFFC400.toInt(),
            0xFFA855F7.toInt(),
            0xFF00E676.toInt(),
            0xFFFF6D00.toInt(),
            0xFFFF2E4C.toInt()
        ).distinct()
    }

    val strokeWidths = listOf(
        0.028f to "Fino",
        0.055f to "Medio",
        0.095f to "Grueso",
        0.145f to "Extra"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("logo_designer_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Atrás"
                    )
                }
                Text(
                    text = "Diseñador de Logo",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            Button(
                onClick = {
                    val pngBytes = renderLogoToPng(
                        strokes = strokes.toList(),
                        badgeShape = badgeShape,
                        badgeFillArgb = badgeFillArgb
                    )
                    onSaveDrawnLogo(pngBytes, brandName, brandNameColorHex)
                    onBack()
                },
                colors = ButtonDefaults.buttonColors(containerColor = modAccent),
                modifier = Modifier.testTag("logo_designer_save_btn")
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Aplicar")
            }
        }

        // Live Header Preview Card
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Vista en cabecera:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .size(32.dp)
                            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    ) {
                        drawLogoArtwork(
                            strokes = strokes,
                            activePoints = activePoints,
                            activeColorArgb = brushColorArgb,
                            activeWidthRatio = brushWidthRatio,
                            activeIsEraser = isEraser,
                            badgeShape = badgeShape,
                            badgeFillArgb = badgeFillArgb
                        )
                    }
                    if (brandName.isNotBlank()) {
                        Text(
                            text = brandName,
                            style = MaterialTheme.typography.titleMedium,
                            color = brandNameColorHex?.let { Color(it) } ?: Color.Unspecified,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Interactive Drawing Artboard
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val boardWidth = if (maxWidth > 340.dp) 320.dp else maxWidth
            Box(
                modifier = Modifier
                    .widthIn(max = boardWidth)
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.5.dp, modAccent.copy(alpha = 0.65f), RoundedCornerShape(24.dp))
            ) {
                // Checkerboard transparency backdrop
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cells = 12
                    val cellSize = size.width / cells
                    for (r in 0 until cells) {
                        for (c in 0 until cells) {
                            val isLightCell = (r + c) % 2 == 0
                            drawRect(
                                color = if (isLightCell) Color(0xFF23242E) else Color(0xFF191A22),
                                topLeft = Offset(c * cellSize, r * cellSize),
                                size = Size(cellSize + 0.5f, cellSize + 0.5f)
                            )
                        }
                    }
                }

                // Interactive offscreen-composited artwork layer (supports real eraser!)
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .testTag("logo_drawing_canvas")
                        .pointerInput(brushColorArgb, brushWidthRatio, isEraser) {
                            detectTapGestures { offset ->
                                val nx = (offset.x / size.width).coerceIn(0f, 1f)
                                val ny = (offset.y / size.height).coerceIn(0f, 1f)
                                strokes.add(
                                    LogoStroke(
                                        points = listOf(Offset(nx, ny), Offset(nx + 0.001f, ny + 0.001f)),
                                        colorArgb = brushColorArgb,
                                        widthRatio = brushWidthRatio,
                                        isEraser = isEraser
                                    )
                                )
                            }
                        }
                        .pointerInput(brushColorArgb, brushWidthRatio, isEraser) {
                            detectDragGestures(
                                onDragStart = { start ->
                                    val nx = (start.x / size.width).coerceIn(0f, 1f)
                                    val ny = (start.y / size.height).coerceIn(0f, 1f)
                                    activePoints = listOf(Offset(nx, ny))
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val nx = (change.position.x / size.width).coerceIn(0f, 1f)
                                    val ny = (change.position.y / size.height).coerceIn(0f, 1f)
                                    activePoints = activePoints + Offset(nx, ny)
                                },
                                onDragEnd = {
                                    if (activePoints.isNotEmpty()) {
                                        strokes.add(
                                            LogoStroke(
                                                points = activePoints,
                                                colorArgb = brushColorArgb,
                                                widthRatio = brushWidthRatio,
                                                isEraser = isEraser
                                            )
                                        )
                                        activePoints = emptyList()
                                    }
                                },
                                onDragCancel = {
                                    activePoints = emptyList()
                                }
                            )
                        }
                ) {
                    drawLogoArtwork(
                        strokes = strokes,
                        activePoints = activePoints,
                        activeColorArgb = brushColorArgb,
                        activeWidthRatio = brushWidthRatio,
                        activeIsEraser = isEraser,
                        badgeShape = badgeShape,
                        badgeFillArgb = badgeFillArgb
                    )
                }
            }
        }

        // Quick Actions Row: Brush / Eraser / Undo / Clear
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = !isEraser,
                onClick = { isEraser = false },
                label = { Text("Pincel") },
                leadingIcon = {
                    Icon(Icons.Filled.Brush, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = modAccent,
                    selectedLabelColor = Color.White,
                    selectedLeadingIconColor = Color.White
                )
            )
            FilterChip(
                selected = isEraser,
                onClick = { isEraser = true },
                label = { Text("Borrador") },
                leadingIcon = {
                    Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = modAccent,
                    selectedLabelColor = Color.White,
                    selectedLeadingIconColor = Color.White
                )
            )

            Spacer(modifier = Modifier.weight(1f))

            IconButton(
                onClick = {
                    if (strokes.isNotEmpty()) {
                        strokes.removeAt(strokes.lastIndex)
                    }
                },
                enabled = strokes.isNotEmpty(),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Deshacer trazo"
                )
            }
            IconButton(
                onClick = { strokes.clear() },
                enabled = strokes.isNotEmpty(),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("logo_clear_canvas_btn")
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteSweep,
                    contentDescription = "Limpiar lienzo",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }

        // Brush Color Palette
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Color de trazo",
                style = MaterialTheme.typography.titleSmall
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(paletteColors) { argb ->
                    val selected = !isEraser && brushColorArgb == argb
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .border(
                                width = if (selected) 3.dp else 1.5.dp,
                                color = if (selected) modAccent else MaterialTheme.colorScheme.outline,
                                shape = CircleShape
                            )
                            .clickable {
                                isEraser = false
                                brushColorArgb = argb
                            }
                    )
                }
            }
        }

        // Stroke Width Chips
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Grosor",
                style = MaterialTheme.typography.titleSmall
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                strokeWidths.forEach { (ratio, label) ->
                    FilterChip(
                        selected = brushWidthRatio == ratio,
                        onClick = { brushWidthRatio = ratio },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = modAccent,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        // Badge Background Shape + Color
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Fondo base del logo",
                style = MaterialTheme.typography.titleSmall
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(LogoBadgeShape.entries, key = { it.name }) { shape ->
                    FilterChip(
                        selected = badgeShape == shape,
                        onClick = { badgeShape = shape },
                        label = { Text(shape.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = modAccent,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
            if (badgeShape != LogoBadgeShape.TRANSPARENT) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(paletteColors) { argb ->
                        val selected = badgeFillArgb == argb
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(argb))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { badgeFillArgb = argb }
                        )
                    }
                }
            }
        }

        // Starter Vector Templates to Combine / Draw Over
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Agregar figuras base (puedes dibujar encima)",
                style = MaterialTheme.typography.titleSmall
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    AssistChip(
                        onClick = { strokes.addAll(buildPlayTemplateStrokes(brushColorArgb)) },
                        label = { Text("Play") }
                    )
                }
                item {
                    AssistChip(
                        onClick = { strokes.addAll(buildBoltTemplateStrokes(brushColorArgb)) },
                        label = { Text("Rayo") }
                    )
                }
                item {
                    AssistChip(
                        onClick = { strokes.addAll(buildStarTemplateStrokes(brushColorArgb)) },
                        label = { Text("Estrella") }
                    )
                }
                item {
                    AssistChip(
                        onClick = { strokes.addAll(buildCrownTemplateStrokes(brushColorArgb)) },
                        label = { Text("Corona") }
                    )
                }
                item {
                    AssistChip(
                        onClick = { strokes.addAll(buildHeartTemplateStrokes(brushColorArgb)) },
                        label = { Text("Corazón") }
                    )
                }
            }
        }

        // Brand Label Next to Logo
        OutlinedTextField(
            value = brandName,
            onValueChange = { if (it.length <= 18) brandName = it },
            label = { Text("Texto junto al logo (opcional)") },
            placeholder = { Text("YouMod") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("logo_brand_name_input")
        )

        // App Name Text Color Picker
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Color del nombre de la app",
                style = MaterialTheme.typography.titleSmall
            )
            val nameColors = listOf(
                0xFFFFFFFFL,
                0xFFFF2E4CL,
                0xFF00E5FFL,
                0xFFFFC400L,
                0xFFA855F7L,
                0xFF00E676L,
                0xFFFF6D00L,
                0xFFEC4899L,
                0xFF14141BL
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item {
                    FilterChip(
                        selected = brandNameColorHex == null,
                        onClick = { brandNameColorHex = null },
                        label = { Text("Auto") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = modAccent,
                            selectedLabelColor = Color.White
                        )
                    )
                }
                items(nameColors) { hex ->
                    val selected = brandNameColorHex == hex
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .border(
                                width = if (selected) 3.dp else 1.5.dp,
                                color = if (selected) modAccent else MaterialTheme.colorScheme.outline,
                                shape = CircleShape
                            )
                            .clickable { brandNameColorHex = hex }
                    )
                }
            }
        }

        // Gallery Import + Reset Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    imagePickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.Image,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Importar PNG")
            }

            TextButton(
                onClick = {
                    onResetLogo()
                    onBack()
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.Restore,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Logo original")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

private fun DrawScope.drawLogoArtwork(
    strokes: List<LogoStroke>,
    activePoints: List<Offset>,
    activeColorArgb: Int,
    activeWidthRatio: Float,
    activeIsEraser: Boolean,
    badgeShape: LogoBadgeShape,
    badgeFillArgb: Int
) {
    val w = size.width
    val h = size.height
    val fillColor = Color(badgeFillArgb)

    when (badgeShape) {
        LogoBadgeShape.TRANSPARENT -> Unit
        LogoBadgeShape.ROUNDED_SQUARE -> {
            drawRoundRect(
                color = fillColor,
                topLeft = Offset(w * 0.04f, h * 0.04f),
                size = Size(w * 0.92f, h * 0.92f),
                cornerRadius = CornerRadius(w * 0.22f, h * 0.22f)
            )
        }
        LogoBadgeShape.CIRCLE -> {
            drawCircle(
                color = fillColor,
                radius = w * 0.46f,
                center = Offset(w * 0.5f, h * 0.5f)
            )
        }
        LogoBadgeShape.PILL -> {
            drawRoundRect(
                color = fillColor,
                topLeft = Offset(w * 0.04f, h * 0.16f),
                size = Size(w * 0.92f, h * 0.68f),
                cornerRadius = CornerRadius(w * 0.24f, h * 0.24f)
            )
        }
    }

    strokes.forEach { stroke ->
        drawNormalizedStroke(stroke.points, stroke.colorArgb, stroke.widthRatio, stroke.isEraser)
    }
    if (activePoints.isNotEmpty()) {
        drawNormalizedStroke(activePoints, activeColorArgb, activeWidthRatio, activeIsEraser)
    }
}

private fun DrawScope.drawNormalizedStroke(
    points: List<Offset>,
    colorArgb: Int,
    widthRatio: Float,
    isEraser: Boolean
) {
    if (points.isEmpty()) return
    val w = size.width
    val h = size.height
    val strokePx = (w * widthRatio).coerceAtLeast(1.5f)
    val path = Path().apply {
        val first = points.first()
        moveTo(first.x * w, first.y * h)
        if (points.size == 1) {
            lineTo(first.x * w + 0.5f, first.y * h + 0.5f)
        } else {
            for (i in 1 until points.size) {
                val prev = points[i - 1]
                val curr = points[i]
                val midX = (prev.x + curr.x) * 0.5f * w
                val midY = (prev.y + curr.y) * 0.5f * h
                quadraticTo(prev.x * w, prev.y * h, midX, midY)
            }
            val last = points.last()
            lineTo(last.x * w, last.y * h)
        }
    }

    drawPath(
        path = path,
        color = if (isEraser) Color.Transparent else Color(colorArgb),
        style = Stroke(
            width = strokePx,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        ),
        blendMode = if (isEraser) BlendMode.Clear else BlendMode.SrcOver
    )
}

private fun renderLogoToPng(
    strokes: List<LogoStroke>,
    badgeShape: LogoBadgeShape,
    badgeFillArgb: Int
): ByteArray {
    val sizePx = 512
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    val s = sizePx.toFloat()

    val bgPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        style = AndroidPaint.Style.FILL
        color = badgeFillArgb
    }

    when (badgeShape) {
        LogoBadgeShape.TRANSPARENT -> Unit
        LogoBadgeShape.ROUNDED_SQUARE -> {
            canvas.drawRoundRect(
                RectF(s * 0.04f, s * 0.04f, s * 0.96f, s * 0.96f),
                s * 0.22f,
                s * 0.22f,
                bgPaint
            )
        }
        LogoBadgeShape.CIRCLE -> {
            canvas.drawCircle(s * 0.5f, s * 0.5f, s * 0.46f, bgPaint)
        }
        LogoBadgeShape.PILL -> {
            canvas.drawRoundRect(
                RectF(s * 0.04f, s * 0.16f, s * 0.96f, s * 0.84f),
                s * 0.24f,
                s * 0.24f,
                bgPaint
            )
        }
    }

    val strokePaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        style = AndroidPaint.Style.STROKE
        strokeCap = AndroidPaint.Cap.ROUND
        strokeJoin = AndroidPaint.Join.ROUND
    }
    val clearXfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)

    strokes.forEach { stroke ->
        if (stroke.points.isEmpty()) return@forEach
        strokePaint.color = stroke.colorArgb
        strokePaint.strokeWidth = (s * stroke.widthRatio).coerceAtLeast(2f)
        strokePaint.xfermode = if (stroke.isEraser) clearXfermode else null

        val path = AndroidPath().apply {
            val first = stroke.points.first()
            moveTo(first.x * s, first.y * s)
            if (stroke.points.size == 1) {
                lineTo(first.x * s + 0.5f, first.y * s + 0.5f)
            } else {
                for (i in 1 until stroke.points.size) {
                    val prev = stroke.points[i - 1]
                    val curr = stroke.points[i]
                    val midX = (prev.x + curr.x) * 0.5f * s
                    val midY = (prev.y + curr.y) * 0.5f * s
                    quadTo(prev.x * s, prev.y * s, midX, midY)
                }
                val last = stroke.points.last()
                lineTo(last.x * s, last.y * s)
            }
        }
        canvas.drawPath(path, strokePaint)
    }

    val out = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
    bitmap.recycle()
    return out.toByteArray()
}

private fun buildPlayTemplateStrokes(colorArgb: Int): List<LogoStroke> = listOf(
    LogoStroke(
        points = listOf(
            Offset(0.36f, 0.27f),
            Offset(0.73f, 0.50f),
            Offset(0.36f, 0.73f),
            Offset(0.36f, 0.27f)
        ),
        colorArgb = colorArgb,
        widthRatio = 0.065f
    )
)

private fun buildBoltTemplateStrokes(colorArgb: Int): List<LogoStroke> = listOf(
    LogoStroke(
        points = listOf(
            Offset(0.56f, 0.16f),
            Offset(0.32f, 0.52f),
            Offset(0.51f, 0.52f),
            Offset(0.42f, 0.84f),
            Offset(0.70f, 0.45f),
            Offset(0.51f, 0.45f),
            Offset(0.56f, 0.16f)
        ),
        colorArgb = colorArgb,
        widthRatio = 0.055f
    )
)

private fun buildStarTemplateStrokes(colorArgb: Int): List<LogoStroke> {
    val pts = mutableListOf<Offset>()
    val cx = 0.5f
    val cy = 0.5f
    val outer = 0.34f
    val inner = 0.15f
    for (i in 0..10) {
        val angle = -PI / 2.0 + i * PI / 5.0
        val r = if (i % 2 == 0) outer else inner
        pts.add(Offset(cx + (r * cos(angle)).toFloat(), cy + (r * sin(angle)).toFloat()))
    }
    return listOf(LogoStroke(points = pts, colorArgb = colorArgb, widthRatio = 0.055f))
}

private fun buildCrownTemplateStrokes(colorArgb: Int): List<LogoStroke> = listOf(
    LogoStroke(
        points = listOf(
            Offset(0.20f, 0.72f),
            Offset(0.20f, 0.34f),
            Offset(0.36f, 0.54f),
            Offset(0.50f, 0.26f),
            Offset(0.64f, 0.54f),
            Offset(0.80f, 0.34f),
            Offset(0.80f, 0.72f),
            Offset(0.20f, 0.72f)
        ),
        colorArgb = colorArgb,
        widthRatio = 0.055f
    )
)

private fun buildHeartTemplateStrokes(colorArgb: Int): List<LogoStroke> = listOf(
    LogoStroke(
        points = listOf(
            Offset(0.50f, 0.78f),
            Offset(0.20f, 0.52f),
            Offset(0.22f, 0.30f),
            Offset(0.38f, 0.25f),
            Offset(0.50f, 0.37f),
            Offset(0.62f, 0.25f),
            Offset(0.78f, 0.30f),
            Offset(0.80f, 0.52f),
            Offset(0.50f, 0.78f)
        ),
        colorArgb = colorArgb,
        widthRatio = 0.055f
    )
)
