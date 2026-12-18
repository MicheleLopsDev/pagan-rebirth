package io.github.michelelopsdev.paganrebirth.android

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Dove l'app cerca i dati del gioco (docs/57): la cartella dell'app; senza APK con i dati, niente altro. */
class GameDataTest {
    @Test
    fun `i dati si leggono dalla cartella dell'app e le opzioni ci si scrivono`() {
        val home = Files.createTempDirectory("u8").toFile()
        val data = GameData(home, assets = null)
        assertNull(data.readExtracted("catalog.json"), "senza dati non c'è niente")
        home.resolve("estratto").mkdirs()
        home.resolve("estratto/catalog.json").writeText("{}")
        assertContentEquals("{}".encodeToByteArray(), data.readExtracted("catalog.json"))
        assertNull(data.optionsFolder.read("traduzione.csv"))
        data.optionsFolder.write("opzioni.txt", "music = true\n".encodeToByteArray())
        assertTrue(home.resolve("opzioni.txt").isFile)
        assertTrue(data.optionsFolder.exists("opzioni.txt"))
        home.deleteRecursively()
    }
}
