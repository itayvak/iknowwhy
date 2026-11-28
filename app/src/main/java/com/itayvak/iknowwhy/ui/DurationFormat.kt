package com.itayvak.iknowwhy.ui

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.itayvak.iknowwhy.R

/** "45 s", "12 min", "2 h", "1 h 5 min". */
fun formatDuration(resources: Resources, millis: Long): String {
    val totalSeconds = millis / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    return when {
        totalSeconds < 60 -> resources.getString(R.string.duration_seconds, totalSeconds)
        hours == 0L -> resources.getString(R.string.duration_minutes, minutes)
        minutes == 0L -> resources.getString(R.string.duration_hours, hours)
        else -> resources.getString(R.string.duration_hours_minutes, hours, minutes)
    }
}

@Composable
fun formatDuration(millis: Long): String = formatDuration(LocalContext.current.resources, millis)
