package com.personal.rotationcontroller

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object AppRepository {
    /** All apps that have a launcher icon (except this app), sorted by name. */
    suspend fun loadApps(ctx: Context): List<AppInfo> = withContext(Dispatchers.IO) {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(intent, 0)
            .map { AppInfo(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
            .filter { it.packageName != ctx.packageName }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }
}

/** Icons are loaded lazily (only for rows that are on screen) and cached. */
object IconCache {
    private val cache = LruCache<String, ImageBitmap>(150)

    suspend fun get(pm: PackageManager, pkg: String): ImageBitmap? {
        cache.get(pkg)?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                val bmp = pm.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap()
                cache.put(pkg, bmp)
                bmp
            } catch (e: Exception) {
                null
            }
        }
    }
}
