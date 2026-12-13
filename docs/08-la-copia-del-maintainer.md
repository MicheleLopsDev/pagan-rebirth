# La copia del maintainer

*Scritto il 13 dicembre 2026.* Cosa c'è sul CD del maintainer (*Ultima VIII - Pagan (1997) (M3) (DOS)*), cosa ne esce una volta scompattato, e cosa cambia per la [fase 1](05-fase-1-estrazione-risorse.md) e per l'[analisi dei formati](07-analisi-dei-formati.md). I file sono stati scompattati solo in una cartella temporanea per la verifica: non sono nel repository.

## 1. Com'è fatto il CD

Il CD **non contiene il gioco installato**: contiene archivi **ARJ** e un programma di installazione per DOS. È un'edizione in tre lingue ("M3").

| Cartella | Contenuto |
| --- | --- |
| `ENGLISH/`, `DEUTSCH/`, `FRANCAIS/` | Per ogni lingua: `ULTIMA8.001` (archivio ARJ, circa 12,5 MB), `INSTALL.EXE`, `DEARJ.EXE` |
| `ENGSPCH/`, `GERSPCH/`, `FRNSPCH/` | Il parlato per ogni lingua: `U8SPEECH.001` (archivio ARJ, 3,6-4 MB) |
| `PATCH/` | La patch ufficiale v2.12 per l'inglese (`U8PATCH.EXE`, `U8PATCH.RTP` in formato RTPatch) e un driver AdLib |
| `Manual/PDF/` | Manuali in PDF, **anche in italiano** (`italian/itcronic.pdf`) |
| Radice | `INSTALL.BAT`, lettere ai fan e note della patch in tre lingue |

`INSTALL.BAT English` entra in `ENGLISH`, lancia `INSTALL.EXE` (che scompatta `ULTIMA8.001` nella cartella scelta) e poi installa il parlato da `ENGSPCH`.

## 2. Gli archivi ARJ

- Creati il 18 novembre 1995. Un solo volume per archivio (`.001`).
- Metodi usati: **1** (compressione) e **0** (file memorizzati senza compressione, per esempio `ECREDITS.DAT` e `QUOTES.DAT`).
- Si aprono con **7-Zip** su Windows o con `arj` (open source, GPL) su Linux.
- **Apache Commons Compress non basta**: il suo lettore ARJ legge solo i file memorizzati senza compressione (metodo 0) e rifiuta gli altri. Verificato nel sorgente della versione 1.27.1 (`ArjArchiveInputStream.canReadEntryData`).

## 3. Cosa c'è dentro l'archivio inglese

28 file, 25,4 MB scompattati.

| Cartella | File |
| --- | --- |
| Radice | `U8.EXE`, `PATCH.EXE`, `README.TXT`, `RESTART.BAT`, `DEMO.BAT` |
| `STATIC/` | `U8PAL.PAL`, `XFORMPAL.DAT`, `U8SHAPES.FLX`, `U8GUMPS.FLX`, `U8MOUSE.SHP`, `U8FONTS.FLX`, `TYPEFLAG.DAT`, `ANIM.DAT`, `WPNOVLAY.DAT`, `FIXED.DAT`, `GLOB.FLX`, `EINTRO.SKF`, `ENDGAME.SKF`, `ECREDITS.DAT`, `QUOTES.DAT`, `GUMPAGE.DAT` |
| `USECODE/` | `EUSECODE.FLX`, `UNKCOFF.DAT` |
| `SOUND/` | `MUSIC.FLX`, `SOUND.FLX`, `A16SBFM.DLL`, `A16MT32.DLL` (driver audio DOS: non servono) |
| `SAVEGAME/` | `U8SAVE.000` (la partita nuova) |

L'archivio del parlato inglese aggiunge `SOUND/E44.FLX`, `E80.FLX`, `E109.FLX`, `E129.FLX`, `E289.FLX`, `E385.FLX`, `E433.FLX`, `E597.FLX`, `E666.FLX` e un file `SPOT`.

