// Porting di Bounds di crates/u8engine/src/geom.rs.
package io.github.michelelopsdev.paganrebirth.engine.world

/**
 * Una scatola nel mondo. In U8 una cosa sta al suo angolo in basso davanti (x1, y1, z0); la scatola va indietro fino a
 * (x0, y0) e in alto fino a z1. Le unità: 32 per cella di TYPEFLAG in x e y (una mattonella del pavimento è 128), 8 in z.
 */
data class Bounds(val x0: Int, val y0: Int, val z0: Int, val x1: Int, val y1: Int, val z1: Int) {
    /** Le impronte si sovrappongono (intervalli aperti: i bordi che si toccano non contano). */
    fun overlapsXy(o: Bounds) = x0 < o.x1 && o.x0 < x1 && y0 < o.y1 && o.y0 < y1

    /** Le scatole si sovrappongono in tutti e tre gli assi. */
    fun overlaps(o: Bounds) = overlapsXy(o) && z0 < o.z1 && o.z0 < z1

    fun shifted(dx: Int, dy: Int, dz: Int) = Bounds(x0 + dx, y0 + dy, z0 + dz, x1 + dx, y1 + dy, z1 + dz)
}
