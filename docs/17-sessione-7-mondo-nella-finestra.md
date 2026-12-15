# Sessione 7: il mondo in una finestra del PC

*Scritto il 15 dicembre 2026.* Prima sessione della [fase 2](06-fase-2-porting-rust-kotlin.md#3-ordine-del-porting): il passo 2.1, **mondo statico e disegno isometrico**. È il blocco 2a. La fase 1 è finita e provata sul PC del maintainer il 15 dicembre 2026: 167 test superati e 10 righe `[OK]` su 10 in **prova completa**.

## 1. Cosa deve succedere

Alla fine della sessione la configurazione nuova **finestra** apre la finestra *Pagan Rebirth* con il mondo del gioco:

- si apre la **mappa 3** com'è all'inizio di una partita nuova, centrata sull'**Avatar**: oggetti fissi, glob, oggetti mobili e personaggi fermi al loro posto;
- **frecce** o **WASD** spostano la vista, la **rotella** o **+** e **-** cambiano lo zoom, sugli stessi gradini del fork (da 1x a 8x);
- **PagSu** e **PagGiù** passano alla mappa piena precedente o successiva;
- **T** toglie i tetti a gradini di altezza (sopra 40, 80, 120 unità, poi di nuovo tutto): si vede dentro gli edifici, come nello spaccato del fork. Il fork taglia proprio al soffitto sopra l'Avatar, ma per trovarlo servono le collisioni, che arrivano nel passo 2.4;
- in alto ci sono il numero della mappa, la posizione nel mondo al centro della vista e lo zoom.

La finestra legge **solo la cartella estratta** (`games/u8/estratto`), mai i file originali del gioco. Se la cartella manca o è di una versione vecchia, la finestra lo dice e consiglia di lanciare **estrai tutto**.

Niente movimento, script, suoni o interfaccia di gioco: arrivano nei passi dopo (2.2-2.9).

## 2. Cosa c'è già e cosa manca

Dalla fase 1 il motore ha già quasi tutto il disegno di una mappa intera, confrontato con il fork:

| Già fatto | Dove |
| --- | --- |
| Proiezione isometrica, scatole di ordinamento, **ordine di disegno** del fork, tetti che coprono | `engine/render`: `Projection`, `SortBox`, `DrawOrder`, `RoofCover`, `MapScene` |
| Oggetti fissi, glob e oggetti mobili della partita nuova | `engine/data`: `MapReader`, `Globs`, `SaveGame` |
| Proprietà delle shape | `engine/data/TypeFlags` |
| Shape in atlanti PNG con il JSON dei rettangoli, mappe e glob in JSON, `typeflag.json`, catalogo | Cartella estratta |
| La mappa 3 intera in un PNG, 8.702 x 4.791 pixel | `content/world/MapRenderer` (legge i file originali) |

Manca:

1. **I personaggi**: stanno in `ITEMCACH.DAT`, dentro `U8SAVE.000`. Il fork li legge con `load_actors` (`u8data/src/map.rs`): 255 colonne di numeri, poche righe.
2. **Leggere il mondo dalla cartella estratta** invece che dai file originali.
3. **I file che restano nel formato originale** nella cartella estratta. La regola della fase 1 dice che i salvataggi e il bytecode dell'Usecode non si convertono. Oggi però restano solo nella cartella del gioco, e l'app dovrebbe leggere due cartelle.
4. **Una vista che si muove**: la telecamera e lo zoom (`u8view/src/view.rs`), e un indice per celle dello schermo, così a ogni immagine si ordina solo ciò che si vede (`u8render/src/painter.rs`, `sync` e `cells`).
5. **Il disegno in un buffer di pixel**: `Canvas::blit` di `u8render/src/lib.rs`, con gli sprite specchiati e quelli semitrasparenti.
6. **La finestra**: i moduli `:shared-ui` e `:desktop`, come negli altri progetti Rebirth.

## 3. Scelte

### 3.1 Scelte dell'assistente (facilità e velocità)

| Domanda | Scelta | Perché |
| --- | --- | --- |
| Da dove legge l'app | **Solo dalla cartella estratta**. `--extract` copia lì, così come sono, i file che restano nel formato originale: `original/U8SAVE.000` e `original/EUSECODE.FLX`. La versione dell'estrattore passa a **2** | Una cartella sola, su PC e Android; i file non cambiano di un byte, come vuole la regola della fase 1 |
| Che finestra | **Compose Desktop**: la vista sta in `:shared-ui`, la finestra in `:desktop` | Come AGI Rebirth e gli altri; su Android la stessa vista andrà nell'app. Per ora `:shared-ui` ha solo la parte per PC: Android arriva nella fase 4 |
| Come si leggono i PNG | Con `decodeToImageBitmap` di Compose, nel codice comune di `:shared-ui`, una shape alla volta, solo quando serve, tenuta poi in memoria | Funziona uguale su PC e Android, senza codice per piattaforma |
| Dove sta il disegno | In `:engine-u8`, in codice comune senza Compose | Si prova con i test senza finestra, confrontando i pixel |

### 3.2 Scelta del maintainer: come si disegna

| Opzione | Come | Pro | Contro |
| --- | --- | --- | --- |
| **A. Buffer di pixel, come il fork** (consigliata) | Il motore disegna la vista in un `IntArray` di pixel del gioco; Compose la mostra ingrandita, con i pixel netti | Stesso codice del fork e della mappa PNG; si prova pixel per pixel; su Android funziona uguale | Il lavoro lo fa la CPU: a zoom 1x, con la vista più grande (1.920 x 1.200), sono circa 2,3 milioni di pixel a ogni immagine |
| B. Compose disegna ogni sprite | Il motore dà l'ordine; Compose disegna i pezzi degli atlanti con la scheda video | Zoom morbido gratis, CPU libera | Il disegno non si prova senza finestra; trasparenze e specchiature vanno rifatte in Compose |

### 3.3 Le tre scelte rimandate dalla fase 1

Dalla [valutazione di fattibilità](04-fattibilita-tutto-kotlin.md#5-le-tre-scelte-da-fare), con la proposta dell'assistente:

| Domanda | Proposta | Perché |
| --- | --- | --- |
| Ingranditore delle immagini | **Solo pixel netti** (nearest) nella fase 2. Gli ingranditori del fork sugli sprite (xBRZ, MMPX, `u8render/src/upscale.rs`) restano un'opzione per dopo, sempre sulla CPU. Gli effetti della scheda video del fork (xBR, ScaleFX, CRT) non si portano | I pixel netti sono come l'originale e non costano niente; gli shader non si scrivono in Compose comune |
| Gamepad sul PC | **Non nella fase 2**; se ne riparla nella fase 4, insieme ai comandi per il tocco | Il gioco si gioca con mouse e tastiera; il gamepad serve soprattutto sui dispositivi portatili |
| Musica su Android | **`MediaPlayer` di Android con i `.mid` estratti**; sul PC **Gervill** (`javax.sound.midi`) | Android suona i file MIDI da solo, senza librerie in più; i file MIDI General MIDI ci sono già |

## 4. Classi e risorse

| N. | Classe | Modulo | Cosa fa | Dal fork | Difficoltà |
| --- | --- | --- | --- | --- | --- |
| 1 | `ItemCache` | `:engine-u8` | I personaggi di una mappa da `ITEMCACH.DAT` (voce 0, colonne di numeri); l'Avatar è il numero 1 | `load_actors` | Facile |
| 2 | `Globs` e `MapReader.fixed` | `:engine-u8` | L'espansione dei glob anche su una lista di oggetti letta dal JSON (fatto: senza una `Globs.expand` nuova, vedi blocco 2a-1) | Già in `MapReader` | Facile |
| 3 | `OriginalFiles` | `:content-pack` | Copia `U8SAVE.000` e `EUSECODE.FLX` in `original/`, dentro `--extract`; il catalogo li elenca | Nuovo | Facile |
| 4 | `ExtractedGame` | `:content-pack` | Apre la cartella estratta: controlla il catalogo e la versione; dà `TypeFlags`, gli oggetti di una mappa (fissi più glob, mobili, personaggi), la posizione dell'Avatar, il JSON di una shape | Nuovo | Media |
| 5 | `Camera` | `:engine-u8` | Centro della vista, gradini dello zoom (1, 1,25, 1,5, 1,75, 2, 2,5, 3, 3,5, 4, 5, 6, 7, 8), al massimo 1.920 x 1.200 pixel visti, il rettangolo visto per una finestra | `view.rs` | Facile |
| 6 | `SceneIndex` | `:engine-u8` | Indice per celle di 128 pixel dello schermo: dà subito gli oggetti di un rettangolo, poi `DrawOrder` li ordina | `painter.rs` (`sync`, `cells`) | Media |
| 7 | `SpriteSheet` | `:engine-u8` | Un atlante in pixel ARGB con i suoi fotogrammi: disegna un fotogramma, anche specchiato e semitrasparente | `Canvas::blit` | Facile |
| 8 | `WorldPainter` | `:engine-u8` | Disegna la vista di una scena in un buffer di pixel del gioco, con o senza tetti | `Painter::draw` | Media |
| 9 | `WorldScreen` | `:shared-ui` | La vista in Compose: mostra il buffer ingrandito con i pixel netti; tasti, rotella, scritte in alto | `view.rs`, `input.rs` (solo le regole) | Media |
| 10 | `Main` | `:desktop` | La finestra; la cartella estratta da `u8.extracted.dir` di `local.properties`, altrimenti `games/u8/estratto` | Nuovo | Facile |
| 11 | Gradle e configurazioni | progetto | `:shared-ui` e `:desktop` in `settings.gradle.kts`; Compose nel catalogo delle versioni (1.11.1, come gli altri Rebirth); configurazione **finestra** | Come AGI Rebirth | Facile |

## 5. Formati

Nessun formato nuovo. Cambia poco:

| Cosa | Cambio |
| --- | --- |
| `original/U8SAVE.000`, `original/EUSECODE.FLX` | Nuovi nella cartella estratta: copie identiche dei file del gioco |
| `catalog.json` | `extractorVersion` passa a 2; elenca anche i due file copiati |

## 6. Test

| Test | Modulo | Con i file veri |
| --- | --- | --- |
| `ItemCache` su dati finti: colonne, mappa, Avatar | `:engine-u8` | No |
| `Globs.expand` dà gli stessi oggetti di prima in `MapReader` | `:engine-u8` | Sì |
| `Camera`: gradini, limiti dello zoom, rettangolo visto | `:engine-u8` | No |
| `SceneIndex` dà gli stessi oggetti di una ricerca su tutti, su scene a caso | `:engine-u8` | No |
| `SpriteSheet`: specchiato, trasparente, semitrasparente, ai bordi del buffer | `:engine-u8` | No |
| `ExtractedGame` su una cartella finta: versione vecchia, file mancanti, oggetti di una mappa | `:content-pack` | No |
| La mappa 3 dalla cartella estratta ha gli stessi oggetti della mappa letta dai file originali, più i personaggi | `:tools-extractor` | Sì |
| **La mappa 3 disegnata da `WorldPainter` è uguale, pixel per pixel, al PNG di `MapRenderer`** | `:tools-extractor` | Sì |
| Una vista di 1.920 x 1.200 si disegna in meno di 50 millisecondi | `:tools-extractor` | Sì |

L'ultimo confronto è il più importante: `MapRenderer` è stato confrontato con il fork nella sessione 3, quindi se i pixel sono uguali anche il disegno nuovo fa come il fork.

## 7. Casi limite

- **Cartella estratta mancante o con `extractorVersion` 1**: la finestra non si chiude, ma mostra un messaggio che consiglia **estrai tutto**.
- **Mappa vuota o senza niente da mostrare** (ce ne sono tra le 42 piene): la vista resta nera, e in alto lo dice.
- **Avatar non su quella mappa**: la vista parte dal centro della mappa.
- **Bordi**: la telecamera si ferma poco oltre la fine della mappa, per non perdersi nel nero.
- **Shape mai estratta o rotta**: l'oggetto non si disegna, come nel fork.

## 8. Blocchi

| Blocco | Cosa | Si vede |
| --- | --- | --- |
| 2a-1 | `ItemCache`, `Globs.expand`, `OriginalFiles`, `ExtractedGame`, con i loro test | La mappa 3 dalla cartella estratta ha gli stessi oggetti di quella dai file originali |
| 2a-2 | `Camera`, `SceneIndex`, `SpriteSheet`, `WorldPainter`, con i loro test | La mappa 3 disegnata dal motore nuovo è uguale al PNG della fase 1 |
| 2a-3 | `:shared-ui`, `:desktop`, `WorldScreen`, configurazione **finestra**, documenti | **Prova del maintainer**: **prova completa**, poi **finestra** |

Come al solito l'assistente scrive tutto il codice, a blocchi, con un commit e un push alla fine di ognuno, e lascia una sola prova a fine sessione.

## Blocco 2a-1: fatto

- **File in `:engine-u8`** (`engine/data`):
  - `ItemCache.kt`: `ItemCache(voce 0 di ITEMCACH.DAT, voce 0 di NPCDATA.DAT)`; `actor(numero)` dà mappa e oggetto (con la parte alta del fotogramma), `actors(mappa)` i personaggi di una mappa.
  - `CachedArea.kt` (**nuovo rispetto al piano**): la zona che il gioco aveva in memoria quando ha salvato, dalla voce 1 di `ITEMCACH.DAT`. Anche la partita nuova ce l'ha, intorno all'Avatar: 908 blocchi della mappa 3, con 2.823 oggetti. `merge` mette quegli oggetti al posto di quelli dei file, come `map_layers` del fork: un oggetto fisso che non c'è più sparisce, uno nuovo diventa mobile. La mappa PNG della fase 1 non ne teneva conto. Nella partita nuova cambia poco, ma nei salvataggi servirà.
  - `Globs` si costruisce anche da una lista già letta, e `MapReader.fixed` anche dai record già letti. Così l'espansione dei glob resta in un posto solo e non serve una `Globs.expand` nuova.
- **File in `:content-pack`**:
  - `OriginalFiles.kt`: copia `SAVEGAME/U8SAVE.000` e `USECODE/EUSECODE.FLX` in `original/`.
  - `ExtractedGame.kt`: `ExtractedGame.open(sorgente)` dà `Opening.Ready`, `Missing` o `Outdated`. Poi ci sono `maps`, `typeFlags`, `map(numero)` (`MapLayers` con fissi, mobili e personaggi, con la zona in memoria), `avatar()`, `shapeSheet(shape)`, `animates(shape)` e `read(percorso)`. `ResourceSource` è l'interfaccia che legge un file della cartella: sul PC da disco, su Android dalla memoria dell'app.
  - `CatalogOutput.EXTRACTOR_VERSION` passa a 2.
- **File in `:tools-extractor`**: `--extract` copia i file originali e il riepilogo di **prova completa** li conta nella riga del catalogo.
- **Test**:
  - `ItemCacheTest` 2, `CachedAreaTest` 4 (in `:engine-u8`);
  - `ExtractedGameTest` 4 (in `:content-pack`): oggetti di una mappa con glob, contenitori, mobili e personaggi; cartella mancante o vecchia; senza partita nuova; copia dei file originali;
  - `RealExtractedGameTest` 1 (in `:tools-extractor`, sui file veri): la mappa 3 dalla cartella estratta ha gli stessi oggetti di quella dai file originali fuori dalla zona in memoria, e dentro ci sono gli oggetti della memoria.
- **Numeri veri**: mappa 3 con 20.775 oggetti fissi, 127 mobili e 9 personaggi. L'**Avatar** parte dalla mappa 3, a x 14.527, y 5.887, z 8. Gli altri personaggi della partita nuova sono su altre mappe o li mettono a posto gli script, che arrivano nel passo 2.2.
- **Provato**: tutti i test dei tre moduli passano, senza avvisi del compilatore; `--extract` scrive `original/` e il catalogo con la versione 2.

## Blocco 2a-2: fatto

- **File in `:engine-u8`**:
  - `engine/data/FrameBox.kt` (nuovo): le misure di un fotogramma senza i pixel. Le hanno `ShapeFrame` (file originali) e `SpriteFrame` (atlanti estratti), così `Projection.spriteRect` e `MapScene` funzionano con tutti e due.
  - `engine/render/Camera.kt`: centro, gradini dello zoom del fork, zoom minimo per la finestra (al massimo 1.920 x 1.200 pixel visti), `view(larghezza, altezza)`, `zoomIn`, `zoomOut`, `move` con i limiti, `lookAt(x, y, z)`.
  - `engine/render/SceneIndex.kt`: celle da 128 pixel; `within(vista)` dà gli oggetti vicini, nell'ordine della scena. `MapScene.drawOrder` ora lo usa, e l'ordine resta identico (il test della sessione 3 sui file veri passa ancora).
  - `engine/render/SpriteSheet.kt`: `SpriteFrame`, `FrameBuffer` (i pixel della vista) e `SpriteSheet.draw(fotogramma, x, y, specchiato, buffer)`. L'alfa 0 non si disegna, 255 si copia, il resto si mescola come in `MapRenderer`.
  - `engine/render/WorldPainter.kt`: `paint(vista, buffer, maxZ)` riempie di nero e disegna gli oggetti nell'ordine giusto.
- **File in `:content-pack`**: `ExtractedGame` ha anche `frames(shape)`, `scene(mappa)` e `spriteSheet(shape, decodifica)`. La decodifica del PNG la passa chi chiama: ImageIO sul PC, Compose nella finestra.
- **Test**:
  - in `:engine-u8`: `CameraTest` 3, `SceneIndexTest` 1 (50 scene a caso, confrontate con la ricerca su tutti), `SpriteSheetTest` 3, `WorldPainterTest` 1;
  - in `:tools-extractor`, sui file veri, `RealWorldPainterTest` 2. Il test estrae da sé le parti che servono in una cartella temporanea:
    - **la mappa 3 disegnata dal motore nuovo con gli atlanti estratti è uguale pixel per pixel alla mappa PNG della fase 1**: 0 pixel diversi su 41,7 milioni, con lo stesso numero di oggetti disegnati;
    - una vista di 1.920 x 1.200 intorno all'Avatar si disegna in **12-25 millisecondi** nel container. Il limite del test è 50.
- **Provato**: tutti i test dei tre moduli passano, senza avvisi del compilatore.
- **Nota**: i nomi dei test con lettere accentate non vanno bene se dentro c'è una lambda, perché Kotlin crea un file `.class` con quel nome. Quei test hanno nomi senza accenti.

## Blocco 2a-3: fatto

- **Gradle**:
  - `settings.gradle.kts` include `:shared-ui` e `:desktop`;
  - il catalogo delle versioni ha Compose Multiplatform 1.11.1, con i plugin `org.jetbrains.compose` e `org.jetbrains.kotlin.plugin.compose`, come AGI Rebirth.
- **`:shared-ui`** (Kotlin Multiplatform, per ora solo la parte per PC):
  - `Platform.kt`: `decodePng` e `FrameBuffer.toImageBitmap`, una versione per piattaforma. Sul PC usano ImageIO, che legge i PNG senza premoltiplicare l'alfa, uguale al test pixel per pixel. Android avrà le sue nella fase 4.
  - `WorldView.kt`: lo stato della vista, senza Compose. Tiene la mappa, la telecamera, lo spaccato e gli atlanti già caricati. Parte dalla mappa dell'Avatar, centrata su di lui, e passa da una mappa all'altra in giro. `render` disegna la vista e `status` scrive la riga in alto.
  - `WorldScreen.kt`: `PaganApp` mostra il mondo, oppure un messaggio se la cartella manca o è vecchia. `WorldScreen` mostra il buffer ingrandito a pixel netti e risponde a tasti, trascinamento e rotella. Si ridisegna solo quando qualcosa cambia. Lo zoom iniziale è 2 per ogni punto dello schermo, come nel fork.
- **`:desktop`**: `Main.kt` apre la finestra di 1.280 x 800. La cartella estratta la passa Gradle: `u8.extracted.dir` di `local.properties`, altrimenti `games/u8/estratto`.
- **Configurazioni**: nuova **finestra** (`:desktop:run`). **test** e **prova completa** fanno girare anche i test di `:shared-ui`. In tutto le configurazioni sono tredici.
- **Test**: `WorldViewTest` 2 (in `:shared-ui`): una cartella finta con due mappe, il disegno della prima, il giro delle mappe, i gradini dei tetti, la mappa vuota.
- **Provato nel container**: la finestra si apre su uno schermo virtuale e mostra l'inizio del gioco. Si vedono la riva, la barca, il fuoco e l'Avatar sdraiato accanto al pescatore. L'immagine è in `immagini/sessione-7-finestra.png`, nei file del progetto.
- **Ambiente del container**: per scaricare Compose serve `dl.google.com` (Maven di Google), che il maintainer ha aggiunto il 15 dicembre 2026.

## Fine della sessione 7

La prova del maintainer sul PC:

1. Nella cartella del progetto: `git fetch` e `git reset --hard origin/main`, poi **Sync Gradle** in Android Studio. La prima volta Gradle scarica Compose: ci vuole qualche minuto.
2. Lanciare **prova completa**: tutte le righe del riepilogo devono essere `[OK]`. Serve anche a rifare la cartella estratta con la versione 2 dell'estrattore.
3. Lanciare **finestra** e provare:
   - frecce o WASD, o trascinare con il mouse, per spostarsi;
   - la rotella o + e - per lo zoom;
   - PagSu e PagGiù per cambiare mappa;
   - T per togliere i tetti.

**Provata sul PC del maintainer il 15 dicembre 2026**: 190 test superati (121 in `engine-u8`, 53 in `content-pack`, 14 in `tools-extractor`, 2 in `shared-ui`), 10 righe `[OK]` in **prova completa**, e la finestra mostra l'inizio del gioco come nel container. Dopo la prova ho aggiunto `--enable-native-access=ALL-UNNAMED` ai `jvmArgs` di `:desktop`, per togliere l'avviso di Java su Skiko, la libreria grafica di Compose.
