# Sessione 42: il gioco su Android, l'APK

*Scritto il 18 dicembre 2026.* Prima sessione Android (A1 di [docs/56](56-valutazione-android.md)). Il maintainer ha scelto come il gioco arriva sul telefono: **il PC crea l'APK, lo si copia sul telefono e lo si installa da lì**, senza altri passaggi (niente cavo col debug, niente estrazione sul telefono).

## 1. Cosa deve succedere

- Un modulo nuovo **`:android-app`** crea l'APK del gioco: `./gradlew :android-app:assembleRelease` (o la configurazione `.run` **"apk"** in Android Studio) scrive `android-app/build/outputs/apk/release/pagan-rebirth-<versione>-release.apk`.
- L'APK è **firmato** (Android non installa un APK senza firma). Senza una chiave propria si firma con la chiave di debug di Android Studio, che va bene per installarlo sui propri telefoni. Una chiave per le release si potrà aggiungere più avanti (sessione A5).
- Copiato l'APK sul telefono (cavo USB, Drive, Telegram...), lo si tocca e si installa. Android chiede **una volta sola** di permettere l'installazione da quell'app (File, Drive...): è un permesso del telefono, non si può evitare.
- Aperta l'app, il gioco parte a tutto schermo, in orizzontale, dal diario o dalla partita nuova come sul PC.
- **I dati del gioco**: l'app li legge dalla sua cartella (`Android/data/io.github.michelelopsdev.paganrebirth/files/u8/estratto`, che dal PC si vede col cavo USB) o, se chi compila l'APK li ha messi dentro, direttamente dall'APK (cartella `assets/u8/estratto`). Le release pubbliche non li contengono mai. Opzioni e salvataggi vanno nella cartella dell'app (`files/u8/opzioni.txt`, `files/u8/salvataggi`). La traduzione italiana (`traduzione.csv`) si legge negli stessi due posti.
- Se i dati non ci sono, una pagina dice dove metterli.
- In questa sessione si gioca con **tocchi come clic del mouse** (tocco = clic, due tocchi = doppio clic, trascinare = trascinare) e con una tastiera o un pad Bluetooth se ci sono. Effetti e voci si sentono; la **musica no** finché non c'è la scelta 5.2 di docs/56 (sessione A2). I comandi a tocco veri sono la sessione A3.

## 2. Come si fa

- **Versioni**: Kotlin 2.4.21, Compose Multiplatform 1.11.1, **AGP 9.2.1** (già previsto nel catalogo), `minSdk` 26, `compileSdk`/`targetSdk` all'ultima versione che Compose 1.11.1 accetta (si verifica compilando). AGP e le librerie Android (`androidx.activity:activity-compose`) si aggiungono al catalogo delle versioni.
- **Moduli condivisi** (`:engine-u8`, `:content-pack`, `:shared-ui`): plugin `com.android.kotlin.multiplatform.library` e blocco `android { namespace, compileSdk, minSdk }` dentro `kotlin { }`, come chiede AGP 9. I test restano quelli `jvm`.
- **`androidMain` di `:content-pack`**: `sha256Hex` e la risorsa del pacchetto con le stesse API Java.
- **`androidMain` di `:shared-ui`** (i 9 `expect`): `decodePng` con `BitmapFactory`; `toImageBitmap` con una `Bitmap` riusata; `platformCores`/`platformBands` con i thread; `gamePointerIcon`/`hiddenPointerIcon` null; `platformPads` null per ora (il pad Android è la sessione A4; i tasti del pad arrivano comunque come tasti); `drawCrt` false (il CRT torna a Pixel, AGSL in A4); `platformAudio` con `AudioTrack` per i WAV (volume, destra/sinistra, ripetizione) e musica muta. `FileSaveFolder` e il resto dei file `jvmMain` che usano solo `java.io` passano in un insieme di sorgenti comune a PC e Android, così non si copiano.
- **`:android-app`**: `MainActivity` (`ComponentActivity`, `setContent { WorldScreen(...) }` come `desktop/Main.kt`), tutto schermo senza barre, orizzontale, schermo sempre acceso mentre si gioca. Apre il gioco con `ExtractedGame.open { nome -> ... }` che cerca prima nella cartella dell'app e poi negli assets (la funzione di lettura c'è già: prende un nome e dà i byte). Opzioni con `schermo intero` e finestra ignorate.
- **Firma**: `signingConfig` di release che usa una chiave indicata in `local.properties` o nelle variabili d'ambiente (mai nel repository) e, se non c'è, la chiave di debug.
- **Nel container**: l'SDK Android (command line tools da dl.google.com) per compilare e provare l'APK senza telefono; un emulatore no (niente grafica accelerata): l'APK si prova sul telefono del maintainer.