**Non c'è la cartella `GAMEDAT`**: il gioco la crea quando si comincia una partita, a partire da `U8SAVE.000`, che contiene proprio quei file (vedi [Analisi dei formati, punto 4.6](07-analisi-dei-formati.md#46-stato-della-partita-gamedat-e-savegame)). Anche Pagan Rebirth farà così.

## 4. Confronto con l'analisi dei formati

Controllato leggendo i file con un piccolo script, senza modificarli.

| File | Atteso dall'analisi | Trovato |
| --- | --- | --- |
| `SOUND/MUSIC.FLX` | Percorso da confermare | **Confermato**. 261 voci, 71 piene; la voce 0 è l'indice testuale (`intro.xmi 1 10 5`, `theme.xmi 3 49 1`...) |
| `SOUND/SOUND.FLX` | Percorso da confermare | **Confermato**. 256 voci, 133 piene; la voce 0 ha i nomi da 8 caratteri (`ARMHIT1A`, `AROWFYR1`...) |
| `U8PAL.PAL` | 4 + 768 byte | 772 byte |
| `TYPEFLAG.DAT` | 8 byte per shape | 16.384 byte: 2.048 shape |
| `U8SHAPES.FLX` | Una voce per shape | 2.048 voci, 855 piene |
| `U8GUMPS.FLX` | Come le shape | 256 voci, 73 piene |
| `U8FONTS.FLX` | Un carattere per voce | 16 caratteri |
| `FIXED.DAT` | Una voce per mappa | 256 voci, 42 mappe piene |
| `GLOB.FLX` | Gruppi prefabbricati | 3.072 voci, 2.129 piene |
| `WPNOVLAY.DAT` | Una voce per azione dell'Avatar | 64 voci, 13 piene |
| `XFORMPAL.DAT` | Due voci | 2 voci |
| `EUSECODE.FLX` | Classi da `c + 2` | 1.433 voci, 518 piene |
| `EINTRO.SKF`, `ENDGAME.SKF` | Flex di eventi e oggetti | 354 e 422 voci |
| `U8.EXE` | Firma della tabella delle armi | **Trovata** (posizione 888.924) |

**File che l'analisi non descriveva**:

- `STATIC/GUMPAGE.DAT` (416 byte) e `USECODE/UNKCOFF.DAT` (1.024 byte): il fork non li legge. Si copiano così come sono e si studiano solo se servono.
- `SOUND/A16*.DLL`, `PATCH.EXE`, i `.BAT`: programmi DOS, non si usano.

## 5. Quale versione è

- I file principali (`U8.EXE`, `EUSECODE.FLX`, `FIXED.DAT`, `ANIM.DAT`, i filmati, `SOUND.FLX`, `MUSIC.FLX`) hanno la data del **18 novembre 1995**. La patch v2.12 sul CD è del gennaio 1995.
- Negli script c'è già il *Birthplace of Moriens*, che la patch v2.12 aggiunge. Il nome *Bonecrusher*, che la patch dice di aggiungere, invece non compare come testo negli script.
- **I dati sono quelli della 2.12**: le dimensioni di `EUSECODE.FLX` e `FIXED.DAT` sono quelle che la patch produce. `U8.EXE` è invece un'altra compilazione. Dettagli in [La patch 2.12](09-la-patch-2-12.md#2-il-cd-contiene-già-i-dati-della-patch).

## 6. Impronte SHA-256

Archivi del CD:

| File | Impronta |
| --- | --- |
| `ENGLISH/ULTIMA8.001` | `41fd07e7bb23bc8ffc1bb289e9418f00a9fa896432e94f2693a3773f118882d3` |
| `ENGSPCH/U8SPEECH.001` | `2a2ce6fc6d3beb747b2a8acd3d3aaa47ecaffee22a9c1ecd9b48649c556be87e` |

File scompattati (inglese e parlato inglese). Diventeranno le voci di `supported-games.json`.

