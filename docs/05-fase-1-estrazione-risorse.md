# Fase 1: estrazione delle risorse

*Scritto il 13 dicembre 2026.* Come si trasformano i file originali di Ultima VIII in formati nativi o semplici da leggere in Kotlin. Parte da [Fattibilità](04-fattibilita-tutto-kotlin.md) e dalle scelte in [Decisioni](01-decisioni.md).

## 1. Obiettivo

Alla fine della fase 1:

- uno strumento (`:tools-extractor`) prende la cartella del gioco, la **riconosce dalle impronte SHA-256** e produce una cartella di risorse estratte;
- ogni risorsa estratta è in un formato che si apre con un programma comune (visualizzatore di immagini, lettore audio, editor di testo) o si legge con poche righe di Kotlin;
- un **catalogo** (`catalog.json`) dice cosa c'è, da quale file e voce originale viene, e con quale impronta;
- i lettori dei formati scritti per l'estrazione sono **la base del motore** della fase 2.

Le risorse estratte **non escono mai dal dispositivo** di chi gioca e la loro cartella è esclusa da git (vedi [Licenze e marchi](03-licenze-e-marchi.md)).

### Cosa serve prima

L'estrattore parte da una **cartella con il gioco già scompattato o installato**: `U8.EXE`, `STATIC`, `USECODE`, `SOUND` (con i file `E*.FLX` del parlato, se ci sono) e `SAVEGAME`. È quello che c'è nella versione GOG. Chi ha il CD scompatta prima gli archivi ARJ con 7-Zip ([La copia del maintainer](08-la-copia-del-maintainer.md#8-dal-cd-ai-file-del-gioco)).

La versione supportata è la **2.12**, con il materiale della patch ufficiale. Se l'estrattore trova i file della versione precedente, si ferma e lo dice ([La patch 2.12](09-la-patch-2-12.md#4-conseguenze)).

## 2. Due regole

1. **Il file originale non si modifica mai.** Si legge e basta.
2. **Ciò che il gioco scrive resta nel formato originale.** I salvataggi (`SAVEGAME/U8SAVE.nnn`) e lo stato iniziale (`GAMEDAT/*`) non si convertono: servono per la compatibilità con l'originale e con il fork. Il bytecode Usecode resta binario: si estraggono a parte i testi e un disassemblato da leggere.

## 3. I file originali e il formato di arrivo

Nomi dei file presi dal codice del fork e confermati sul CD del maintainer ([La copia del maintainer](08-la-copia-del-maintainer.md)). La struttura di ogni formato è descritta in [Analisi dei formati](07-analisi-dei-formati.md).

| File originale | Cosa contiene | Formato di arrivo | Note |
| --- | --- | --- | --- |
| `STATIC/U8PAL.PAL` | Palette a 256 colori (6 bit per canale) | `palette.json` (256 colori RGB a 8 bit) + `palette.png` (striscia 16x16) | Il primo file da estrarre: serve a tutti gli altri |
| `STATIC/XFORMPAL.DAT` | Colori traslucidi degli effetti | `xform.json` | |
| `STATIC/U8SHAPES.FLX` | Tutte le shape del mondo: oggetti, personaggi, fotogrammi | Un PNG per fotogramma, con trasparenza (`shapes/0123/04.png`), + `shapes.json` con dimensioni e punto di aggancio | Migliaia di file: vedi la scelta 6.2 |
| `STATIC/U8GUMPS.FLX` | Finestre dell'interfaccia: zaino, paperdoll, libri, menu | PNG per fotogramma + `gumps.json` | |
| `STATIC/U8FONTS.FLX` | Caratteri del gioco, CP437 | PNG per carattere + `fonts.json` (larghezze, altezze) | Servono per sapere quali lettere accentate mancano |
| `STATIC/U8MOUSE.SHP` | Puntatori del mouse | PNG + JSON | |
| `STATIC/TYPEFLAG.DAT` | Proprietà di ogni shape: solido, superficie, dimensioni, peso | `typeflag.json` | |
| `STATIC/ANIM.DAT` | Animazioni degli attori (azioni, fotogrammi, spostamenti) | `anim.json` | |
| `STATIC/WPNOVLAY.DAT` | Armi disegnate in mano | `weapon-overlay.json` | |
| `STATIC/FIXED.DAT`, `STATIC/GLOB.FLX` | Oggetti fissi delle mappe e gruppi di oggetti | `maps/NNN.json` (oggetti con posizione, shape, fotogramma, qualità) | Vedi la scelta 6.3 per il formato |
| `USECODE/EUSECODE.FLX` | Script del gioco (bytecode) e tutti i testi | Copia binaria per voce (`usecode/NNNN.bin`) + `usecode-strings.json` (testi per indirizzo) + `usecode/NNNN.txt` (disassemblato) | I testi sono la base della traduzione |
| `SOUND/MUSIC.FLX` | Musica XMIDI | `music/NN.mid` (MIDI standard, tipo 0 o 1) | Si suona con un SoundFont |
| `SOUND/SOUND.FLX` | Effetti sonori Sonarc | `sounds/NNN.wav` (PCM) | |
| `SOUND/E*.FLX` | Parlato di Titani e statue | `speech/NN/MMM.wav` | |
| `STATIC/EINTRO.SKF`, `STATIC/ENDGAME.SKF` | Filmati di apertura e finale | `films/intro/NNNN.png` + `films/intro.json` (tempi, sottotitoli, suoni) | |
| `STATIC/ECREDITS.DAT`, `STATIC/QUOTES.DAT` | Crediti e citazioni | `credits.txt`, `quotes.txt` in UTF-8 | Testo del gioco: solo in locale |
| `U8.EXE` | Tabella delle armi compilata nel programma | `weapons.json` | Si cerca la firma come nel fork; il programma non si esegue |
| `GAMEDAT/*`, `SAVEGAME/*` | Stato iniziale e salvataggi | **Non si convertono** | Regola 2; per controllo si possono stampare in JSON con un comando apposito |

Le versioni tradotte dell'originale (tedesco, francese, spagnolo) hanno file con un'altra lettera iniziale (`GUSECODE.FLX`, `GINTRO.SKF`...): l'estrattore li tratta allo stesso modo, se ci sono.

## 4. Il catalogo

`catalog.json` nella cartella estratta:

- versione del gioco riconosciuta e impronte SHA-256 dei file originali;
- versione dell'estrattore (se cambia, l'app chiede di estrarre di nuovo);
- per ogni risorsa: percorso nella cartella estratta, file e voce originale, impronta del file estratto.

L'elenco delle copie supportate sta in `supported-games.json` (in `:content-pack`), come negli altri progetti.

## 5. Comandi previsti

| Comando | Cosa fa |
| --- | --- |
| `--verify <cartella>` | Riconosce la copia del gioco dalle impronte |
| `--hashes <cartella>` | Stampa le impronte di una copia nuova |
| `--extract <cartella> <uscita>` | Estrae tutto e scrive il catalogo |
| `--extract-only <tipo>` | Estrae un solo tipo (palette, shapes, music...), utile durante lo sviluppo |
| `--strings`, `--export-csv`, `--import-csv` | Testi da tradurre e foglio di traduzione, come negli altri progetti |
| `--compare <uscita> <riferimento>` | Confronta l'output con quello di `u8tool` del fork |
| `--map <numero> <png>` | Disegna una mappa intera in un PNG: la prova visiva che mappe, shape e ordinamento sono giusti |

## 6. Scelte da fare

### 6.1 Strumento di estrazione

**Decisa il 13 dicembre 2026: Kotlin**, con `u8tool` del fork come riferimento, dopo la [valutazione di fattibilità](04-fattibilita-tutto-kotlin.md). La struttura di ogni file e il formato di uscita sono in [Analisi dei formati](07-analisi-dei-formati.md).

### 6.2 Shape: un PNG per fotogramma o un atlante per shape

| Opzione | Pro | Contro |
| --- | --- | --- |
| **A. Un PNG per fotogramma** | Semplicissimo da guardare e da leggere | Decine di migliaia di file piccoli: lento da copiare, soprattutto su Android |
| B. Un PNG per shape (atlante con tutti i fotogrammi) + JSON con i rettangoli | Pochi file, caricamento veloce | Un passo in più per ritagliare il fotogramma |
| C. PNG per fotogramma dentro un unico zip | Un solo file da spostare; dentro resta semplice | Lettura da zip in più |

**Consigliata: B**, il formato più usato dai motori di gioco; il numero di file resta gestibile anche sul telefono.

### 6.3 Mappe: JSON o binario semplice

| Opzione | Pro | Contro |
| --- | --- | --- |
| **A. JSON** | Si legge a occhio, kotlinx.serialization lo legge da solo | File più grandi, lettura più lenta |
| B. Binario nostro, documentato | Piccolo e veloce | Non si legge a occhio |

**Consigliata: A**, e si passa a B solo se la prova di prestazioni sul telefono lo chiede.

### 6.4 Dove avviene l'estrazione per chi gioca

| Opzione | Pro | Contro |
| --- | --- | --- |
| **A. Nell'app, alla prima apertura del gioco** (PC e Android) | Chi gioca non usa la riga di comando | L'estrattore deve stare in Kotlin comune |
| B. Solo sul PC con `:tools-extractor`, poi si copia la cartella sul telefono | Più semplice all'inizio | Scomodo per chi gioca solo su Android |

**Consigliata: A**, con la fase 1 sviluppata e provata prima come comando sul PC.

## 7. Come si verifica

- **Test unitari** per ogni formato, portati da `crates/u8data/tests/formats.rs`; i lettori non devono mai bloccarsi su dati rotti, come nel fork.
- **Confronto con il fork**: per ogni tipo di risorsa, l'output di Kotlin si confronta con quello di `u8tool` (palette, shape in PNG, suoni in WAV, musica).
- **Prova visiva**: `--map` disegna le mappe; si confrontano con quelle di `u8tool U8 map`.
- **Prova d'ascolto**: alcuni suoni e brani estratti si ascoltano con un lettore comune.
- I test che usano i file del gioco leggono il percorso da `local.properties`. Se manca, non fanno nulla.

## 8. Piano a blocchi

| Blocco | Cosa | Si vede |
| --- | --- | --- |
| 1a | Scheletro del progetto Gradle, moduli vuoti, `--verify`, `--hashes` | Il gioco è riconosciuto |
| 1b | Flex, palette, shape, typeflag → PNG e JSON | Le shape si guardano in una cartella |
| 1c | Mappe, glob, ANIM.DAT, WPNOVLAY.DAT, `--map` | Una mappa intera in un PNG |
| 1d | Usecode: testi, disassemblato, `--strings`, foglio CSV | **La traduzione può cominciare** |
| 1e | Suoni, parlato, musica, filmati, crediti, tabella armi | Si ascoltano suoni e musica |
| 1f | Catalogo, `--extract` completo, `--compare`, prova di prestazioni sul telefono | Fase 1 conclusa |

Prima di ogni blocco l'assistente presenta la lista di classi e risorse, e il maintainer sceglie quelle che vuole scrivere.
