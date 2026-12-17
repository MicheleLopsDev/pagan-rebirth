package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.text.EngineTexts
import io.github.michelelopsdev.paganrebirth.content.text.ExtraText
import io.github.michelelopsdev.paganrebirth.content.text.SheetCheck
import io.github.michelelopsdev.paganrebirth.content.text.SheetRow
import io.github.michelelopsdev.paganrebirth.content.text.TextCatalog
import io.github.michelelopsdev.paganrebirth.content.text.Translation
import io.github.michelelopsdev.paganrebirth.content.text.TranslationSheet
import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import io.github.michelelopsdev.paganrebirth.engine.film.Skf
import io.github.michelelopsdev.paganrebirth.engine.film.SkfObject
import io.github.michelelopsdev.paganrebirth.engine.usecode.Usecode
import java.io.File

/** Il foglio di traduzione quando non si indica dove: fuori dalla cartella dell'estrazione. */
val DEFAULT_SHEET = File("games/u8/traduzione.csv")

private fun catalogOf(gameFolder: File): TextCatalog {
    val file = GameFolderReader.find(gameFolder, "USECODE/EUSECODE.FLX") ?: error("manca USECODE/EUSECODE.FLX in $gameFolder")
    return TextCatalog(Usecode(FlexArchive(file.readBytes())))
}

/**
 * I testi fuori dagli script (docs/26): i sottotitoli del filmato iniziale (STATIC/EINTRO.SKF; quelli del finale sono
 * vuoti) e i testi del motore.
 */
fun extrasOf(gameFolder: File): List<ExtraText> {
    val intro = GameFolderReader.find(gameFolder, "STATIC/EINTRO.SKF")?.readBytes()?.let { Skf(FlexArchive(it)) }
    val subtitles = intro?.let { skf ->
        (0 until skf.objectCount).mapNotNull { (runCatching { skf.objectAt(it) }.getOrNull() as? SkfObject.Subtitle)?.text?.trimEnd('\u0000') }
    }.orEmpty().filter { it.isNotBlank() }
    return subtitles.map { ExtraText(TranslationSheet.FILM, it) } + EngineTexts.ALL.map { ExtraText(TranslationSheet.ENGINE, it) }
}

/**
 * La traduzione del foglio [DEFAULT_SHEET], se c'è: le prove di confronto girano con la traduzione accesa, e devono
 * restare uguali al fork (gli script vedono sempre l'inglese, docs/26).
 */
fun sheetTranslation(sheet: File = DEFAULT_SHEET): Translation? =
    sheet.takeIf { it.isFile }?.let { Translation.parse(it.readText(Charsets.UTF_8)) }?.takeIf { it.size > 0 }

/** --export-csv: scrive il foglio; se c'è già, tiene le traduzioni e le note che contiene. */
fun exportCsvCommand(gameFolder: File, sheet: File): Boolean {
    val catalog = catalogOf(gameFolder)
    val previous = if (sheet.isFile) readSheet(sheet) ?: return false else emptyList()
    sheet.absoluteFile.parentFile.mkdirs()
    sheet.writeText(TranslationSheet.export(catalog, previous, extrasOf(gameFolder)), Charsets.UTF_8)
    println("Foglio scritto: ${sheet.absolutePath}")
    println("${catalog.entries.size} testi da tradurre; traduzioni già presenti: ${previous.count { it.italian.isNotBlank() }}.")
    println("Si apre con LibreOffice o Excel (UTF-8, separatore virgola). Va salvato di nuovo come CSV UTF-8.")
    return true
}

/** --import-csv: rilegge il foglio e lo controlla contro i testi del gioco. */
fun importCsvCommand(gameFolder: File, sheet: File): SheetCheck? {
    if (!sheet.isFile) {
        println("Il foglio non c'è: $sheet. Prima lancia --export-csv.")
        return null
    }
    val rows = readSheet(sheet) ?: return null
    val check = TranslationSheet.check(catalogOf(gameFolder), rows, extrasOf(gameFolder))
    println("Foglio: ${sheet.absolutePath}, ${check.rows} righe.")
    val percent = if (check.totalWords == 0) 0 else check.translatedWords * 100 / check.totalWords
    println("Tradotti ${check.translated} testi, ${check.translatedWords} parole su ${check.totalWords} ($percent%).")
    if (check.errors.isEmpty()) println("Nessun errore.") else {
        println("Errori (${check.errors.size}), da correggere:")
        check.errors.take(50).forEach { println("  $it") }
    }
    if (check.warnings.isNotEmpty()) {
        println("Avvisi (${check.warnings.size}), da guardare:")
        check.warnings.take(50).forEach { println("  $it") }
    }
    return check
}

/** Le righe del foglio, o null con un messaggio se il file non è un foglio UTF-8 valido. */
private fun readSheet(sheet: File): List<SheetRow>? {
    val text = sheet.readText(Charsets.UTF_8)
    if ('\uFFFD' in text) {
        println("Il foglio non è in UTF-8: $sheet. In LibreOffice o Excel salvalo come \"CSV UTF-8\".")
        return null
    }
    return TranslationSheet.parse(text) ?: run {
        println("La prima riga di $sheet non è l'intestazione del foglio: ${TranslationSheet.HEADER.joinToString(",")}")
        null
    }
}
