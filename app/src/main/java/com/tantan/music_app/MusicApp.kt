package com.tantan.music_app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private enum class Tab(val label: String) { SONGS("Bài hát"), FAVORITES("Yêu thích"), FOLDERS("Thư mục") }

@Composable
fun MusicApp(player: PlayerState, granted: Boolean, canDelete: Boolean, askPermission: () -> Unit) {
    MaterialTheme(darkColorScheme(primary = Accent, onPrimary = InkOnAccent, surface = NightColor, onSurface = Color.White)) {
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            val settings by Store.settings.collectAsState()
            val tracks by Library.tracks.collectAsState()
            var playerOpen by rememberSaveable { mutableStateOf(false) }
            var settingsOpen by rememberSaveable { mutableStateOf(false) }
            var trashOpen by rememberSaveable { mutableStateOf(false) }
            val all = remember(tracks, settings.trash.keys) { tracks.orEmpty().filter { it.path !in settings.trash } }
            // Tìm trong cả thùng rác: bài vừa xoá còn đứng đây một nhịp trước khi trình phát sang bài kế.
            val current = remember(tracks, player.path) { tracks?.firstOrNull { it.path == player.path } }

            AppBackground(settings)
            if (!granted) return@CompositionLocalProvider PermissionScreen(askPermission)

            AnimatedVisibility(!playerOpen && !settingsOpen, enter = fadeIn(), exit = fadeOut()) {
                LibraryScreen(all.takeIf { tracks != null }, settings, player, current, canDelete, openPlayer = { playerOpen = true }, openSettings = { settingsOpen = true })
            }
            AnimatedVisibility(settingsOpen && !trashOpen, enter = fadeIn(), exit = fadeOut()) {
                BackHandler { settingsOpen = false }
                SettingsScreen(settings, all, openTrash = { trashOpen = true }) { settingsOpen = false }
            }
            AnimatedVisibility(trashOpen, enter = fadeIn(), exit = fadeOut()) {
                BackHandler { trashOpen = false }
                TrashScreen(settings.trash, tracks.orEmpty()) { trashOpen = false }
            }
            AnimatedVisibility(playerOpen && current != null, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                BackHandler { playerOpen = false }
                current?.let { PlayerScreen(it, all, player, it.path in settings.favorites, canDelete) { playerOpen = false } }
            }
            // Bài đang phát bị xoá khỏi máy: không để màn hình trống.
            LaunchedEffect(current == null, tracks) { if (tracks != null && current == null) playerOpen = false }
        }
    }
}

@Composable
private fun PermissionScreen(ask: () -> Unit) {
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Icon(painterResource(R.drawable.ic_note), null, Modifier.size(72.dp))
        Text("Cho phép đọc nhạc trong máy", Modifier.padding(top = 20.dp, bottom = 8.dp), fontSize = 22.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
        Text("App chỉ đọc tệp âm thanh để phát, không sửa, không xoá. Mạng chỉ dùng để tải bản mới của app.", color = Soft, textAlign = TextAlign.Center)
        Button(ask, Modifier.padding(top = 24.dp).height(48.dp)) { Text("Cho phép", fontSize = 16.sp) }
    }
}

