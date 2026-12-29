package com.tantan.music_app

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        val scope = MainScope()
        scope.launch {
            Store.settings.map { it.trash }.distinctUntilChanged().collectLatest { trash ->
                val next = trash.values.minOfOrNull { it.deleteAt } ?: return@collectLatest
                delay(next - System.currentTimeMillis())
                // Coroutine riêng: xoá xong thì trash đổi, collectLatest sẽ huỷ khối này.
                scope.launch { Trash.purge(this@App) }
            }
        }
        scope.launch {
            combine(Store.now, Store.settings) { now, s -> listOf(now, s.bg, s.bgVersion, s.dim, s.blur, now.path in s.favorites) }
                .distinctUntilChanged()
                .collect { MusicWidget().updateAll(this@App) }
        }
    }
}

enum class BgMode { NONE, OWN }

data class Settings(
    /** Rỗng: dùng tên mặc định. */
    val appName: String = "",
    val bg: BgMode = BgMode.NONE,
    /** Tăng mỗi lần đổi ảnh, để màn hình và widget đọc lại file. */
    val bgVersion: Int = 0,
    val dim: Int = DEFAULT_DIM,
    val blur: Int = 0,
    val hideShort: Boolean = true,
    val hideRecordings: Boolean = true,
    val sort: SortBy = SortBy.TITLE,
    val favorites: Set<String> = emptySet(),
    /** Tệp bị lọc nhưng người dùng cho hiện lại. */
    val alwaysShow: Set<String> = emptySet(),
    val trash: Map<String, TrashEntry> = emptyMap(),
) {
    val title get() = appName.ifEmpty { DEFAULT_APP_NAME }

    /** Lý do đang ẩn, null nếu bài được hiện. */
    fun hiddenBy(t: Track): HideReason? = t.hide?.takeIf {
        t.path !in alwaysShow && when (it) {
            HideReason.SHORT -> hideShort
            HideReason.RECORDING -> hideRecordings
            HideReason.SYSTEM -> true
        }
    }
}

/** Bài đang phát, cho widget: vẫn đọc được khi dịch vụ phát chưa chạy. */
data class NowPlaying(val path: String? = null, val uri: String = "", val title: String = "", val artist: String = "", val playing: Boolean = false, val shuffle: Boolean = false)

data class SavedQueue(val paths: List<String>, val index: Int, val positionMs: Long, val shuffle: Boolean, val repeat: Int)

object Store {
    private lateinit var prefs: SharedPreferences
    private val _settings = MutableStateFlow(Settings())
    val settings: StateFlow<Settings> = _settings
    private val _now = MutableStateFlow(NowPlaying())
    val now: StateFlow<NowPlaying> = _now

    fun init(context: Context) {
        prefs = context.getSharedPreferences("store", Context.MODE_PRIVATE)
        _settings.value = Settings(
            appName = cleanAppName(prefs.getString("appName", null).orEmpty()),
            bg = enumOr(prefs.getString("bg", null), BgMode.NONE),
            bgVersion = prefs.getInt("bgVersion", 0),
            dim = prefs.getInt("ownDim", DEFAULT_DIM),
            blur = prefs.getInt("blur", 0),
            hideShort = prefs.getBoolean("hideShort", true),
            hideRecordings = prefs.getBoolean("hideRecordings", true),
            sort = enumOr(prefs.getString("sort", null), SortBy.TITLE),
            favorites = prefs.getStringSet("favorites", null)?.toSet().orEmpty(),
            alwaysShow = prefs.getStringSet("alwaysShow", null)?.toSet().orEmpty(),
            trash = decodeTrash(prefs.getStringSet("trash", null).orEmpty()),
        )
        _now.value = NowPlaying(
            prefs.getString("nowPath", null), prefs.getString("nowUri", "")!!, prefs.getString("nowTitle", "")!!,
            prefs.getString("nowArtist", "")!!, shuffle = prefs.getBoolean("shuffle", false),
        )
    }

    private inline fun <reified T : Enum<T>> enumOr(name: String?, default: T) = enumValues<T>().firstOrNull { it.name == name } ?: default

    fun update(change: (Settings) -> Settings) {
        val s = change(_settings.value)
        _settings.value = s
        prefs.edit {
            putString("appName", s.appName); putString("bg", s.bg.name); putInt("bgVersion", s.bgVersion); putInt("ownDim", s.dim); putInt("blur", s.blur)
            putBoolean("hideShort", s.hideShort); putBoolean("hideRecordings", s.hideRecordings); putString("sort", s.sort.name)
            putStringSet("favorites", s.favorites); putStringSet("alwaysShow", s.alwaysShow); putStringSet("trash", encodeTrash(s.trash))
        }
    }

    fun toggleFavorite(path: String) = update { it.copy(favorites = if (path in it.favorites) it.favorites - path else it.favorites + path) }

    fun setNow(n: NowPlaying) {
        _now.value = n
        prefs.edit { putString("nowPath", n.path); putString("nowUri", n.uri); putString("nowTitle", n.title); putString("nowArtist", n.artist) }
    }

    fun saveQueue(paths: List<String>) = prefs.edit { putString("queue", paths.joinToString("\n")) }

    fun savePosition(index: Int, positionMs: Long, shuffle: Boolean, repeat: Int) = prefs.edit {
        putInt("index", index); putLong("position", positionMs); putBoolean("shuffle", shuffle); putInt("repeat", repeat)
    }

    fun loadQueue() = SavedQueue(
        prefs.getString("queue", "")!!.split('\n').filter { it.isNotEmpty() },
        prefs.getInt("index", 0), prefs.getLong("position", 0), prefs.getBoolean("shuffle", false), prefs.getInt("repeat", 0),
    )
}
