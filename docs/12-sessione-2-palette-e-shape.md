# Sessione 2: palette, shape e proprietà delle shape

*Scritto il 13 dicembre 2026.* Seconda sessione di sviluppo: il blocco 1b della [fase 1](05-fase-1-estrazione-risorse.md#8-piano-a-blocchi). Si leggono palette, colori traslucidi, shape, finestre, puntatori, caratteri e `TYPEFLAG.DAT`, e si scrivono in PNG e JSON. Il maintainer ha dato il via il 13 dicembre 2026 e ha lasciato le scelte del punto 3 all'assistente ("lo scopo è rendere più facile e veloce il programma, non risparmiare spazio"): si seguono le tre consigliate.

Come nella [sessione 1](11-sessione-1-scheletro-e-flex.md), l'assistente scrive tutte le classi, a blocchi brevi; alla fine di ogni blocco si ferma, manda un resoconto e aspetta il via.

## 1. Cosa deve succedere

1. `--extract-only graphics` scrive in `games/u8/estratto/` (fuori da git) palette, colori traslucidi, proprietà delle shape, shape, finestre, puntatori e caratteri.
2. Il maintainer apre la cartella e **guarda le shape**: l'Avatar, i muri, le finestre dello zaino, i caratteri. È il punto di controllo del blocco 1b ("Le shape si guardano in una cartella").
3. L'estrattore stampa quanta memoria occuperebbero tutte le shape decodificate, come chiesto in [Analisi dei formati, punto 7.1](07-analisi-dei-formati.md#71-come-si-salvano-i-pixel-delle-shape).
4. Il codice che legge e decodifica è Kotlin comune: lo stesso servirà al motore (fase 2) e all'estrazione su Android.

## 2. I numeri dei file veri

Letti sul CD inglese del maintainer con uno script di prova (non nel repository), con le stesse regole del fork.

| File | Shape piene | Fotogrammi | Fotogramma più grande | Pixel in tutto | RGBA decodificato |
| --- | --- | --- | --- | --- | --- |
| `STATIC/U8SHAPES.FLX` | 855 (66 traslucide) | 21.450 | 210 x 176 | 24,9 milioni | **95 MB** |
| `STATIC/U8GUMPS.FLX` | 73 | 186 | 307 x 173 | 0,43 milioni | 1,6 MB |
| `STATIC/U8FONTS.FLX` | 16 | 3.172 | 23 x 14 | 0,11 milioni | 0,4 MB |
| `STATIC/U8MOUSE.SHP` | 1 | 42 | | | |

- **Nessuna shape rotta**: tutti i fotogrammi dei tre Flex si decodificano senza uscire dai dati.
- La shape con più fotogrammi è la 1, l'Avatar, con 1.550. Nell'atlante (righe di 1.024 pixel al massimo, un pixel di distanza tra i fotogrammi) diventa un'immagine di 1.023 x 2.609, cioè **10 MB in RGBA**: si carica senza problemi anche su un telefono.
- I 95 MB dicono che le shape **non si caricano tutte insieme**: si caricano quando servono, con una cache a limite di memoria, come già deciso.
- **Caratteri e lettere accentate**: i caratteri 0, 1, 4-9, 14 e 15 hanno tutti i 256 simboli, quindi anche à, è, é, ì, ò, ù. I caratteri 2, 3, 10, 11, 12 e 13 ne hanno meno di 128: niente lettere accentate. La lettera È non esiste nella code page 437. Serve alla fase 3 (traduzione); l'estrattore lo scrive in `fonts/fonts.json`.

## 3. Scelte da fare

### 3.1 Shape: atlante per shape o un PNG per fotogramma

La scelta aperta di [Fase 1, punto 6.2](05-fase-1-estrazione-risorse.md#62-shape-un-png-per-fotogramma-o-un-atlante-per-shape), ora con i numeri veri.

| Opzione | File per le shape | Pro | Contro |
| --- | --- | --- | --- |
| **A. Un atlante per shape**, con un JSON dei rettangoli | 855 PNG + 855 JSON | Pochi file; una shape si carica con una sola lettura; formato usato dai motori di gioco | Per guardare un fotogramma bisogna aprire l'atlante; circa un quarto dell'atlante è spazio vuoto (solo sul disco: il PNG lo comprime quasi a zero) |
| B. Un PNG per fotogramma | 21.450 PNG | Ogni fotogramma si guarda da solo | Copiare e aprire ventimila file piccoli è lento, soprattutto su Android; il motore deve aprire 1.550 file per l'Avatar |

**Consigliata: A.** Il controllo a occhio resta facile, perché un atlante mostra tutti i fotogrammi di una shape uno accanto all'altro.

### 3.2 Dove stanno le informazioni dei fotogrammi

| Opzione | Pro | Contro |
| --- | --- | --- |
| **A. Un JSON accanto a ogni atlante** (`shapes/0001.json`) | Il motore legge solo le shape che usa; un atlante e il suo JSON viaggiano insieme | 855 file JSON |
| B. Un solo `shapes.json` con tutti i 21.450 fotogrammi | Un file solo | Circa 2 MB da leggere tutti all'avvio, anche sul telefono |

**Consigliata: A**, per la stessa regola delle shape caricate quando servono.

### 3.3 Chi scrive i PNG

Kotlin comune non ha un codificatore PNG. Decodifica, traslucenza e atlante restano in Kotlin comune; cambia solo l'ultimo passo.

| Opzione | Pro | Contro |
| --- | --- | --- |
| **A. Il PNG lo scrive la piattaforma**: `ImageIO` di Java nell'estrattore per il PC; su Android, quando servirà, `Bitmap.compress` | Poche righe, librerie già incluse in Java e in Android, PNG compressi bene | Due versioni di una funzione di poche righe |
| B. Un codificatore PNG scritto da noi in Kotlin comune | Una sola versione | Bisogna scrivere anche la compressione (deflate): codice in più da mantenere, e PNG più grandi se la compressione è semplice |

**Consigliata: A.** Il codice comune consegna i pixel a un'interfaccia `ExtractOutput`; la versione per il PC li scrive con `ImageIO`.

### 3.4 Già confermato: PNG RGBA

La scelta del PNG RGBA andava confermata guardando il disegno del fork. Confermata:

- tutte le shape si disegnano dall'immagine RGBA di `Frame::to_rgba` (`u8render/src/sprite.rs`, riga 113; `u8view/src/art.rs` e `mouse.rs` per finestre e puntatori);
- la traslucenza si applica solo alle shape con il flag `TRANSL` di `TYPEFLAG.DAT` (66 shape), con gli indici 8-14 trasformati nei colori di `XFORMPAL.DAT`;
- l'Avatar "non visto" ricolora lo sfondo **sotto** la parte opaca della shape (`painter.rs`, riga 628): basta sapere quali pixel sono opachi, cioè quelli con alfa diverso da zero;
- dissolvenze, temporali e lampi agiscono sull'immagine finale (`fade.rs`), non sugli indici.

Quindi nessuna parte del disegno ha bisogno dell'indice della palette dopo l'estrazione.

## 4. Classi

| # | Classe | Modulo | Cosa fa | Riuso | Difficoltà |
| --- | --- | --- | --- | --- | --- |
| 1 | `Palette` | `:engine-u8` | Legge `U8PAL.PAL`: 4 byte di intestazione, 256 colori RGB a 6 bit. Tiene i colori come `Int` ARGB (`0xAARRGGBB`), il formato di `Bitmap` su Android e di `BufferedImage` sul PC | Porting di `palette.rs` | Facile |
| 2 | `XForm` | `:engine-u8` | Legge `XFORMPAL.DAT`: i 7 colori RGBA degli indici 8-14 e la tabella di 256 voci dell'Avatar non visto; i valori del fork se il file manca; `unseen(palette, colore)` | Porting di `palette.rs` | Facile |
| 3 | `ShapeFrame` | `:engine-u8` | Un fotogramma: larghezza, altezza, `xoff`, `yoff`, indici della palette e pixel opachi; `left(flip)`, `hit(x, y)`, `toArgb(palette, xform)` | Porting di `shape.rs` | Facile |
| 4 | `ShapeReader` | `:engine-u8` | Decodifica una shape (elenco di fotogrammi, RLE con e senza riempimento); `frameAt` per i fotogrammi dei filmati, che servirà nel blocco 1e | Porting di `shape.rs` | Media |
| 5 | `ShapeFormatException` | `:engine-u8` | Errore per una shape rotta (tabella o righe che escono dai dati) | Da `Error::Bad` | Facile |
| 6 | `TypeFlags`, `ShapeInfo` | `:engine-u8` | Legge `TYPEFLAG.DAT`: per ogni shape flag, famiglia, ingombro, peso, volume, dove si indossa, animazione, e gli 8 byte grezzi. Costanti dei flag e delle famiglie | Porting di `typeflag.rs` | Facile |
| 7 | `AtlasPacker` | `:content-pack` | Mette i fotogrammi di una shape in righe, in un atlante largo al massimo 1.024 pixel; restituisce la posizione di ogni fotogramma e la misura dell'atlante | Nuova | Facile |
| 8 | `GraphicsJson` | `:content-pack` | Le classi `@Serializable` dei JSON del punto 5 | Nuova | Facile |
| 9 | `ExtractOutput` | `:content-pack` | Interfaccia: `writePng(percorso, larghezza, altezza, pixel ARGB)`, `writeText(percorso, testo)` | Nuova | Facile |
| 10 | `GraphicsExtractor` | `:content-pack` | Da un `GameFiles` scrive tutto il punto 5 su un `ExtractOutput`; restituisce un resoconto (numeri di file, fotogrammi, shape rotte, memoria in RGBA) | Nuova, guardando `u8tool/src/export.rs` | Media |
| 11 | `FolderOutput` | `:tools-extractor` | `ExtractOutput` su una cartella del PC; i PNG con `ImageIO` | Nuova | Facile |
| 12 | `Main` | `:tools-extractor` | `--extract-only <tipo> [cartella] [uscita]`, con tipo `palette`, `typeflag`, `shapes`, `gumps`, `cursors`, `fonts` oppure `graphics` (tutto) | Si allarga | Facile |

Tutte le classi dell'`:engine-u8` stanno nel pacchetto `engine.data`, come `FlexArchive`; quelle del `:content-pack` in `content.graphics`.

## 5. Uscite

Tutto in `games/u8/estratto/` (già escluso da git), oppure nella cartella indicata.

| File | Contenuto |
| --- | --- |
| `palette.json` | 256 colori `"#RRGGBB"` |
| `palette.png` | La palette in 16 x 16 quadretti da 8 pixel, per guardarla |
| `xform.json` | I 7 colori traslucidi `"#RRGGBBAA"` e la tabella di 256 voci |
| `typeflag.json` | Per ogni shape: i campi con nome e gli 8 byte grezzi in esadecimale |
| `shapes/NNNN.png` e `shapes/NNNN.json` | Un atlante e i suoi rettangoli per ogni shape piena di `U8SHAPES.FLX` (`NNNN` = numero della shape, 4 cifre) |
| `gumps/NNN.png` e `gumps/NNN.json` | Lo stesso per `U8GUMPS.FLX` |
| `cursors.png` e `cursors.json` | I 42 puntatori di `U8MOUSE.SHP` |
| `fonts/NN.png` e `fonts/NN.json` | Un atlante per carattere; il fotogramma N è il simbolo del byte N |
| `fonts/fonts.json` | Per ogni carattere: altezza e lettere accentate italiane che mancano |

Esempio di `shapes/0001.json` (l'Avatar, 1.550 fotogrammi; qui i primi due e uno vuoto):

```json
{
  "shape": 1,
  "atlasWidth": 1023,
  "atlasHeight": 2609,
  "translucent": false,
  "frames": [
    { "width": 24, "height": 50, "xoff": 14, "yoff": 53 },
    { "x": 25, "width": 19, "height": 51, "xoff": 13, "yoff": 53 },
    { }
  ]
}
```

- Tra un fotogramma e l'altro dell'atlante resta un pixel trasparente: se il motore ridimensiona con un filtro, i bordi di due fotogrammi vicini non si mescolano.
- Un fotogramma vuoto resta nell'elenco (`{ }`, larghezza 0), così la posizione nell'elenco è sempre il numero del fotogramma.
- I campi con valore 0 non si scrivono (`encodeDefaults = false`), così il JSON resta piccolo.
- Le shape traslucide hanno già i pixel semitrasparenti; `translucent` serve al motore per l'ordine di disegno.
- Le shape specchiate non si salvano: il motore specchia il fotogramma al momento del disegno, come il fork.

## 6. Test

| Test | Modulo | File del gioco? |
| --- | --- | --- |
| La conversione a 8 bit porta 0 a 0, 63 a 255 e 32 a 130 | `:engine-u8` | No |
| Una palette costruita nel test dà i colori attesi; una più corta di 772 byte lancia un errore | `:engine-u8` | No |
| Senza `XFORMPAL.DAT` `XForm` usa i valori del fork | `:engine-u8` | No |
| Una shape costruita nel test con un fotogramma senza compressione e uno con riempimento dà i pixel attesi | `:engine-u8` | No |
| Un fotogramma con larghezza 0 o compressione 2 è vuoto, non un errore | `:engine-u8` | No |
| Una riga che esce dai dati lancia `ShapeFormatException` | `:engine-u8` | No |
| Byte a caso non fanno mai cadere il lettore di shape (solo `ShapeFormatException`) | `:engine-u8` | No |
| `TYPEFLAG` costruito nel test: flag, famiglia, ingombro e byte grezzi | `:engine-u8` | No |
| `toArgb` con traslucenza: l'indice 8 diventa il primo colore di `XForm`, solo se la shape è traslucida | `:engine-u8` | No |
| `AtlasPacker`: i rettangoli non si sovrappongono e stanno dentro l'atlante; un fotogramma più largo di 1.024 allarga l'atlante | `:content-pack` | No |
| `GraphicsExtractor` su un gioco finto scrive i file attesi in un `ExtractOutput` di prova | `:content-pack` | No |
| I file veri: 855 shape piene, 21.450 fotogrammi, nessuna shape rotta; 73 finestre con 186 fotogrammi; 16 caratteri; 42 puntatori; i flag di tre shape note (pavimento 4 x 4 x 0, Avatar 2 x 2 x 5, colonna 1 x 1 x 5, dal commento di `typeflag.rs`) | `:engine-u8` | Sì |
| La palette vera: il colore 0 è nero, nessun canale supera 63 | `:engine-u8` | Sì |

**Confronto con `u8tool`**: `u8tool shape` scrive un PNG per fotogramma (`shape0001_00.png`...). Se il maintainer lo lancia sul PC per due o tre shape (Avatar, una traslucida, un muro), si confrontano i pixel con quelli dei nostri atlanti. Il confronto automatico (`--compare`) è nel blocco 1f.

## 7. Casi limite

- **Shape rotta**: come nel fork diventa una shape vuota; si annota nel resoconto e l'estrazione continua. Sul CD non ce ne sono.
- **Fotogramma vuoto** (posizione 0, larghezza o altezza 0, compressione diversa da 0 e 1): resta nel JSON con larghezza 0.
- **Fotogramma più largo dell'atlante**: l'atlante si allarga a quella misura (oggi non succede: il più largo è 307 pixel).
- **`XFORMPAL.DAT` mancante**: si usano i valori del fork, con un avviso.
- **Shape senza voce in `TYPEFLAG.DAT`** (ci sono 2.048 righe per 2.048 voci, quindi non succede sul CD): proprietà a zero, come nel fork.
- **Cartella d'uscita già piena**: i file si sovrascrivono; i file in più di un'estrazione precedente restano. Il catalogo (blocco 1f) dirà quali sono validi.

## 8. Blocchi

| Blocco | Cosa | Punto di controllo |
| --- | --- | --- |
| 1b-1 | `Palette`, `XForm`, `TypeFlags` con i loro test | Test senza file del gioco verdi; test sui file veri verdi. **Fatto** (vedi sotto) |
| 1b-2 | `ShapeFrame`, `ShapeReader`, `ShapeFormatException` con i loro test | Test verdi, anche i 21.450 fotogrammi veri. **Fatto** (vedi sotto) |
| 1b-3 | `AtlasPacker`, `GraphicsJson`, `ExtractOutput`, `GraphicsExtractor` | Test senza file del gioco verdi. **Fatto** (vedi sotto) |
| 1b-4 | `FolderOutput`, `--extract-only`, configurazione **estrai grafica** in Android Studio | Il maintainer apre `games/u8/estratto/shapes/` e guarda le shape. **Fatto** (vedi sotto) |

Alla fine di ogni blocco l'assistente si ferma, manda un resoconto breve e aspetta il via.

## Blocco 1b-1: fatto, da provare in Android Studio

- **File** (in `engine-u8/src/commonMain/kotlin/.../engine/data/`):
  - `Palette.kt`: `Palette.parse`, `palette[indice]` dà un `Int` ARGB; `sixBitTo8` e `argb` per gli altri lettori.
  - `XForm.kt`: `XForm.parse(flex)` (null se manca la voce 1), `XForm.DEFAULT` con i valori del fork, `blendColor(indice)` per gli indici 8-14, `unseenIndex` e `unseen(palette, colore)` per l'Avatar non visto.
  - `TypeFlags.kt`: `TypeFlags`, `ShapeInfo`, `Footprint`, le costanti `ShapeFlag` e `ShapeFamily`. Si legge come nel codice del fork: il tipo dell'animazione sta nei 4 bit bassi del byte 4, i dati in quelli alti (il commento in cima a `typeflag.rs` dice il contrario, ma vale il codice).
- **Test**:
  - `commonTest`: `PaletteTest` 3, `XFormTest` 4, `TypeFlagsTest` 4.
  - `TestFlex.kt`: `flexOf`, spostata qui da `FlexArchiveTest` perché ora serve a più test.
  - `jvmTest`, `RealGraphicsFilesTest` 3: la palette vera comincia col nero; **i colori traslucidi letti dal file sono identici ai valori scritti nel fork**, il che conferma il lettore; `TYPEFLAG.DAT` ha 2.048 shape, 66 traslucide, e l'Avatar (shape 1) è 2 x 2 x 5 celle.
- **Provato**: `gradlew :engine-u8:jvmTest` passa, 33 test su 33 sui file veri del CD inglese, senza avvisi del compilatore.

## Blocco 1b-2: fatto, da provare in Android Studio

- **File** (in `engine-u8/src/commonMain/kotlin/.../engine/data/`):
  - `ShapeFrame.kt`: larghezza, altezza, punto di aggancio, `index(x, y)`, `isOpaque(x, y)`, `hit`, `left(flip)`, `toArgb(palette, xform)`. In più `drawArgb`, che scrive i pixel direttamente in un array più grande: l'atlante del blocco 1b-3 si riempie senza creare un array per ogni fotogramma.
  - `ShapeReader.kt`: `read(byte)` dà l'elenco dei fotogrammi; `frameAt(byte, inizio)` servirà ai filmati (blocco 1e).
  - `ShapeFormatException.kt`.
  - Le regole sono quelle del fork, riga per riga:
    - un fotogramma con posizione 0, larghezza o altezza non positive, o compressione diversa da 0 e 1, è vuoto, ma conserva il punto di aggancio;
    - una tabella o una riga che escono dai dati sono un errore.
- **Test**:
  - `commonTest`, `ShapeReaderTest` 9: fotogramma senza compressione, con riempimento, vuoti, riga e tabella fuori dai dati, 500 shape di byte a caso, ARGB con e senza traslucenza, `hit` e specchio, `drawArgb` in un atlante.
  - `jvmTest`, `RealShapeFilesTest` 3:
    - si decodificano senza errori 855 shape con 21.450 fotogrammi, 73 finestre con 186, 16 caratteri con 3.172;
    - i puntatori del mouse sono 42;
    - l'Avatar ha 1.550 fotogrammi e il primo è 24 x 50 con aggancio (14, 53).
  - Ho controllato che il test sui file veri giri davvero: con un numero sbagliato apposta fallisce.
- **Provato**: `gradlew :engine-u8:jvmTest` passa, 45 test su 45, senza avvisi del compilatore. Decodificare tutte le shape del gioco richiede circa un decimo di secondo sul PC del container.

## Blocco 1b-3: fatto, da provare in Android Studio

- **File** (in `content-pack/src/commonMain/kotlin/.../content/graphics/`, Kotlin comune):
  - `AtlasPacker.kt`: `AtlasPacker.pack(fotogrammi)` dà un `AtlasLayout` con larghezza, altezza e posizione di ogni fotogramma (null se vuoto). Righe larghe al massimo 1.024 pixel, un pixel trasparente tra i fotogrammi.
  - `GraphicsJson.kt`: il `Json` comune (leggibile, senza i campi a zero) e le classi `PaletteJson`, `XFormJson`, `TypeFlagJson`, `ShapeInfoJson`, `ShapeSheetJson`, `FrameJson`, `FontsJson`, `FontInfoJson`.
  - `ExtractOutput.kt`: l'interfaccia con `writePng` e `writeText`.
  - `GraphicsExtractor.kt`:
    - `GraphicsExtractor(file, uscita).extract(parti)` scrive tutto il punto 5, oppure solo le parti chieste (`GraphicsKind`: palette, typeflag, shapes, gumps, cursors, fonts).
    - Restituisce un `GraphicsReport` con file scritti, fotogrammi, byte in RGBA, shape rotte e avvisi.
    - Palette, `TYPEFLAG.DAT` e `XForm` si leggono una volta sola e solo se servono.
    - Ogni atlante si riempie con `drawArgb`, senza un array per fotogramma.
- **Test** (`commonTest`, senza file del gioco):
  - `AtlasPackerTest` 5: fila, a capo, fotogramma più largo del massimo, fotogrammi vuoti, 300 rettangoli a caso che non si sovrappongono.
  - `GraphicsExtractorTest` 6: su un gioco finto con una shape rotta e senza `XFORMPAL.DAT`:
    - si scrivono i 15 file attesi; la shape rotta finisce nel resoconto e l'estrazione continua;
    - il JSON di una shape si rilegge con i rettangoli giusti;
    - la shape traslucida ha i colori di `XForm`, le finestre no;
    - il carattere dice quali lettere accentate mancano;
    - palette e typeflag sono in JSON;
    - si estrae anche una parte sola.
  - `FakeGame.kt`: costruisce Flex, shape e fotogrammi finti, più un'uscita in memoria.
- **Provato**: `gradlew :content-pack:jvmTest` passa, 22 test su 22, senza avvisi del compilatore. La prova sui file veri, con i PNG da guardare, è il blocco 1b-4.

## Blocco 1b-4: fatto, da provare in Android Studio

- **File** (in `tools-extractor/src/main/kotlin/.../extractor/`):
  - `FolderOutput.kt`: `ExtractOutput` su una cartella; i PNG con `BufferedImage` ARGB e `ImageIO`, i testi in UTF-8, le sottocartelle create da sole.
  - `ExtractCommand.kt`: `--extract-only <tipo> [cartella] [uscita]`. I tipi sono `graphics` (tutto), `palette`, `typeflag`, `shapes`, `gumps`, `cursors` e `fonts`. Stampa file scritti, fotogrammi, tempo, memoria in RGBA, avvisi e shape rotte.
  - `Main.kt`: il nuovo comando nell'uso. Senza uscita si scrive in `games/u8/estratto`, già fuori da git.
- **Build**: `content-pack` espone kotlinx-serialization con `api` invece di `implementation`, perché `GraphicsJson.json` e le classi `@Serializable` fanno parte della sua interfaccia.
- **Android Studio**: nuova configurazione **estrai grafica** (`--extract-only graphics` sulla cartella di `u8.game.dir`).
- **Test**:
  - `FolderOutputTest` 2: un PNG con un pixel semitrasparente si rilegge identico; il testo in UTF-8 va nelle sottocartelle.
  - `RealGraphicsExtractionTest` 1: estrae dalla copia vera tutto tranne le shape del mondo (palette, typeflag, finestre, puntatori, caratteri) in una cartella temporanea. Controlla i 3.400 fotogrammi, i 73 PNG delle finestre e i 16 dei caratteri, e che il PNG dei puntatori abbia la misura scritta nel suo JSON. Le shape del mondo restano fuori dal test per tenerlo veloce: le estrae la configurazione.
- **Provato sul CD inglese**:
  - `--extract-only graphics` scrive **1.895 file (19 MB sul disco) con 24.850 fotogrammi in circa 2 secondi**.
  - I fotogrammi decodificati occuperebbero 97 MB in RGBA. Nessuna shape rotta.
  - Ho guardato l'atlante dell'Avatar: corse, salti, attacchi e cadute sono nell'ordine giusto.
  - Ho guardato le prime finestre e grate traslucide: i vetri hanno i colori semitrasparenti.
- **La sessione 2 è finita**. Il prossimo è il blocco 1c della fase 1 (mappe, glob, `ANIM.DAT`, `WPNOVLAY.DAT`, `--map`), con prima il suo documento.
