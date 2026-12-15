// Porting di event di crates/u8data/src/usecode/mod.rs.
package io.github.michelelopsdev.paganrebirth.engine.usecode

/** I numeri degli eventi delle classi (la tabella dei 32 gestori in testa a ogni classe). */
object UsecodeEvent {
    const val LOOK = 0
    const val USE = 1
    const val ANIM = 2
    const val CACHED_IN = 4

    /** La parte di chi si muove in un contatto (argomenti: cosa ha toccato, forza). */
    const val HIT = 5

    /** Toccato da qualcosa che si muove (argomenti: chi si muove, forza): piastre, lava, ragnatele. */
    const val GOT_HIT = 6
    const val HATCH = 7
    const val SCHEDULE = 8

    /** Non più toccato (o toccante) dopo uno spostamento: una piastra torna su. */
    const val RELEASE = 9

    /** Le cose contate a quantità scelgono il fotogramma secondo la quantità. */
    const val COMBINE = 12
    const val ENTER_FAST_AREA = 15
    const val LEAVE_FAST_AREA = 16

    /** Gira quando qualcuno entra in combattimento: la gente grida, qualcuno decide di non combattere. */
    const val CAST = 17

    /** Spostato (dal giocatore, o messo da qualche parte). */
    const val JUST_MOVED = 18

    /** L'Avatar ha preso qualcosa non suo con qualcuno intorno (argomento: la cosa). */
    const val AVATAR_STOLE = 19

    /** Parla il Guardiano (guardianBark(n) su una cosa). */
    const val GUARDIAN_BARK = 21
}
