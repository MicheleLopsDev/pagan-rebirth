# Sessione 19: l'illuminazione

*Scritto il 17 dicembre 2026.* Seconda miglioria di [PaganRebuild](30-migliorie-da-paganrebuild.md): la luce cambia con l'ora del giorno, sottoterra è più buio, lampade, fuochi, candele e lava illuminano intorno a sé nel loro colore, e le pareti fanno ombra alla luce delle lampade. Riferimento: `src/lighting.rs` (1.492 righe), più `sky_here`, `ambient_light` e il pezzo di `game.rs` che la chiama, e `outdoors`, `void_directions`, `sees_stars` di `src/shadows.rs`.

## 1. Cosa deve succedere

Con l'opzione **Luci** accesa (Opzioni, scheda Grafica; tasto **L** come nel riferimento, libero da noi):

- **Cielo aperto**: di giorno la luce è quella dell'originale; all'alba e al tramonto è calda; di notte è scura e bluastra. Il passaggio è morbido (tabella `SKY` per ora, curva dolce tra un'ora e l'altra) e, quando cambia di colpo (si entra in una grotta), scivola in circa mezzo secondo.
- **Sottoterra** (mappe senza cielo, cantine che stanno "nel vuoto", la casa tra le stelle): una luce un po' più bassa, sempre uguale.
- **Lampade, fuochi, candele, lava, magie di fuoco** (tabella `light_of`, per shape e fotogramma): intorno a loro il mondo si schiarisce nel loro colore, di più quanto più è buio; i fuochi tremolano ognuno al suo ritmo, la lava pulsa lenta. Le cose che fanno luce restano nei loro colori.
- **Altezze**: una luce illumina solo quello che sta più o meno alla sua altezza (la candela al primo piano non illumina il tetto né la stanza di sotto).
- **Dentro le case** (quando l'Avatar è sotto un tetto): le stanze hanno una luce propria, un po' più bassa di giorno, più calda e chiara della notte fuori.
- **Ombre delle pareti** (opzione **Ombre delle lampade**, accesa): la luce di una lampada non passa i muri.

Le chiavi in `opzioni.txt`: `luci` (true/false, normalmente accesa come nel riferimento) e `ombre_lampade` (true/false, accesa). Le luci toccano solo il mondo: finestre, frasi, menu e filmati restano come sono.

## 2. Come si fa

Come nel riferimento, l'illuminazione si fa **sull'immagine finita del mondo**, dopo `WorldPainter.paint` e prima di finestre e frasi. Le parti, in un package nuovo `engine/light` (commonMain, così vale anche per Android):

| File | Cosa fa | Dal Rust |
| --- | --- | --- |
| `Sky.kt` | `ambient(ora, cielo)`, `indoor`, `Look`, la tabella `SKY`; `outdoors(mappa)`, `voidDirections`, `seesStars` | `lighting.rs` (inizio), `shadows.rs` |
| `Lights.kt` | `lightOf(shape, frame)`, `Light`, `lights(...)`: le luci vicino alla vista, con tremolio, coperta da un pavimento, piano di sopra | `lighting.rs` (`light_of`, `lights`, `covered`, `storey_floor`) |
| `Lighting.kt` | `apply(...)`: griglia ogni 4 pixel per altezza di luce, colori dei pixel non raggiunti (tabelle), quota del pixel, stanze | `lighting.rs` (`fields`, `apply`, `Seen`, `unlit_table`, `rooms`, `inside_house`) |
| `WallShadows.kt` | chi vede chi: quali punti della griglia ogni luce raggiunge, con la cache | `lighting.rs` (`sights`, `targets`, `lit_points`, `ShadeCache`) |

Servono due cose che oggi il disegno non dà:

1. **Il numero dell'oggetto a ogni pixel** (`ids`): `WorldPainter.paint` riceve un `IntArray` facoltativo e ci scrive, per ogni pixel disegnato, il posto dell'oggetto nella mappa + 1; `SpriteSheet.draw` ha la stessa variante. Senza luci non si passa e non costa niente.
2. **Dove sta ogni oggetto nell'immagine** (`origins`, per l'altezza dei pixel delle cose alte vicino alla lava): lo dà già l'ordine di disegno.

