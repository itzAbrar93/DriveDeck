package com.drivedeck.app.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

data class AppEntry(
    val label: String,
    val component: ComponentName,
    val icon: ImageBitmap,
    val category: AppCategory = AppCategory.DAILY,
)

object AppsRepo {
    internal val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps: StateFlow<List<AppEntry>> = _apps

    suspend fun load(ctx: Context) = withContext(Dispatchers.IO) {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val px = (72 * ctx.resources.displayMetrics.density).toInt()
        _apps.value = pm.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != ctx.packageName }
            .mapNotNull { ri ->
                try {
                    AppEntry(
                        label = ri.loadLabel(pm).toString(),
                        component = ComponentName(ri.activityInfo.packageName, ri.activityInfo.name),
                        icon = ri.loadIcon(pm).toBitmap(px, px).asImageBitmap(),
                        category = AppCategories.of(ri.activityInfo.packageName,
                            if (android.os.Build.VERSION.SDK_INT >= 26) ri.activityInfo.applicationInfo.category
                            else android.content.pm.ApplicationInfo.CATEGORY_UNDEFINED),
                    )
                } catch (_: Exception) { null }
            }
            .sortedBy { it.label.lowercase() }
    }
}