| File | Byte | SHA-256 |
| --- | --- | --- |
| `U8.EXE` | 935440 | `1b1f470832e699a1eb4521f485acba8f1e62b641492a61de5c8d2561b01f3f6f` |
| `SAVEGAME/U8SAVE.000` | 419047 | `2475bc036a09729098fd57b0a787b2591a4e91069c6891b3c7befee44a7e8507` |
| `SOUND/MUSIC.FLX` | 1378135 | `9d3308c6e3f4e712275d59615e23391aa49a809b6fd3b94b13303c0dfad64e65` |
| `SOUND/SOUND.FLX` | 1229584 | `5fc4468b503aea62e53421f4204a1cbfbfa9f262e1e471394770f1d39f78ccfe` |
| `STATIC/ANIM.DAT` | 402184 | `e3a9f4eaf3cb7e846aaee8856c83a73fe72274b4cb57f8a9ae38109bc6adaf5c` |
| `STATIC/ECREDITS.DAT` | 5592 | `f20e3e62d359243a8560e562ac775ed34120bdb9f1bac250f3e649e6456864be` |
| `STATIC/EINTRO.SKF` | 1297731 | `33ff48d4a9d311ef7f296e58e7f2e3649501acbf693c2762e405a90ff7687cc8` |
| `STATIC/ENDGAME.SKF` | 767670 | `58dcf21b0be05a249afd1ad9da3686bb134706bcb6e35e45cceb9a07b21702ed` |
| `STATIC/FIXED.DAT` | 1403824 | `2ef821057eab275042818f984ff83e0d5e7680b5c035fd88bb837ead13f22705` |
| `STATIC/GLOB.FLX` | 296916 | `5b627dad8863519fb9a1c1b45a8ee116b3b85d3642d5794a09fbd063b5370cfc` |
| `STATIC/GUMPAGE.DAT` | 416 | `4b3dc0ab938f068b697ca1b6733223b06ce908b0f6e96c87413df9e4ca952a5d` |
| `STATIC/QUOTES.DAT` | 8084 | `d5ed671e855ed93ed5ae08fb8ef092a9f63a6d1c967dc20289b4891d6391e80e` |
| `STATIC/TYPEFLAG.DAT` | 16384 | `2b07f4a6acc5504d9d07c47d3686f74107cac7b594ccb18251e01249fadebc62` |
| `STATIC/U8FONTS.FLX` | 233563 | `a9cfaa1cb0948fb5495ff8c6a5330e2290ef3fc5e754c284e306d7a29fdbb513` |
| `STATIC/U8GUMPS.FLX` | 266615 | `7698251200f483027c5cd3728ca62b812fe0b249f8ff1916c3779545fc9bd3f4` |
| `STATIC/U8MOUSE.SHP` | 6554 | `58b8d7f441110a2a66b3614f5a3290621b7cd8a86d9bd608976fcb905d9255a9` |
| `STATIC/U8PAL.PAL` | 772 | `738e609f43a99427c3809d09d4fc56af61a6bfef01b78cc5d11022e9d90bc0b2` |
| `STATIC/U8SHAPES.FLX` | 15374715 | `9f2a2dc9076c5d06d1a7023822466273ed6291ef0243a4283a5b5f551e36dbda` |
| `STATIC/WPNOVLAY.DAT` | 56320 | `99dd7fa2ce57951f1247f8947b1d11c322b61a5c4acb0fe8d662670dfa289eee` |
| `STATIC/XFORMPAL.DAT` | 2480 | `cce331f61ef0b7bb8f3f3e4c5fd520fcd32edd3006e76b72b80c62ea76f5542c` |
| `USECODE/EUSECODE.FLX` | 1251108 | `5eceb14286f06f6bb07c35d0c83c0670d500474cd9a7390ad533c0f0f93f4e38` |
| `USECODE/UNKCOFF.DAT` | 1024 | `8763cb68d4435ee4065b41dc32b7136e8fd1224359598f0ddcc5406e20f063a4` |
| `SOUND/E44.FLX` | 282980 | `bb33f60e1f5e5eac961649ae63edc28df691fe58715912d7dab049dcf7d543ba` |
| `SOUND/E80.FLX` | 840523 | `9278d1ae297806949833f89ad4bd6f991420e2cd231e055726201ce12ccc5a41` |
| `SOUND/E109.FLX` | 197562 | `2d51753ccd18820414f09e9e2757a597dd8bfa9ad58b5071a02cc19f8082b46d` |
| `SOUND/E129.FLX` | 248768 | `31d8cb1d2d171ea091ca4567a375dde57b87940db97dcaeb705602da60ac7bb1` |
| `SOUND/E289.FLX` | 68649 | `d45311971221897e4e5812fb7d2d07023a24763ace11dc8cdfb020a472f57b7c` |
| `SOUND/E385.FLX` | 935537 | `412df7585f5d7c4f5b3890393f0b2d658d3ce4ff0ab6d11f3ff5d8e80462a8b9` |
| `SOUND/E433.FLX` | 414824 | `ba1ccef983ca95766a906500ecfae6902287d45bc2788d9d193b91695adc307b` |
| `SOUND/E597.FLX` | 178597 | `0cb23fb4c9dff9c9625efb4d8855757a7778ce6b7c7af5a909c2d4a65d61d96b` |
| `SOUND/E666.FLX` | 464180 | `57ffacac40734d7437d2a43fb162406732137d9c10457049acb49790bae38dc9` |

