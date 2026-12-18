package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.text.ExtraText
import io.github.michelelopsdev.paganrebirth.content.text.SheetCheck
import io.github.michelelopsdev.paganrebirth.content.text.SheetRow
import io.github.michelelopsdev.paganrebirth.content.text.TextCatalog
import io.github.michelelopsdev.paganrebirth.content.text.Translation
import io.github.michelelopsdev.paganrebirth.content.text.TranslationPack
import io.github.michelelopsdev.paganrebirth.content.text.TranslationSheet
import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import io.github.michelelopsdev.paganrebirth.engine.usecode.Usecode
import io.github.michelelopsdev.paganrebirth.content.AvailablePack
import io.github.michelelopsdev.paganrebirth.content.PACK_GAME
import io.github.michelelopsdev.paganrebirth.content.TranslationIndex
import io.github.michelelopsdev.paganrebirth.content.loadTranslationSource
import io.github.michelelopsdev.paganrebirth.content.sha256Hex
import io.github.michelelopsdev.paganrebirth.content.translationIndexToJson
import java.io.File

/** Il foglio di traduzione quando non si indica dove: fuori dalla cartella dell'estrazione. */
val DEFAULT_SHEET = File("games/u8/traduzione.csv")

private fun catalogOf(gameFolder: File): TextCatalog {
    val file = GameFolderReader.find(gameFolder, "USECODE/EUSECODE.FLX") ?: error("manca USECODE/EUSECODE.FLX in $gameFolder")
    return TextCatalog(Usecode(FlexArchive(file.readBytes())))
}

/** I testi fuori dagli script (docs/26), da [TranslationPack.extras]. */
fun extrasOf(gameFolder: File): List<ExtraText> = TranslationPack.extras(GameFolderReader.find(gameFolder, "STATIC/EINTRO.SKF")?.readBytes())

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

/** La versione del pacchetto italiano: si alza a ogni pacchetto nuovo pubblicato in translations/. */
const val PACK_VERSION = 1

/**
 * --pack: dal foglio [sheet] scrive in [folder] il pacchetto italiano (pagan-it-N.csv, solo id, indirizzo e italiano)
 * e l'indice index.json con le impronte (docs/61). Il foglio deve passare il controllo di --import-csv.
 */
fun packCommand(gameFolder: File, sheet: File, folder: File): Boolean {
    val check = importCsvCommand(gameFolder, sheet) ?: return false
    if (check.errors.isNotEmpty()) return false
    val rows = readSheet(sheet) ?: return false
    val usecode = GameFolderReader.find(gameFolder, "USECODE/EUSECODE.FLX") ?: return false
    val name = "pagan-it-$PACK_VERSION.csv"
    val bytes = TranslationPack.write(rows).encodeToByteArray()
    folder.mkdirs()
    File(folder, name).writeBytes(bytes)
    val source = loadTranslationSource().indexUrl.substringBeforeLast('/')
    val pack = AvailablePack(PACK_GAME, sha256Hex(usecode.readBytes()), "it", "Italiano", PACK_VERSION, "$source/$name", sha256Hex(bytes))
    File(folder, "index.json").writeText(translationIndexToJson(TranslationIndex(listOf(pack))) + "\n")
    println("Pacchetto scritto: ${File(folder, name).absolutePath} (${bytes.size} byte), indice: ${File(folder, "index.json").absolutePath}")
    return true
}