## 3. Test

- I test di sempre (519) passano ancora e la prova completa dà 18 [OK]: i moduli condivisi cambiano solo nella configurazione.
- `./gradlew :android-app:assembleRelease` crea l'APK; `apkanalyzer` (o `aapt dump badging`) conferma nome del pacchetto, versione, `minSdk` e che **non ci sono dati del gioco** dentro.
- Un test JVM per la lettura dei dati: prima la cartella, poi gli assets, poi la pagina "dati mancanti".

## 4. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 42-1 | SDK Android nel container, AGP nel catalogo, target Android nei tre moduli condivisi; tutto compila, i test passano |
| 42-2 | `androidMain` (le parti della piattaforma, l'audio dei WAV), sorgenti comuni PC/Android |
| 42-3 | `:android-app`: attività, dati dalla cartella o dall'APK, opzioni e salvataggi, firma, configurazione `.run` "apk"; APK compilato e controllato; "Fine della sessione 42" |

## Blocchi 42-1, 42-2 e 42-3 (fatti, insieme)

- Catalogo: AGP 9.2.1, `activity-compose` 1.12.4, `kotlin-test-junit`, `compileSdk` 36 e `minSdk` 26; plugin `com.android.application` e `com.android.kotlin.multiplatform.library`.
- `:engine-u8`, `:content-pack`, `:shared-ui`: target `android` nel blocco `kotlin { }`. Il codice che usa solo Java sta in un insieme di sorgenti nuovo, **`jvmShared`**, comune a PC e Android: `Sha256`, `BundledResource`, `FileSaveFolder`, `Threads` (`platformCores`/`platformBands`, usciti da `Crt.jvm.kt`).
- `shared-ui/androidMain`: `Platform.android.kt` (immagini con `BitmapFactory` e `Bitmap`, puntatore e pad null, CRT false) e `AndroidAudio.kt` (WAV con `AudioTrack` statico: volume, lato, ripetizione; musica muta).
- `:android-app`: `MainActivity` (tutto schermo senza barre, orizzontale, schermo acceso), `GameData` (cartella dell'app, poi assets), firma da `local.properties` (`android.keystore`, `android.keystore.password`, `android.key.alias`, `android.key.password`) o di debug; configurazione `.run` **"apk"**. `GameDataTest` (1).
- L'APK pubblico è di 7,4 MB, firmato, pacchetto `io.github.michelelopsdev.paganrebirth`, versione 0.1.0, `minSdk` 26; dentro non ci sono dati del gioco. 521 test, prova completa 18 [OK].
- Nel container l'SDK Android sta in `/opt/android-sdk` (`sdk.dir` in `local.properties`, che non va su git). Sul PC del maintainer c'è già (Android Studio).

## Fine della sessione 42

Per la prova del maintainer:

1. **Prova completa**: deve dare 18 [OK]. La finestra del PC (configurazione "finestra") funziona come prima.
2. Lancia la configurazione **"apk"** (o `gradlew :android-app:assembleRelease`): in `android-app/build/outputs/apk/release` c'è `pagan-rebirth-0.1.0-release.apk`.
3. Copia l'APK sul telefono e toccalo per installarlo (la prima volta Android chiede di permettere l'installazione da quell'app).
4. Copia col cavo USB la cartella `games/u8/estratto` (e, se vuoi l'italiano, `games/u8/traduzione.csv`) in `Android/data/io.github.michelelopsdev.paganrebirth/files/u8/` sul telefono. La cartella `files` compare dopo il primo avvio dell'app.
5. Apri l'app: parte il gioco a tutto schermo in orizzontale. Un tocco è un clic, due tocchi un doppio clic, trascinare sposta. Effetti e voci si sentono, la musica ancora no. Con una tastiera Bluetooth i tasti sono quelli del PC.
6. Dimmi com'è la velocità sul tuo telefono: è il punto da misurare per le sessioni dopo.