@Composable
private fun LibraryScreen(tracks: List<Track>?, settings: Settings, player: PlayerState, current: Track?, canDelete: Boolean, openPlayer: () -> Unit, openSettings: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(Tab.SONGS) }
    var folder by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf<String?>(null) }
    val visible = remember(tracks, settings) { tracks.orEmpty().filter { settings.hiddenBy(it) == null }.sortedByMode(settings.sort) }
    val songs = remember(visible, tab, folder, query, settings.favorites) {
        val key = fold(query.orEmpty().trim())
        visible.filter {
            (tab != Tab.FAVORITES || it.path in settings.favorites) && (tab != Tab.FOLDERS || it.path.substringBeforeLast('/') == folder) && key in it.searchKey
        }
    }
    val showFolders = tab == Tab.FOLDERS && folder == null
    BackHandler(folder != null) { folder = null }
    BackHandler(query != null) { query = null }
    // null: không ở chế độ chọn nhiều.
    var picked by remember(tab, folder) { mutableStateOf<Set<String>?>(null) }
    var deleting by remember { mutableStateOf<List<Track>?>(null) }
    BackHandler(picked != null) { picked = null }
    deleting?.let { list -> DeleteDialog(list, canDelete, { deleting = null }) { picked = null } }

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 6.dp).heightIn(min = 60.dp).padding(bottom = if (query == null) 0.dp else 8.dp), verticalAlignment = Alignment.CenterVertically) {
            val chosen = picked
            if (chosen != null) {
                IconAction(R.drawable.ic_close, "Thoát chọn nhiều") { picked = null }
                Text("Đã chọn ${chosen.size} bài", Modifier.weight(1f).padding(start = 6.dp), fontSize = 20.sp, fontWeight = FontWeight.Medium)
                IconAction(R.drawable.ic_trash, "Xoá bài đã chọn") { deleting = tracks.orEmpty().filter { it.path in chosen }.takeIf { it.isNotEmpty() } }
            } else if (query == null) {
                Text(settings.title, Modifier.weight(1f), fontSize = 21.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                IconAction(R.drawable.ic_search, "Tìm bài") {
                    if (showFolders) tab = Tab.SONGS
                    query = ""
                }
                IconAction(R.drawable.ic_gear, "Cài đặt", onClick = openSettings)
            } else {
                SearchField(query.orEmpty(), Modifier.weight(1f)) { query = it }
                IconAction(R.drawable.ic_close, "Đóng tìm kiếm") { query = null }
            }
        }
        Updater.found?.let { UpdateRow(it) }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp)) {
            Tab.entries.forEach { t ->
                Pill(t.label, tab == t) {
                    tab = t
                    folder = null
                    if (t == Tab.FOLDERS) query = null
                }
            }
        }
        if (showFolders) {
            val folders = remember(visible) { visible.groupBy { it.path.substringBeforeLast('/') }.toList().sortedBy { fold(it.first.substringAfterLast('/')) } }
            Text("${folders.size} thư mục", Modifier.padding(start = 18.dp, top = 14.dp, bottom = 14.dp), Soft, fontSize = 14.sp)
            LazyColumn(Modifier.weight(1f)) {
                items(folders, { it.first }) { (path, list) ->
                    Row(Modifier.fillMaxWidth().clickable { folder = path }.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(46.dp).clip(MaterialTheme.shapes.small).background(Glass), Alignment.Center) { Icon(painterResource(R.drawable.ic_folder), null) }
                        TwoLines(path.substringAfterLast('/'), "${list.size} bài", Modifier.padding(start = 14.dp))
                    }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (folder != null) IconAction(R.drawable.ic_back, "Về danh sách thư mục") { folder = null }
                Text(folder?.let { "${it.substringAfterLast('/')} · ${songs.size} bài" } ?: "${songs.size} bài", Modifier.weight(1f), Soft, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                SortMenu(settings.sort)
            }
            Box(Modifier.weight(1f)) {
                when {
                    tracks == null -> Unit
                    songs.isEmpty() -> Text(
                        when {
                            !query.isNullOrBlank() -> "Không có bài nào khớp."
                            tab == Tab.FAVORITES -> "Chưa có bài yêu thích. Bấm trái tim khi đang nghe để thêm."
                            else -> "Chưa có bài nhạc nào trong máy."
                        },
                        Modifier.fillMaxWidth().padding(36.dp), Soft, textAlign = TextAlign.Center,
                    )
                    else -> SongList(songs, settings.sort == SortBy.TITLE, player.path, picked, { picked = picked.orEmpty() + songs[it].path }) { i ->
                        val path = songs[i].path
                        when (val now = picked) {
                            null -> player.play(songs, i)
                            else -> picked = (if (path in now) now - path else now + path).ifEmpty { null }
                        }
                    }
                }
                if (songs.size > 1 && picked == null) FloatingActionButton({ player.playShuffled(songs) }, Modifier.align(Alignment.BottomEnd).padding(16.dp).then(if (current == null) Modifier.navigationBarsPadding() else Modifier), CircleShape, Accent, InkOnAccent) {
                    Icon(painterResource(R.drawable.ic_shuffle), "Phát ngẫu nhiên")
                }
            }
        }
        if (current != null) MiniPlayer(current, player, openPlayer)
    }
}

