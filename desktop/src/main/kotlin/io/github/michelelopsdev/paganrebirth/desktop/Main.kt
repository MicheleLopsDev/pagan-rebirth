package io.github.michelelopsdev.paganrebirth.desktop

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.engine.EngineInfo
import io.github.michelelopsdev.paganrebirth.ui.FileSaveFolder
import io.github.michelelopsdev.paganrebirth.ui.GameOptions
import io.github.michelelopsdev.paganrebirth.ui.PaganApp
import io.github.michelelopsdev.paganrebirth.ui.SoundFonts
import io.github.michelelopsdev.paganrebirth.ui.WindowPlace
import java.io.File
import java.io.OutputStream
import java.io.PrintStream

/**
 * La finestra del PC: apre la cartella estratta e mostra il mondo. Lanciata da Gradle la cartella è u8.extracted.dir;
 * dal pacchetto della release (docs/28) è games/u8/estratto accanto al programma. I salvataggi del diario vanno nella
 * cartella salvataggi accanto a quella estratta (games/u8/salvataggi), le opzioni in games/u8/opzioni.txt.
 */
fun main(args: Array<String>) {
    val home = packageHome()
    // estrai.bat ed estrai.sh lanciano il programma con --extract: fa l'estrattore (docs/28).
    if (args.firstOrNull()?.startsWith("--") == true) return extract(args, home)
    val folder = (System.getProperty("u8.extracted.dir")?.let(::File) ?: File(home ?: File("."), "games/u8/estratto")).absoluteFile
    val opening = ExtractedGame.open { path -> folder.resolve(path).takeIf(File::isFile)?.readBytes() }
    // Il SoundFont della musica, se c'è, accanto alla cartella estratta (docs/41).
    System.setProperty(SoundFonts.DIR_PROPERTY, folder.parentFile.resolve("soundfonts").path)
    // La finestra torna com'era all'ultima uscita (docs/35).
    val placeFile = folder.parentFile.resolve(WindowPlace.FILE)
    val place = WindowPlace.parse(placeFile.takeIf(File::isFile)?.readText())
    // Lo schermo intero delle opzioni vale fin dalla prima immagine: chiederlo dopo, a finestra già aperta, su alcuni
    // PC (due schermi) non bastava e la finestra restava normale.
    val options = folder.parentFile.resolve(GameOptions.FILE).takeIf(File::isFile)?.readText()?.let(GameOptions::parse) ?: GameOptions()
    application {
        val state = rememberWindowState(
            placement = when {
                options.fullscreen -> WindowPlacement.Fullscreen
                place.maximized -> WindowPlacement.Maximized
                else -> WindowPlacement.Floating
            },
            position = if (place.x != null && place.y != null) WindowPosition(place.x!!.dp, place.y!!.dp) else WindowPosition.PlatformDefault,
            size = DpSize(place.width.dp, place.height.dp),
        )
        fun quit() {
            runCatching { placeFile.writeText(placeOf(state, place).toText()) }
            exitApplication()
        }
        Window(onCloseRequest = ::quit, title = EngineInfo.NAME, state = state) {
            PaganApp(
                opening,
                folder.path,
                onQuit = ::quit,
                saves = FileSaveFolder(folder.parentFile.resolve("salvataggi")),
                optionsFolder = FileSaveFolder(folder.parentFile),
                onFullscreen = { on -> state.placement = if (on) WindowPlacement.Fullscreen else WindowPlacement.Floating },
                extractHint = if (home != null) "estrai.bat (su Linux estrai.sh) con la cartella del gioco" else "la configurazione \"estrai tutto\"",
            )
        }
    }
}

/**
 * Come sta la finestra adesso: massimizzata si tengono le misure di prima (quelle che riprende rimpicciolita); a
 * schermo intero (l'opzione) tutto come prima.
 */
private fun placeOf(state: WindowState, before: WindowPlace): WindowPlace = when (state.placement) {
    WindowPlacement.Maximized -> before.copy(maximized = true)
    WindowPlacement.Fullscreen -> before
    WindowPlacement.Floating -> {
        val at = state.position
        WindowPlace(
            x = if (at.isSpecified) at.x.value.toInt() else null,
            y = if (at.isSpecified) at.y.value.toInt() else null,
            width = state.size.width.value.toInt(),
            height = state.size.height.value.toInt(),
        )
    }
}

/**
 * La cartella del pacchetto della release, o null se il programma non è lanciato dal pacchetto: jpackage dice dove sta
 * il programma (Windows: la cartella dell'exe; Linux: bin, dentro la cartella del pacchetto).
 */
private fun packageHome(): File? {
    val exe = System.getProperty("jpackage.app-path")?.let { File(it).absoluteFile } ?: return null
    val dir = exe.parentFile ?: return null
    return if (dir.name == "bin") dir.parentFile else dir
}

/**
 * L'estrattore dentro il programma: quello che scrive va anche in games/u8/estrazione.txt, perché su Windows il
 * programma non ha una console ed estrai.bat poi lo mostra.
 */
private fun extract(args: Array<String>, home: File?) {
    val log = File(home ?: File("."), "games/u8/estrazione.txt").absoluteFile
    log.parentFile.mkdirs()
    val file = log.outputStream()
    val console = System.out
    val both = object : OutputStream() {
        override fun write(b: Int) {
            console.write(b)
            file.write(b)
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            console.write(b, off, len)
            file.write(b, off, len)
        }

        override fun flush() {
            console.flush()
            file.flush()
        }
    }
    val out = PrintStream(both, true, Charsets.UTF_8)
    System.setOut(out)
    System.setErr(out)
    io.github.michelelopsdev.paganrebirth.extractor.main(args)
    out.flush()
}
