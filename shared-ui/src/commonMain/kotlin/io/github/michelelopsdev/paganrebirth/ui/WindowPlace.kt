package io.github.michelelopsdev.paganrebirth.ui

/**
 * Dove stava la finestra del PC e quanto era grande (docs/35): si scrive in `games/u8/finestra.txt` quando si esce e si
 * rilegge alla partenza. Misure in dp; [x] e [y] null: la finestra la mette il sistema. Con [maximized] la finestra
 * riparte massimizzata, e [width] e [height] sono le misure che riprende quando la si rimpicciolisce.
 */
data class WindowPlace(
    val x: Int? = null,
    val y: Int? = null,
    val width: Int = 1280,
    val height: Int = 800,
    val maximized: Boolean = false,
) {
    fun toText(): String = buildString {
        append("# La finestra di Pagan Rebirth (scritto dal gioco quando si esce)\n")
        if (x != null && y != null) append("x = $x\ny = $y\n")
        append("larghezza = $width\naltezza = $height\nmassimizzata = $maximized\n")
    }

    companion object {
        const val FILE = "finestra.txt"

        /** Le misure più piccole e più grandi accettate (un file rovinato non fa una finestra invisibile). */
        private const val MIN = 320
        private const val MAX = 10000

        fun parse(text: String?): WindowPlace {
            var p = WindowPlace()
            for (line in text.orEmpty().lines()) {
                val (k, v) = line.split('=', limit = 2).takeIf { it.size == 2 }?.map { it.trim() } ?: continue
                val n = v.toIntOrNull()
                p = when (k) {
                    "x" -> p.copy(x = n?.coerceIn(-MAX, MAX))
                    "y" -> p.copy(y = n?.coerceIn(-MAX, MAX))
                    "larghezza" -> p.copy(width = n?.coerceIn(MIN, MAX) ?: p.width)
                    "altezza" -> p.copy(height = n?.coerceIn(MIN, MAX) ?: p.height)
                    "massimizzata" -> p.copy(maximized = v == "true")
                    else -> p
                }
            }
            return if (p.x == null || p.y == null) p.copy(x = null, y = null) else p
        }
    }
}
