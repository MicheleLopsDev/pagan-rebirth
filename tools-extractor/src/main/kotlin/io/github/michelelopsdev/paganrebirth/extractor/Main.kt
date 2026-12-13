package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.EngineInfo

private const val USAGE = """uso: tools-extractor <comando>
  --verify <cartella>   riconosce la copia del gioco (blocco 1a-4)
  --hashes <cartella>   stampa le impronte dei file (blocco 1a-4)
  --flex <file>         elenca le voci di un archivio Flex (blocco 1a-4)"""

fun main(args: Array<String>) {
    println("${EngineInfo.NAME}: estrattore per ${EngineInfo.SUPPORTED_GAME}")
    println(USAGE)
}
