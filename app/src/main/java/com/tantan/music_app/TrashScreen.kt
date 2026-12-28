package com.tantan.music_app

import android.content.Intent
import android.net.Uri
import android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** Hỏi trước khi đưa [tracks] vào thùng rác; chưa có quyền xoá thì chỉ đường mở quyền. */
@Composable
fun DeleteDialog(tracks: List<Track>, canDelete: Boolean, close: () -> Unit, onDeleted: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = close,
        containerColor = NightColor,
        titleContentColor = Color.White,
        textContentColor = Soft,
        title = { Text(if (!canDelete) "Cần quyền xoá tệp" else if (tracks.size == 1) "Xoá bài này?" else "Xoá ${tracks.size} bài?", fontSize = 21.sp) },
        text = {
            Text(
                if (!canDelete) "Android chỉ cho app tự xoá nhạc khi bật «Truy cập tất cả tệp». Bật một lần rồi quay lại đây."
                else (if (tracks.size == 1) "«${tracks[0].title}»\n\n" else "") + "Vào thùng rác, sau ${TRASH_MS / 1000} giây sẽ xoá hẳn khỏi máy. Lấy lại ở Cài đặt, mục Thùng rác.",
                fontSize = 16.sp,
            )
        },
        dismissButton = { TextButton(close) { Text("Huỷ", color = Color.White, fontSize = 16.sp) } },
        confirmButton = {
            TextButton({
                if (canDelete) {
                    Trash.put(context, tracks)
                    onDeleted()
                    close()
                } else {
                    context.startActivity(Intent(ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.fromParts("package", context.packageName, null)))
                }
            }) { Text(if (canDelete) "Xoá" else "Mở cài đặt", color = Accent, fontSize = 16.sp) }
        },
    )
}

@Composable
fun TrashScreen(trash: Map<String, TrashEntry>, tracks: List<Track>, close: () -> Unit) {
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(200)
        }
    }
    val byPath = remember(tracks) { tracks.associateBy { it.path } }
    val rows = remember(trash) { trash.toList().sortedBy { it.second.deleteAt } }
    LazyColumn(Modifier.fillMaxSize().systemBarsPadding(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Row(Modifier.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconAction(R.drawable.ic_back, "Quay lại", onClick = close)
                Text("Thùng rác", Modifier.padding(start = 6.dp), fontSize = 21.sp, fontWeight = FontWeight.Medium)
            }
            if (rows.isEmpty()) Text("Thùng rác trống.", Modifier.fillMaxWidth().padding(36.dp), Soft, fontSize = 16.sp, textAlign = TextAlign.Center)
        }
        items(rows, { it.first }) { (path, entry) ->
            val status = when {
                !entry.expired(now) -> "Xoá hẳn sau ${entry.secondsLeft(now)} giây"
                Trash.allowed() -> "Đang xoá..."
                else -> "Hết giờ, chờ quyền xoá tệp"
            }
            Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                TwoLines(byPath[path]?.title ?: path.substringAfterLast('/'), status, Modifier.weight(1f))
                TextButton({ Trash.restore(path) }) { Text("Khôi phục", color = Accent, fontSize = 15.sp) }
            }
        }
    }
}
