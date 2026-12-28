package com.tantan.music_app

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(settings: Settings, all: List<Track>, openTrash: () -> Unit, close: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pick = rememberLauncherForActivityResult(PickVisualMedia()) { uri: Uri? ->
        if (uri != null) scope.launch {
            runCatching { Background.import(context, uri) }.onFailure {
                Log.w("SettingsScreen", "Không đọc được ảnh nền", it)
                Toast.makeText(context, "Không mở được ảnh này, thử ảnh khác nhé", Toast.LENGTH_LONG).show()
            }
        }
    }
    val hidden = remember(all, settings) { all.filter { settings.hiddenBy(it) != null }.sortedByDescending { it.addedAt } }
    val restored = remember(all, settings.alwaysShow) { all.filter { it.path in settings.alwaysShow } }

    LazyColumn(Modifier.fillMaxSize().systemBarsPadding().imePadding(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Row(Modifier.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconAction(R.drawable.ic_back, "Quay lại", onClick = close)
                Text("Cài đặt", Modifier.padding(start = 6.dp), fontSize = 21.sp, fontWeight = FontWeight.Medium)
            }
            Column(Modifier.padding(horizontal = 18.dp)) {
                Header("Tên hiển thị")
                var name by rememberSaveable { mutableStateOf(settings.appName) }
                TextField(
                    name, { text -> name = text.take(MAX_APP_NAME * 2); Store.update { it.copy(appName = cleanAppName(text)) } }, Modifier.fillMaxWidth(),
                    placeholder = { Text(DEFAULT_APP_NAME) }, singleLine = true, shape = RoundedCornerShape(10.dp), colors = glassFieldColors(),
                    supportingText = { Text("Hiện ở đầu app, tối đa $MAX_APP_NAME ký tự. Để trống thì dùng «$DEFAULT_APP_NAME».", color = Soft) },
                )
                Header("Nền")
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val own by produceState<ImageBitmap?>(null, settings.bgVersion) { value = withContext(Dispatchers.IO) { Background.decodeOwn(context)?.asImageBitmap() } }
                    Choice("Không nền", settings.bg == BgMode.NONE, Modifier.weight(1f), { Store.update { it.copy(bg = BgMode.NONE) } }) { Box(Modifier.fillMaxSize().background(Color.Black)) }
                    Choice("Ảnh của bạn", settings.bg == BgMode.OWN, Modifier.weight(1f), {
                        if (own != null && settings.bg != BgMode.OWN) Store.update { it.copy(bg = BgMode.OWN) }
                        else pick.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                    }) {
                        own?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) } ?: Icon(painterResource(R.drawable.ic_image), null)
                    }
                    Spacer(Modifier.weight(1f))
                }
                if (settings.bg == BgMode.OWN) Text("Bấm «Ảnh của bạn» lần nữa để đổi ảnh khác.", color = Soft, fontSize = 14.sp)
                if (settings.bg == BgMode.OWN) {
                    Level("Làm tối nền", settings.dim, MIN_DIM..MAX_DIM, "%") { v -> Store.update { it.copy(dim = v) } }
                    Level("Làm mờ nền", settings.blur, 0..25, "") { v -> Store.update { it.copy(blur = v) } }
                }
                Header("Lọc thư viện")
                Toggle("Ẩn tệp dưới 30 giây", settings.hideShort) { on -> Store.update { it.copy(hideShort = on) } }
                Toggle("Ẩn file ghi âm", settings.hideRecordings) { on -> Store.update { it.copy(hideRecordings = on) } }
                Header("Thùng rác")
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(onClick = openTrash), verticalAlignment = Alignment.CenterVertically) {
                    Text("Bài đã xoá", Modifier.weight(1f), fontSize = 16.sp)
                    Text(if (settings.trash.isEmpty()) "Trống" else "${settings.trash.size} bài", color = Soft, fontSize = 15.sp)
                }
                val widgets = remember { AppWidgetManager.getInstance(context) }
                if (widgets.isRequestPinAppWidgetSupported) {
                    Header("Widget")
                    TextButton({ widgets.requestPinAppWidget(ComponentName(context, MusicWidgetReceiver::class.java), null, null) }, contentPadding = PaddingValues(0.dp)) {
                        Text("Thêm widget ra màn hình chính", color = Color.White, fontSize = 16.sp)
                    }
                }
                Header("Thông tin")
                InfoLink("Tác giả", stringResource(R.string.author), stringResource(R.string.author_url))
                InfoLink("Mã nguồn", stringResource(R.string.source_name), stringResource(R.string.source_url))
                InfoRow("Phiên bản", AnnotatedString(remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }))
                Header(if (hidden.isEmpty()) "Không ẩn tệp nào" else "Đang ẩn ${hidden.size} tệp")
                if (hidden.isNotEmpty()) Text("Tệp vẫn còn nguyên trong máy.", color = Soft, fontSize = 14.sp)
            }
        }
        items(hidden, { it.path }) { t ->
            FileRow(t, "${settings.hiddenBy(t)?.label} · ${formatTime(t.durationMs)}", "Hiện") { Store.update { it.copy(alwaysShow = it.alwaysShow + t.path) } }
        }
        if (restored.isNotEmpty()) item { Box(Modifier.padding(horizontal = 18.dp)) { Header("Đã cho hiện lại") } }
        items(restored, { "restored:" + it.path }) { t ->
            FileRow(t, formatTime(t.durationMs), "Ẩn lại") { Store.update { it.copy(alwaysShow = it.alwaysShow - t.path) } }
        }
    }
}