L'ora viene dall'orologio della partita (`GameTick.clock`, 27.000 tick all'ora, come il riferimento). In `WorldView.drawWorld` si chiama `Lighting.apply` sul buffer del mondo quando l'opzione è accesa.

Per velocità, come nel riferimento: la luce si somma su una griglia di un punto ogni 4 pixel e si mescola tra i quattro punti vicini; i pixel che nessuna luce raggiunge prendono il colore da una tabella; sul PC le righe si dividono a bande sui core (come xBR).

## 3. Test

- `SkyTest`: `ambient` a varie ore e sottoterra, `indoor`, e le tabelle dei pixel non raggiunti, **uguali al Rust** (impronte calcolate nel container con `lighting.rs`).
- `LightsTest`: `lightOf` per lampade, fuochi, candele accese e spente, esplosioni nei loro fotogrammi; tremolio e pulsare della lava.
- `LightingTest`: su un'immagine di prova con gli id, una luce schiarisce intorno a sé e non sopra la sua altezza; la cosa che fa luce resta nei suoi colori; di notte un pixel lontano è più scuro e più blu. Con le ombre: una parete tra la luce e il pavimento lascia il pavimento al buio.
- `RealLightingTest` (con i dati del gioco): mappe all'aperto e sottoterra riconosciute come nel riferimento (Tenebrae all'aperto, le grotte no, le cantine nel vuoto no); nella mappa 3 di notte le lampade di Tenebrae trovate e accese.
- Schermate (nei file del progetto, non nel repository): Tenebrae di giorno, al tramonto e di notte, una grotta con la lava.

## 4. Casi limite

