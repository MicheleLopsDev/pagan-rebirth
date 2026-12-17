// Porting dello shader CRT di src/gpuscale.rs di PaganRebuild (scareglow23, GPL-3.0-or-later), a sua volta dallo
// shader CRT di Timothy Lottes (pubblico dominio), da WGSL a SkSL.
package io.github.michelelopsdev.paganrebirth.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.michelelopsdev.paganrebirth.engine.render.Xbr
import java.util.stream.IntStream
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Shader

actual fun platformXbr(): Xbr {
    val cores = Runtime.getRuntime().availableProcessors().coerceIn(1, 16)
    return Xbr(cores) { n, job -> IntStream.range(0, n).parallel().forEach { job(it) } }
}

actual fun DrawScope.drawCrt(image: ImageBitmap, offset: IntOffset, size: IntSize): Boolean = runCatching {
    val picture = Image.makeFromBitmap(image.asSkiaBitmap())
    val shader = Crt.shader(picture, offset.x.toFloat(), offset.y.toFloat(), size.width.toFloat(), size.height.toFloat())
        ?: return false
    val paint = Paint().apply { this.shader = shader }
    drawIntoCanvas { it.nativeCanvas.drawRect(Rect.makeXYWH(offset.x.toFloat(), offset.y.toFloat(), size.width.toFloat(), size.height.toFloat()), paint) }
    paint.close()
    true
}.getOrDefault(false)

/**
 * Il monitor a tubo: ogni riga dell'immagine è un fascio di luce, chiaro nel mezzo e buio verso la riga dopo; di
 * traverso i pixel si fondono un poco; le colonne della finestra sono a turno rosse, verdi e blu, come le strisce dello
 * schermo. Calcolato in luce lineare, come brilla uno schermo.
 */
object Crt {
    /** Lo shader in SkSL; null se Skia non lo compila (allora si disegna come Pixel). */
    val effect: RuntimeEffect? by lazy { runCatching { RuntimeEffect.makeForShader(SKSL) }.getOrNull() }

    /** Lo shader per [picture] disegnata nel rettangolo [x], [y], [w], [h] (pixel della finestra). */
    fun shader(picture: Image, x: Float, y: Float, w: Float, h: Float): Shader? {
        val effect = effect ?: return null
        val pixels = picture.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, FilterMipmap(FilterMode.NEAREST, MipmapMode.NONE), null)
        return RuntimeShaderBuilder(effect).run {
            child("pic", pixels)
            uniform("at", x, y, w, h)
            uniform("picSize", picture.width.toFloat(), picture.height.toFloat())
            makeShader(null)
        }
    }

    // Come lo shader del Rust: nitidezza di traverso (HARD_PIX -4) e in giù (HARD_SCAN -8), strisce scure 0,75 e
    // chiare 1,25, luce restituita 1,35.
    private const val SKSL = """
uniform shader pic;
uniform float4 at;
uniform float2 picSize;

float3 fetch(float2 b) {
    float2 q = clamp(b, float2(0.0), picSize - 1.0);
    return pow(pic.eval(q + 0.5).rgb, float3(2.2));
}

float gaus(float d, float hard) {
    return exp2(hard * d * d);
}

float3 row(float2 base, float fx, float dy) {
    float3 sum = float3(0.0);
    float weight = 0.0;
    for (int i = -2; i <= 2; i++) {
        float fi = float(i);
        float k = gaus(fx - 0.5 - fi, -4.0);
        sum += fetch(base + float2(fi, dy)) * k;
        weight += k;
    }
    return sum / weight;
}

half4 main(float2 pos) {
    float2 p = (pos - at.xy) / at.zw * picSize;
    float2 base = floor(p);
    float2 f = p - base;
    float3 c = float3(0.0);
    for (int dy = -1; dy <= 1; dy++) {
        float fdy = float(dy);
        c += row(base, f.x, fdy) * gaus(f.y - 0.5 - fdy, -8.0);
    }
    float3 mask = float3(0.75);
    float col = mod(floor(pos.x), 3.0);
    if (col < 0.5) { mask.r = 1.25; } else if (col < 1.5) { mask.g = 1.25; } else { mask.b = 1.25; }
    c = clamp(c * mask * 1.35, 0.0, 1.0);
    return half4(half3(pow(c, float3(1.0 / 2.2))), 1.0);
}
"""
}