@Composable
private fun UpdateRow(version: String) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    Text(
        if (Updater.downloading) "Đang tải bản $version…" else "Có bản $version, bấm để cập nhật",
        Modifier.fillMaxWidth().clickable(!Updater.downloading, role = Role.Button) { scope.launch { Updater.install(context) } }.padding(horizontal = 18.dp, vertical = 14.dp),
        Accent, fontSize = 15.sp,
    )
}

@Composable
private fun SearchField(value: String, modifier: Modifier, onChange: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    val manager = LocalFocusManager.current
    LaunchedEffect(Unit) { focus.requestFocus() }
    TextField(
        value, onChange, modifier.focusRequester(focus),
        placeholder = { Text("Tên bài, ca sĩ (không cần dấu)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true, shape = CircleShape,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions { manager.clearFocus() },
        colors = glassFieldColors(),
    )
}

@Composable
private fun Pill(label: String, on: Boolean, onClick: () -> Unit) {
    Button(
        onClick, Modifier.height(48.dp).padding(vertical = 3.dp).semantics { selected = on },
        colors = ButtonDefaults.buttonColors(if (on) Color.White else Glass, if (on) InkOnAccent else Color.White), contentPadding = PaddingValues(horizontal = 17.dp),
    ) { Text(label, fontSize = 15.sp) }
}

@Composable
private fun SortMenu(sort: SortBy) {
    var open by remember { mutableStateOf(false) }
    Box {
        Text(sort.label + " ▾", Modifier.clip(CircleShape).clickable(onClickLabel = "Đổi cách sắp xếp") { open = true }.padding(horizontal = 14.dp, vertical = 13.dp), Soft, fontSize = 14.sp)
        DropdownMenu(open, { open = false }) {
            SortBy.entries.forEach { s ->
                DropdownMenuItem({ Text(s.label, color = if (s == sort) Accent else Color.White) }, { Store.update { it.copy(sort = s) }; open = false })
            }
        }
    }
}

@Composable
fun TwoLines(title: String, sub: String, modifier: Modifier = Modifier, titleColor: Color = Color.White) {
    Column(modifier) {
        Text(title, color = titleColor, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(sub, color = Soft, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SongList(songs: List<Track>, byTitle: Boolean, playing: String?, picked: Set<String>?, onHold: (Int) -> Unit, onTap: (Int) -> Unit) {
    val state = rememberLazyListState()
    val sections = remember(songs, byTitle) {
        if (byTitle) songs.withIndex().distinctBy { it.value.section }.map { it.value.section to it.index }.takeIf { songs.size >= 40 && it.size > 3 } else null
    }
    var target by remember(sections) { mutableIntStateOf(-1) }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), state, PaddingValues(bottom = 88.dp)) {
            itemsIndexed(songs, { _, t -> t.path }) { i, t ->
                val chosen = picked != null && t.path in picked
                Row(
                    Modifier.fillMaxWidth().background(if (chosen) Glass else Color.Transparent)
                        .combinedClickable(onClickLabel = if (picked == null) "Phát" else "Chọn", onLongClickLabel = "Chọn nhiều bài", onLongClick = { onHold(i) }) { onTap(i) }
                        .semantics { if (picked != null) selected = chosen }.padding(start = 14.dp, end = if (sections != null) 34.dp else 16.dp, top = 9.dp, bottom = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (chosen) Box(Modifier.size(46.dp).clip(MaterialTheme.shapes.small).background(Accent), Alignment.Center) { Icon(painterResource(R.drawable.ic_check), null, tint = InkOnAccent) }
                    else Art(t.uri, 144, 6.dp, .52f, Modifier.size(46.dp))
                    val time = formatTime(t.durationMs)
                    TwoLines(t.title, t.artist?.let { "$it · $time" } ?: time, Modifier.padding(start = 14.dp), if (t.path == playing) Accent else Color.White)
                }
            }
        }
        if (sections != null) LetterBar(sections.map { it.first }, target, Modifier.align(Alignment.TopEnd)) {
            target = it
            state.requestScrollToItem(sections[it].second)
        }
    }
}

/** Dải chữ cái bên phải: chạm hoặc kéo để nhảy tới nhóm bài. */
@Composable
private fun LetterBar(letters: List<Char>, target: Int, modifier: Modifier, onPick: (Int) -> Unit) {
    var touching by remember { mutableStateOf(false) }
    val pickLetter by rememberUpdatedState(onPick)
    Box(modifier.fillMaxSize().padding(bottom = 88.dp)) {
        BoxWithConstraints(
            Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(30.dp).clearAndSetSemantics { }.pointerInput(letters) {
                awaitEachGesture {
                    fun pick(y: Float) = pickLetter((y / size.height * letters.size).toInt().coerceIn(letters.indices))
                    val down = awaitFirstDown()
                    down.consume()
                    touching = true
                    pick(down.position.y)
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume(); pick(it.position.y) }
                    } while (event.changes.any { it.pressed })
                    touching = false
                }
            },
        ) {
            val font = with(androidx.compose.ui.platform.LocalDensity.current) { (maxHeight / letters.size * .72f).coerceAtMost(13.dp).toSp() }
            Column(Modifier.fillMaxSize()) {
                letters.forEach { Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) { Text(it.toString(), color = Soft, fontSize = font, lineHeight = font) } }
            }
        }
        if (touching && target in letters.indices) Box(Modifier.align(Alignment.Center).size(88.dp).background(Accent, CircleShape), Alignment.Center) {
            Text(letters[target].toString(), color = InkOnAccent, fontSize = 40.sp, fontWeight = FontWeight.Medium)
        }
    }
}

/** Vị trí phát, đọc lại mỗi 0,5 giây khi đang hiện trên màn hình. */
@Composable
fun rememberPosition(player: PlayerState): MutableFloatState {
    val ms = remember(player.path) { mutableFloatStateOf(player.positionMs.toFloat()) }
    LaunchedEffect(player.path, player.showPause) {
        while (isActive) {
            ms.floatValue = player.positionMs.toFloat()
            delay(500)
        }
    }
    return ms
}

@Composable
private fun MiniPlayer(track: Track, player: PlayerState, open: () -> Unit) {
    val position by rememberPosition(player)
    Column(Modifier.background(Color(0xF21B1533)).navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth((position / track.durationMs.coerceAtLeast(1)).coerceIn(0f, 1f)).height(2.dp).background(Accent))
        Row(Modifier.fillMaxWidth().padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).clickable(onClickLabel = "Mở trình phát", onClick = open).padding(start = 12.dp, top = 9.dp, bottom = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Art(track.uri, 144, 6.dp, .52f, Modifier.size(46.dp))
                TwoLines(track.title, track.artist ?: track.folder, Modifier.padding(start = 12.dp))
            }
            Spacer(Modifier.width(4.dp))
            IconAction(if (player.showPause) R.drawable.ic_pause else R.drawable.ic_play, if (player.showPause) "Tạm dừng" else "Phát") { player.toggle() }
            IconAction(R.drawable.ic_next, "Bài sau") { player.next() }
        }
    }
}
