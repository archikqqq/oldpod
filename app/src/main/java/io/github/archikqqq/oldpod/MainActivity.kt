package io.github.archikqqq.oldpod

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import io.github.archikqqq.oldpod.service.playback.PlaybackService
import io.github.archikqqq.oldpod.ui.screens.PlayerScreen
import io.github.archikqqq.oldpod.ui.theme.DeviceSettings
import io.github.archikqqq.oldpod.ui.theme.MatteGrain

class MainActivity : ComponentActivity() {
    private val audioPermission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
        else Manifest.permission.READ_EXTERNAL_STORAGE
    private var hasPermission by mutableStateOf(false)
    private var permissionWasDenied by mutableStateOf(false)
    private var controller by mutableStateOf<MediaController?>(null)
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        hasPermission = checkSelfPermission(audioPermission) == PackageManager.PERMISSION_GRANTED
        grants[audioPermission]?.let { permissionWasDenied = !it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            SystemBarStyle.dark(android.graphics.Color.rgb(40, 43, 49)),
            SystemBarStyle.dark(android.graphics.Color.rgb(40, 43, 49)),
        )
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        volumeControlStream = AudioManager.STREAM_MUSIC
        permissionWasDenied = savedInstanceState?.getBoolean("audioDenied") ?: false
        MatteGrain.warmUp()
        hasPermission = checkSelfPermission(audioPermission) == PackageManager.PERMISSION_GRANTED
        val settings = DeviceSettings(this)
        val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        setContent { PlayerScreen(settings, audio, hasPermission, permissionWasDenied, controller, ::askForAudio) }
        if (savedInstanceState == null) {
            val permissions = buildList {
                if (!hasPermission) add(audioPermission)
                if (Build.VERSION.SDK_INT >= 33 &&
                    checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) add(Manifest.permission.POST_NOTIFICATIONS)
            }
            if (permissions.isNotEmpty()) permissionLauncher.launch(permissions.toTypedArray())
        }
    }

    override fun onStart() {
        super.onStart()
        hasPermission = checkSelfPermission(audioPermission) == PackageManager.PERMISSION_GRANTED
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        controllerFuture = future
        future.addListener({
            if (controllerFuture == future) controller = runCatching { future.get() }.getOrNull()
        }, mainExecutorCompat)
    }

    override fun onStop() {
        controller = null
        controllerFuture?.let(MediaController::releaseFuture)
        controllerFuture = null
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("audioDenied", permissionWasDenied)
    }

    private fun askForAudio() {
        if (permissionWasDenied && !shouldShowRequestPermissionRationale(audioPermission)) {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
        } else permissionLauncher.launch(arrayOf(audioPermission))
    }

    private val mainExecutorCompat = java.util.concurrent.Executor { runOnUiThread(it) }
}
