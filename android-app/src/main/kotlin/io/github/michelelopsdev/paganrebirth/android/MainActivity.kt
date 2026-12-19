package io.github.michelelopsdev.paganrebirth.android

import android.content.pm.ActivityInfo
import android.hardware.input.InputManager
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import io.github.michelelopsdev.paganrebirth.content.GameExtraction
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.content.Verification
import io.github.michelelopsdev.paganrebirth.ui.WORKING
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
import io.github.michelelopsdev.paganrebirth.content.downloadFile
import io.github.michelelopsdev.paganrebirth.content.loadTranslationSource
import io.github.michelelopsdev.paganrebirth.content.matches
import io.github.michelelopsdev.paganrebirth.content.packFor
import io.github.michelelopsdev.paganrebirth.content.parseTranslationIndex
import io.github.michelelopsdev.paganrebirth.content.sha256Hex
import io.github.michelelopsdev.paganrebirth.content.text.Csv
import io.github.michelelopsdev.paganrebirth.content.text.TranslationPack
import io.github.michelelopsdev.paganrebirth.content.text.TranslationSheet
import java.io.File

/**
 * Il gioco su Android (docs/57): a tutto schermo, in orizzontale, con lo schermo acceso. I dati del gioco si leggono
 * dalla cartella dell'app (Android/data/.../files/u8, che si vede dal PC col cavo) e, se l'APK li contiene, dall'APK.
 */
class MainActivity : ComponentActivity() {
    /** In secondo piano (tra onPause e onResume): il gioco si ferma, salva al volo e tace (docs/60). */
    private var paused by mutableStateOf(false)

    /** Il gioco aperto (cambia dopo l'estrazione nell'app) e a che punto è l'estrazione (docs/61). */
    private var opening by mutableStateOf<Opening>(Opening.Missing)
    private var extractStatus by mutableStateOf<String?>(null)
    private lateinit var data: GameData

    // Il selettore di sistema per le cartelle (come open-mutant-rebirth): memoria interna o SD, senza permessi.
    // Lettura ed estrazione fuori dal filo dell'interfaccia.
    private val openFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) Thread { extract(uri) }.start()
    }

    private fun extract(uri: Uri) {
        fun say(text: String?) = runOnUiThread { extractStatus = text }
        try {
            say("$WORKING: lettura della cartella...")
            val files = readGameFolder(contentResolver, uri)
            val target = File(data.home, "estratto")
            target.deleteRecursively()
            val result = GameExtraction.run(files, AndroidOutput(target), { File(target, it).readBytes() }) { step ->
                say("$WORKING: ${STEP_NAMES.getOrElse(step) { "fatto" }} (${step * 100 / GameExtraction.STEPS}%)")
            }
            if (result is GameExtraction.Result.Refused) {
                target.deleteRecursively()
                return say(refusal(result.why))
            }
            say("$WORKING: lingua italiana...")
            File(data.home, ENGLISH_SHEET).writeText(TranslationPack.englishSheet(files), Charsets.UTF_8)
            File(data.home, SHEET).delete()
            fetchItalian()
            runOnUiThread {
                extractStatus = null
                opening = ExtractedGame.open(data::readExtracted)
            }
        } catch (e: OutOfMemoryError) {
            say("Memoria del telefono finita durante l'estrazione: chiudi le altre app e riprova.")
        } catch (e: Exception) {
            say("Estrazione non riuscita: ${e.message}")
        }
    }

    /**
     * L'italiano (docs/61): il pacchetto di translations/ per questa copia, scaricato, controllato con l'SHA-256 e unito
     * al foglio inglese ricavato dal gioco in traduzione.csv. Senza rete, o senza foglio inglese, non fa niente: si gioca
     * in inglese e si riprova al prossimo avvio. Va chiamato fuori dal filo dell'interfaccia.
     */
    private fun fetchItalian() {
        val target = File(data.home, SHEET)
        if (target.isFile && target.length() > 0L) return

        val zipBytes = runCatching {
            val conn = (java.net.URL(ITALIAN_ZIP_URL).openConnection() as java.net.HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
            }
            try {
                if (conn.responseCode !in 200..299) null else conn.inputStream.use { it.readBytes() }
            } finally {
                conn.disconnect()
            }
        }.getOrNull() ?: return

        if (!sha256Hex(zipBytes).equals(ITALIAN_ZIP_SHA256, ignoreCase = true)) return

        var extractedCsv: ByteArray? = null
        java.util.zip.ZipInputStream(java.io.ByteArrayInputStream(zipBytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name.replace('\\', '/').substringAfterLast('/')
                if (!entry.isDirectory && name == SHEET) {
                    extractedCsv = zip.readBytes().takeIf { it.isNotEmpty() }
                    break
                }
                zip.closeEntry()
            }
        }
        val csv = extractedCsv ?: return

        val tmp = File(data.home, "$SHEET.tmp")
        tmp.writeBytes(csv)
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            target.writeBytes(csv)
            tmp.delete()
        }
    }

    private fun refusal(v: Verification): String = when (v) {
        Verification.NotUltima8 -> "In questa cartella non c'è Ultima VIII (manca STATIC/U8SHAPES.FLX)."
        is Verification.NeedsPatch -> "È Ultima VIII, ma senza la patch 2.12: installala e riprova."
        is Verification.MissingFiles -> "Mancano dei file del gioco, per esempio ${v.paths.first()}."
        is Verification.DifferentFiles -> "Questa copia è diversa da quella supportata (per esempio ${v.paths.first()})."
        is Verification.Recognized -> ""
    }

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
        data = GameData(File(getExternalFilesDir(null) ?: filesDir, GameData.HOME), assets)
        opening = ExtractedGame.open(data::readExtracted)
        // L'italiano non ancora scaricato (niente rete la prima volta): si riprova a ogni avvio, prima della partita.
        if (!File(data.home, SHEET).isFile && File(data.home, ENGLISH_SHEET).isFile) {
            Thread { runCatching { fetchItalian() } }.start()
        }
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
                pickGameFolder = { openFolder.launch(null) },
                extractStatus = extractStatus,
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

/** Il foglio della traduzione che il gioco legge, e quello inglese ricavato dal gioco del giocatore (docs/61). */
private const val SHEET = "traduzione.csv"
private const val ENGLISH_SHEET = "inglese.csv"

/** I passi dell'estrazione, per l'avanzamento (GameExtraction.run). */
private val STEP_NAMES = listOf("grafica", "mondo", "script e testi", "audio", "filmati", "armi", "file originali", "catalogo")

private const val ITALIAN_ZIP_URL =
    "https://github.com/MicheleLopsDev/pagan-rebirth-translations/releases/download/pagan-it-1/pagan-it.zip"
private const val ITALIAN_ZIP_SHA256 =
    "CCF66CC0536E19279DF1FA836F4E7C232A6C9916E949BF6999865C55764E5CC0"