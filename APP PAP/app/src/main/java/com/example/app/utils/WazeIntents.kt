package com.example.app.utils

import android.content.Context
import android.content.Intent
import android.net.Uri

object WazeIntents {

    fun openWazeToLatLng(context: Context, lat: Double, lng: Double) {
        val uri = Uri.parse("https://waze.com/ul?ll=$lat,$lng&navigate=yes")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun bringAppToFront(context: Context) {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
        launchIntent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
        )
        context.startActivity(launchIntent)
    }
}