@Composable
private fun Header(text: String) = Text(text, Modifier.padding(top = 20.dp, bottom = 8.dp), Accent, fontSize = 15.sp, fontWeight = FontWeight.Medium)

/** Chữ bấm được, mở trình duyệt. */
@Composable
private fun InfoLink(label: String, text: String, url: String) = InfoRow(
    label,
    buildAnnotatedString {
        withLink(LinkAnnotation.Url(url, TextLinkStyles(SpanStyle(Accent, textDecoration = TextDecoration.Underline)))) { append(text) }
    },
)

@Composable
private fun InfoRow(label: String, value: AnnotatedString) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(96.dp), Soft, fontSize = 15.sp)
        Text(value, fontSize = 16.sp)
    }
}

@Composable
private fun Choice(label: String, on: Boolean, modifier: Modifier, onClick: () -> Unit, content: @Composable () -> Unit) {
    Column(modifier.selectable(on, role = Role.RadioButton, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        val shape = RoundedCornerShape(10.dp)
        Box(Modifier.fillMaxWidth().aspectRatio(.75f).clip(shape).background(Glass).border(2.dp, if (on) Accent else Color(0x40FFFFFF), shape), Alignment.Center) { content() }
        Text(label, Modifier.padding(vertical = 6.dp), fontSize = 14.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Level(label: String, value: Int, range: IntRange, unit: String, onChange: (Int) -> Unit) {
    var shown by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), Arrangement.SpaceBetween) {
        Text(label, fontSize = 15.sp)
        Text("${shown.roundToInt()}$unit", color = Soft, fontSize = 15.sp)
    }
    ThinSlider(shown, range.first.toFloat()..range.last.toFloat(), label) {
        shown = it
        onChange(it.roundToInt())
    }
}

@Composable
private fun Toggle(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).toggleable(on, role = Role.Switch, onValueChange = onChange), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontSize = 16.sp)
        Switch(on, null, colors = SwitchDefaults.colors(checkedTrackColor = Accent, checkedThumbColor = InkOnAccent, uncheckedTrackColor = Glass, uncheckedThumbColor = Color.White, uncheckedBorderColor = Color.Transparent))
    }
}

@Composable
private fun FileRow(t: Track, sub: String, action: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        TwoLines(t.title, sub, Modifier.weight(1f))
        TextButton(onClick) { Text(action, color = Accent, fontSize = 15.sp) }
    }
}
