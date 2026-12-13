# Sessione 5: suoni, parlato e musica

*Scritto il 13 dicembre 2026.* Quinta sessione di sviluppo: la parte audio del blocco 1e della [fase 1](05-fase-1-estrazione-risorse.md#8-piano-a-blocchi). Si decodificano gli effetti sonori e il parlato (compressione **Sonarc**) in WAV, e la musica (**XMIDI**) in MIDI standard. Alla fine si ascolta tutto con un lettore qualsiasi.

Filmati (`EINTRO.SKF`, `ENDGAME.SKF`) e tabella delle armi in `U8.EXE`, che il piano metteva nel blocco 1e, passano alla sessione 6 con il catalogo (blocco 1f): non sono audio e così questa sessione resta corta.

Come nelle sessioni precedenti, l'assistente scrive tutte le classi, a blocchi brevi, e all'inizio di ogni blocco spiega cosa farà. Il maintainer fa **una sola prova a fine sessione**, con **prova completa**.

## 1. Cosa deve succedere

1. `--extract-only audio` scrive in `games/u8/estratto/`:
   - gli effetti sonori in `sounds/`;
   - il parlato in `speech/`;
   - la musica in `music/`.
2. I WAV si ascoltano con qualsiasi lettore. I MIDI suonano con il lettore di Windows o con un SoundFont General MIDI, con gli strumenti già convertiti da Roland MT-32 a General MIDI.
3. Il porting delle due decodifiche è quello del fork (che le ha prese da Pentagram/ScummVM), e servirà uguale al motore nella fase 2.

## 2. I numeri dei file veri

Letti sul CD del maintainer con uno script di prova (non nel repository).

| Cosa | Numero |
| --- | --- |
| `SOUND/SOUND.FLX` | 256 voci, **132 effetti**, 206 secondi in tutto, il più lungo 11 secondi |
| Frequenze degli effetti | da 5.000 a 11.111 Hz, 8 bit mono |
| Nomi degli effetti (voce 0) | 220 nomi da 8 lettere (`ARMHIT1A`, `TELEPORT`, ...) |
| Parlato `SOUND/E<shape>.FLX` | **9 file** (CD del parlato, cartella `ENGSPCH`), **172 battute**, 634 secondi (10 minuti e mezzo), 11.111 Hz |
| Chi parla | shape 44, 80, 109, 129, 289, 385, 433, 597, 666: i Titani, le statue, il Guardiano |
| `SOUND/MUSIC.FLX` | 261 voci, **33 brani** XMIDI, circa **66 minuti** a 120 tick al secondo (fino all'ultima nota) |
| Brano più lungo | `water`, 5 minuti e 16 secondi |
| Indice della musica (voce 0) | i 33 brani, poi una tabella di passaggi da un brano all'altro (`docks.xmi tenebrae.xmi !1 ...`) che il fork non usa |

### 2.1 Il parlato e la traduzione

Ogni file del parlato ha nella voce 0 il **testo delle battute**, una frase per voce audio. Solo 66 frasi su 172 sono uguali a un testo dello script. Le altre sono pezzi di testi più lunghi: lo script dice una frase intera e il gioco la divide nelle battute registrate.

Quindi:

- **sullo schermo** si vede il testo dello script, che è già nel foglio di traduzione;
- **la voce** resta in inglese;
- nella fase 3 il motore deve trovare la battuta registrata **dal testo inglese originale**, non da quello tradotto. È un requisito per il motore, non un lavoro di traduzione in più.

`speech.json` scrive accanto a ogni battuta se il suo testo è nello script, così il motore della fase 3 ha già l'elenco.

## 3. Scelte (lasciate all'assistente: facilità e velocità)

| Domanda | Scelta | Perché |
| --- | --- | --- |
| Formato dei suoni | **WAV PCM 8 bit mono alla frequenza originale** | Nessuna perdita, nessun ricampionamento; Java e Android li suonano direttamente; 10 MB in tutto |
| Formato della musica | **MIDI standard (tipo 0)**, strumenti convertiti in General MIDI, tempo fisso di 120 tick al secondo | Si ascolta ovunque; il motore lo rilegge con poche righe; la tabella MT-32 → GM è quella del fork |
| La musica in audio (OGG o WAV con un SoundFont) | **No, per ora** | Servirebbe un sintetizzatore e un SoundFont; è la scelta aperta "Musica su Android" di [Decisioni](01-decisioni.md#scelte-aperte), da fare con il motore |
| Il WAV si scrive | in Kotlin comune, a mano: 44 byte di intestazione e i campioni | Va uguale su PC e Android, senza librerie |

## 4. Classi e risorse

| N. | Classe | Modulo | Cosa fa | Dal fork | Difficoltà |
| --- | --- | --- | --- | --- | --- |
| 1 | `Sonarc` | `:engine-u8` | Decodifica un campione: blocchi con controllo `0xACED`, residui a lunghezza variabile, predizione lineare | `sound.rs` | Media: è il punto delicato della sessione |
| 2 | `Sample` | `:engine-u8` | Frequenza e campioni PCM a 8 bit senza segno; durata | `sound.rs` | Facile |
| 3 | `SoundArchive` | `:engine-u8` | Nomi degli effetti (`SOUND.FLX`), frasi del parlato (`E*.FLX`) | `names`, `phrases` | Facile |
| 4 | `XMidi` | `:engine-u8` | Indice dei brani, lettura di un brano XMIDI in eventi MIDI con il tempo, note spente ricostruite | `music.rs` | Media |
| 5 | `MidiFile` | `:engine-u8` | Scrive gli eventi in un file MIDI standard tipo 0, con la conversione MT-32 → General MIDI | Nuovo (il fork suona direttamente) | Facile |
| 6 | `WavFile` | `:content-pack` | I byte di un WAV PCM 8 bit mono | Nuovo | Facile |
| 7 | `AudioJson` | `:content-pack` | Le classi di `sounds.json`, `speech.json` e `music.json` | Nuovo | Facile |
| 8 | `AudioExtractor` | `:content-pack` | Scrive suoni, parlato e musica con i loro JSON; le parti si estraggono anche una alla volta (`sounds`, `speech`, `music`) | Nuovo | Facile |
| 9 | `Main` | `:tools-extractor` | `--extract-only audio` (o `sounds`, `speech`, `music`); `--full-check` aggiunge l'audio al riepilogo; configurazione **estrai audio** | Si allarga | Facile |

## 5. Formati di uscita

| File | Contenuto |
| --- | --- |
| `sounds/NNN.wav` | Un effetto per file, con il numero del gioco (`001.wav` = `ARMHIT1A`) |
| `sounds.json` | Numero, nome, frequenza, durata in secondi di ogni effetto |
| `speech/<shape>/NNN.wav` | Una battuta per file (`speech/44/001.wav`) |
| `speech.json` | Per ogni battuta: shape di chi parla, numero, frase inglese, durata, se la frase è nello script |
| `music/<nome>.mid` | Un brano per file (`music/tenebrae.mid`) |
| `music.json` | Nome, voce di `MUSIC.FLX`, durata, numero di note, e le righe grezze della tabella dei passaggi tra brani |

Il testo inglese del parlato resta solo nella cartella dell'estrazione, come i testi dello script.

## 6. Test

| Test | Modulo | File del gioco? |
| --- | --- | --- |
| `Sonarc`: un blocco costruito nel test si decodifica; un blocco con il controllo sbagliato si rifiuta; byte a caso non fanno cadere niente | `:engine-u8` | No |
| `XMidi`: pause come somme di byte, nota con durata che diventa nota accesa e nota spenta, fine traccia; byte a caso | `:engine-u8` | No |
| `MidiFile`: intestazione, tempo, numeri a lunghezza variabile, strumenti convertiti tranne il canale 10 (percussioni) | `:engine-u8` | No |
| `WavFile`: intestazione di 44 byte con i valori giusti | `:content-pack` | No |
| I file veri: 132 effetti tutti decodificati, ogni blocco passa il controllo `0xACED`, la lunghezza è quella dell'intestazione | `:engine-u8` | Sì |
| I file veri: 172 battute del parlato (se ci sono i file `E*.FLX`), 33 brani con le loro durate | `:engine-u8` | Sì |

La prova vera è **l'ascolto**: un effetto, una battuta di un Titano e il brano `tenebrae`.

## 7. Casi limite

- **Parlato mancante**: se i file `E*.FLX` non sono in `SOUND`, l'estrazione lo dice e va avanti con il resto, come `--verify`.
- **Blocco con il controllo sbagliato**: il campione si rifiuta e si segnala, come nel fork; sul CD non succede.
- **Campioni lunghi** (oltre 32.767 campioni): cominciano con un blocco finto di 0x20 byte e 0x100 byte da saltare. Vedi il blocco 1e-1.
- **Voce di `SOUND.FLX` vuota** (123 su 256): non c'è un effetto con quel numero, si salta.
- **Brano con eventi sconosciuti**: si ferma e si segnala, come nel fork.
- **Note accese nello stesso istante in cui una si spegne**: prima la nota spenta, come nel fork, così una nota ribattuta non si interrompe subito.

## 8. Blocchi

| Blocco | Cosa | Si vede |
| --- | --- | --- |
| 1e-1 | `Sample`, `Sonarc`, `SoundArchive`, `WavFile` con i loro test | Test verdi, anche i 132 effetti veri |
| 1e-2 | `XMidi`, `MidiFile` con i loro test | Test verdi, i 33 brani veri |
| 1e-3 | `AudioJson`, `AudioExtractor`, `--extract-only audio`, configurazione **estrai audio**, `--full-check` con l'audio, documenti | **Prova completa** a fine sessione, poi l'ascolto |

Alla fine di ogni blocco l'assistente manda un resoconto breve e prosegue; la prova del maintainer è una sola, alla fine.

## Blocco 1e-1: fatto

- **Un errore del fork, trovato e corretto.** Il fork non decodifica **7 battute del parlato su 172**: quelle lunghe, oltre 32.767 campioni (E129 n. 7, E385 n. 22, E433 n. 5, E666 n. 16 e 23, E80 n. 12 e 27).
  - In questi campioni il primo blocco è finto: dice 0x20 byte, e prima del primo blocco vero ci sono 0x100 byte da saltare.
  - `SonarcAudioSample` di ScummVM lo fa. Il fork no: il controllo `0xACED` fallisce e la battuta si perde.
  - Il porting in Kotlin salta quei byte come ScummVM. Ora tutte le 172 battute si decodificano.
  - La stessa correzione va fatta nel fork Rust (`u8data/src/sound.rs`, funzione `decode`), se lo si vuole tenere allineato.
- **File in `:engine-u8`**, pacchetto nuovo `engine/audio/`:
  - `Sample.kt`: frequenza, campioni PCM a 8 bit senza segno, durata.
  - `Sonarc.kt`: `length` (dall'intestazione), `decode`, `checksum`.
  - `SoundArchive.kt`: `names` (nomi degli effetti) e `phrases` (frasi del parlato).
- **File in `:content-pack`**: `content/audio/WavFile.kt`, i byte di un WAV PCM 8 bit mono.
- **Come si è controllato che la decodifica è giusta**:
  1. Il codice del fork è stato compilato a parte in Rust sul container, con la correzione dei campioni lunghi.
  2. Con quel codice si sono decodificati tutti i 304 campioni del CD (132 effetti e 172 battute).
  3. Le impronte SHA-256 dei campioni decodificati in Kotlin sono **identiche** a quelle del fork, byte per byte.
  4. Le due impronte sono nel test, così ogni modifica futura che cambiasse anche un solo campione si vede subito.
- **Test**:
  - `SonarcTest` 5 (in `commonTest`): un blocco di silenzio costruito nel test; un controllo sbagliato; un campione lungo con il blocco finto; nomi e frasi; byte a caso e blocchi validi con dati a caso.
  - `RealSoundFilesTest` 2 (in `jvmTest`):
    - 132 effetti, 2.196.467 campioni, con l'impronta del fork;
    - 172 battute e 172 frasi, 7.046.348 campioni, con l'impronta del fork. Le battute servono nella cartella `SOUND` del gioco: senza, il test non fa nulla.
  - `WavFileTest` 1 (in `:content-pack`).
- **Provato**: tutti i test passano (93 in `engine-u8`, 40 in `content-pack`), senza avvisi del compilatore.

## Blocco 1e-2: fatto

- **File in `:engine-u8`** (`engine/audio/`):
  - `XMidi.kt`:
    - `MidiEvent` e `Song`;
    - `XMidi.songs` legge l'indice dei brani;
    - `XMidi.transitions` dà le righe dei passaggi tra brani, così come sono;
    - `XMidi.parse` dà gli eventi di un brano con le note spente ricostruite.
  - `MidiFile.kt`:
    - `MidiFile.bytes` scrive un MIDI standard tipo 0, a 60 tick per semiminima e 500.000 microsecondi, quindi 120 tick al secondo;
    - gli strumenti MT-32 diventano General MIDI, tranne il canale 10;
    - `seconds` dà la durata; `MT32_TO_GM` è la tabella del fork.
- **Come si è controllato**:
  1. La lettura XMIDI del fork è stata compilata a parte in Rust.
  2. I 254.655 eventi dei 33 brani, scritti una riga per evento, hanno la stessa impronta SHA-256 in Rust e in Kotlin.
- **Il numero corretto**: la musica dura circa **66 minuti** fino all'ultima nota. Il primo conteggio, 68 minuti, veniva da uno script che contava anche le pause finali; il punto 2 è stato corretto.
- **Test**:
  - `XMidiTest` 6 (in `commonTest`):
    - pause, note con durata e fine traccia;
    - a pari tick prima le note spente;
    - indice e passaggi;
    - il file MIDI byte per byte (intestazione, tempo, strumenti, durate a lunghezza variabile);
    - le percussioni non si convertono;
    - file rovinati e byte a caso.
  - `RealMusicFilesTest` 1 (in `jvmTest`): 33 brani, 254.655 eventi con l'impronta del fork, circa 66 minuti; ogni brano si scrive in MIDI.
- **Provato**: 100 test su 100 in `engine-u8`, senza avvisi del compilatore.

## Blocco 1e-3: fatto, da provare con "prova completa"

- **File in `:content-pack`** (`content/audio/`):
  - `AudioJson.kt`: le classi di `sounds.json`, `speech.json` e `music.json`.
  - `AudioExtractor.kt`: `AudioExtractor(file, uscita).extract(parti)`, con le parti `AudioKind` (`sounds`, `speech`, `music`) e un `AudioReport`.
    - Trova da solo i file del parlato `SOUND/E<shape>.FLX`.
    - Se mancano, dà un avviso ed estrae il resto.
    - Per ogni battuta scrive se la frase è nello script.
- **Estrattore**:
  - `--extract-only audio`, oppure `sounds`, `speech`, `music`.
  - Configurazione nuova **estrai audio**.
  - `--full-check` ha il passo 7, l'audio, e una settima riga nel riepilogo.
- **Provato sul CD inglese**: `--extract-only audio` scrive 340 file in mezzo secondo.
  - Effetti: 132, 2,4 MB.
  - Parlato: 172 battute, 7,1 MB.
  - Musica: 33 brani, 1,1 MB.
  - Delle 172 frasi del parlato, 66 sono uguali a un testo dello script.
  - I WAV si aprono come PCM 8 bit mono; i MIDI sono "Standard MIDI data (format 0)".
  - Prova completa riuscita, sette righe `[OK]`.
- **Test**: `AudioExtractorTest` 3 (in `commonTest` di `:content-pack`):
  - effetti, parlato e musica con i loro JSON;
  - senza parlato, un avviso e il resto estratto;
  - una parte sola.
- Tutti i test passano (100 in `engine-u8`, 43 in `content-pack`, 10 in `tools-extractor`), senza avvisi del compilatore. **Fine della sessione 5.**