## 7. Il manuale italiano

Sul CD c'è il manuale in italiano (`Manual/PDF/italian/itcronic.pdf`). Il gioco non è mai uscito in italiano, ma il manuale sì: è la fonte migliore per i **nomi ufficiali in italiano** di luoghi, personaggi, scuole di magia e oggetti. Si userà per il glossario della traduzione nella fase 3. Come il gioco, resta in locale.

## 8. Dal CD ai file del gioco

| Opzione | Pro | Contro |
| --- | --- | --- |
| **A. Si scompatta una volta con 7-Zip** (o si installa il gioco in DOSBox) e all'app si indica la cartella risultante, come per la versione GOG | Nessun codice in più; lo stesso percorso per CD e GOG | Un passo a mano per chi ha il CD |
| B. L'estrattore legge direttamente la cartella del CD, con un lettore ARJ (metodi 0 e 1) scritto in Kotlin, portato da `arj` (GPL, compatibile) | Chi ha il CD indica il CD e basta, anche su Android | Circa 500 righe in più da portare e provare, utili solo per i CD |

**Scelta: A**, decisa dal maintainer il 13 dicembre 2026: si parte dal presupposto che **il gioco sia già scompattato o installato**, come nella versione GOG. Niente lettore ARJ. La patch RTPatch non si applica in nessun caso: è un formato chiuso, e i file del CD sembrano già aggiornati (punto 5).

### Per chi ha il CD

1. Con 7-Zip si scompatta `ENGLISH/ULTIMA8.001` in una cartella (per esempio `games/u8/gioco/`): escono `U8.EXE`, `STATIC`, `USECODE`, `SOUND`, `SAVEGAME`.
2. Nella stessa cartella si scompatta `ENGSPCH/U8SPEECH.001`: aggiunge i file `SOUND/E*.FLX` del parlato. Senza, il gioco va lo stesso, ma Titani e statue non parlano.
3. All'app e all'estrattore si indica quella cartella.

Il maintainer ha già scompattato l'inglese in `C:\PERSONALE\Ultima VIII - Pagan (1997) (M3) (DOS)\ENGLISH`: i 22 file del gioco hanno le dimensioni attese (punto 6). Il parlato è stato scompattato in `ENGSPCH\SOUND`: i file `E*.FLX` vanno spostati in `ENGLISH\SOUND`, perché il gioco li cerca nella cartella `SOUND` del gioco.
