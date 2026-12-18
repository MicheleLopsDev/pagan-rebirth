package io.github.michelelopsdev.paganrebirth.ui

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** La cartella dei salvataggi sul disco (games/u8/salvataggi): si crea al primo salvataggio. */
class FileSaveFolder(private val dir: File) : SaveFolder {
    override fun exists(name: String) = dir.resolve(name).isFile

    override fun read(name: String): ByteArray? = dir.resolve(name).takeIf(File::isFile)?.readBytes()

    /** Prima in un file .tmp, poi al posto di quello vecchio: un salvataggio interrotto non rovina quello che c'era. */
    override fun write(name: String, bytes: ByteArray) {
        dir.mkdirs()
        val tmp = dir.resolve("$name.tmp")
        tmp.writeBytes(bytes)
        Files.move(tmp.toPath(), dir.resolve(name).toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }
}
