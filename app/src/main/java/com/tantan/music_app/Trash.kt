package com.tantan.music_app

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.os.Environment
import android.provider.MediaStore.Audio.Media
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Bài trong thùng rác vẫn nằm nguyên chỗ cũ trong máy, chỉ bị ẩn cho tới khi hết giờ. */
object Trash {
    private val purging = Mutex()

    /** Xoá tệp do app khác tạo mà không bị hệ thống hỏi từng lần, kể cả khi app đã đóng. */
    fun allowed() = Environment.isExternalStorageManager()

    fun put(context: Context, tracks: List<Track>) {
        val deleteAt = System.currentTimeMillis() + TRASH_MS
        Store.update { it.copy(trash = it.trash + tracks.associate { t -> t.path to TrashEntry(t.addedAt, deleteAt) }) }
        // Bộ đếm trong App lo khi app còn sống; job này lo khi app đã đóng.
        val job = JobInfo.Builder(1, ComponentName(context, PurgeJob::class.java)).setMinimumLatency(TRASH_MS + 500).setOverrideDeadline(TRASH_MS + 1_000).build()
        context.getSystemService(JobScheduler::class.java).schedule(job)
    }

    fun restore(path: String) = Store.update { it.copy(trash = it.trash - path) }

    /** Xoá hẳn các bài đã hết giờ. Bài chưa xoá được (thiếu quyền) ở lại thùng rác. */
    suspend fun purge(context: Context) = purging.withLock {
        if (!allowed()) return@withLock
        val gone = withContext(Dispatchers.IO) {
            Store.settings.value.trash.filterValues { it.expired(System.currentTimeMillis()) }.filter { (path, entry) ->
                // Vừa được khôi phục thì thôi.
                Store.settings.value.trash[path] == entry && delete(context, path, entry)
            }.keys
        }
        if (gone.isEmpty()) return@withLock
        Log.i("Trash", "đã xoá hẳn ${gone.size} tệp")
        Store.update { it.copy(trash = it.trash - gone, favorites = it.favorites - gone, alwaysShow = it.alwaysShow - gone) }
        Library.refresh(context)
    }

    /** true nếu tệp cần xoá không còn; tệp khác nằm trùng đường dẫn (ngày thêm khác) thì không đụng. */
    private fun delete(context: Context, path: String, entry: TrashEntry): Boolean = runCatching {
        val resolver = context.contentResolver
        val id = resolver.query(Media.EXTERNAL_CONTENT_URI, arrayOf(Media._ID, Media.DATE_ADDED), "${Media.DATA} = ?", arrayOf(path), null)!!.use { c ->
            if (!c.moveToFirst() || !entry.mayDelete(c.getLong(1), System.currentTimeMillis())) return true
            c.getLong(0)
        }
        resolver.delete(ContentUris.withAppendedId(Media.EXTERNAL_CONTENT_URI, id), null, null) > 0
    }.onFailure { Log.w("Trash", "Không xoá được", it) }.getOrDefault(false)
}

class PurgeJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        MainScope().launch {
            Trash.purge(applicationContext)
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters) = true
}
