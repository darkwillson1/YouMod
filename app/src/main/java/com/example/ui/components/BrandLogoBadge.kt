package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import java.io.File

@Composable
fun BrandLogoBadge(
    customLogoPath: String?,
    brandName: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    brandNameColor: Color? = null,
    iconSize: Dp = 28.dp,
    showText: Boolean = true
) {
    val context = LocalContext.current
    val logoFile = remember(customLogoPath) {
        customLogoPath?.let { File(it) }?.takeIf { it.exists() }
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        if (logoFile != null) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(logoFile)
                    .build(),
                contentDescription = brandName.ifBlank { "Logo personalizado" },
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(iconSize)
                    .clip(RoundedCornerShape(7.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(width = iconSize, height = (iconSize.value * 0.74f).dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(accentColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size((iconSize.value * 0.54f).dp)
                )
            }
        }

        if (showText && brandName.isNotBlank()) {
            Text(
                text = brandName,
                style = MaterialTheme.typography.titleMedium,
                color = brandNameColor ?: Color.Unspecified,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
