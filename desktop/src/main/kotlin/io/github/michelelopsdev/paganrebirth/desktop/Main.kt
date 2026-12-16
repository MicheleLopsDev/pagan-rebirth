package io.github.michelelopsdev.paganrebirth.desktop

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.engine.EngineInfo
import io.github.michelelopsdev.paganrebirth.ui.FileSaveFolder
import io.github.michelelopsdev.paganrebirth.ui.PaganApp
import java.io.File

/**
 * La finestra del PC: apre la cartella estratta (u8.extracted.dir, passata da Gradle) e mostra il mondo. I salvataggi
 * del diario vanno nella cartella salvataggi accanto a quella estratta (games/u8/salvataggi).
 */
fun main() {
    val folder = File(System.getProperty("u8.extracted.dir") ?: "games/u8/estratto").absoluteFile
    val opening = ExtractedGame.open { path -> folder.resolve(path).takeIf(File::isFile)?.readBytes() }
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = EngineInfo.NAME,
            state = rememberWindowState(width = 1280.dp, height = 800.dp),
        ) {
            PaganApp(opening, folder.path, onQuit = ::exitApplication, saves = FileSaveFolder(folder.parentFile.resolve("salvataggi")))
        }
    }
}
