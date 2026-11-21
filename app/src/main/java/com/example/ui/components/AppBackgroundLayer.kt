package com.example.ui.components

import android.net.Uri
import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.preferences.AppBackgroundPreset
import java.io.File

@Composable
fun AppBackgroundLayer(
    preset: AppBackgroundPreset,
    customImagePath: String?,
    customVideoPath: String?,
    dimAlpha: Float,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val context = LocalContext.current
    val customImageFile = customImagePath?.let { File(it) }?.takeIf { it.exists() }
    val customVideoFile = customVideoPath?.let { File(it) }?.takeIf { it.exists() }

    Box(modifier = modifier.fillMaxSize()) {
        when {
            preset == AppBackgroundPreset.CUSTOM_VIDEO && customVideoFile != null -> {
                MutedLoopingVideoWallpaper(
                    videoFile = customVideoFile,
                    dimAlpha = dimAlpha
                )
            }
            preset == AppBackgroundPreset.CUSTOM_IMAGE && customImageFile != null -> {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(customImageFile)
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = dimAlpha.coerceIn(0.20f, 0.90f)))
                )
            }
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(preset.startHex),
                                    Color(preset.endHex)
                                )
                            )
                        )
                )
            }
        }

        content()
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun MutedLoopingVideoWallpaper(
    videoFile: File,
    dimAlpha: Float
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val bgPlayer = remember(videoFile.absolutePath) {
        ExoPlayer.Builder(context).build().apply {
            setAudioAttributes(AudioAttributes.DEFAULT, /* handleAudioFocus = */ false)
            trackSelectionParameters = trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                .build()
            volume = 0f
            repeatMode = Player.REPEAT_MODE_ALL
            playWhenReady = true
            setMediaItem(MediaItem.fromUri(Uri.fromFile(videoFile)))
            prepare()
        }
    }

    DisposableEffect(bgPlayer, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> bgPlayer.play()
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> bgPlayer.pause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            bgPlayer.release()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                (LayoutInflater.from(ctx).inflate(R.layout.view_bg_texture_player, null) as PlayerView).apply {
                    useController = false
                    player = bgPlayer
                }
            },
            update = { view ->
                if (view.player !== bgPlayer) {
                    view.player = bgPlayer
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = dimAlpha.coerceIn(0.20f, 0.90f)))
        )
    }
}
