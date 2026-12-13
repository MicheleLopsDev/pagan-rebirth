# Sessione 3: mappe, glob, animazioni e armi in mano

*Scritto il 13 dicembre 2026.* Terza sessione di sviluppo: il blocco 1c della [fase 1](05-fase-1-estrazione-risorse.md#8-piano-a-blocchi). Si leggono le mappe (`FIXED.DAT`), i gruppi di oggetti (`GLOB.FLX`), le animazioni dei personaggi (`ANIM.DAT`) e la posizione delle armi in mano (`WPNOVLAY.DAT`), si scrivono in JSON e si disegna una mappa intera in un PNG. Il maintainer ha scelto le tre opzioni consigliate del punto 3 il 13 dicembre 2026.

Come nelle sessioni precedenti, l'assistente scrive tutte le classi, a blocchi brevi. All'inizio di ogni blocco spiega cosa farà; alla fine si ferma, manda un resoconto e aspetta il via.

## 1. Cosa deve succedere

1. `--extract-only maps`, `anim` e `overlay` scrivono in `games/u8/estratto/` le mappe, i glob, le animazioni e le armi in mano in JSON.
2. `--map <numero>` disegna una mappa intera in un PNG, con le shape estratte nella sessione 2. È il punto di controllo del blocco 1c ("Una mappa intera in un PNG"): se l'immagine è giusta, mappe, shape e ordine di disegno sono giusti.
3. L'ordine di disegno (chi copre chi) è quello del fork. È la parte più delicata del motore e servirà uguale nella fase 2.

## 2. I numeri dei file veri

Letti sul CD inglese del maintainer con uno script di prova (non nel repository).

| Cosa | Numero |
| --- | --- |
| Mappe piene in `FIXED.DAT` | 42 (su 256 voci) |
| Oggetti fissi (record da 16 byte) | 87.603 |
| ...di cui uova di glob | 31.250 |
| Oggetti dopo aver espanso i glob | **671.943** |
| Mappa più grande | la 4: 4.377 record, 37.603 oggetti con i glob |
| Glob pieni in `GLOB.FLX` | 1.513, con 44.659 oggetti |
| Shape con animazioni in `ANIM.DAT` | 57 |
| Voci piene in `WPNOVLAY.DAT` | 13 |
| `SAVEGAME/U8SAVE.000` (la partita nuova) | 4 file: `NONFIXED.DAT` 242.096 byte, `ITEMCACH.DAT` 164.010, `NPCDATA.DAT` 12.757, `AVATAR.DAT` 77 |

I glob sono pezzi di scenario già pronti (una stanza, un muro con le finestre): la mappa ha solo un "uovo" che dice quale glob mettere e dove. Espandere tutti i glob moltiplica gli oggetti per otto.

## 3. Scelte da fare

### 3.1 Mappe: JSON o binario

La scelta aperta di [Fase 1, punto 6.3](05-fase-1-estrazione-risorse.md#63-mappe-json-o-binario-semplice), con i numeri veri.

| Opzione | Pro | Contro |
| --- | --- | --- |
| **A. JSON, con i glob non espansi**: `maps/NNN.json` con gli 87.603 record così come sono, `globs.json` a parte; il motore espande i glob quando carica la mappa, come il fork | Si legge e si confronta a occhio; circa 10 MB in tutto, la mappa più grande circa 500 KB, che kotlinx-serialization legge in pochi millisecondi; espandere i glob costa poco | Più grande di un binario |
| B. JSON con i glob già espansi | Il motore non deve espandere nulla | 672.000 oggetti, circa 60 MB di JSON: lento da leggere, soprattutto sul telefono |
| C. Binario nostro | Il più piccolo e il più veloce | Non si legge a occhio; un formato in più da descrivere e mantenere |

**Consigliata: A.** Con i glob non espansi il JSON resta piccolo e veloce, e l'espansione è la stessa che farà il motore.

### 3.2 Ordine di disegno per `--map`

Il fork decide chi copre chi con le regole del gioco originale (`DL_ItemNode::compare`) e di ScummVM (`SortItem::below`), più il tetto che nasconde l'interno degli edifici visti da fuori. Sono circa 400 righe di `u8render/src/painter.rs`.

| Opzione | Pro | Contro |
| --- | --- | --- |
| **A. Porting dell'ordine del fork adesso**, in `:engine-u8`, su un semplice elenco di oggetti | La mappa PNG è quella del gioco e diventa la prova che l'ordine funziona; nella fase 2 il motore lo riusa così com'è | Un blocco in più in questa sessione |
| B. Un ordine semplice (per profondità `x + y + z`) solo per il PNG, e il porting vero nella fase 2 | Più veloce adesso | Il PNG ha errori visibili (muri sopra i personaggi, pavimenti sopra i tappeti) e non prova niente; il lavoro vero resta da fare |

**Consigliata: A.** Il porting si fa comunque, e farlo adesso dà una prova visiva subito.

### 3.3 Cosa si disegna in `--map`

| Opzione | Pro | Contro |
| --- | --- | --- |
| **A. Oggetti fissi, glob e oggetti mobili della partita nuova** (`NONFIXED.DAT` dentro `U8SAVE.000`) | La mappa si vede come all'inizio del gioco: porte, casse, oggetti sui tavoli | Serve leggere il contenitore dei salvataggi (poche righe, servirà comunque nella fase 2) |
| B. Solo oggetti fissi e glob | Più semplice | Mancano porte e oggetti: la mappa sembra vuota |

**Consigliata: A.** I personaggi (`ITEMCACH.DAT`) restano fuori: per il fotogramma giusto servono anche le loro statistiche e le animazioni, che arrivano con il motore nella fase 2. I salvataggi non si convertono: si leggono e basta, come già deciso.

## 4. Classi

| # | Classe | Modulo | Cosa fa | Riuso | Difficoltà |
| --- | --- | --- | --- | --- | --- |
| 1 | `MapItem` | `:engine-u8` | Un oggetto della mappa: x, y, z, shape, fotogramma, flag, qualità, `npcnum`, `mapnum`, `objid`; lettura e scrittura del record da 16 byte | Porting di `Item` di `map.rs` | Facile |
| 2 | `Globs` | `:engine-u8` | Legge `GLOB.FLX`: per ogni glob l'elenco degli oggetti (x, y, z da un byte, shape, fotogramma) | Porting di `map.rs` | Facile |
| 3 | `MapReader` | `:engine-u8` | Gli oggetti di una mappa da `FIXED.DAT` (con l'espansione dei glob: posizione `(x and 0x1FF.inv()) + 2 * gx + 1`, flag `0x82`) e da `NONFIXED.DAT` (gli oggetti dentro i contenitori si saltano, contando la profondità) | Porting di `load_fixed`, `load_nonfixed` | Media |
| 4 | `SaveGame` | `:engine-u8` | Legge il contenitore `U8SAVE.nnn`: intestazione "Ultima 8 SaveGame File.", numero di file, poi nome e byte di ognuno | Porting di `save.rs` (solo la lettura) | Facile |
| 5 | `AnimDat` | `:engine-u8` | Legge `ANIM.DAT`: per shape, 64 azioni, ognuna con flag, ripetizione e 8 direzioni di fotogrammi (fotogramma, `dz`, suono, `ddir`, flag) | Porting di `anim.rs` | Facile |
| 6 | `WeaponOverlays` | `:engine-u8` | Legge `WPNOVLAY.DAT`: per azione dell'Avatar, per modo di impugnare e direzione, lo spostamento e il fotogramma dell'arma | Porting di `overlay.rs` | Facile |
| 7 | `DrawOrder` | `:engine-u8` (pacchetto `engine.render`) | Chi copre chi: la scatola di ogni oggetto sullo schermo e nel mondo, le regole del gioco originale e di ScummVM, l'ordine finale con una visita in profondità | Porting di `Sorted`, `original`, `before`, `below`, `sort` di `painter.rs` | **Difficile** |
| 8 | `RoofCover` | `:engine-u8` (`engine.render`) | Cosa nasconde il tetto: gli oggetti sotto un tetto, visti da fuori, non si disegnano | Porting di `Hidden` di `painter.rs` | Media |
| 9 | `WorldJson` | `:content-pack` | Le classi `@Serializable` di mappe, glob, animazioni e armi in mano | Nuova | Facile |
| 10 | `WorldExtractor` | `:content-pack` | Scrive mappe, glob, animazioni e armi in mano su un `ExtractOutput`, con resoconto | Nuova, come `GraphicsExtractor` | Facile |
| 11 | `MapRenderer` | `:content-pack` | Disegna una mappa in un array ARGB: proietta ogni oggetto (`x/4 - y/4`, `x/8 + y/8 - z`), ordina con `DrawOrder`, salta quelli coperti dal tetto, disegna i fotogrammi (anche specchiati) | Porting di `Painter::draw` e `project` | Media |
| 12 | `Main` | `:tools-extractor` | `--extract-only` con i tipi `maps`, `anim`, `overlay` (e `world` per tutti e tre); `--map <numero> [png]` | Si allarga | Facile |

La tabella delle armi dentro `U8.EXE` resta nel blocco 1e, come da piano.

## 5. Uscite

Tutto in `games/u8/estratto/` (già escluso da git).

| File | Contenuto |
| --- | --- |
| `maps/NNN.json` | Per ogni mappa piena: gli oggetti fissi così come sono nel file, uova dei glob comprese |
| `globs.json` | Per ogni glob pieno: i suoi oggetti |
| `anim.json` | Per ogni shape con animazioni: le 64 azioni con flag, ripetizione e fotogrammi per direzione |
| `weapon-overlay.json` | Per ogni azione dell'Avatar che mostra l'arma: fotogrammi per direzione e, per ogni modo di impugnare, spostamento e fotogramma dell'arma |
| `map-NNN.png` (solo con `--map`) | La mappa intera, nella cartella indicata o in `games/u8/` |

Esempio di `maps/003.json`, con il primo record vero della mappa 3 (i campi a zero non si scrivono, come nella sessione 2):

```json
{
  "map": 3,
  "items": [
    { "x": 1023, "y": 511, "z": 48, "shape": 2, "quality": 750 }
  ]
}
```

## 6. Test

| Test | Modulo | File del gioco? |
| --- | --- | --- |
| Un record da 16 byte si legge e si riscrive uguale | `:engine-u8` | No |
| Un uovo di glob si espande alla posizione e con le flag del fork | `:engine-u8` | No |
| `NONFIXED`: gli oggetti dentro un contenitore (anche annidati) non sono sulla mappa | `:engine-u8` | No |
| Un salvataggio costruito nel test si legge; uno troncato è un errore | `:engine-u8` | No |
| `ANIM.DAT` e `WPNOVLAY.DAT` costruiti nel test: fotogrammi e flag giusti | `:engine-u8` | No |
| Byte a caso non fanno cadere nessuno dei lettori | `:engine-u8` | No |
| L'ordine di disegno sui casi di `u8render/tests/order.rs` del fork (pavimento sotto il personaggio, muro davanti e dietro, tappeto, tetto) | `:engine-u8` | No |
| Il tetto nasconde ciò che sta sotto, non ciò che sta accanto | `:engine-u8` | No |
| `WorldExtractor` su un gioco finto scrive i file attesi | `:content-pack` | No |
| I file veri: 42 mappe, 87.603 record, 671.943 oggetti con i glob, 1.513 glob, 57 shape con animazioni, 13 voci delle armi, `U8SAVE.000` con 4 file | `:engine-u8` | Sì |
| `--map 3` scrive un PNG della misura attesa | `:tools-extractor` | Sì |

**Confronto con `u8tool`**: `u8tool U8 map 3 0 0 all all` disegna la stessa mappa con il codice del fork. Se il maintainer lo lancia sul PC, si confrontano i due PNG; le differenze dicono dove l'ordine non è ancora uguale.

## 7. Casi limite

- **Record a metà** in fondo a una voce di `FIXED.DAT` (la lunghezza non è un multiplo di 16): si ignora, come nel fork.
- **Uovo di glob con un numero di glob che non esiste**: non aggiunge nulla.
- **Oggetto con una shape senza fotogrammi o con un fotogramma che non esiste**: non si disegna e non conta nell'ordine.
- **Mappa vuota o inesistente** (per esempio `--map 999`): un messaggio, nessun PNG. Sul CD tutte le 42 mappe hanno qualcosa (anche la 0).
- **PNG troppo grande**: come nel fork, oltre 16.384 pixel per lato o 400 milioni di pixel si rifiuta con un messaggio.
- **Ordini circolari** (A copre B, B copre C, C copre A): la visita in profondità li spezza come nel fork, senza bloccarsi.

## 8. Blocchi

| Blocco | Cosa | Punto di controllo |
| --- | --- | --- |
| 1c-1 | `MapItem`, `Globs`, `MapReader`, `SaveGame` con i loro test | Test verdi, anche i numeri delle mappe vere. **Fatto** (vedi sotto) |
| 1c-2 | `AnimDat`, `WeaponOverlays`, `WorldJson`, `WorldExtractor`, `--extract-only maps/anim/overlay` | Il maintainer apre `games/u8/estratto/maps/`. **Fatto** (vedi sotto) |
| 1c-3 | `DrawOrder` e `RoofCover` con i test del fork | Test dell'ordine verdi. **Fatto** (vedi sotto) |
| 1c-4 | `MapRenderer`, `--map`, `--full-check`, configurazioni **disegna mappa** e **prova completa** in Android Studio | Il maintainer lancia **prova completa** e guarda la mappa 3 in un PNG. **Fatto** (vedi sotto) |

Alla fine di ogni blocco l'assistente si ferma, manda un resoconto breve e aspetta il via. Dal blocco 1c-4 il maintainer fa **una sola prova a fine sessione**, con la configurazione **prova completa**.

## Blocco 1c-1: fatto, da provare in Android Studio

- **File** (in `engine-u8/src/commonMain/kotlin/.../engine/data/`):
  - `MapItem.kt`: l'oggetto della mappa, `MapItem.read(byte, posizione)` e `toRecord()` (le coordinate fuori dai limiti si fermano ai limiti, come nel fork).
  - `Globs.kt`: `Globs(flex)`, `globs[numero]` dà gli oggetti del glob (`GlobItem`). Se un glob dice più oggetti di quanti ne contiene, si leggono solo quelli che ci sono.
  - `MapReader.kt`: quattro funzioni piccole invece di una grande.
    - `records` dà tutti i record della voce, come nel file. Sono quelli che andranno nel JSON.
    - `onMap` toglie il contenuto dei contenitori, contando la profondità.
    - `withGlobs` mette gli oggetti di ogni glob prima del suo uovo, con la posizione e le flag del fork.
    - `fixed` e `nonFixed` le combinano come fa il gioco.
  - `SaveGame.kt`: `SaveGame.parse(byte)`, `names`, `save["NONFIXED.DAT"]`, e `SaveFormatException`.
- **Test**:
  - `commonTest`, `MapReaderTest` 8: record letto e riscritto, limiti, record a metà, contenitori annidati, espansione di un glob, glob che non esiste, glob troppo corto, 300 mappe di byte a caso.
  - `commonTest`, `SaveGameTest` 3: file per nome, salvataggio troncato o estraneo, 300 salvataggi di byte a caso.
  - `jvmTest`, `RealMapFilesTest` 2:
    - 42 mappe e 87.603 record, 1.513 glob pieni;
    - il primo record della mappa 3 è quello del documento;
    - con i glob espansi gli oggetti sono 671.943, lo stesso numero dello script di prova;
    - `U8SAVE.000` ha i 4 file;
    - `NONFIXED.DAT` della partita nuova ha 12.443 oggetti mobili, di cui 10.713 sulla mappa e 1.730 dentro casse, borse e barili.
- **Provato**: `gradlew :engine-u8:jvmTest` passa, 58 test su 58, senza avvisi del compilatore.

## Blocco 1c-2: fatto, da provare in Android Studio

- **File in `:engine-u8`** (`engine/data/`):
  - `AnimDat.kt`: `AnimDat`, `AnimAction`, `AnimFrame` con le flag `FLIPPED`, `ON_GROUND`, `SPECIAL` e `attackRange`, e le costanti `ActorAction`, cioè i numeri delle azioni.
  - `WeaponOverlays.kt`: `WeaponOverlays(flex, animazioni)`, `has`, `framesPerDirection`, `kindCount` e `get(azione, modo, direzione, fotogramma)`. La lunghezza delle azioni viene dalle animazioni dell'Avatar, come nel fork.
- **File in `:content-pack`** (`content/world/`):
  - `WorldJson.kt`: le classi dei JSON di mappe, glob, animazioni e armi.
  - `WorldExtractor.kt`: `WorldExtractor(file, uscita).extract(parti)`, con le parti `WorldKind` (`maps`, `anim`, `overlay`) e un `WorldReport`.
- **Estrattore**: `--extract-only world` (tutto il mondo) oppure `maps`, `anim`, `overlay`. Nuova configurazione **estrai mondo** in Android Studio.
- **Una cosa scoperta nei test**: in `ANIM.DAT` la tabella in testa ha sempre 2.048 posizioni, una per shape. Un file di prova più corto fa leggere i dati come posizioni di altre shape. Lo fa anche il fork, perché calcola il numero di shape dalla lunghezza del file. Sul file vero non succede; i dati di prova ora hanno la tabella intera.
- **Test**:
  - `AnimDatTest` 3 (in `commonTest`): fotogrammi, flag e ripetizione; 300 file di byte a caso; l'arma per azione, modo, direzione e fotogramma.
  - `WorldExtractorTest` 3 (in `commonTest`): su un gioco finto si scrivono i 4 file, i JSON si rileggono con i valori del file, e si può estrarre una parte sola.
  - `RealAnimFilesTest` 1 (in `jvmTest`): ci sono 57 shape animate, l'Avatar cammina in 8 direzioni e 13 azioni mostrano l'arma.
- **Provato sul CD inglese**: `--extract-only world` scrive 45 file in 0,4 secondi.
  - Mappe: 13 MB, la più grande (`004.json`) 650 KB.
  - `globs.json`: 7,3 MB.
  - `anim.json`: 9,9 MB.
  - `weapon-overlay.json`: 940 KB.
  - Tutti i test passano: 62 in `engine-u8`, 25 in `content-pack`, 7 in `tools-extractor`, senza avvisi del compilatore.

## Blocco 1c-3: fatto, da provare in Android Studio

- **File in `:engine-u8`, pacchetto nuovo `engine/render/`**:
  - `ScreenRect.kt`: `ScreenRect` e `Projection` (proiezione isometrica, rettangolo dello sprite di un oggetto, anche con tutti i fotogrammi per le cose animate).
  - `SortBox.kt`: la scatola di un oggetto nel mondo e sullo schermo, e la scatola del gioco originale in quarti.
  - `DrawOrder.kt`:
    - `original`: la regola del DOS.
    - `before`: prima la regola del DOS, poi quella di ScummVM.
    - `below`: la regola di ScummVM, riga per riga dal fork.
    - `order`: l'ordine stabile di partenza, la griglia da 64 pixel e la visita in profondità senza ricorsione, così una mappa intera non esaurisce lo stack.
  - `RoofCover.kt`: cosa nasconde il tetto da fuori, con lo spaccato (`maxZ`) e i tetti accesi o spenti.
  - `MapScene.kt`:
    - mette insieme gli oggetti di una mappa con le loro proprietà, i rettangoli e le scatole;
    - `drawOrder(vista, maxZ)` dà ciò che si vede, in ordine;
    - `bounds()` dà la misura della mappa vista da fuori.
    - Per ora fa da `World` del fork, con solo ciò che serve a disegnare.
  - `MapItem.kt`: si aggiungono le costanti `ItemFlag` (`FLIPPED`, `INVISIBLE`, ...).
- **Test**:
  - `DrawOrderTest` 6 (in `commonTest`):
    - il pavimento sta sotto chi ci sta sopra, e il tappeto sopra il pavimento;
    - il pavimento va per primo nell'ordine;
    - 400 oggetti a caso compaiono tutti una volta sola;
    - il tetto nasconde ciò che sta sotto, ma non ciò che sta accanto né se stesso;
    - lo spaccato toglie il tetto.
  - `RealDrawOrderTest` 5 (in `jvmTest`): sono **i casi che il fork ha controllato sul gioco DOS**, presi da `u8render/tests/order.rs`. Tutti passano al primo colpo:
    - il pentacolo di Gorgrond sopra il suo pavimento;
    - le 7 coppie in cui decide la regola originale (acqua e roccia, muro e rampicanti, ringhiera e palo...);
    - il diario posato fuori dalla griglia nella cella della prigione;
    - il fuoco nascosto dal tetto, da fuori;
    - i due arazzi affiancati, con lo spaccato della stanza.
  - Non sono portati i casi che hanno bisogno dei personaggi o del motore: l'Avatar non visto, l'uomo al piano di sopra, la camminata. Arriveranno con la fase 2.
- **Una nota**: un tappeto (OVER) accanto a un personaggio gli va sopra anche quando si sovrappongono. È la regola del fork e del DOS, non un errore.
- **Provato**: `gradlew :engine-u8:jvmTest` passa, 73 test su 73, senza avvisi del compilatore. I test sulle mappe vere girano in meno di un secondo.

## Blocco 1c-4: fatto, da provare con "prova completa"

- **File in `:content-pack`** (`content/world/`):
  - `MapRenderer.kt`: `MapRenderer(file).render(mappa)` disegna la mappa intera vista da fuori, su sfondo nero: oggetti fissi, glob e oggetti mobili di `U8SAVE.000`. Ordina con `MapScene.drawOrder`, specchia i fotogrammi con la flag `FLIPPED`, mescola i pixel semitrasparenti delle shape `TRANSL` con ciò che c'è sotto.
  - Il risultato è un `MapDrawing`: `Image` (larghezza, altezza, pixel ARGB, oggetti disegnati), `Empty`, `Missing` (numero di mappa che non esiste) o `TooLarge` (oltre 16.384 pixel per lato o 400 milioni di pixel).
- **File in `:tools-extractor`**:
  - `MapCommand.kt`: `--map <numero> [png] [cartella]` (senza png scrive `games/u8/map-NNN.png`) e `--full-check [cartella] [uscita]`.
  - `--full-check` fa in fila verifica, estrazione di grafica e mondo, disegno della mappa 3, e chiude con un **riepilogo** di righe `[OK]` o `[KO]`.
  - `verifyCommand` e `extractCommand` ora restituiscono il loro esito, che serve al riepilogo.
- **Configurazioni nuove**:
  - **prova completa**: tutti i test dei tre moduli, poi `--full-check`. Se un test fallisce Gradle si ferma prima dell'estrazione e lo dice.
  - **disegna mappa**: solo `--map 3`; per un'altra mappa si cambia il numero negli argomenti della configurazione.
- **Test**:
  - `MapRendererTest` 4 (in `commonTest`): la misura di una mappa con un oggetto, l'oggetto specchiato dall'altra parte dell'aggancio, mappa vuota e inesistente, la mescolanza dei colori semitrasparenti.
  - `RealMapTest` 2 (in `test` di `:tools-extractor`): la mappa 3 diventa un PNG di 8.702 x 4.791 pixel; una mappa che non esiste non scrive niente.
- **Provato sul CD inglese**: `--full-check` riconosce la copia, estrae 1.895 file di grafica e 45 del mondo, disegna la mappa 3 (19.818 oggetti) in circa 2 secondi. Il PNG mostra la costa di Tenebrae con le mura, il cimitero, il molo e la barca: tetti, alberi e acqua al loro posto.
- Tutti i test passano: 73 in `engine-u8`, 29 in `content-pack`, 9 in `tools-extractor`. **Fine della sessione 3.**