- **Opzione spenta**: niente cambia, neanche il costo (niente `ids`).
- **Tempi**: la luce si calcola a ogni immagine; se in una città di notte costa troppo si spengono prima le ombre delle lampade (l'opzione serve a questo anche nel riferimento).
- **Filtri**: le luci vengono prima di xBR e CRT, che lavorano sull'immagine già illuminata.
- **Vista ruotata** (sessione 20): il riferimento illumina anche lì, senza altezze né ombre; si vedrà allora.

## 5. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 19-1 | `Sky.kt`: ora, cielo aperto o no, luce generale e tabelle; l'opzione **Luci** e il tasto L; il mondo si scurisce di notte e sottoterra (ancora senza lampade) |
| 19-2 | `ids` nel disegno, `Lights.kt`, `Lighting.kt` senza ombre delle pareti: lampade, fuochi, lava, altezze |
| 19-3 | Le stanze delle case e `WallShadows.kt` con l'opzione **Ombre delle lampade** (tutte e due guardano i muri della mappa); schermate; **prova del maintainer** |

## Blocco 19-1 (fatto)

- `engine/light/Sky.kt`: `Sky` (tabella del cielo, `ambient`, `indoor`, `hour` dall'orologio, `outdoors`, `voidDirections`, `seesStars`, `dimFactor`, `unlitTable`), `Look`, `SkyWatch` (cielo con isteresi, luce che scivola, ultime quattro tabelle).
- `engine/light/Lighting.kt`: per ora solo la luce generale su tutto il mondo disegnato.
- `World.itemsAt(x, y, range)`: le cose il cui punto sta vicino, come `items_near` del riferimento.
- `WorldView`: dopo il disegno del mondo e prima di finestre e frasi, `light()` (solo sulla mappa dove si gioca). Opzioni, scheda Grafica: **Luci** e **Ombre delle lampade** (la seconda servirà nel 19-3); chiavi `luci` e `ombre_lampade`; tasto **L**.
- `SkyTest` (4 test): luce a otto ore del giorno, all'aperto e sottoterra, stanze e tabelle **uguali bit per bit** al Rust (righe e impronta nel test, calcolate nel container con le funzioni di `lighting.rs`); ora dall'orologio; luce che scivola; di notte il mondo si scurisce verso il blu e di giorno resta com'era. 430 test.

## Blocco 19-2 (fatto)

- `WorldPainter.paint(..., marks)` e `SpriteSheet.draw(..., ids, id)`: con `PaintMarks` il disegno annota per ogni pixel la cosa che lo copre e per ogni cosa il suo punto di appoggio sullo schermo. Senza luci non si passa.
- `MapScene.near(rect)`: le cose vicino alla vista, anche nascoste; le luci si cercano 340 pixel oltre i bordi.
- `engine/light/Lights.kt`: `LightFinder` (tabella `lightOf` con lampade, fuochi, candele, lava, esplosioni; tremolio, lava che pulsa, cuore dei dardi di fuoco, terreno sotto i lampioni, luce coperta da un pavimento ricordata per qualche secondo, piano di sopra), `Light`, `glows`, `isLava`. Il tremolio usa il posto nella scena al posto del numero dell'oggetto (stesso effetto: ogni fuoco al suo ritmo).
- `engine/light/Lighting.kt`: classe con la griglia ogni 4 pixel per altezza di luce, altezza di ogni pixel, `share` (sopra la luce, tetti, piano di sotto, luce piatta che sfuma), luce massima, colore aggiunto; righe a bande su tutti i core (`platformCores`, `platformBands`, ora usati anche da xBR).
- Tempo misurato nel container: circa **3-8 ms** per un'immagine di 641x382 con il fuoco di Devon, dopo il primo giro.
- `LightingTest` (3 test): tabella delle luci; una luce schiarisce intorno a sé; un tetto sopra la luce resta al buio e il fuoco tiene i suoi colori. 432 test.
- Schermata: `immagini/luci-notte-fuoco-di-devon.png` (scena iniziale fatta alle 22 con una prova a mano, il fuoco che illumina Devon e la radura).
- Le **stanze delle case** passano al 19-3, con le ombre: tutte e due guardano i muri della mappa.

## Blocco 19-3 (fatto)

- `engine/light/WallShadows.kt`: `Walls` guarda i muri della mappa (sonde intorno all'Avatar e intorno a ogni cosa vista) e dice se un punto è sotto un tetto, dentro una casa, contro un muro; `Sight` è la linea di vista dalla luce su quadretti di 8 unità, ferma ai muri più alti della luce.
- **Stanze delle case**: quando l'Avatar entra sotto un tetto la luce di fuori sfuma piano verso la luce di dentro (`SkyWatch.room`); le cose dentro la casa prendono la luce di dentro, quelle fuori la luce del cielo.
- **Ombre delle pareti**: una lampada non schiarisce più quello che c'è dietro un muro; il bordo dell'ombra è morbido. La griglia della luce è ancorata al mondo, così l'ombra non trema quando la vista scorre.
- Opzione **Ombre delle lampade** (scheda Grafica, chiave `ombre_lampade`, accesa di serie): spenta, le lampade illuminano senza guardare i muri (più veloce sui PC lenti).
- `World.itemsTouching`: le cose che toccano un rettangolo (per i muri vicino alle luci).
- Tempo misurato nel container: circa **16 ms** con sei lampade e ombre a 640x400 su 4 core; senza lampade vicino resta come al 19-2.
- `LightingTest` (4 test): in più, un muro tra la lampada e il punto lo lascia al buio. 433 test.
- Schermata: `immagini/luci-notte-lampioni-mura-tenebrae.png` (lampioni sulle mura di notte, disegnati senza finestra).

## Fine della sessione 19

Prova di Michele, una sola, con la configurazione **finestra**:

1. Partita nuova (o un salvataggio): di giorno il mondo è come prima.
2. Dormire o aspettare la sera (o caricare un salvataggio di notte): il mondo diventa blu scuro, i libri e le finestre restano chiari.
3. Vicino a un fuoco o a un lampione la luce è calda e tremola; dietro un muro resta buio.
4. Entrare in una casa: la luce cambia piano, senza scatti.
5. Sottoterra o vicino alla lava: buio con la lava che pulsa.
6. Tasto **L**: luci spente e accese. Opzioni, scheda Grafica: **Luci** e **Ombre delle lampade** si salvano e restano alla partita dopo.
7. Se il gioco va a scatti con le ombre, spegnere **Ombre delle lampade** e dirmelo.
