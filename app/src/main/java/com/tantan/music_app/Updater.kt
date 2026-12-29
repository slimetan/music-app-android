package com.tantan.music_app

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun parts(version: String) = version.removeSuffix(".0").split('.').map { it.toInt() }

/** Bản trong địa chỉ `.../tag/vX.Y` nếu mới hơn [current]. */
fun newerVersion(url: String, current: String): String? {
    val version = url.substringAfter("/tag/v", "").ifEmpty { return null }
    val (new, old) = parts(version) to parts(current)
    val diff = new.zip(old) { a, b -> a.compareTo(b) }.firstOrNull { it != 0 } ?: new.size.compareTo(old.size)
    return version.takeIf { diff > 0 }
}

/** Cập nhật app từ GitHub Releases; Android tự kiểm chữ ký và hỏi trước khi cài. */
object Updater {
    /** Bản mới hơn đang có trên GitHub. */
    var found by mutableStateOf<String?>(null)
        private set
    var downloading by mutableStateOf(false)
        private set

    private fun releases(context: Context) = context.getString(R.string.source_url) + "/releases"

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 30_000
        if (responseCode != 200) throw IOException("HTTP $responseCode: $url")
    }

    suspend fun check(context: Context) {
        val current = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
        runCatching {
            // /latest chuyển hướng sang /tag/vX.Y; không dùng API vì API giới hạn số lượt theo IP.
            withContext(Dispatchers.IO) { open(releases(context) + "/latest").run { disconnect(); url.toString() } }.let { newerVersion(it, current) }
        }.onSuccess { found = it }.onFailure { Log.i("Updater", "Chưa xem được bản mới: $it") }
    }

    suspend fun install(context: Context) {
        val version = found ?: return
        if (downloading) return
        downloading = true
        try {
            withContext(Dispatchers.IO) { download(context, version) }
        } catch (e: IOException) {
            Log.w("Updater", "Không tải được", e)
            Toast.makeText(context, "Chưa tải được bản mới, xem lại mạng rồi thử lại nhé", Toast.LENGTH_LONG).show()
        } finally {
            downloading = false
        }
    }

    private fun download(context: Context, version: String) {
        val installer = context.packageManager.packageInstaller
        installer.mySessions.forEach { installer.abandonSession(it.sessionId) } // lần trước tải dở
        val apk = open("${releases(context)}/download/v$version/music-$version.apk")
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply { setAppPackageName(context.packageName) }
        installer.openSession(installer.createSession(params)).use { session ->
            session.openWrite("apk", 0, -1).use { out ->
                val copied = apk.inputStream.use { it.copyTo(out) }
                if (copied != apk.contentLengthLong) throw IOException("Tải thiếu: $copied / ${apk.contentLengthLong}")
                session.fsync(out)
            }
            // Hệ thống ghi thêm kết quả vào intent nên phải là MUTABLE.
            val result = PendingIntent.getBroadcast(context, 0, Intent(context, UpdateReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
            session.commit(result.intentSender)
        }
    }
}

/** Nhận kết quả từ trình cài đặt. Không exported: app khác không gửi intent giả vào được. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION ->
                intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            PackageInstaller.STATUS_SUCCESS, PackageInstaller.STATUS_FAILURE_ABORTED -> Unit
            else -> {
                Log.w("Updater", "Không cài được ($status): ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)}")
                Toast.makeText(context, "Không cài được bản mới", Toast.LENGTH_LONG).show()
            }
        }
    }
}
