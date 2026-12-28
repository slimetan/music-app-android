package com.tantan.music_app

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

fun Track.toMediaItem(): MediaItem = MediaItem.Builder()
    .setMediaId(path)
    .setUri(uri)
    .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist(artist ?: folder).setIsPlayable(true).setIsBrowsable(false).build())
    .build()

suspend fun connectController(caller: Context): MediaController {
    val context = caller.applicationContext // context của widget (BroadcastReceiver) không được phép bind service
    val future = MediaController.Builder(context, SessionToken(context, ComponentName(context, PlaybackService::class.java))).buildAsync()
    return suspendCancellableCoroutine { cont ->
        future.addListener({ runCatching { future.get() }.fold(cont::resume, cont::resumeWithException) }, context.mainExecutor)
        cont.invokeOnCancellation { MediaController.releaseFuture(future) }
    }
}

/** Nơi duy nhất giữ trạng thái phát; màn hình và widget chỉ gửi lệnh qua MediaController. */
@androidx.annotation.OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private lateinit var player: ExoPlayer
    private lateinit var session: MediaSession
    private val handler = Handler(Looper.getMainLooper())
    private val scope = MainScope()
    private var failures = 0
    private var dropping = false

    override fun onCreate() {
        super.onCreate()
        player = ExoPlayer.Builder(this)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        restoreQueue()
        player.addListener(listener)
        scope.launch { Store.settings.map { it.trash.keys }.distinctUntilChanged().collect(::dropTrashed) }
        session = MediaSession.Builder(this, player)
            .setCallback(callback)
            .setSessionActivity(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    override fun onDestroy() {
        scope.cancel()
        handler.removeCallbacksAndMessages(null)
        savePosition()
        Store.setNow(Store.now.value.copy(playing = false))
        session.release()
        player.release()
        super.onDestroy()
    }

    /** shortcut: đọc MediaStore trên luồng chính khi thư viện chưa có, chuyển sang nền nếu thư viện lên hàng chục nghìn bài. */
    private fun libraryByPath() = (Library.tracks.value ?: Library.load(this)).filter { it.path !in Store.settings.value.trash }.associateBy { it.path }

    /** Bài đang phát bị xoá thì trình phát tự sang bài kế. */
    private fun dropTrashed(paths: Set<String>) {
        if (paths.isEmpty()) return
        dropping = true
        for (i in player.mediaItemCount - 1 downTo 0) if (player.getMediaItemAt(i).mediaId in paths) player.removeMediaItem(i)
        dropping = false
        saveQueue()
    }

    private fun saveQueue() = Store.saveQueue((0 until player.mediaItemCount).map { player.getMediaItemAt(it).mediaId })

    private fun restoreQueue() {
        val saved = Store.loadQueue()
        val library = libraryByPath()
        val items = saved.paths.mapNotNull { library[it]?.toMediaItem() }
        player.shuffleModeEnabled = saved.shuffle
        player.repeatMode = saved.repeat
        if (items.isEmpty()) return
        val index = items.indexOfFirst { it.mediaId == saved.paths.getOrNull(saved.index) }
        player.setMediaItems(items, index.coerceAtLeast(0), if (index >= 0) saved.positionMs else 0)
        currentFirstInShuffle()
    }

    /** Bài đang phát đứng đầu thứ tự trộn, nếu không các bài xếp trước nó sẽ bị bỏ qua. */
    private fun currentFirstInShuffle() {
        val current = player.currentMediaItemIndex
        if (!player.shuffleModeEnabled || player.mediaItemCount < 2 || player.currentTimeline.getFirstWindowIndex(true) == current) return
        val order = intArrayOf(current) + (0 until player.mediaItemCount).filter { it != current }.shuffled()
        player.setShuffleOrder(DefaultShuffleOrder(order, System.nanoTime()))
    }

    private fun savePosition() = Store.savePosition(player.currentMediaItemIndex, player.currentPosition, player.shuffleModeEnabled, player.repeatMode)

    private val saveTick = object : Runnable {
        override fun run() {
            savePosition()
            if (player.isPlaying) handler.postDelayed(this, 10_000)
        }
    }

    private fun publishNow() {
        val item = player.currentMediaItem
        val now = NowPlaying(
            item?.mediaId, item?.localConfiguration?.uri?.toString().orEmpty(), item?.mediaMetadata?.title?.toString().orEmpty(),
            item?.mediaMetadata?.artist?.toString().orEmpty(), player.playWhenReady && player.playbackState in listOf(Player.STATE_READY, Player.STATE_BUFFERING), player.shuffleModeEnabled,
        )
        if (now != Store.now.value) Store.setNow(now)
    }

    private val listener = object : Player.Listener {
        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            // Xoá bớt bài thì giữ nguyên thứ tự trộn, không trộn lại các bài đã nghe.
            if (reason != Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED || dropping) return
            saveQueue()
            currentFirstInShuffle()
        }

        override fun onShuffleModeEnabledChanged(enabled: Boolean) = currentFirstInShuffle()

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) failures = 0
            handler.removeCallbacks(saveTick)
            handler.post(saveTick)
        }

        /** Tệp hỏng hoặc đã bị xoá: sang bài kế, dừng hẳn nếu hỏng liên tiếp. */
        override fun onPlayerError(error: PlaybackException) {
            Log.w("PlaybackService", "Không phát được: ${error.errorCodeName}")
            if (++failures > 5 || !player.hasNextMediaItem()) {
                failures = 0 // lần bấm phát sau lại được thử tiếp
                return
            }
            player.seekToNextMediaItem()
            player.prepare()
        }

        override fun onEvents(player: Player, events: Player.Events) {
            if (events.containsAny(Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_REPEAT_MODE_CHANGED, Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED)) savePosition()
            publishNow()
        }
    }

    private val callback = object : MediaSession.Callback {
        /** Bên gửi chỉ truyền mediaId (đường dẫn); URI luôn lấy từ thư viện của app. */
        override fun onAddMediaItems(mediaSession: MediaSession, controller: MediaSession.ControllerInfo, mediaItems: List<MediaItem>): ListenableFuture<List<MediaItem>> {
            val library = libraryByPath()
            return Futures.immediateFuture(mediaItems.mapNotNull { library[it.mediaId]?.toMediaItem() })
        }
    }
}
