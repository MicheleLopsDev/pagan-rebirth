# Sessione 18: i filtri grafici

*Scritto il 17 dicembre 2026.* Mentre gioca la versione di prova, il maintainer ha chiesto le migliorie grafiche che ha visto in una versione in Rust: **filtri grafici** (pixel originali, levigatura xBR, effetto CRT), **illuminazione** (giorno e notte, lampade, fuochi, lava, ombre delle pareti), **zoom** e **vista ruotabile**. Ha detto di partire dalla più semplice e di farle tutte. La partita lunga (prima prevista come sessione 18) la sta facendo lui giocando.

## 0. Da dove vengono

Le migliorie sono in **PaganRebuild** di scareglow23, un altro porting in Rust di Ultima VIII (versione 0.7.0 del 1° dicembre 2026, licenza **GPL-3.0-or-later** come la nostra: il codice si può portare, citando gli autori nel NOTICE). Il maintainer ne ha fatto un fork, [PaganRebuildIItalian](https://github.com/MicheleLopsDev/PaganRebuildIItalian), identico all'originale: è il nostro riferimento.

| Miglioria | Dove sta nel riferimento | Sessione |
| --- | --- | --- |
| Zoom | c'è già in Pagan Rebirth (+ e -, rotella; sessione 7) | fatto |
| Filtri: pixel, xBR, CRT | `src/xbr.rs` (xBR sul processore), `src/gpuscale.rs` (CRT sulla scheda video), `src/menu.rs` (opzione) | **18, questa** |
| Illuminazione | `src/lighting.rs` (circa 1.500 righe) | 19 |
| Vista ruotabile | `src/turnview.rs` (circa 1.700 righe) | 20 |

## 1. Cosa deve succedere

Nelle **Opzioni**, scheda Grafica, la voce **Filtro**, e il tasto **F2** che la fa girare. Il riferimento usa G, che da noi è già il calcio in guardia.

| Filtro | Come si vede |
| --- | --- |
| **Pixel** | come oggi: i pixel del gioco netti, ingranditi |
| **xBR** | levigatura dei contorni (xBR di Hyllian, al doppio): le diagonali a scalini diventano linee, i bordi dritti e le zone piatte restano nette |
| **CRT** | come un vecchio monitor a tubo: righe di luce con il buio tra una e l'altra, i pixel che si fondono un poco, le strisce rosse, verdi e blu dello schermo |

Il filtro si tiene in `opzioni.txt` (chiave `filtro`: `pixel`, `xbr`, `crt`) e vale per tutto quello che si vede: mondo, finestre, frasi, menu, filmati.

## 2. Come si fa

Due strade diverse, come nel riferimento, perché i due filtri sono diversi:

- **xBR** lavora sui pixel del gioco: da ogni pixel ne fa quattro. Si porta `xbr.rs` riga per riga in Kotlin comune (`engine-u8`, `render/Xbr.kt`), sul processore. Vantaggi: gira uguale sul PC e su Android, e si confronta con il Rust pixel per pixel come tutto il resto del porting. `WorldView.render` passa l'immagine del gioco da xBR e la dà al Canvas grande il doppio, con lo zoom a metà; il Canvas la disegna come oggi.
- **CRT** lavora sui pixel della finestra (le strisce colorate sono le colonne dello schermo): sul processore costerebbe troppo a ogni immagine. Si porta lo shader CRT di `gpuscale.rs` (di Timothy Lottes, pubblico dominio) in **SkSL**, il linguaggio degli shader di Skia, che Compose usa per disegnare: gira sulla scheda video. Su Android (fase 4) lo stesso SkSL va con `RuntimeShader`.

File:

- `engine-u8/.../render/Xbr.kt` (commonMain): `Xbr.scale2x(src, w, h, dst)`, porting di `xbr.rs` senza i thread (una sola passata; se si rivela lento, sul PC si divide a bande).
- `shared-ui/.../ui/GameFilter.kt` (commonMain): `enum class GameFilter { PIXEL, XBR, CRT }` e `expect fun DrawScope.drawCrt(image, offset, size): Boolean`.
- `shared-ui/.../ui/Crt.jvm.kt` (jvmMain): lo shader SkSL; se non si compila restituisce `false` e si disegna come Pixel (mai uno schermo nero).
- `WorldView`: con xBR passa l'immagine da `Xbr`. `WorldScreen`: con CRT chiama `drawCrt`; F2 cambia il filtro. `GameOptions`, `OptionsPanel`: la voce Filtro.

Fade e luminosità sono già nell'immagine del gioco (`FadePainter`, `brighten`): i filtri vengono dopo.

**Lasciato fuori** (la cosa più semplice): la maschera del riferimento che lascia netti alcuni pixel in xBR (motivi fini), e la versione di xBR sulla scheda video. Si possono aggiungere se la prova mostra che servono. Nessuna scelta per il maintainer.

## 3. Test

- `XbrTest`: una zona piatta resta uguale, una diagonale a scalini prende pixel intermedi (il test del riferimento), e su una schermata vera della mappa 3 il risultato è **uguale pixel per pixel** a `xbr.rs` (impronta SHA-256 calcolata nel container con il Rust del riferimento). Tempo su una schermata grande.
- `CrtTest`: lo shader SkSL si compila con Skia e, disegnato su un'immagine di prova, scurisce tra le righe.
- `GameOptionsTest`: la voce `filtro` si tiene nel file.
- Schermate dei tre filtri nei file del progetto (`immagini/`), non nel repository.

## 4. Casi limite

- **Zoom sotto 2**: xBR raddoppia e poi si rimpicciolisce, quindi non serve: si disegna come Pixel.
- **Scheda video assente** (Skia in software): il CRT gira lo stesso, più lento.
- **Shader che non si compila** (driver strano): si disegna come Pixel.

## 5. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 18-1 | `Xbr.kt` e `XbrTest` con il confronto con il Rust |
| 18-2 | Shader CRT, voce Filtro nelle Opzioni, F2, Canvas e `WorldView` che usano il filtro; schermate; **prova del maintainer**: Opzioni, scheda Grafica, Filtro (o F2) |

## Blocco 18-1 (fatto)

- `engine-u8/.../render/Xbr.kt`: classe `Xbr` con `scale2x(src, w, h, dst)`, porting di `xbr.rs` (quattro passate: bordo e YUV, differenze tra vicini, diagonali dei quadrati, pixel nuovi). I buffer restano da un'immagine all'altra; l'alfa dei pixel resta pieno.
- `XbrTest` (3 test): zona piatta e scalini (la prova del Rust); **uguale al Rust** sul disegno di prova di 97x61 pixel con cerchi e diagonali (impronte dell'ingresso e dell'uscita scritte nel test); tempo su 700x450.
- Controllo fatto una volta sola nel container, fuori dai test: un pezzo di 400x300 della mappa 3 vera dà la stessa impronta del Rust (`dd2532f5...`).
- Tempo: circa **40 ms** per un'immagine di 700x450 (finestra di 1400x900 con zoom 2) su un solo core. A 30 immagini al secondo è troppo: nel blocco 18-2 l'ultima passata (la più cara) si divide a bande sui core del PC, come nel Rust.
