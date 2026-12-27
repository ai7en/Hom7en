package com.ai7en.hom7en.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.net.Uri
import android.os.Process
import android.os.UserHandle
import android.provider.MediaStore
import android.util.LruCache
import android.graphics.Bitmap
import android.graphics.PorterDuffColorFilter
import android.os.Build
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.res.ResourcesCompat
import com.ai7en.hom7en.ui.components.toPath
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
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

enum class IconKind { Glyph, Masked, Pack }

@Immutable
class RenderedIcon(val bitmap: ImageBitmap, val kind: IconKind)

@Immutable
data class IconPackInfo(val pkg: String, val label: String)

@Immutable
data class AppsState(val apps: List<AppEntry> = emptyList(), val dock: List<AppEntry> = emptyList())

/**
 * Список приложений через LauncherApps; обновляется по колбэку установки/удаления, без опроса.
 * Значки грузятся лениво и кэшируются в памяти.
 */
private const val THEMED_PLATE = 0xFF2B2F3A.toInt()
private const val THEMED_GLYPH = 0xFFE8EAF6.toInt()

/** autoLoad = false нужен только тестам: они подставляют свой список приложений. */
class AppRepository(private val context: Context, autoLoad: Boolean = true) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val density = context.resources.displayMetrics.density
    private val rendered = LruCache<String, RenderedIcon>(256)
    private val packCache = HashMap<String, Map<String, String>?>()
    private val launches = context.getSharedPreferences("launches", Context.MODE_PRIVATE)

    private fun topKeys(): List<String> = launches.all.mapNotNull { (k, v) -> (v as? Int)?.let { k to it } }
        .filter { it.second >= 2 }.sortedByDescending { it.second }.take(4).map { it.first }

    private val _frequent = MutableStateFlow(topKeys())

    /** Самые частые запуски через этот лаунчер (без доступа к статистике использования). */
    val frequent: StateFlow<List<String>> = _frequent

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
        if (autoLoad) {
            launcherApps.registerCallback(callback)
            refresh()
        }
    }

    internal fun replaceStateForTest(state: AppsState) {
        _state.value = state
    }

    fun refresh() {
        scope.launch {
            rendered.evictAll()
            synchronized(packCache) { packCache.clear() }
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

    /** Значок в нужном виде: из набора значков, адаптивный по выбранной форме или как отдала система. */
    suspend fun icon(entry: AppEntry, spec: IconSpec): RenderedIcon? {
        val cacheKey = "${entry.key}|${spec.mode}|${spec.shape}|${spec.pack}|${spec.scale}"
        rendered.get(cacheKey)?.let { return it }
        return withContext(Dispatchers.IO) {
            val px = (64 * spec.scale * density).toInt().coerceAtLeast(96)
            val result = packIcon(entry, spec.pack, px) ?: run {
                val info = launcherApps.getActivityList(entry.component.packageName, entry.user)
                    .firstOrNull { it.componentName == entry.component } ?: return@withContext null
                val drawable = info.getBadgedIcon(0)
                when (spec.mode) {
                    IconMode.System -> RenderedIcon(drawable.toBitmap(px, px).asImageBitmap(), IconKind.Glyph)
                    IconMode.Adaptive -> RenderedIcon(renderAdaptive(drawable, spec.shape, px).asImageBitmap(), IconKind.Masked)
                    IconMode.Themed -> RenderedIcon(renderThemed(drawable, spec.shape, px).asImageBitmap(), IconKind.Masked)
                }
            }
            rendered.put(cacheKey, result)
            result
        }
    }

    /**
     * Тематический значок: одноцветный слой приложения (Android 13+) поверх однотонной плашки.
     * Цвета фиксированные, контраст около 12:1. Приложения без такого слоя рисуются как адаптивные.
     */
    private fun renderThemed(drawable: Drawable, shape: IconShape, px: Int): Bitmap {
        val mono = if (Build.VERSION.SDK_INT >= 33 && drawable is AdaptiveIconDrawable) drawable.monochrome else null
        if (mono == null) return renderAdaptive(drawable, shape, px)
        val out = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val plate = if (Build.VERSION.SDK_INT >= 31) context.getColor(android.R.color.system_accent1_800) else THEMED_PLATE
        val glyph = if (Build.VERSION.SDK_INT >= 31) context.getColor(android.R.color.system_accent1_100) else THEMED_GLYPH
        canvas.drawColor(plate)
        val pad = (px * 0.25f).toInt()
        mono.mutate().apply {
            colorFilter = PorterDuffColorFilter(glyph, PorterDuff.Mode.SRC_IN)
            setBounds(-pad, -pad, px + pad, px + pad)
            draw(canvas)
        }
        return maskTo(out, shape, px)
    }

    /** Слои адаптивного значка рисуются под выбранную форму; обычный значок кладётся на светлую подложку. */
    private fun renderAdaptive(drawable: Drawable, shape: IconShape, px: Int): Bitmap {
        val out = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        if (drawable is AdaptiveIconDrawable) {
            // Видимая зона адаптивного значка — центральные 72 из 108, поэтому слои растягиваем в 1,5 раза.
            val pad = (px * 0.25f).toInt()
            drawable.background?.apply { setBounds(-pad, -pad, px + pad, px + pad); draw(canvas) }
            drawable.foreground?.apply { setBounds(-pad, -pad, px + pad, px + pad); draw(canvas) }
        } else {
            canvas.drawColor(0xFFF1F1F5.toInt())
            val inset = (px * 0.16f).toInt()
            drawable.setBounds(inset, inset, px - inset, px - inset)
            drawable.draw(canvas)
        }
        return maskTo(out, shape, px)
    }

    /** Маска с мягким краем: clipPath на программном Canvas даёт «лесенку». */
    private fun maskTo(out: Bitmap, shape: IconShape, px: Int): Bitmap {
        val canvas = Canvas(out)
        val mask = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val outline = shape.shape().createOutline(Size(px.toFloat(), px.toFloat()), LayoutDirection.Ltr, Density(density))
        Canvas(mask).drawPath(outline.toPath().asAndroidPath(), Paint(Paint.ANTI_ALIAS_FLAG))
        canvas.drawBitmap(mask, 0f, 0f, Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) })
        return out
    }

    /** Наборы значков форматов ADW / Nova / Apex, установленные на устройстве. */
    fun iconPacks(): List<IconPackInfo> {
        val pm = context.packageManager
        return listOf("org.adw.launcher.THEMES", "com.novalauncher.THEME", "com.anddoes.launcher.THEME")
            .flatMap { pm.queryIntentActivities(Intent(it), 0) }
            .map { IconPackInfo(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
            .distinctBy { it.pkg }
            .sortedBy { it.label.lowercase() }
    }

    private fun packMap(pkg: String): Map<String, String>? = synchronized(packCache) {
        if (!packCache.containsKey(pkg)) packCache[pkg] = parsePack(pkg)
        packCache[pkg]
    }

    /** appfilter.xml: component="ComponentInfo{пакет/класс}" drawable="имя". */
    private fun parsePack(pkg: String): Map<String, String>? = runCatching {
        val res = context.packageManager.getResourcesForApplication(pkg)
        val id = res.getIdentifier("appfilter", "xml", pkg)
        val parser: XmlPullParser = if (id != 0) {
            res.getXml(id)
        } else {
            XmlPullParserFactory.newInstance().newPullParser().also { it.setInput(res.assets.open("appfilter.xml"), "UTF-8") }
        }
        val map = HashMap<String, String>()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "item") {
                val component = parser.getAttributeValue(null, "component")
                val drawable = parser.getAttributeValue(null, "drawable")
                if (component != null && drawable != null) {
                    val start = component.indexOf('{')
                    val end = component.indexOf('}')
                    if (start >= 0 && end > start) map.putIfAbsent(component.substring(start + 1, end), drawable)
                }
            }
            event = parser.next()
        }
        map
    }.getOrNull()

    private fun packIcon(entry: AppEntry, pack: String?, px: Int): RenderedIcon? {
        if (pack == null) return null
        val name = packMap(pack)?.get("${entry.component.packageName}/${entry.component.className}") ?: return null
        return runCatching {
            val res = context.packageManager.getResourcesForApplication(pack)
            val id = res.getIdentifier(name, "drawable", pack)
            val drawable = if (id != 0) ResourcesCompat.getDrawable(res, id, null) else null
            drawable?.let { RenderedIcon(it.toBitmap(px, px).asImageBitmap(), IconKind.Pack) }
        }.getOrNull()
    }

    /** Быстрые действия приложения; системa отдаёт их только лаунчеру, назначенному главным. */
    suspend fun shortcuts(entry: AppEntry): List<ShortcutInfo> = withContext(Dispatchers.IO) {
        runCatching {
            if (!launcherApps.hasShortcutHostPermission()) return@runCatching emptyList()
            val query = LauncherApps.ShortcutQuery()
                .setPackage(entry.component.packageName)
                .setActivity(entry.component)
                .setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST,
                )
            launcherApps.getShortcuts(query, entry.user).orEmpty()
                .filter { it.isEnabled && !it.shortLabel.isNullOrBlank() }
                .take(4)
        }.getOrDefault(emptyList())
    }

    fun startShortcut(info: ShortcutInfo) {
        runCatching { launcherApps.startShortcut(info, null, null) }
    }

    fun launch(entry: AppEntry) {
        runCatching { launcherApps.startMainActivity(entry.component, entry.user, null, null) }
        launches.edit().putInt(entry.key, launches.getInt(entry.key, 0) + 1).apply()
        _frequent.value = topKeys()
    }
}
