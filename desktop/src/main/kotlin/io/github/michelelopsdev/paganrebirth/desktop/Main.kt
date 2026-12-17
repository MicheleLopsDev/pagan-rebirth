package io.github.michelelopsdev.paganrebirth.desktop

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.engine.EngineInfo
import io.github.michelelopsdev.paganrebirth.ui.FileSaveFolder
import io.github.michelelopsdev.paganrebirth.ui.PaganApp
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
    application {
        val state = rememberWindowState(width = 1280.dp, height = 800.dp)
        Window(onCloseRequest = ::exitApplication, title = EngineInfo.NAME, state = state) {
            PaganApp(
                opening,
                folder.path,
                onQuit = ::exitApplication,
                saves = FileSaveFolder(folder.parentFile.resolve("salvataggi")),
                optionsFolder = FileSaveFolder(folder.parentFile),
                onFullscreen = { on -> state.placement = if (on) WindowPlacement.Fullscreen else WindowPlacement.Floating },
                extractHint = if (home != null) "estrai.bat (su Linux estrai.sh) con la cartella del gioco" else "la configurazione \"estrai tutto\"",
            )
        }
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
