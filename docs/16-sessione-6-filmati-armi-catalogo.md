# Sessione 6: filmati, armi, catalogo ed estrazione completa

*Scritto il 15 dicembre 2026.* Sesta e ultima sessione della [fase 1](05-fase-1-estrazione-risorse.md#8-piano-a-blocchi): il blocco 1f, più i filmati e la tabella delle armi spostati dalla sessione 5. Alla fine **un solo comando, `--extract`, estrae tutto** e scrive il catalogo; con questo la fase 1 è conclusa.

Il maintainer è fuori casa: l'assistente scrive tutti i blocchi di seguito, li prova sul CD nel container e lascia **una sola prova** sul PC per quando torna, con **prova completa**.

## 1. Cosa deve succedere

1. `--extract-only films` scrive i due filmati:
   - ogni immagine come PNG già composto sulla precedente, con la sua palette;
   - le battute registrate in WAV;
   - eventi e sottotitoli in JSON.
2. `--extract-only weapons` legge la tabella delle armi dentro `U8.EXE` e la scrive in `weapons.json`.
3. `--extract [cartella] [uscita]`:
   - riconosce la copia;
   - estrae tutto: grafica, mondo, script e testi, audio, filmati, armi;
   - scrive `catalog.json`, con l'elenco di ogni file estratto, la sua dimensione e la sua impronta.
4. **prova completa** usa `--extract` e aggiunge le righe di filmati, armi e catalogo al riepilogo.

## 2. I numeri dei file veri

Letti sul CD inglese con uno script di prova.

| Cosa | Numero |
| --- | --- |
| `STATIC/EINTRO.SKF` (introduzione) | 354 voci: 3 palette, **294 immagini**, 8 battute registrate (29 secondi), 8 sottotitoli (54 parole), 53 eventi |
| `STATIC/ENDGAME.SKF` (finale) | 422 voci: 6 palette, **410 immagini**, 2 battute (8 secondi), 2 sottotitoli vuoti, 25 eventi |
| Schermo dei filmati | 320 x 200 pixel, 15 immagini al secondo (come ScummVM) |
| Battute dei filmati | PCM 8 bit **con segno**, mono, 11.111 Hz, da 34 byte |
| Tabella delle armi in `U8.EXE` | firma trovata una volta sola, a 888.924 byte; **7 impugnature** (shape 241, 243, 244, 245, 398, 399, 400) e **15 armi** |

### 2.1 Come si compone un filmato

Il fork legge i filmati con `u8data/src/skf.rs`; il lettore che li suona è in `u8engine` e riprende `SKFPlayer` di ScummVM. Le regole:

- Si parte da uno schermo nero di 320 x 200 indici di palette.
- A ogni immagine del filmato si leggono le voci in ordine:
  - una **palette** (tipo 1) cambia i colori;
  - un'**immagine** (tipo 2) è un fotogramma di shape, disegnato **sopra** lo schermo precedente nel suo punto di aggancio. Le parti trasparenti lasciano quello che c'era.
- Gli **eventi** scattano al numero di immagine. Fanno partire musica, effetti e battute, cambiano velocità, sfumano in nero o in bianco, aspettano un certo numero di immagini e tolgono i sottotitoli.
- Il **sottotitolo** di una battuta è la voce subito prima della battuta.

Il lettore `ShapeReader.frameAt` scritto nella sessione 2 legge già questi fotogrammi: hanno 2 byte di tipo invece degli 8 delle shape.

### 2.2 I sottotitoli e la traduzione

Gli 8 sottotitoli dell'introduzione (54 parole) **non sono nello script**, quindi non sono nel foglio di traduzione. Escono in `films/intro.json`. Nella fase 3 vanno aggiunti al foglio con tipo `filmato`. È poco lavoro e non cambia il formato.

## 3. Scelte (lasciate all'assistente: facilità e velocità)

| Domanda | Scelta | Perché |
| --- | --- | --- |
| Un PNG per immagine o un video | **Un PNG per immagine**, già composto | Nessun codec da scrivere; il motore li mostra in fila a 15 al secondo; circa 700 PNG piccoli |
| Le dissolvenze | **Non calcolate nei PNG**, solo negli eventi del JSON | Le fa il motore mentre suona, come ScummVM e il fork |
| Il catalogo | **Un elenco piatto**: percorso, byte, impronta SHA-256 di ogni file estratto, più la copia del gioco e la versione dell'estrattore | Basta all'app per capire se l'estrazione è completa e aggiornata; niente di più complicato |
| `--compare` con `u8tool` del fork | **Tolto** | Ogni decodifica è già stata confrontata con il fork, impronta per impronta (shape, ordine di disegno, suoni, musica). Rifarlo con un comando chiede Rust sul PC e non aggiunge niente |
| Prova di prestazioni sul telefono | **Spostata alla fase 4** | Senza l'app Android non c'è niente da misurare |

## 4. Classi e risorse

| N. | Classe | Modulo | Cosa fa | Dal fork | Difficoltà |
| --- | --- | --- | --- | --- | --- |
| 1 | `Skf` | `:engine-u8` | Legge un filmato: eventi (`SkfEvent`), voci per tipo (palette, immagine, battuta, sottotitolo) | `skf.rs` | Facile |
| 2 | `FilmScreen` | `:engine-u8` | Lo schermo 320 x 200: disegna un'immagine sopra la precedente, dà i pixel ARGB con la palette del momento | `SKFPlayer` di ScummVM | Facile |
| 3 | `WeaponTable` | `:engine-u8` | Cerca la firma in `U8.EXE` e legge impugnature e armi | `weapons.rs` | Facile |
| 4 | `FilmJson`, `WeaponsJson` | `:content-pack` | Le classi dei JSON di filmati e armi | Nuovo | Facile |
| 5 | `FilmExtractor` | `:content-pack` | Scrive PNG, WAV e JSON dei filmati, e `weapons.json` | Nuovo | Facile |
| 6 | `CatalogOutput` | `:content-pack` | Un'uscita che passa i file a quella vera e intanto prende nota di percorso, byte e impronta | Nuovo | Facile |
| 7 | `CatalogJson` | `:content-pack` | `catalog.json`: copia del gioco, versione dell'estrattore, data, file | Nuovo | Facile |
| 8 | `Main` | `:tools-extractor` | `--extract-only films` e `weapons`; `--extract`; `--full-check` usa `--extract`; configurazione **estrai tutto** | Si allarga | Facile |

## 5. Formati di uscita

| File | Contenuto |
| --- | --- |
| `films/intro/NNNN.png`, `films/endgame/NNNN.png` | Lo schermo dopo l'immagine numero NNNN (da 0001) |
| `films/intro/line-NNN.wav` | La battuta della voce NNN del filmato, convertita in PCM 8 bit senza segno |
| `films/intro.json`, `films/endgame.json` | Misure, immagini al secondo, eventi (immagine, azione con il nome, dato), voci (numero, tipo, PNG o WAV, sottotitolo con la posizione) |
| `weapons.json` | Le shape delle impugnature e le 15 armi: shape, impugnatura, danno base e variabile, bonus di destrezza, armatura, tipo di danno |
| `catalog.json` | Copia del gioco riconosciuta, versione dell'estrattore, numero di file, byte totali, e per ogni file percorso, byte e SHA-256 |

## 6. Test

| Test | Modulo | File del gioco? |
| --- | --- | --- |
| `Skf`: eventi fino a `0xFFFF`, voci per tipo, battuta stereo mescolata in mono | `:engine-u8` | No |
| `FilmScreen`: un'immagine con buchi lascia sotto la precedente; la palette nuova cambia i colori | `:engine-u8` | No |
| `WeaponTable`: il caso del test del fork (pugnale, 5 impugnature); senza firma niente | `:engine-u8` | No |
| Byte a caso non fanno cadere niente | `:engine-u8` | No |
| `FilmExtractor` e `CatalogOutput` su un gioco finto | `:content-pack` | No |
| I file veri: 294 e 410 immagini, 10 battute, 15 armi | `:engine-u8` | Sì |
| `--extract` sul CD: il catalogo elenca tutti i file scritti, con le impronte giuste | `:tools-extractor` | Sì |

## 7. Casi limite

- **Immagine che esce dallo schermo**: si taglia ai bordi.
- **Voce di tipo sconosciuto** (40 nell'introduzione sono voci vuote): si salta, come ScummVM.
- **`U8.EXE` mancante o di un'altra edizione senza firma**: `weapons.json` non si scrive e l'estrazione lo dice. Il fork cerca la firma apposta, così anche altre lingue dovrebbero funzionare.
- **Copia non riconosciuta** con `--extract`: l'estrazione si fa lo stesso, ma il catalogo lo scrive e il riepilogo dà `[KO]`.

## 8. Blocchi

| Blocco | Cosa | Si vede |
| --- | --- | --- |
| 1f-1 | `Skf`, `FilmScreen`, `WeaponTable` con i loro test | Test verdi, anche i numeri veri |
| 1f-2 | `FilmJson`, `WeaponsJson`, `FilmExtractor`, `--extract-only films` e `weapons` | I PNG dei filmati nel container |
| 1f-3 | `CatalogOutput`, `catalog.json`, `--extract`, prova completa con `--extract`, configurazione **estrai tutto**, documenti | **Prova completa** quando il maintainer torna |

## Blocco 1f-1: fatto

- **File in `:engine-u8`**:
  - Pacchetto nuovo `engine/film/`:
    - `Skf.kt`: `Skf(flex)` con `events` (`SkfEvent`, con i nomi delle azioni), `objectCount`, e `objectAt(voce)`. Quest'ultimo dà uno dei `SkfObject`: `PaletteChange`, `Picture`, `Line`, `Subtitle` o `Other`.
    - `FilmScreen.kt`: lo schermo 320 x 200. `draw(fotogramma)` disegna sopra la precedente, `palette` è quella del momento, `argb()` dà i pixel; `FRAME_RATE = 15`.
  - `engine/data/WeaponTable.kt`: `WeaponTable.parse(byte di U8.EXE)` dà `holdShapes` (le shape delle impugnature) e `weapons` (`Weapon`).
- **Test**:
  - `SkfTest` 5 (in `commonTest`):
    - eventi;
    - voci per tipo, con la battuta stereo mescolata come nel fork;
    - un'immagine con un buco sopra la precedente, e la palette che cambia i colori;
    - la tabella delle armi con il caso del test del fork;
    - byte a caso.
  - `RealFilmFilesTest` 2 (in `jvmTest`):
    - introduzione: 3 palette, 294 immagini, 8 battute, 8 sottotitoli, 53 eventi;
    - finale: 6 palette, 410 immagini, 2 battute, 2 sottotitoli, 25 eventi;
    - 15 armi e 7 impugnature in `U8.EXE`.
- **Provato**: 107 test su 107 in `engine-u8`, senza avvisi del compilatore.

## Blocco 1f-2: fatto

- **File in `:content-pack`** (pacchetto nuovo `content/film/`):
  - `FilmJson.kt`: `FilmJson` (nome, misure, 15 immagini al secondo, numero di immagini, eventi, voci), `FilmEventJson`, `FilmObjectJson`, `WeaponsJson`, `WeaponJson`.
  - `FilmExtractor.kt`: `FilmExtractor(file, uscita).extract(parti)` scrive:
    - `films/<nome>/NNNN.png`: ogni immagine già composta sopra la precedente, 320 x 200, con la palette del momento;
    - `films/<nome>/line-NNN.wav`: le battute (NNN è la voce del filmato, la stessa degli eventi `playSound`);
    - `films/<nome>.json`: eventi e voci, con i sottotitoli (posizione e testo);
    - `weapons.json`: impugnature e armi.
  - Le parti si scelgono con `FilmKind`: `films` e `weapons`. Se manca un file, o la tabella non si trova, c'è un avviso e il resto va avanti.
- **File in `:tools-extractor`**: `--extract-only films` e `--extract-only weapons`, con le righe "Filmati" e "Armi" nel resoconto.
- **Test**: `FilmExtractorTest` 4 (in `commonTest`): immagini, battute e JSON; la palette sui pixel; un avviso per ogni file mancante; una parte sola.
- **Provato nel container**:
  - `--extract-only films`: 2 filmati, 704 immagini, 10 battute, 10 sottotitoli, in 2,7 secondi, circa 21 MB.
  - `--extract-only weapons`: 15 armi.
  - Ho guardato alcune immagini: il pentagramma e l'isola dell'introduzione, l'Avatar e il Titano del finale. Sono giuste.
  - Tutti i test di `content-pack` e `tools-extractor` passano, senza avvisi del compilatore.

## Blocco 1f-3: fatto

- **File in `:content-pack`**: `Catalog.kt`, con:
  - `CatalogOutput`: un'uscita che passa ogni file a quella vera e si segna il percorso; `catalog(copia, leggi)` rilegge i file scritti e ne prende byte e SHA-256 (così l'impronta dei PNG è quella del file vero);
  - `CatalogJson` e `CatalogFileJson`: `game` (l'id della copia, `null` se non riconosciuta), `extractorVersion` (si alza quando cambia il formato di uscita), `fileCount`, `totalBytes`, `files`.
- **File in `:tools-extractor`**:
  - `ExtractAllCommand.kt`: `--extract [cartella] [uscita]` riconosce la copia, estrae grafica, mondo, script e testi, audio, filmati e armi leggendo il gioco una volta sola, poi scrive `catalog.json`.
  - `--verify` ora restituisce la copia riconosciuta (serve al catalogo).
  - **prova completa** usa `--extract`: tre passi (estrazione di tutto, mappa 3, foglio) e un riepilogo di **10 righe**: copia, grafica, mondo, mappa, testi, foglio, audio, filmati, armi, catalogo.
  - Configurazione nuova **estrai tutto** (`--extract`). In tutto le configurazioni sono dodici.
- **Test**:
  - `CatalogTest` 2 (in `commonTest`): i file passano all'uscita vera e finiscono in catalogo in ordine; catalogo vuoto.
  - `RealCatalogTest` 1 (in `tools-extractor`, sui file veri): filmati e armi con il catalogo; l'elenco è uguale ai file su disco, con byte e impronte giusti. L'estrazione intera resta alla configurazione, per tenere veloci i test.
- **Provato nel container**, su una cartella di uscita vuota:
  - `--full-check`: 10 righe `[OK]`, in circa 29 secondi in tutto;
  - catalogo: 4.033 file, 81 MB (i file sulla cartella sono 4.034, con `catalog.json`); scriverlo prende 0,14 secondi;
  - tutti i test di `content-pack` e `tools-extractor` passano, senza avvisi del compilatore.

## Fine della sessione 6 e della fase 1

Il codice della fase 1 è finito: un solo comando estrae tutto il gioco in formati semplici, con il catalogo. Resta la **prova del maintainer** sul PC:

1. Se non è già fatto, copiare i file `E*.FLX` del parlato da `ENGSPCH\SOUND` a `ENGLISH\SOUND`.
2. Nella cartella del progetto: `git fetch` e `git reset --hard origin/main`, poi **Sync Gradle** in Android Studio.
3. Lanciare **prova completa**: tutte e 10 le righe del riepilogo devono essere `[OK]`.
4. Guardare qualche immagine in `games\u8\estratto\films\intro\` e aprire `games\u8\estratto\catalog.json`.

Note per le fasi dopo:

- Gli 8 sottotitoli dell'introduzione (54 parole) andranno nel foglio di traduzione nella fase 3.
- Il motore dovrà abbinare il parlato al testo inglese originale, anche quando il testo mostrato sarà in italiano.
