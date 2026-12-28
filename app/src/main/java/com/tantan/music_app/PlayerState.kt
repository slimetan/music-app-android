package com.tantan.music_app

import androidx.annotation.OptIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.MediaItem
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.session.MediaController

/** Bản chụp trạng thái của dịch vụ phát cho Compose. */
@OptIn(UnstableApi::class)
class PlayerState : Player.Listener {
    private var controller: MediaController? = null
    var path by mutableStateOf<String?>(null)
        private set
    var showPause by mutableStateOf(false)
        private set
    var shuffle by mutableStateOf(false)
        private set
    var repeat by mutableIntStateOf(Player.REPEAT_MODE_OFF)
        private set
    var durationMs by mutableLongStateOf(0L)
        private set
    val positionMs: Long get() = controller?.currentPosition ?: 0

    fun attach(c: MediaController) {
        controller = c
        c.addListener(this)
        sync(c)
    }

    fun detach() {
        controller?.release()
        controller = null
    }

    override fun onEvents(player: Player, events: Player.Events) = sync(player)

    private fun sync(p: Player) {
        path = p.currentMediaItem?.mediaId
        showPause = !Util.shouldShowPlayButton(p)
        shuffle = p.shuffleModeEnabled
        repeat = p.repeatMode
        durationMs = p.duration.takeIf { it != C.TIME_UNSET } ?: 0
    }

    fun play(tracks: List<Track>, index: Int) = controller?.run {
        setMediaItems(tracks.map { MediaItem.Builder().setMediaId(it.path).build() }, index, 0)
        prepare()
        play()
    }

    fun playShuffled(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        controller?.shuffleModeEnabled = true
        play(tracks, tracks.indices.random())
    }

    fun toggle() { controller?.let(Util::handlePlayPauseButtonAction) }
    fun next() { controller?.seekToNext() }
    fun previous() { controller?.seekToPrevious() }
    fun seekTo(ms: Long) { controller?.seekTo(ms) }
    fun toggleShuffle() { controller?.run { shuffleModeEnabled = !shuffleModeEnabled } }

    /** Không lặp -> lặp tất cả -> lặp một bài. */
    fun cycleRepeat() {
        controller?.run {
            repeatMode = when (repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    /** Bài đang phát và các bài sau nó theo đúng thứ tự sẽ phát: (vị trí trong danh sách, đường dẫn). */
    fun upcoming(): List<Pair<Int, String>> {
        val c = controller ?: return emptyList()
        if (c.mediaItemCount == 0) return emptyList()
        return generateSequence(c.currentMediaItemIndex) { i ->
            c.currentTimeline.getNextWindowIndex(i, Player.REPEAT_MODE_OFF, c.shuffleModeEnabled).takeIf { it != C.INDEX_UNSET }
        }.map { it to c.getMediaItemAt(it).mediaId }.toList()
    }

    fun jumpTo(index: Int) { controller?.run { seekToDefaultPosition(index); Util.handlePlayButtonAction(this) } }
}
