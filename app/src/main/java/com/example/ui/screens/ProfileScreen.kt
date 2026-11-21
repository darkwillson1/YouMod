package com.example.ui.screens

import android.net.Uri
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.WatchLater
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.ui.util.formatBytes
import com.example.ui.viewmodel.StreamixUiState
import java.io.File

@Composable
fun ProfileScreen(
    uiState: StreamixUiState,
    onBack: () -> Unit,
    onSaveProfile: (name: String, handle: String, bio: String) -> Unit,
    onPickAvatar: (Uri) -> Unit,
    onClearAvatar: () -> Unit,
    onOpenYouTubeUrl: (String) -> Unit,
    onSyncYouTubeNow: () -> Unit,
    onApplyYouTubeToProfile: () -> Unit,
    onSignOutYouTube: () -> Unit,
    onOpenOfflineVault: () -> Unit,
    onOpenModsStudio: () -> Unit,
    onOpenLogoDesigner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = uiState.preferences
    val telemetry = uiState.modTelemetry
    val synced = prefs.syncedYouTube
    val modAccent = Color(prefs.modSettings.modAccentHex)

    val effectiveName = if (prefs.profileName == "Usuario YouMod" && synced.accountName.isNotBlank()) {
        synced.accountName
    } else {
        prefs.profileName
    }
    val effectiveHandle = if (prefs.profileHandle == "@youmod_user" && synced.accountHandle.isNotBlank()) {
        synced.accountHandle
    } else {
        prefs.profileHandle
    }
    val ytAvatarUrl = synced.avatarUrl.ifBlank { null }
    val isYouTubeLinked = synced.isSignedIn || ytAvatarUrl != null || synced.accountHandle.isNotBlank()

    var editDialogOpen by remember { mutableStateOf(false) }

    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPickAvatar(uri)
        }
    }

    if (editDialogOpen) {
        var nameInput by remember { mutableStateOf(effectiveName) }
        var handleInput by remember { mutableStateOf(effectiveHandle) }
        var bioInput by remember { mutableStateOf(prefs.profileBio) }

        AlertDialog(
            onDismissRequest = { editDialogOpen = false },
            title = { Text("Editar Perfil de YouMod") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Nombre visible") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_name_input")
                    )
                    OutlinedTextField(
                        value = handleInput,
                        onValueChange = { handleInput = it },
                        label = { Text("Identificador (@usuario)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_handle_input")
                    )
                    OutlinedTextField(
                        value = bioInput,
                        onValueChange = { bioInput = it },
                        label = { Text("Descripción") },
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_bio_input")
                    )
                    if (prefs.profileAvatarPath != null) {
                        TextButton(
                            onClick = {
                                onClearAvatar()
                            }
                        ) {
                            Text("Restablecer foto de avatar", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveProfile(nameInput, handleInput, bioInput)
                        editDialogOpen = false
                    },
                    modifier = Modifier.testTag("profile_save_button")
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { editDialogOpen = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("profile_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Atrás"
                        )
                    }
                    Text(
                        text = "Perfil de Usuario",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                IconButton(
                    onClick = { editDialogOpen = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("profile_edit_icon_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Editar perfil",
                        tint = modAccent
                    )
                }
            }
        }

        // Hero Profile Card
        item {
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(
                            modifier = Modifier.clickable {
                                avatarPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        ) {
                            UserProfileAvatar(
                                displayName = effectiveName,
                                localAvatarPath = prefs.profileAvatarPath,
                                ytAvatarUrl = ytAvatarUrl,
                                accentColor = modAccent,
                                size = 78.dp
                            )
                            Surface(
                                color = modAccent,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(26.dp)
                                    .align(Alignment.BottomEnd)
                                    .border(2.dp, MaterialTheme.colorScheme.surfaceContainer, CircleShape)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.CameraAlt,
                                        contentDescription = "Cambiar foto de perfil",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = effectiveName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = effectiveHandle,
                                style = MaterialTheme.typography.labelLarge,
                                color = modAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                color = if (isYouTubeLinked) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isYouTubeLinked) {
                                            Icons.Filled.VerifiedUser
                                        } else {
                                            Icons.Filled.Person
                                        },
                                        contentDescription = null,
                                        tint = if (isYouTubeLinked) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = if (isYouTubeLinked) {
                                            "Cuenta YouTube sincronizada"
                                        } else {
                                            "Perfil local YouMod"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isYouTubeLinked) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (prefs.profileBio.isNotBlank()) {
                        Text(
                            text = prefs.profileBio,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { editDialogOpen = true },
                            colors = ButtonDefaults.buttonColors(containerColor = modAccent),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_edit_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Editar perfil")
                        }
                        OutlinedButton(
                            onClick = {
                                avatarPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_pick_avatar_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CameraAlt,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Foto")
                        }
                    }
                }
            }
        }

        // Activity & Protection Stats Grid
        item {
            Text(
                text = "Estadísticas de YouMod",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ProfileStatCard(
                        icon = Icons.Filled.Shield,
                        label = "Anuncios saltados",
                        value = "${telemetry.adsSkippedCount + telemetry.promosHiddenCount}",
                        accent = modAccent,
                        modifier = Modifier.weight(1f)
                    )
                    ProfileStatCard(
                        icon = Icons.Filled.Tune,
                        label = "Sponsors saltados",
                        value = "${telemetry.sponsorsSkippedCount}",
                        accent = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ProfileStatCard(
                        icon = Icons.Filled.CloudDone,
                        label = "Videos Offline",
                        value = "${uiState.downloadedVideos.size} (${formatBytes(uiState.cacheBytesUsed)})",
                        accent = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                    ProfileStatCard(
                        icon = Icons.Filled.Bookmark,
                        label = "Marcadores YT",
                        value = "${uiState.modBookmarks.size}",
                        accent = modAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Dedicated YouTube Account Synchronization Card
        item {
            val lastSyncText = remember(synced.lastSyncedAtMs) {
                if (synced.lastSyncedAtMs > 0L) {
                    DateUtils.getRelativeTimeSpanString(
                        synced.lastSyncedAtMs,
                        System.currentTimeMillis(),
                        DateUtils.MINUTE_IN_MILLIS
                    ).toString()
                } else {
                    "Nunca sincronizada"
                }
            }

            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Sincronización con YouTube",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (isYouTubeLinked) {
                                    val accountTag = synced.accountHandle.ifBlank {
                                        synced.accountName.ifBlank { "Sesión activa" }
                                    }
                                    "$accountTag • Última sync: $lastSyncText"
                                } else {
                                    "Conecta tu cuenta para traer tu foto, canales y sesión persistente"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            color = if (isYouTubeLinked) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = if (isYouTubeLinked) "Activa" else "Sin vincular",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isYouTubeLinked) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onSyncYouTubeNow,
                            enabled = !telemetry.isYouTubeSyncing,
                            colors = ButtonDefaults.buttonColors(containerColor = modAccent),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_sync_youtube_button")
                        ) {
                            if (telemetry.isYouTubeSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Sincronizando...")
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Sync,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Sincronizar ahora")
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                onOpenYouTubeUrl("https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fm.youtube.com%2F")
                            },
                            modifier = Modifier.testTag("profile_connect_youtube_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Login,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isYouTubeLinked) "Cambiar" else "Conectar")
                        }
                    }

                    if (isYouTubeLinked) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onApplyYouTubeToProfile,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("profile_apply_yt_button")
                            ) {
                                Text("Aplicar a perfil YouMod", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onSignOutYouTube,
                                modifier = Modifier.testTag("profile_signout_yt_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = "Cerrar sesión de YouTube",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Salir", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }

                    if (synced.channels.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = "Canales sincronizados (${synced.channels.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(synced.channels, key = { it.url }) { channel ->
                                val ctx = LocalContext.current
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .width(92.dp)
                                        .clickable { onOpenYouTubeUrl(channel.url) }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(modAccent.copy(alpha = 0.22f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (channel.avatarUrl.isNotBlank()) {
                                                AsyncImage(
                                                    model = ImageRequest.Builder(ctx)
                                                        .data(channel.avatarUrl)
                                                        .diskCachePolicy(CachePolicy.ENABLED)
                                                        .build(),
                                                    contentDescription = channel.name,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Text(
                                                    text = channel.name.firstOrNull()?.uppercaseChar()?.toString() ?: "C",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        Text(
                                            text = channel.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Fused YouTube Account Space
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    Text(
                        text = "Tu Cuenta en YouTube",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                    ProfileActionRow(
                        icon = Icons.Filled.VideoLibrary,
                        title = "Tu Espacio y Biblioteca en YouTube",
                        subtitle = "Listas, descargas e historial de tu cuenta",
                        accent = modAccent,
                        onClick = { onOpenYouTubeUrl("https://m.youtube.com/feed/you") }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ProfileActionRow(
                        icon = Icons.Filled.History,
                        title = "Historial de reproducción YT",
                        subtitle = "Revisa tus últimos videos vistos en YouTube",
                        accent = modAccent,
                        onClick = { onOpenYouTubeUrl("https://m.youtube.com/feed/history") }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ProfileActionRow(
                        icon = Icons.Filled.WatchLater,
                        title = "Ver más tarde (YouTube)",
                        subtitle = "Tu lista de reproducción guardada en YouTube",
                        accent = modAccent,
                        onClick = { onOpenYouTubeUrl("https://m.youtube.com/playlist?list=WL") }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ProfileActionRow(
                        icon = Icons.Filled.ThumbUp,
                        title = "Videos que te gustan",
                        subtitle = "Favoritos marcados con Me gusta en YouTube",
                        accent = modAccent,
                        onClick = { onOpenYouTubeUrl("https://m.youtube.com/playlist?list=LL") }
                    )
                }
            }
        }

        // Offline Vault & Customization Shortcuts
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    Text(
                        text = "Bóveda y Personalización",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                    ProfileActionRow(
                        icon = Icons.Filled.CloudDone,
                        title = "Bóveda Offline",
                        subtitle = "${uiState.downloadedVideos.size} descargas listas sin internet",
                        accent = MaterialTheme.colorScheme.secondary,
                        onClick = onOpenOfflineVault
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ProfileActionRow(
                        icon = Icons.Filled.Tune,
                        title = "Estudio de Mods y Fondo",
                        subtitle = "${uiState.activeModsCount} mods activos • Tema: ${prefs.backgroundPreset.label}",
                        accent = modAccent,
                        onClick = onOpenModsStudio
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ProfileActionRow(
                        icon = Icons.Filled.Brush,
                        title = "Diseñar Logo de YouMod",
                        subtitle = if (prefs.customLogoPath != null) "Logo dibujado personalizado activo" else "Dibuja tu propio logo dentro de la app",
                        accent = modAccent,
                        onClick = onOpenLogoDesigner
                    )
                }
            }
        }

        // Recent Bookmarks
        if (uiState.modBookmarks.isNotEmpty()) {
            item {
                Text(
                    text = "Marcadores Recientes de YouMod",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            items(uiState.modBookmarks.take(5), key = { "prof_bm_${it.videoId}" }) { bookmark ->
                val context = LocalContext.current
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenYouTubeUrl(bookmark.watchUrl) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(bookmark.thumbnailUrl)
                                .diskCachePolicy(CachePolicy.ENABLED)
                                .build(),
                            contentDescription = bookmark.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(104.dp)
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = bookmark.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Abrir en YouMod",
                                style = MaterialTheme.typography.labelSmall,
                                color = modAccent
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UserProfileAvatar(
    displayName: String,
    localAvatarPath: String?,
    ytAvatarUrl: String?,
    accentColor: Color,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val localFile = remember(localAvatarPath) {
        localAvatarPath?.let { File(it) }?.takeIf { it.exists() }
    }
    val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "Y"

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(accentColor, accentColor.copy(alpha = 0.65f))
                )
            )
            .border(1.5.dp, accentColor.copy(alpha = 0.85f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        when {
            localFile != null -> {
                AsyncImage(
                    model = ImageRequest.Builder(context).data(localFile).build(),
                    contentDescription = "Avatar de $displayName",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            !ytAvatarUrl.isNullOrBlank() -> {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(ytAvatarUrl)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .build(),
                    contentDescription = "Avatar de $displayName",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                Text(
                    text = initial,
                    style = if (size >= 56.dp) {
                        MaterialTheme.typography.headlineMedium
                    } else {
                        MaterialTheme.typography.labelLarge
                    },
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ProfileStatCard(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ProfileActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = accent.copy(alpha = 0.14f),
            shape = RoundedCornerShape(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.padding(8.dp).size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
