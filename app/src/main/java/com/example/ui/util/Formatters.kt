package com.example.ui.util

import java.util.Locale

fun formatDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val hrs = safe / 3600
    val mins = (safe % 3600) / 60
    val secs = safe % 60
    return if (hrs > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%d:%02d", mins, secs)
    }
}

fun formatMillis(millis: Long): String {
    val totalSeconds = (millis.coerceAtLeast(0L) / 1000L).toInt()
    return formatDuration(totalSeconds)
}

fun formatCompactCount(count: Int): String {
    return when {
        count >= 1_000_000 -> String.format(Locale.US, "%.1fM", count / 1_000_000f)
        count >= 1_000 -> String.format(Locale.US, "%.1fK", count / 1_000f)
        else -> count.toString()
    }
}

fun formatBytes(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    return when {
        safe >= 1_073_741_824L -> String.format(Locale.US, "%.2f GB", safe / 1_073_741_824f)
        safe >= 1_048_576L -> String.format(Locale.US, "%.1f MB", safe / 1_048_576f)
        safe >= 1_024L -> String.format(Locale.US, "%.0f KB", safe / 1_024f)
        else -> "$safe B"
    }
}
