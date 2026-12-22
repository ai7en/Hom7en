package com.ai7en.hom7en.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process
import android.os.UserHandle
import android.provider.MediaStore
import android.util.LruCache
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class AppEntry(val key: String, val label: String, val component: ComponentName, val user: UserHandle)

@Immutable
data class AppsState(val apps: List<AppEntry> = emptyList(), val dock: List<AppEntry> = emptyList())

/**
 * Список приложений через LauncherApps; обновляется по колбэку установки/удаления, без опроса.
 * Значки грузятся лениво и кэшируются в памяти.
 */
class AppRepository(private val context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val iconPx = (48 * context.resources.displayMetrics.density).toInt().coerceAtLeast(96)
    private val iconCache = LruCache<String, ImageBitmap>(256)

    private val _state = MutableStateFlow(AppsState())
    val state: StateFlow<AppsState> = _state

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = refresh()
        override fun onPackageAdded(packageName: String, user: UserHandle) = refresh()
        override fun onPackageChanged(packageName: String, user: UserHandle) = refresh()
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = refresh()
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = refresh()
    }

    init {
        launcherApps.registerCallback(callback)
        refresh()
    }

    fun refresh() {
        scope.launch {
            iconCache.evictAll()
            _state.value = load()
        }
    }

    private fun load(): AppsState {
        val apps = launcherApps.profiles.flatMap { user ->
            launcherApps.getActivityList(null, user).map { info ->
                AppEntry(
                    key = info.componentName.flattenToString() + "#" + user.hashCode(),
                    label = info.label.toString(),
                    component = info.componentName,
                    user = user,
                )
            }
        }.sortedBy { it.label.lowercase() }
        return AppsState(apps, defaultDock(apps))
    }

    /** Телефон, сообщения, браузер, камера — через системные интенты, без широких разрешений. */
    private fun defaultDock(apps: List<AppEntry>): List<AppEntry> {
        val intents = listOf(
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:")),
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")),
            Intent(MediaStore.ACTION_IMAGE_CAPTURE),
        )
        val own = Process.myUserHandle()
        return intents.mapNotNull { intent ->
            val pkg = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
                ?.activityInfo?.packageName
            if (pkg == null || pkg == "android") null else apps.firstOrNull { it.component.packageName == pkg && it.user == own }
        }.distinctBy { it.key }
    }

    suspend fun icon(entry: AppEntry): ImageBitmap? {
        iconCache.get(entry.key)?.let { return it }
        return withContext(Dispatchers.IO) {
            val info = launcherApps.getActivityList(entry.component.packageName, entry.user)
                .firstOrNull { it.componentName == entry.component } ?: return@withContext null
            val bitmap = info.getBadgedIcon(0).toBitmap(iconPx, iconPx).asImageBitmap()
            iconCache.put(entry.key, bitmap)
            bitmap
        }
    }

    fun launch(entry: AppEntry) {
        runCatching { launcherApps.startMainActivity(entry.component, entry.user, null, null) }
    }
}
