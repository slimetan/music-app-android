package com.tantan.music_app

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.MediaStore
import android.provider.MediaStore.Audio.Media
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

object Library {
    private val _tracks = MutableStateFlow<List<Track>?>(null)

    /** Mọi tệp âm thanh, kể cả tệp bị ẩn; null khi chưa đọc. */
    val tracks: StateFlow<List<Track>?> = _tracks

    fun hasPermission(context: Context) =
        context.checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED

    suspend fun refresh(context: Context) = withContext(Dispatchers.IO) { load(context) }

    /** Đọc MediaStore ngay trên luồng đang gọi. */
    fun load(context: Context): List<Track> {
        if (!hasPermission(context)) return emptyList()
        val recordingFolders = context.resources.getStringArray(R.array.recording_folders).toList()
        val columns = arrayOf(
            Media._ID, Media.DATA, Media.TITLE, Media.ARTIST, Media.DURATION, Media.DATE_ADDED, Media.RELATIVE_PATH,
            Media.IS_RECORDING, Media.IS_RINGTONE, Media.IS_NOTIFICATION, Media.IS_ALARM,
        )
        val list = mutableListOf<Track>()
        context.contentResolver.query(Media.EXTERNAL_CONTENT_URI, columns, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val path = c.getString(1) ?: continue
                val duration = c.getLong(4)
                list += Track(
                    path = path,
                    uri = ContentUris.withAppendedId(Media.EXTERNAL_CONTENT_URI, c.getLong(0)).toString(),
                    title = displayTitle(c.getString(2) ?: path.substringAfterLast('/')),
                    artist = c.getString(3)?.takeIf { it.isNotBlank() && it != MediaStore.UNKNOWN_STRING },
                    durationMs = duration,
                    addedAt = c.getLong(5),
                    hide = hideReason(duration, c.getString(6).orEmpty(), c.getInt(7) != 0, (8..10).any { c.getInt(it) != 0 }, recordingFolders),
                )
            }
        }
        Log.i("Library", "tệp: ${list.size}, ẩn: ${list.groupingBy { it.hide }.eachCount()}")
        _tracks.value = list
        return list
    }
}
