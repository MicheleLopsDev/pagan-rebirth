package io.github.michelelopsdev.paganrebirth.content

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

// Lo scaricamento dei pacchetti delle lingue (docs/61), come in zmachine-rebirth: vale per il PC e per Android.

private const val TIMEOUT_MILLIS = 15_000

/** La misura massima di un file scaricato. */
const val MAX_DOWNLOAD_SIZE = 8 * 1024 * 1024

/** I byte di [url] (solo https: i pacchetti vengono da GitHub), o null se non si riesce. */
fun downloadFile(url: String): ByteArray? {
    if (!url.startsWith("https://")) return null
    return try {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MILLIS
        connection.readTimeout = TIMEOUT_MILLIS
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            val bytes = connection.inputStream.use { it.readUpTo(MAX_DOWNLOAD_SIZE + 1) }
            if (bytes.size > MAX_DOWNLOAD_SIZE) null else bytes
        } finally {
            connection.disconnect()
        }
    } catch (e: IOException) {
        null
    }
}

// readNBytes c'è solo da Android 13: si legge a pezzi, fermandosi al limite.
private fun InputStream.readUpTo(limit: Int): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (output.size() < limit) {
        val count = read(buffer)
        if (count < 0) break
        output.write(buffer, 0, count)
    }
    return output.toByteArray()
}
