package com.tantan.music_app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player

@Composable
fun PlayerScreen(track: Track, all: List<Track>, player: PlayerState, favorite: Boolean, canDelete: Boolean, close: () -> Unit) {
    var queueOpen by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Track?>(null) }
    Column(Modifier.fillMaxSize().systemBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(R.drawable.ic_down, "Thu nhỏ", onClick = close)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Đang phát từ", color = Soft, fontSize = 14.sp)
                Text(track.folder, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconAction(R.drawable.ic_trash, "Xoá bài này") { deleting = track }
        }
        // Phần co giãn duy nhất: chữ to lên thì ô bìa nhỏ lại, hàng nút luôn còn trên màn hình.
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 22.dp, vertical = 4.dp), Alignment.TopCenter) {
            Art(track.uri, 1000, 10.dp, .5f, Modifier.aspectRatio(1f))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(if (favorite) R.drawable.ic_full else R.drawable.ic_heart, if (favorite) "Bỏ yêu thích" else "Yêu thích", tint = if (favorite) Accent else Color.White) { Store.toggleFavorite(track.path) }
            Column(Modifier.weight(1f).padding(horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(track.title, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                track.artist?.let { Text(it, color = Soft, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            IconAction(R.drawable.ic_queue, "Danh sách chờ") { queueOpen = true }
        }
        SeekBar(track, player)
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 26.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            val one = player.repeat == Player.REPEAT_MODE_ONE
            IconAction(
                if (one) R.drawable.ic_repeat_one else R.drawable.ic_repeat,
                when (player.repeat) { Player.REPEAT_MODE_OFF -> "Không lặp"; Player.REPEAT_MODE_ALL -> "Lặp tất cả"; else -> "Lặp một bài" },
                tint = if (player.repeat == Player.REPEAT_MODE_OFF) Color.White else Accent,
            ) { player.cycleRepeat() }
            IconAction(R.drawable.ic_prev, "Bài trước") { player.previous() }
            IconButton({ player.toggle() }, Modifier.size(76.dp).background(Color.White, CircleShape)) {
                Icon(painterResource(if (player.showPause) R.drawable.ic_pause else R.drawable.ic_play), if (player.showPause) "Tạm dừng" else "Phát", Modifier.size(40.dp), InkOnAccent)
            }
            IconAction(R.drawable.ic_next, "Bài sau") { player.next() }
            IconAction(R.drawable.ic_shuffle, if (player.shuffle) "Tắt trộn bài" else "Trộn bài", tint = if (player.shuffle) Accent else Color.White) { player.toggleShuffle() }
        }
    }
    deleting?.let { DeleteDialog(listOf(it), canDelete, { deleting = null }) { } }
    if (queueOpen) QueueSheet(all, player) { queueOpen = false }
}

@Composable
private fun SeekBar(track: Track, player: PlayerState) {
    val duration = player.durationMs.takeIf { it > 0 } ?: track.durationMs
    var position by rememberPosition(player)
    var dragged by remember(track.path) { mutableStateOf<Float?>(null) }
    val shown = dragged ?: position
    Column(Modifier.padding(horizontal = 22.dp)) {
        ThinSlider(shown, 0f..duration.coerceAtLeast(1).toFloat(), "Vị trí phát", onDone = {
            dragged?.let {
                player.seekTo(it.toLong())
                position = it // không chờ nhịp đọc kế tiếp, nếu không thanh tua giật về chỗ cũ
            }
            dragged = null
        }) { dragged = it }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text(formatTime(shown.toLong()), color = Soft, fontSize = 14.sp)
            Text(formatTime(duration), color = Soft, fontSize = 14.sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QueueSheet(all: List<Track>, player: PlayerState, close: () -> Unit) {
    val byPath = remember(all) { all.associateBy { it.path } }
    val queue = remember(player.path, player.shuffle) { player.upcoming() }
    ModalBottomSheet(close, containerColor = NightColor, contentColor = Color.White) {
        Text("Danh sách chờ · ${queue.size} bài", Modifier.padding(start = 18.dp, bottom = 10.dp), fontSize = 18.sp, fontWeight = FontWeight.Medium)
        LazyColumn {
            items(queue, { it.first }) { (index, path) ->
                val t = byPath[path] ?: return@items
                TwoLines(
                    t.title, t.artist ?: formatTime(t.durationMs),
                    Modifier.fillMaxWidth().clickable(onClickLabel = "Phát") { player.jumpTo(index) }.padding(horizontal = 18.dp, vertical = 9.dp),
                    if (path == player.path) Accent else Color.White,
                )
            }
        }
    }
}
