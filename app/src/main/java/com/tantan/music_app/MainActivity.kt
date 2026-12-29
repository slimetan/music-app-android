package com.tantan.music_app

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val player = PlayerState()
    private var connection: Job? = null
    private var granted by mutableStateOf(false)
    private var canDelete by mutableStateOf(false)
    private val permission = registerForActivityResult(RequestPermission()) { ok ->
        // Đã từ chối hẳn thì hệ thống không hỏi lại nữa, chỉ còn cách mở cài đặt.
        if (!ok && !shouldShowRequestPermissionRationale(Manifest.permission.READ_MEDIA_AUDIO)) {
            startActivity(Intent(ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        window.isNavigationBarContrastEnforced = false
        setContent { MusicApp(player, granted, canDelete) { permission.launch(Manifest.permission.READ_MEDIA_AUDIO) } }
    }

    override fun onStart() {
        super.onStart()
        // Không đặt ở onCreate: app thường nằm sẵn trong bộ nhớ hoặc được hệ thống khôi phục.
        if (Updater.found == null) lifecycleScope.launch { Updater.check(applicationContext) }
        connection = lifecycleScope.launch {
            runCatching { connectController(this@MainActivity) }
                .onSuccess(player::attach)
                .onFailure { Log.w("MainActivity", "Không nối được dịch vụ phát", it) }
        }
    }

    /** Hộp thoại quyền không làm activity dừng, nên đọc lại thư viện ở đây chứ không ở onStart. */
    override fun onResume() {
        super.onResume()
        granted = Library.hasPermission(this)
        canDelete = Trash.allowed()
        if (granted) lifecycleScope.launch {
            Library.refresh(this@MainActivity)
            Trash.purge(applicationContext) // bài hết giờ lúc chưa có quyền xoá
        }
    }

    override fun onStop() {
        connection?.cancel()
        player.detach()
        super.onStop()
    }
}
