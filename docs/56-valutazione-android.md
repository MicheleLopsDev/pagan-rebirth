# Valutazione: cosa serve per Android

*Scritto il 18 dicembre 2026.* Solo analisi, niente codice. Il gioco gira sul PC con tutte le migliorie di [docs/30](30-migliorie-da-paganrebuild.md). Questo documento dice cosa manca perché giri anche su un telefono o un tablet Android, quanto costa, e quali scelte servono dal maintainer prima di cominciare.

## 1. Da dove si parte

La buona notizia è che quasi tutto è già pronto. Il porting è stato scritto pensando ad Android fin dalla sessione 1:

| Modulo | Oggi | Per Android |
| --- | --- | --- |
| `:engine-u8` (formati, mondo, VM Usecode, combattimento, guida...) | Kotlin `commonMain`, solo target `jvm` | basta aggiungere il target Android: non usa niente del PC |
| `:content-pack` (legge la cartella estratta, JSON) | `commonMain` + 2 file `jvmMain` piccoli (SHA-256, risorse) | target Android; i due file si rifanno uguali (le stesse API Java ci sono su Android) |
| `:shared-ui` (la vista del gioco, menu, Opzioni, pad, mappa...) | Compose Multiplatform `commonMain` + 6 file `jvmMain` (462 righe) | target Android e i 6 file "actual" per Android (punto 3) |
| `:desktop` (la finestra del PC) | solo PC | non serve: al suo posto un modulo nuovo `:android-app` |
| `:tools-extractor` (estrattore e prove) | solo PC (`java.io.File`, `ImageIO`) | resta sul PC; serve solo se si estrae sul telefono (scelta 5.1) |

Il disegno del gioco è già "software": un buffer di pixel (`IntArray`) che diventa un'immagine Compose. Niente OpenGL, niente Skia diretto (salvo il filtro CRT): su Android funziona allo stesso modo.

## 2. Il progetto Gradle

- **AGP 9.2.1** (già previsto nel catalogo delle versioni, scelto con gli altri Rebirth). Con AGP 9 i moduli Kotlin Multiplatform usano il plugin `com.android.kotlin.multiplatform.library` (blocco `kotlin { android { ... } }`), non più `com.android.library`. I tre moduli condivisi lo aggiungono; i test `commonTest` girano anche lì.
- Modulo nuovo **`:android-app`** con `com.android.application`, una `ComponentActivity` che mostra `WorldScreen` (lo stesso Composable della finestra del PC), `minSdk` 26 (Android 8), `compileSdk`/`targetSdk` all'ultima versione supportata da Compose Multiplatform 1.11.1 (da verificare all'inizio della sessione; la 1.12 chiederebbe compileSdk 37).
- Configurazione `.run` per Android Studio ("android": installa e avvia sul telefono), come le altre.
- Nell'APK **non entra niente del gioco**: né grafica estratta, né suoni, né `traduzione.csv`. Come sul PC, i dati li mette il giocatore (punto 4).

## 3. Le parti da rifare per Android (file `androidMain`)

