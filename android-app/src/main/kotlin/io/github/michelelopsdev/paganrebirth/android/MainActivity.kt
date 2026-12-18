package io.github.michelelopsdev.paganrebirth.android

import android.content.pm.ActivityInfo
import android.hardware.input.InputManager
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.michelelopsdev.paganrebirth.ui.AndroidPads
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.ui.FileSaveFolder
import io.github.michelelopsdev.paganrebirth.ui.PaganApp
import java.io.File

/**
 * Il gioco su Android (docs/57): a tutto schermo, in orizzontale, con lo schermo acceso. I dati del gioco si leggono
 * dalla cartella dell'app (Android/data/.../files/u8, che si vede dal PC col cavo) e, se l'APK li contiene, dall'APK.
 */
class MainActivity : ComponentActivity() {
    /** In secondo piano (tra onPause e onResume): il gioco si ferma, salva al volo e tace (docs/60). */
    private var paused by mutableStateOf(false)

    /** I pad staccati smettono di contare (docs/60). */
    private val devices = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(id: Int) = Unit
        override fun onInputDeviceChanged(id: Int) = Unit
        override fun onInputDeviceRemoved(id: Int) = AndroidPads.removed(id)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE // (anche dal codice, oltre al manifest)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        val data = GameData(File(getExternalFilesDir(null) ?: filesDir, GameData.HOME), assets)
        val opening = ExtractedGame.open(data::readExtracted)
        setContent {
            PaganApp(
                opening,
                data.extractedPath,
                onQuit = ::finish,
                saves = FileSaveFolder(File(data.home, "salvataggi")),
                optionsFolder = data.optionsFolder,
                extractHint = "l'estrattore sul PC e copia la cartella estratto qui (col cavo USB)",
                touch = true,
                statusBar = false,
                paused = paused,
            )
        }
        getSystemService(InputManager::class.java)?.registerInputDeviceListener(devices, null)
    }

    override fun onDestroy() {
        getSystemService(InputManager::class.java)?.unregisterInputDeviceListener(devices)
        super.onDestroy()
    }

    override fun onPause() {
        paused = true
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        paused = false
    }

    // I tasti e gli assi dei pad vanno al gioco come pad (docs/60), non come tasti.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean = AndroidPads.key(event) || super.dispatchKeyEvent(event)

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean = AndroidPads.motion(event) || super.dispatchGenericMotionEvent(event)
}
