package io.github.michelelopsdev.paganrebirth.android

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import io.github.michelelopsdev.paganrebirth.engine.data.GameFiles

// Preso da open-mutant-rebirth (docs/61): legge in memoria la cartella scelta con il selettore di sistema (Storage
// Access Framework). Per Pagan anche le sottocartelle del gioco (STATIC, USECODE, SOUND, SAVEGAME), come
// GameFolderReader sul PC; se si è scelta la cartella sopra, si scende in quella che ha STATIC.

private val GAME_SUBFOLDERS = setOf("STATIC", "USECODE", "SOUND", "SAVEGAME")

private class Entry(val id: String, val name: String, val folder: Boolean)

private fun list(resolver: ContentResolver, tree: Uri, folderId: String): List<Entry> {
    val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, folderId)
    val columns = arrayOf(
        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_MIME_TYPE,
    )
    val out = mutableListOf<Entry>()
    resolver.query(children, columns, null, null, null)?.use { c ->
        while (c.moveToNext()) out += Entry(c.getString(0), c.getString(1), c.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR)
    }
    return out
}

fun readGameFolder(resolver: ContentResolver, tree: Uri): GameFiles {
    var folderId = DocumentsContract.getTreeDocumentId(tree)
    var entries = list(resolver, tree, folderId)
    if (entries.none { it.folder && it.name.equals("STATIC", ignoreCase = true) }) {
        entries.filter { it.folder }.firstOrNull { sub -> list(resolver, tree, sub.id).any { it.folder && it.name.equals("STATIC", ignoreCase = true) } }
            ?.let { sub ->
                folderId = sub.id
                entries = list(resolver, tree, folderId)
            }
    }
    fun read(e: Entry): ByteArray? =
        resolver.openInputStream(DocumentsContract.buildDocumentUriUsingTree(tree, e.id))?.use { it.readBytes() }
    val files = buildMap {
        for (e in entries.sortedBy { it.name }) {
            if (!e.folder) read(e)?.let { put(e.name, it) }
            else if (e.name.uppercase() in GAME_SUBFOLDERS) {
                for (f in list(resolver, tree, e.id)) if (!f.folder) read(f)?.let { put("${e.name}/${f.name}", it) }
            }
        }
    }
    return GameFiles(files)
}
