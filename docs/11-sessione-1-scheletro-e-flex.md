# Sessione 1: scheletro, riconoscimento della 2.12 e archivi Flex

*Scritto il 13 dicembre 2026.* Prima sessione di sviluppo: blocco 1a della [fase 1](05-fase-1-estrazione-risorse.md#8-piano-a-blocchi) e il primo lettore del blocco 1b, quello degli archivi Flex. Il codice arriva dopo il via del maintainer su questo documento.

Qui sotto ci sono la lista di classi e risorse e il piano in blocchi brevi. **Il maintainer sceglie quelle che vuole scrivere**: per quelle riceve una traccia (cosa fa, ingressi e uscite, casi limite, test) e poi una revisione. Il resto lo scrive l'assistente.

## 1. Cosa deve succedere

1. Il progetto si apre in Android Studio e si compila.
2. `--verify <cartella>` dice se la cartella contiene **Ultima VIII 2.12 inglese**, con i file attesi; altrimenti quali mancano, quali sono diversi, o se è la versione **prima della patch** ([La patch 2.12](09-la-patch-2-12.md#4-conseguenze)).
3. `--hashes <cartella>` stampa nomi, dimensioni e impronte nel formato di `supported-games.json`, per aggiungere altre copie (per esempio GOG).
4. `--flex <file>` stampa le voci di un archivio Flex (numero, posizione, lunghezza), come prima prova del lettore.

## 2. Scheletro del progetto

### Moduli di questa sessione

| Modulo | Tipo | Contenuto |
| --- | --- | --- |
| `:engine-u8` | Kotlin Multiplatform, solo codice comune (destinazione JVM; Android si aggiunge alla fase 4) | Lettura dei byte, `GameFiles`, archivi Flex |
| `:content-pack` | Kotlin Multiplatform, solo codice comune | `supported-games.json`, verifica della copia |
| `:tools-extractor` | Kotlin JVM, riga di comando | `--verify`, `--hashes`, `--flex` |

`:shared-ui`, `:desktop` e `:app` **non si creano ancora**: servono solo quando c'è qualcosa da mostrare (fase 2). Così questa sessione non dipende da Compose né dal plugin Android, e le loro versioni si scelgono quando servono. Il pacchetto base è `io.github.michelelopsdev.paganrebirth`.

### File di build

| File | Contenuto |
| --- | --- |
| `settings.gradle.kts` | `rootProject.name = "pagan-rebirth"`, i tre moduli, `foojay-resolver-convention` per scaricare il JDK |
| `build.gradle.kts` | I plugin dichiarati una sola volta, come negli altri progetti |
| `gradle/libs.versions.toml` | Le versioni (punto 3), ognuna con una riga sul perché |
| `gradle.properties` | Come negli altri progetti (`-Xmx2048m`, UTF-8, cache) |
| `gradle/wrapper/` | Wrapper di Gradle |
| `local.properties` | Fuori da git: `u8.game.dir=` con la cartella del gioco del maintainer, per i test con i file veri |

## 3. Versioni

Controllate il 13 dicembre 2026 su Maven Central, sulle note di rilascio di Android e su services.gradle.org.

| Componente | Negli altri progetti Rebirth | Ultima stabile oggi | Serve in questa sessione? |
| --- | --- | --- | --- |
| Kotlin | 2.4.21 | **2.5.0** | Sì |
| kotlinx-serialization | 1.12.0 | **1.13.0** | Sì (`supported-games.json`) |
| Gradle | 9.4.1 | **9.9.4** | Sì |
| kotlinx-coroutines | 1.11.0 | 1.11.0 | No |
| Compose Multiplatform | 1.11.1 | 1.13.0 | No (fase 2) |
| Android Gradle Plugin | 9.2.1 | 9.5.0 (ottobre 2026) | No (fase 4) |
| JDK | 21 (Temurin) | 21 | Sì |

**Scelta del maintainer (13 dicembre 2026): le versioni già collaudate negli altri progetti Rebirth** (seconda colonna). Il catalogo si copia da AGI Rebirth, tenendo solo le voci che servono a questi tre moduli.

## 4. Classi

| # | Classe | Modulo | Cosa fa | Riuso | Difficoltà |
| --- | --- | --- | --- | --- | --- |
| 1 | `LittleEndian` (funzioni) | `:engine-u8` | `readUInt8`, `readUInt16`, `readInt16`, `readUInt24`, `readUInt32` da un `ByteArray` a una posizione; restituiscono `Int` (il `u32` come `Long`, con `readUInt32AsInt` che controlla di stare sotto `Int.MAX_VALUE`) | Nuove; da `u16le`, `i16le`, `u32le` di `lib.rs` | Facile |
| 2 | `GameFiles` | `:engine-u8` | I file del gioco per **percorso relativo** (`STATIC/U8PAL.PAL`), confrontato senza badare a maiuscole e minuscole, anche nelle cartelle; `read`, `has`, `paths`. Non legge dal disco: riceve i byte, così resta Kotlin comune | AGI Rebirth, `GameFiles`, con le sottocartelle; `find_file` di `lib.rs` | Facile |
| 3 | `FlexArchive` | `:engine-u8` | Legge un archivio Flex (punto 5) | Porting di `flex.rs` | Facile |
| 4 | `FlexFormatException` | `:engine-u8` | Errore per un file che non è un Flex (troppo corto, indice che esce dal file) | Da `Error::Bad` | Facile |
| 5 | `Sha256` | `:content-pack` | Impronta SHA-256 in esadecimale minuscolo; `expect`/`actual` di poche righe con `MessageDigest` | AGI Rebirth, uguale | Facile |
| 6 | `SupportedGame` | `:content-pack` | Una copia supportata letta da `supported-games.json`: id, titolo, versione, lingua, file con dimensione e impronta | AGI Rebirth | Facile |
| 7 | `GameVerifier` | `:content-pack` | Confronta i file con le copie supportate. Risultato: `Recognized(copia)`, `MissingFiles(percorsi)`, `DifferentFiles(percorsi)`, `NeedsPatch` (`EUSECODE.FLX` o `FIXED.DAT` con le dimensioni di prima della patch), `NotUltima8` (manca `STATIC/U8SHAPES.FLX`) | AGI Rebirth, più `NeedsPatch` | Media |
| 8 | `GameFolderReader` | `:tools-extractor` | Legge una cartella del PC in un `GameFiles`, con le sottocartelle `STATIC`, `USECODE`, `SOUND`, `SAVEGAME` | AGI Rebirth, con le sottocartelle | Facile |
| 9 | `Main` | `:tools-extractor` | `--verify`, `--hashes`, `--flex` | AGI Rebirth, più `--flex` | Facile |

Niente framework: gli oggetti si creano in `main()` e si passano a mano.

## 5. Il lettore Flex

Porting di `crates/u8data/src/flex.rs`. Formato in [Analisi dei formati, punto 2](07-analisi-dei-formati.md#2-il-contenitore-archivio-flex).

```
class FlexArchive(bytes: ByteArray)       // lancia FlexFormatException se non è un Flex
    val entryCount: Int                   // il numero di voci scritto a 0x54
    fun entry(index: Int): ByteArray?     // i byte della voce; null se vuota o fuori dall'indice
    fun entrySpan(index: Int): IntRange?  // dove sta la voce nel file; null se vuota
    fun header(): ByteArray               // i 128 byte di intestazione (serviranno per riscrivere i salvataggi)
```

- Una voce con posizione 0, lunghezza 0 o che esce dal file è **vuota** (`null`), come nel fork: non è un errore.
- `entry` restituisce una **copia** dei byte (`copyOfRange`): chi la usa non può rovinare l'archivio. Se nelle prove di prestazioni sul telefono costa troppo, si passa a una vista senza copia; per ora vale la semplicità.
- La **scrittura** dei Flex (`build` nel fork) non serve nella fase 1: arriva con i salvataggi, nella fase 2.

## 6. Risorse

| Risorsa | Dove | Contenuto |
| --- | --- | --- |
| `supported-games.json` | `:content-pack`, risorse comuni | Una copia, `u8-212-en-cd`: Ultima VIII 2.12, inglese, i 22 file del gioco più i 9 del parlato, con byte e SHA-256 presi da [La copia del maintainer](08-la-copia-del-maintainer.md#6-impronte-sha-256). Il parlato è facoltativo: se manca, la copia è riconosciuta lo stesso, con un avviso. `PATCH.EXE`, `README.TXT`, i `.BAT` e i `.DLL` non si controllano |
| Dimensioni di prima della patch | Dentro `supported-games.json`, campo `beforePatch` | `EUSECODE.FLX` 1.209.018 e `FIXED.DAT` 1.403.648 byte |

## 7. Test

| Test | Modulo | File del gioco? |
| --- | --- | --- |
| `readUInt16` legge `34 12` come `0x1234`; `readInt16` legge `FF FF` come -1; `readUInt24` e `readUInt32` sui valori limite | `:engine-u8` | No |
| `GameFiles` trova `STATIC/U8PAL.PAL` anche se si chiama `static/u8pal.pal` | `:engine-u8` | No |
| Un Flex costruito nel test con tre voci, una vuota, restituisce le due piene e `null` per quella vuota | `:engine-u8` | No |
| Un Flex più corto di 128 byte lancia `FlexFormatException` | `:engine-u8` | No |
| Un Flex con l'indice che esce dal file lancia `FlexFormatException` | `:engine-u8` | No |
| Una voce che esce dal file è vuota, non un errore | `:engine-u8` | No |
| Byte a caso non fanno mai bloccare il lettore (solo `FlexFormatException`), come `parsers_survive_garbage` del fork | `:engine-u8` | No |
| I Flex veri hanno i numeri di voci attesi: `U8SHAPES.FLX` 2048 (855 piene), `U8GUMPS.FLX` 256 (73), `U8FONTS.FLX` 16 (16), `GLOB.FLX` 3072 (2129), `FIXED.DAT` 256 (42), `EUSECODE.FLX` 1433 (518), `SOUND.FLX` 256 (133), `MUSIC.FLX` 261 (71), `EINTRO.SKF` 354 (352), `ENDGAME.SKF` 422 (421) | `:engine-u8` | Sì: percorso da `local.properties`; se manca, il test non fa nulla |
| La voce 0 di `MUSIC.FLX` comincia con `intro.xmi 1 10 5` | `:engine-u8` | Sì |
| L'impronta di "abc" è quella nota dello standard SHA-256 | `:content-pack` | No |
| `supported-games.json` si legge e `u8-212-en-cd` ha 22 file obbligatori e 9 facoltativi | `:content-pack` | No |
| `GameVerifier` dice quali file mancano e quali sono diversi (cartelle finte) | `:content-pack` | No |
| `GameVerifier` risponde `NeedsPatch` se `EUSECODE.FLX` ha la dimensione di prima della patch | `:content-pack` | No |
| `GameVerifier` risponde `NotUltima8` se manca `U8SHAPES.FLX` | `:content-pack` | No |
| La copia del maintainer è riconosciuta | `:tools-extractor` | Sì |

**Confronto con `u8tool`**: i numeri dei Flex sono già stati letti sui file veri con un piccolo script (vedi [La copia del maintainer](08-la-copia-del-maintainer.md#4-confronto-con-lanalisi-dei-formati)), e `u8tool U8 info` li stampa a sua volta. Il confronto byte per byte con `u8tool` comincia nel blocco successivo, con palette e shape, dove `u8tool` produce file da confrontare.

## 8. Casi limite

- La cartella indicata è quella sopra il gioco (per esempio `C:\PERSONALE\Ultima VIII - Pagan (1997) (M3) (DOS)` invece di `...\ENGLISH`): `--verify` risponde `NotUltima8` e suggerisce di indicare la cartella che contiene `STATIC`.
- Il parlato è in un'altra cartella (`ENGSPCH\SOUND`, com'era sul PC del maintainer): la copia è riconosciuta con l'avviso "parlato non trovato".
- Una copia tedesca o francese (`GUSECODE.FLX`, `FUSECODE.FLX`): per ora `DifferentFiles`; si aggiungeranno alle copie supportate se servirà.
- File in più (`DEARJ.EXE`, `ULTIMA8.001`, `INSTALL.EXE` lasciati nella cartella): si ignorano.

## 9. Blocchi

| Blocco | Cosa | Punto di controllo |
| --- | --- | --- |
| 1a-1 | Scheletro Gradle, i tre moduli vuoti, catalogo delle versioni | Il progetto si apre in Android Studio e `.\gradlew.bat build` passa. **Fatto** (vedi sotto) |
| 1a-2 | `LittleEndian`, `GameFiles`, `FlexArchive` con i loro test | Test senza file del gioco verdi. **Fatto** (vedi sotto) |
| 1a-3 | `Sha256`, `SupportedGame`, `GameVerifier`, `supported-games.json` | Test senza file del gioco verdi. **Fatto** (vedi sotto) |
| 1a-4 | `GameFolderReader`, `Main` con `--verify`, `--hashes`, `--flex`; test con i file veri | Il maintainer lancia `--verify` sulla sua cartella e vede "Ultima VIII 2.12 inglese riconosciuto". **Fatto** (vedi sotto) |

Alla fine di ogni blocco l'assistente si ferma, manda un resoconto breve e aspetta il via.

## Blocco 1a-1: fatto, da provare in Android Studio

- **File**: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml` (solo Kotlin 2.4.21, kotlinx-serialization 1.12.0, kotlin-test), wrapper di Gradle 9.4.1 copiato da AGI Rebirth.
- **Moduli**: `:engine-u8` e `:content-pack` (Kotlin Multiplatform, solo JVM per ora), `:tools-extractor` (Kotlin JVM con `application`). Ognuno ha una sola classe di prova (`EngineInfo`, `ContentInfo`, `Main` che stampa l'uso), per controllare che le dipendenze tra moduli funzionino.
- **Android Studio**: due configurazioni in `.run/`: **test** (i test dei tre moduli) ed **estrattore** (`:tools-extractor:run`). Per passare argomenti all'estrattore: nella configurazione, campo *Arguments*, `--args="--verify <cartella>"`.
- **`local.properties`**: `u8.game.dir=` con la cartella del gioco; i test con i file veri la leggono da lì (si usa dal blocco 1a-2).
- **Provato**: `gradlew build`, `:tools-extractor:run` e i tre task di test passano con JDK 21. Il maintainer ha aperto il progetto in Android Studio, vede le configurazioni e l'estrattore parte.

## Blocco 1a-2: fatto, da provare in Android Studio

- **File** (in `engine-u8/src/commonMain/kotlin/.../engine/data/`): `LittleEndian.kt` (lettura di interi little-endian da `ByteArray`), `GameFiles.kt` (i file del gioco per percorso, senza distinguere maiuscole e `\` da `/`), `FlexArchive.kt` e `FlexFormatException.kt`.
- **Regole del Flex**: intestazione di `0x80` byte, numero di voci a `0x54`, poi coppie (inizio, lunghezza). Una voce con inizio o lunghezza zero, o che esce dal file, è vuota (`entry(i)` restituisce `null`). Un file più corto dell'intestazione o con un indice che esce dal file lancia `FlexFormatException`.
- **Test senza file del gioco** (`commonTest`): `LittleEndianTest` 5, `GameFilesTest` 4, `FlexArchiveTest` 8 (anche 500 file di byte a caso che non devono mai far cadere il lettore).
- **Test sui file veri** (`jvmTest`, `RealFlexFilesTest` 2): controlla numero di voci e voci piene di dodici Flex del CD (per esempio `U8SHAPES.FLX` 2048/855, `EUSECODE.FLX` 1433/518, `MUSIC.FLX` 261/71) e che la voce 0 di `MUSIC.FLX` cominci con l'elenco dei brani. Se `u8.game.dir` manca in `local.properties`, il test si salta.
- **Provato**: `gradlew :engine-u8:jvmTest` passa, 19 test su 19, sui file veri del CD inglese.

## Blocco 1a-3: fatto, da provare in Android Studio

- **File** (in `content-pack/src/`):
  - `commonMain/.../content/Sha256.kt` con `expect fun sha256Hex(bytes)`, e `jvmMain/.../Sha256.jvm.kt` con `MessageDigest`. Una funzione invece di una classe: `expect class` in Kotlin è ancora in prova e chiede un'opzione del compilatore.
  - `BundledResource.kt` (comune) e `BundledResource.jvm.kt`: leggono un file dalle risorse del modulo. Su Android si aggiungerà la sua versione alla fase 4.
  - `SupportedGame.kt`: `SupportedGame` ed `ExpectedFile`, letti con kotlinx-serialization; `SupportedGame.bundled()` legge `supported-games.json`.
  - `GameVerifier.kt`: `GameVerifier` e l'esito `Verification` (`Recognized`, `NeedsPatch`, `MissingFiles`, `DifferentFiles`, `NotUltima8`).
  - `commonMain/resources/supported-games.json`: la copia `u8-212-en-cd`, generata dalla tabella del [punto 6 di La copia del maintainer](08-la-copia-del-maintainer.md#6-impronte-sha-256). Contiene solo nomi, dimensioni e impronte, niente del gioco.
  - `ContentInfo.kt` (la classe di prova del blocco 1a-1) è stata tolta.
- **Ordine dei controlli**:
  1. Manca `STATIC/U8SHAPES.FLX`: `NotUltima8`.
  2. Un file ha la dimensione di prima della patch: `NeedsPatch`.
  3. Manca un file obbligatorio: `MissingFiles`.
  4. Un file presente ha dimensione o impronta diversa: `DifferentFiles`.
  5. Altrimenti `Recognized`, con l'elenco del parlato che manca.
  - L'impronta si calcola solo se la dimensione torna, così una copia sbagliata si scarta subito.
  - Con più copie supportate vince quella riconosciuta, poi quella da patchare, poi quella con meno problemi.
- **Test** (`commonTest`): `Sha256Test` 2 (le impronte note di "abc" e del vuoto), `SupportedGameTest` 3 (22 obbligatori e 9 facoltativi, impronte ben scritte, dimensioni di prima della patch), `GameVerifierTest` 6 (copia finta: riconosciuta, senza parlato, file mancante, file cambiato, da patchare, cartella sbagliata).
- **Provato**: `gradlew :content-pack:jvmTest` passa, 11 test su 11, senza avvisi del compilatore. Il maintainer ha lanciato i test in Android Studio.

## Blocco 1a-4: fatto, da provare in Android Studio

- **File** (in `tools-extractor/src/main/kotlin/.../extractor/`):
  - `GameFolderReader.kt`: `read(cartella)` legge i file della cartella e delle sottocartelle `STATIC`, `USECODE`, `SOUND`, `SAVEGAME` (senza badare alle maiuscole). Le altre sottocartelle, come `ENGSPCH`, non si leggono. `find(cartella, "STATIC/U8SHAPES.FLX")` trova un file senza badare alle maiuscole.
  - `Commands.kt`: i tre comandi.
  - `Main.kt`: legge gli argomenti e chiama il comando.
- **Comandi**:
  - `--verify [cartella]` stampa l'esito in italiano, con l'avviso se manca il parlato.
  - `--hashes [cartella]` stampa una riga per file già nel formato di `supported-games.json`.
  - `--flex <file>` stampa numero di voci, voci piene e, per ognuna, inizio e lunghezza. Il file può essere relativo alla cartella del gioco (`STATIC/U8SHAPES.FLX`).
  - Senza cartella si usa `u8.game.dir` di `local.properties`.
  - Un argomento sbagliato esce con codice 2. Una copia non riconosciuta non è un errore del programma: si legge l'esito.
- **Android Studio**: nuova configurazione **verifica** in `.run/`, che lancia `--verify` sulla cartella di `local.properties`.
- **Test** (`tools-extractor`): `GameFolderReaderTest` 3 (cartella finta: maiuscole e minuscole, sottocartelle ignorate, ricerca di un file) e `RealGameFolderTest` 1 (la copia del maintainer è riconosciuta come `u8-212-en-cd`; si salta senza `u8.game.dir`).
- **Provato** sui file del CD inglese:
  - Con la cartella `ENGLISH` sola, `--verify` dà "Ultima VIII: Pagan 2.12 (en) riconosciuto" con l'avviso del parlato.
  - Con il parlato copiato in `SOUND`, la copia è riconosciuta senza avvisi.
  - Con la cartella sopra, l'esito è `NotUltima8` con il suggerimento.
  - `--flex STATIC/XFORMPAL.DAT` dà 2 voci piene.
- **La sessione 1 è finita**. Il passo dopo è il blocco 1b della [fase 1](05-fase-1-estrazione-risorse.md#8-piano-a-blocchi), palette e shape: prima un documento con la lista delle classi e le scelte aperte (atlante o un PNG per fotogramma).
