package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CommentBank
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.preferences.AppBackgroundPreset
import com.example.data.preferences.ModSettings
import com.example.ui.components.BrandLogoBadge
import com.example.ui.viewmodel.StreamixUiState
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModsStudioScreen(
    uiState: StreamixUiState,
    onUpdateModSettings: ((ModSettings) -> ModSettings) -> Unit,
    onSelectBackgroundPreset: (AppBackgroundPreset) -> Unit,
    onImportCustomBackground: (Uri) -> Unit,
    onClearCustomBackground: () -> Unit,
    onImportCustomBackgroundVideo: (Uri) -> Unit,
    onClearCustomBackgroundVideo: () -> Unit,
    onBackgroundDimChanged: (Float) -> Unit,
    onOpenLogoDesigner: () -> Unit,
    onSelectBrandNameColor: (Long?) -> Unit,
    onSelectSearchIconColor: (Long?) -> Unit,
    onClearCustomLogo: () -> Unit,
    onApplyAndOpenYouTube: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settings = uiState.preferences.modSettings
    val telemetry = uiState.modTelemetry
    val accentColor = Color(settings.modAccentHex)
    val currentPreset = uiState.preferences.backgroundPreset
    val customImageFile = uiState.preferences.customBackgroundImagePath
        ?.let { File(it) }
        ?.takeIf { it.exists() }
    val customVideoFile = uiState.preferences.customBackgroundVideoPath
        ?.let { File(it) }
        ?.takeIf { it.exists() }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImportCustomBackground(uri)
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImportCustomBackgroundVideo(uri)
        }
    }

    var cssDraft by rememberSaveable(settings.customCssPatch) {
        mutableStateOf(settings.customCssPatch)
    }

    val accentSwatches = listOf(
        0xFFFF2E4C to "Crimson",
        0xFF00E5FF to "Cyan",
        0xFFA855F7 to "Violeta",
        0xFF00E676 to "Esmeralda",
        0xFFFFB300 to "Ámbar"
    )

    val selectablePresets = AppBackgroundPreset.entries.filter {
        it != AppBackgroundPreset.CUSTOM_IMAGE && it != AppBackgroundPreset.CUSTOM_VIDEO
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Estudio de Mods",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Personaliza el fondo de YouMod y modifica la reproducción en tiempo real.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Custom Drawn Brand Logo Card
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Logo y Nombre de la App",
                                style = MaterialTheme.typography.titleMedium
                            )
                            BrandLogoBadge(
                                customLogoPath = uiState.preferences.customLogoPath,
                                brandName = uiState.preferences.customBrandName.ifBlank { "(Solo dibujo)" },
                                accentColor = accentColor,
                                brandNameColor = uiState.preferences.customBrandNameColorHex?.let { Color(it) },
                                iconSize = 36.dp
                            )
                            Text(
                                text = "Dibuja tu propio ícono o cambia el color del nombre.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                onClick = onOpenLogoDesigner,
                                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                                modifier = Modifier.testTag("studio_open_logo_designer_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Brush,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Dibujar")
                            }
                            if (uiState.preferences.customLogoPath != null ||
                                uiState.preferences.customBrandNameColorHex != null ||
                                uiState.preferences.customBrandName != "YouMod"
                            ) {
                                TextButton(onClick = onClearCustomLogo) {
                                    Text("Restablecer")
                                }
                            }
                        }
                    }

                    // Quick Color Picker for App Name
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Color del nombre",
                            style = MaterialTheme.typography.labelLarge
                        )
                        val nameColorOptions = listOf(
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
                                    selected = uiState.preferences.customBrandNameColorHex == null,
                                    onClick = { onSelectBrandNameColor(null) },
                                    label = { Text("Auto") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = accentColor,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                            items(nameColorOptions) { hex ->
                                val selected = uiState.preferences.customBrandNameColorHex == hex
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(Color(hex))
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) accentColor else MaterialTheme.colorScheme.outline,
                                            shape = CircleShape
                                        )
                                        .clickable { onSelectBrandNameColor(hex) }
                                        .testTag("brand_name_color_${hex.toString(16)}")
                                )
                            }
                        }
                    }

                    // Color Picker for Search Magnifying Glass Icon
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val activeSearchColor = uiState.preferences.searchIconColorHex?.let { Color(it) }
                            ?: MaterialTheme.colorScheme.onSurface
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Color de la lupita de búsqueda",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = CircleShape
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = "Vista previa lupita de búsqueda",
                                    tint = activeSearchColor,
                                    modifier = Modifier
                                        .padding(6.dp)
                                        .size(18.dp)
                                )
                            }
                        }
                        val searchColorOptions = listOf(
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
                                    selected = uiState.preferences.searchIconColorHex == null,
                                    onClick = { onSelectSearchIconColor(null) },
                                    label = { Text("Auto") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = accentColor,
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("search_icon_color_auto")
                                )
                            }
                            items(searchColorOptions) { hex ->
                                val selected = uiState.preferences.searchIconColorHex == hex
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(Color(hex))
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) accentColor else MaterialTheme.colorScheme.outline,
                                            shape = CircleShape
                                        )
                                        .clickable { onSelectSearchIconColor(hex) }
                                        .testTag("search_icon_color_${hex.toString(16)}")
                                )
                            }
                        }
                    }
                }
            }
        }

        // App Background Customizer Card
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Wallpaper,
                                contentDescription = null,
                                tint = accentColor
                            )
                            Text(
                                text = "Fondo de la Aplicación",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        Text(
                            text = currentPreset.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = accentColor
                        )
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(selectablePresets, key = { it.name }) { preset ->
                            val selected = currentPreset == preset
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .width(74.dp)
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable { onSelectBackgroundPreset(preset) }
                                    .padding(4.dp)
                                    .testTag("bg_preset_${preset.name}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 64.dp, height = 46.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    Color(preset.startHex),
                                                    Color(preset.endHex)
                                                )
                                            )
                                        )
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) accentColor else MaterialTheme.colorScheme.outline,
                                            shape = RoundedCornerShape(12.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = preset.label,
                                            tint = if (preset.isLight) Color.Black else Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    // Custom Gallery Photo & Muted Video Pickers
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly
                                    )
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pick_bg_image_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Image,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Foto",
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                videoPickerLauncher.launch(
                                    PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.VideoOnly
                                    )
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pick_bg_video_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Movie,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Video (Mudo)",
                                maxLines = 1
                            )
                        }
                    }

                    if (currentPreset == AppBackgroundPreset.CUSTOM_IMAGE && customImageFile != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AsyncImage(
                                model = customImageFile,
                                contentDescription = "Vista previa fondo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, accentColor, RoundedCornerShape(10.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Oscuridad sobre la foto (${(uiState.preferences.backgroundDimAlpha * 100).toInt()}%)",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Slider(
                                    value = uiState.preferences.backgroundDimAlpha,
                                    onValueChange = onBackgroundDimChanged,
                                    valueRange = 0.20f..0.90f
                                )
                            }
                            TextButton(
                                onClick = onClearCustomBackground,
                                modifier = Modifier.testTag("clear_bg_image_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = "Quitar foto",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    if (currentPreset == AppBackgroundPreset.CUSTOM_VIDEO && customVideoFile != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.VolumeOff,
                                            contentDescription = null,
                                            tint = accentColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Video de fondo activo (sin sonido, en bucle)",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                    TextButton(
                                        onClick = onClearCustomBackgroundVideo,
                                        modifier = Modifier.testTag("clear_bg_video_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = "Quitar video",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            Column {
                                Text(
                                    text = "Oscuridad sobre el video (${(uiState.preferences.backgroundDimAlpha * 100).toInt()}%)",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Slider(
                                    value = uiState.preferences.backgroundDimAlpha,
                                    onValueChange = onBackgroundDimChanged,
                                    valueRange = 0.20f..0.90f
                                )
                            }
                        }
                    }
                }
            }
        }

        // Live Telemetry Card
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                border = BorderStroke(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(accentColor.copy(alpha = 0.7f), MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f))
                    )
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Telemetría de Sesión",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Surface(
                            color = accentColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "${uiState.activeModsCount} Mods Activos",
                                style = MaterialTheme.typography.labelMedium,
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TelemetryStatBox(
                            value = telemetry.adsSkippedCount.toString(),
                            label = "Anuncios saltados",
                            accent = accentColor,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryStatBox(
                            value = telemetry.sponsorsSkippedCount.toString(),
                            label = "Sponsors saltados",
                            accent = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryStatBox(
                            value = telemetry.promosHiddenCount.toString(),
                            label = "Promos ocultas",
                            accent = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Button(
                        onClick = onApplyAndOpenYouTube,
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("apply_mods_open_yt_button")
                    ) {
                        Text("Abrir YouMod con Mis Mods", color = Color.White)
                    }
                }
            }
        }

        // Accent Color Customizer
        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(imageVector = Icons.Filled.Palette, contentDescription = null, tint = accentColor)
                        Text(text = "Color de Acento del Mod", style = MaterialTheme.typography.titleMedium)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        accentSwatches.forEach { (hex, name) ->
                            val swatchColor = Color(hex)
                            val selected = settings.modAccentHex == hex
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable { onUpdateModSettings { it.copy(modAccentHex = hex) } }
                                    .padding(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .then(
                                            if (selected) Modifier.border(3.dp, Color.White, CircleShape)
                                            else Modifier
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = name,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Core Mod Toggles
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Modificaciones Activas",
                    style = MaterialTheme.typography.titleLarge
                )

                ModToggleCard(
                    icon = Icons.Filled.Block,
                    title = "Bloqueador y Saltador de Anuncios",
                    subtitle = "Salta automáticamente anuncios de video y oculta banners promocionales en el feed.",
                    checked = settings.adBlockEnabled,
                    accent = accentColor,
                    testTag = "mod_switch_adblock",
                    onCheckedChange = { v -> onUpdateModSettings { it.copy(adBlockEnabled = v) } }
                )

                ModToggleCard(
                    icon = Icons.Filled.Shield,
                    title = "SponsorBlock Comunitario",
                    subtitle = "Consulta segmentos patrocinados, intros y outros en tiempo real y los salta al reproducir.",
                    checked = settings.sponsorBlockEnabled,
                    accent = accentColor,
                    testTag = "mod_switch_sponsorblock",
                    onCheckedChange = { v -> onUpdateModSettings { it.copy(sponsorBlockEnabled = v) } }
                )

                ModToggleCard(
                    icon = Icons.Filled.ThumbDown,
                    title = "Return YouTube Dislike",
                    subtitle = "Restaura el contador real de dislikes y proporción de votos en cada video.",
                    checked = settings.returnDislikeEnabled,
                    accent = accentColor,
                    testTag = "mod_switch_dislikes",
                    onCheckedChange = { v -> onUpdateModSettings { it.copy(returnDislikeEnabled = v) } }
                )

                ModToggleCard(
                    icon = Icons.Filled.VisibilityOff,
                    title = "Ocultar Shorts",
                    subtitle = "Elimina los estantes de Shorts y la pestaña Shorts para navegar sin distracciones.",
                    checked = settings.hideShortsEnabled,
                    accent = accentColor,
                    testTag = "mod_switch_shorts",
                    onCheckedChange = { v -> onUpdateModSettings { it.copy(hideShortsEnabled = v) } }
                )

                ModToggleCard(
                    icon = Icons.Filled.DarkMode,
                    title = "Fusionar Fondo con YouMod",
                    subtitle = "Hace transparente el feed de YouMod para mostrar tu fondo o foto elegida detrás de los videos.",
                    checked = settings.oledThemeEnabled,
                    accent = accentColor,
                    testTag = "mod_switch_oled",
                    onCheckedChange = { v -> onUpdateModSettings { it.copy(oledThemeEnabled = v) } }
                )

                ModToggleCard(
                    icon = Icons.Filled.Headphones,
                    title = "Audio en Segundo Plano",
                    subtitle = "Mantiene el audio del video reproduciéndose al cambiar de pestaña dentro de la app.",
                    checked = settings.backgroundPlayEnabled,
                    accent = accentColor,
                    testTag = "mod_switch_background",
                    onCheckedChange = { v -> onUpdateModSettings { it.copy(backgroundPlayEnabled = v) } }
                )

                ModToggleCard(
                    icon = Icons.Filled.CommentBank,
                    title = "Ocultar Sección de Comentarios",
                    subtitle = "Modo enfoque limpio ocultando la caja y lista de comentarios bajo el reproductor.",
                    checked = settings.hideCommentsEnabled,
                    accent = accentColor,
                    testTag = "mod_switch_comments",
                    onCheckedChange = { v -> onUpdateModSettings { it.copy(hideCommentsEnabled = v) } }
                )
            }
        }

        // Speed Override up to 3.0x
        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(imageVector = Icons.Filled.Speed, contentDescription = null, tint = accentColor)
                        Text(
                            text = "Velocidad Forzada Pro (hasta 3.0x)",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 2.5f, 3.0f).forEach { speed ->
                            FilterChip(
                                selected = settings.forcedSpeed == speed,
                                onClick = { onUpdateModSettings { it.copy(forcedSpeed = speed) } },
                                label = { Text("${speed}x") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = accentColor,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }
            }
        }

        // Custom CSS Injection Studio
        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(imageVector = Icons.Filled.Code, contentDescription = null, tint = accentColor)
                        Text(
                            text = "Parche CSS Personalizado",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Text(
                        text = "Escribe reglas CSS propias o usa un preset para modificar cualquier elemento de YouTube.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AssistChip(
                            onClick = {
                                cssDraft = "ytm-watch-next-secondary-results-renderer, ytm-item-section-renderer[section-identifier=\"related-items\"] { display: none !important; }"
                            },
                            label = { Text("Ocultar recomendados") }
                        )
                        AssistChip(
                            onClick = {
                                cssDraft = "ytm-pivot-bar-renderer { display: none !important; }"
                            },
                            label = { Text("Ocultar barra inferior YT") }
                        )
                        AssistChip(
                            onClick = {
                                cssDraft = ""
                                onUpdateModSettings { it.copy(customCssPatch = "") }
                            },
                            label = { Text("Limpiar") }
                        )
                    }

                    OutlinedTextField(
                        value = cssDraft,
                        onValueChange = { cssDraft = it },
                        placeholder = { Text("/* Ej: ytm-pivot-bar-renderer { display: none !important; } */") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_css_input")
                    )

                    Button(
                        onClick = {
                            onUpdateModSettings { it.copy(customCssPatch = cssDraft) }
                        },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Guardar Parche CSS")
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryStatBox(
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ModToggleCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = if (checked) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (checked) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(10.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(text = title, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}