| Funzione (`expect`) | Sul PC | Su Android | Difficoltà |
| --- | --- | --- | --- |
| `decodePng` | `ImageIO` | `BitmapFactory.decodeByteArray` + `getPixels` | facile |
| `FrameBuffer.toImageBitmap` | Skia | `Bitmap.setPixels` + `asImageBitmap()` (riusando la stessa Bitmap a ogni immagine) | facile |
| `platformCores`, `platformBands` | stream paralleli | gli stessi thread Java (funzionano su Android) | facile |
| `FileSaveFolder`, `SoundFonts`, `Sha256`, risorse | `java.io` | uguali, con le cartelle dell'app | facile |
| `gamePointerIcon`, `hiddenPointerIcon` | cursore del gioco | `null` (sul telefono non c'è puntatore; con un mouse collegato resta la freccia di sistema) | facile |
| `drawCrt` | shader Skia | `RuntimeShader` (AGSL) da Android 13; prima di Android 13 il CRT non c'è e si torna a Pixel | media |
| `platformAudio` (effetti, voci, filmati) | Java Sound | `AudioTrack` per i WAV (volume e destra/sinistra ci sono) | media |
| `platformAudio` (musica MIDI) | sintetizzatore Java + SoundFont | **scelta 5.2** | media o alta |
| `platformPads` | GLFW | pad Android: tasti e assi arrivano come `KeyEvent` e `MotionEvent` all'Activity; un `PadReader` nuovo li traduce nello stesso `Raw` di oggi. Tutta la logica del pad (`Pad.kt`, rimappatura) resta com'è | media |

## 4. I dati del gioco sul telefono

Sul PC il programma legge `games/u8/estratto` accanto a sé (81 MB, circa 4.000 file) e scrive `opzioni.txt`, `salvataggi/` e `finestra.txt`. Su Android:

- tutto va nella cartella privata dell'app (`filesDir` o `getExternalFilesDir`, che si vede dal PC via USB in `Android/data/...`);
- `finestra.txt`, schermo intero e F11 non servono (l'app è sempre a tutto schermo, in orizzontale);
- la traduzione italiana (`traduzione.csv`) la copia il giocatore nella stessa cartella, come sul PC;
- al primo avvio, se i dati mancano, una schermata spiega cosa fare (scelta 5.1).

## 5. Le scelte per il maintainer

### 5.1 Come arrivano i dati del gioco

- **A. Si estrae sul PC e si copia** la cartella `estratto` sul telefono (cavo USB o file zip). È la più semplice: niente estrattore su Android, l'app legge e basta.
- **B. Estrazione nell'app**: il giocatore sceglie la cartella del gioco installato (copiata sul telefono) con il selettore di Android, e l'app estrae da sola. Serve togliere dal codice dell'estrattore `ImageIO` e `java.io.File` (scrittura PNG con `Bitmap.compress`, lettura dal selettore di file). Circa una sessione in più.

Consiglio **A** per cominciare (la regola "la cosa più semplice"); B si può aggiungere dopo, se il gioco va distribuito a chi non ha un PC.

### 5.2 La musica

- **A. `MediaPlayer` con i file MIDI** (il sintetizzatore che Android ha già). È semplice, ma il suono dipende dal telefono, il volume della musica si regola solo in parte e "Musica con SoundFont" su Android non c'è. Era la proposta 3.3 della sessione 7.
- **B. Un sintetizzatore con SoundFont** (una libreria open source che suona i `.sf2`, in Kotlin o nativa). La musica suona uguale su tutti i telefoni e come sul PC con il SoundFont, ma serve una libreria in più da scegliere e provare.

Consiglio **A** per la prima versione.

### 5.3 I comandi a tocco

Senza tastiera né mouse serve un modo di giocare col dito. Due strade:

- **A. Comandi moderni accesi di serie su Android** (ci sono già, docs/48-50): tocco su una cosa = usa (se lontana, l'Avatar ci va), tocco a terra = cammina lì, dito tenuto = l'Avatar segue il dito, tocco su un nemico = combatte. Si aggiungono solo pochi bottoni sullo schermo (salta, arma, zaino, paperdoll, menu, diario, mappa) e "guarda" con un tocco lungo. Pizzico con due dita per lo zoom.
- **B. Stick virtuale e bottoni** come un pad disegnato sullo schermo, che riusano tutta la logica del pad di oggi.

Consiglio **A**: i comandi moderni sono fatti apposta per questo, e il pad vero (punto 3) resta per chi ne ha uno.

## 6. Altre cose da fare

- **Ciclo di vita**: quando l'app va in secondo piano il gioco si ferma, la musica si spegne e la partita si salva in un posto rapido (come F7), così una telefonata non fa perdere niente.
- **Schermo**: orizzontale, a tutto schermo senza barre di sistema, attento al "notch". Il testo Grande di serie su schermi piccoli.
- **Opzioni**: la scheda Tasti diventa "Comandi a tocco"; le voci del PC (schermo intero, tasti del mouse) si nascondono. Il pannello si usa col dito (lo è già col mouse).
- **Velocità**: il disegno è tutto sul processore. Sui telefoni recenti dovrebbe bastare, ma va misurato: se serve, prima si spengono xBR, le ombre delle lampade e le ombre delle figure (le stesse leve del PC), poi si guarda dove si perde tempo.
- **Tastiera e mouse Bluetooth**: funzionano senza lavoro in più, perché `WorldScreen` legge già i tasti e il mouse da Compose.
- **Release**: un APK firmato nella release di GitHub, con un workflow come quello del PC (docs/28). Più avanti, se si vuole, F-Droid (il progetto è open source).

## 7. Quanto costa

| Sessione | Cosa |
| --- | --- |
| A1 | Gradle: target Android nei tre moduli, `:android-app`, gli `actual` facili, cartelle dell'app, dati copiati dal PC (5.1 A). Il gioco si vede e gira sul telefono, con la tastiera Bluetooth |
| A2 | Audio: effetti, voci, filmati con `AudioTrack`; musica (5.2) |
| A3 | Comandi a tocco (5.3), bottoni sullo schermo, pizzico per lo zoom, Opzioni adattate |
| A4 | Pad Android, ciclo di vita e salvataggio rapido, schermo, CRT con AGSL, misure di velocità |
| A5 | Release APK e workflow di GitHub; prova completa sul telefono |
| (A6) | Solo con 5.1 B: estrazione nell'app |

In tutto **5 sessioni** (6 con l'estrazione nell'app), da fare come sempre: documento di sessione prima del codice, blocchi brevi, una prova del maintainer a fine sessione. Per provare serve un telefono o un tablet Android collegato al PC con il debug USB, oppure l'emulatore di Android Studio.

## 8. Rischi

- **Velocità** del disegno a software sui telefoni più vecchi (punto 6): è il rischio principale, e si vede già nella sessione A1.
- **Musica MIDI** con `MediaPlayer`: qualche telefono suona i MIDI male o con ritardo al giro del brano.
- **Compose Multiplatform 1.11.1 e AGP 9.2.1** insieme al plugin KMP per Android: da verificare all'inizio della sessione A1, prima di scrivere codice.
