# Analisi dei formati originali

*Scritto il 13 dicembre 2026.* Com'è fatto ogni file di Ultima VIII: Pagan e in quale formato lo scrive l'estrattore in Kotlin della [fase 1](05-fase-1-estrazione-risorse.md). Le strutture vengono dai lettori del fork in Rust (`crates/u8data/src`), che a loro volta riprendono Pentagram e ScummVM. Ogni sezione dice da quale file Rust viene, così il porting parte già con il riferimento giusto.

> Nomi, percorsi e numero di voci sono stati controllati sul CD del maintainer: vedi [La copia del maintainer](08-la-copia-del-maintainer.md#4-confronto-con-lanalisi-dei-formati). Il contenuto delle voci si confronterà con l'output di `u8tool` nella fase 1. Le risorse estratte restano in `games/u8/estratto/` e non vanno mai nel repository.

## 1. Convenzioni comuni

- **Interi little endian** (`u16`, `u32`, `i16`), come in tutti i file DOS su PC. In Kotlin: funzioni di lettura uniche (`readUInt16`, `readInt16`, `readUInt32`) che restituiscono `Int` o `Long`, con maschere esplicite.
- **Nomi dei file in maiuscolo o minuscolo indifferente**: la copia da CD o da GOG può avere qualsiasi combinazione. La ricerca dei file ignora le maiuscole, come `find_file` del fork.
- **Lettera della lingua**: i file tradotti dell'originale cominciano con la lettera della lingua (`E` inglese, `G` tedesco, `F` francese, `S` spagnolo, `J` giapponese): `EUSECODE.FLX`, `EINTRO.SKF`, `ECREDITS.DAT`. L'estrattore li tratta tutti, se ci sono.
- **Testo in code page 437**: un byte per carattere; le lettere accentate sono byte da `0x80` in su (à `0x85`, è `0x8A`, é `0x82`, ì `0x8D`, ò `0x95`, ù `0x97`). Si estrae in UTF-8 con una tabella di 128 voci (`text.rs`).
- **Colori VGA a 6 bit**: ogni canale va da 0 a 63 e si porta a 8 bit con `(v shl 2) or (v shr 4)`.
- **I lettori non devono mai bloccarsi su dati rotti**: una voce danneggiata diventa vuota e si annota, come nei test `parsers_survive_garbage` del fork.

## 2. Il contenitore: archivio Flex

Quasi tutto il gioco è in archivi **Flex** (`.FLX`, ma anche alcuni `.DAT` e `.SKF`). *Da `flex.rs`.*

| Posizione | Contenuto |
| --- | --- |
| `0x00`-`0x7F` | Intestazione di 128 byte (testo e riempimento `0x1A`); a `0x54` il numero di voci (`u32`) |
| `0x80` | Indice: per ogni voce `u32` posizione e `u32` lunghezza |
| Dopo l'indice | I dati delle voci |

Una voce con posizione o lunghezza 0, o che esce dal file, è **vuota**.

**Uscita**: il Flex non si estrae come tale; è il lettore comune di tutti gli altri formati. Per controllo, `--extract-only flex` può scrivere ogni voce grezza in `flex/<file>/NNNN.bin` (solo durante lo sviluppo).

## 3. Grafica

### 3.1 Palette: `STATIC/U8PAL.PAL`

*Da `palette.rs`.* 4 byte di intestazione, poi 256 colori da 3 byte (RGB a 6 bit).

**Uscita**: `palette.json` (256 colori `[r, g, b]` a 8 bit) e `palette.png` (16x16 quadretti, per guardarla).

### 3.2 Colori traslucidi: `STATIC/XFORMPAL.DAT`

*Da `palette.rs` (`XForm`).* È un Flex:

- voce 0: tabella di 256 byte, per disegnare l'Avatar "non visto" (ogni colore dietro di lui diventa un altro indice);
- voce 1: 7 colori RGBA a 6 bit per gli indici da 8 a 14, che nelle shape traslucide (`TRANSL`) si mescolano con lo sfondo invece di disegnarsi (vetri, bagliori, ombre).

**Uscita**: `xform.json` con i 7 colori RGBA a 8 bit e la tabella di 256 voci.

### 3.3 Shape: `STATIC/U8SHAPES.FLX`

*Da `shape.rs`.* Una voce del Flex per ogni shape (oggetti, personaggi, muri, pavimenti). Una shape è un elenco di fotogrammi:

| Parte | Struttura |
| --- | --- |
| Intestazione della shape | 4 byte non usati, `u16` numero di fotogrammi, poi 6 byte per fotogramma: posizione su 3 byte (`u24`), 1 byte, `u16` lunghezza |
| Intestazione del fotogramma | 8 byte non usati, `u16` compressione (0 o 1), `i16` larghezza, altezza, `xoff`, `yoff` |
| Righe | Per ogni riga un `u16` di posizione (relativa, da correggere con `(altezza - y) * 2`) |
| Dati RLE | Per riga: salto trasparente (1 byte), lunghezza; con compressione 1 il bit basso della lunghezza dice se è un riempimento di un solo colore |

Ogni pixel è un **indice della palette** più un'informazione "opaco/trasparente". Il punto di aggancio (`xoff`, `yoff`) dice dove si disegna il fotogramma rispetto all'oggetto; una shape specchiata usa `xoff + 1 - larghezza`.

**Uscita**: PNG con trasparenza più `shapes.json` (per ogni fotogramma: larghezza, altezza, `xoff`, `yoff`). Due scelte aperte: un PNG per fotogramma o un atlante per shape ([Fase 1, punto 6.2](05-fase-1-estrazione-risorse.md#62-shape-un-png-per-fotogramma-o-un-atlante-per-shape)) e come salvare l'indice della palette (punto 7.1 qui sotto).

### 3.4 Finestre dell'interfaccia: `STATIC/U8GUMPS.FLX`

Stesso formato delle shape: zaino, paperdoll, libri, pergamene, menu, diario. *Usato da `u8tool gumps`.*

**Uscita**: come le shape, in `gumps/` e `gumps.json`.

### 3.5 Puntatori del mouse: `STATIC/U8MOUSE.SHP`

Una sola shape (non in un Flex), un fotogramma per puntatore. *Usato da `u8tool cursors`.*

**Uscita**: `cursors.png` (atlante) e `cursors.json`.

### 3.6 Caratteri: `STATIC/U8FONTS.FLX`

*Da `font.rs`.* Un carattere per voce del Flex; ogni carattere è una shape in cui il **fotogramma N è il simbolo del byte N** (code page 437). La larghezza di un simbolo è la larghezza del fotogramma; un simbolo che manca usa quella della `n`.

**Uscita**: un atlante PNG per carattere più `fonts/NN.json` (larghezza, altezza, aggancio di ogni simbolo). L'estrattore scrive anche **quali lettere accentate italiane mancano** in ogni carattere: serve alla fase 3 (traduzione).

## 4. Il mondo

### 4.1 Proprietà delle shape: `STATIC/TYPEFLAG.DAT`

*Da `typeflag.rs`.* 8 byte per shape, senza intestazione.

| Byte | Contenuto |
| --- | --- |
| 0 e 1 (4 bit bassi) | Flag: fisso, solido, mare, terra, occlude, borsa, dannoso, rumoroso, disegna, ignora, tetto, traslucido |
| 1 (4 bit alti) | Famiglia: generico, qualità, quantità, uova (globale, sconosciuta, mostri, teletrasporto), fragile, contenitore, reagente |
| 2 | 4 bit bassi: dove si indossa (scudo, braccia, testa, corpo, gambe, arma); 4 bit alti: larghezza `x` in celle da 32 |
| 3 | 4 bit bassi: profondità `y` in celle da 32; 4 bit alti: altezza `z` in passi da 8 |
| 4 | Animazione dello scenario: tipo e dati |
| 5 | Velocità dell'animazione; bit `0x10` solo per l'editor; bit `0x40` disegnato sopra (tappeti, pentacoli, fuoco) |
| 6, 7 | Peso, volume |

Gli script Usecode leggono anche singoli bit: si conservano gli 8 byte grezzi.

**Uscita**: `typeflag.json`, per ogni shape i campi con nome **e** gli 8 byte grezzi.

### 4.2 Animazioni: `STATIC/ANIM.DAT`

*Da `anim.rs`.* Per ogni shape (fino a 2048) un `u32` di posizione; da lì 64 azioni (camminare, correre, saltare, attaccare, lanciare incantesimi...), ognuna con un `u32` di posizione.

| Parte | Struttura |
| --- | --- |
| Azione | `u8` numero di fotogrammi, `u8` flag bassi, `u8` ripetizione, `u8` flag alti |
| Fotogrammi | 8 direzioni × N fotogrammi, 6 byte ciascuno: fotogramma della shape (11 bit), spostamento in alto `dz`, effetto sonoro, cambio di direzione, flag (specchiato, a terra, portata dell'attacco, passo speciale) |

**Uscita**: `anim.json` con le azioni per shape, direzione e fotogramma; i nomi delle azioni note (dal modulo `action` del fork) accanto al numero.

### 4.3 Armi in mano: `STATIC/WPNOVLAY.DAT`

*Da `overlay.rs`.* Un Flex con una voce per azione dell'Avatar; per ogni modo di impugnare un'arma, 8 direzioni × i fotogrammi dell'azione, 4 byte ciascuno: `i8` spostamento x, `i8` spostamento y, `u16` fotogramma dell'arma.

**Uscita**: `weapon-overlay.json`.

### 4.4 Tabella delle armi: dentro `U8.EXE`

*Da `weapons.rs`.* Il programma non si esegue: si cerca la firma `F1 00 F3 00 F4 00 F5 00` (le shape di mazza, spada, ascia e pugnale), poi si leggono le shape delle impugnature e i record da 10 byte: shape, impugnatura, danno variabile, danno base, bonus di destrezza in attacco e in difesa, armatura, tipo di danno.

**Uscita**: `weapons.json`. Sono solo numeri del gioco: restano comunque in locale.

### 4.5 Mappe: `STATIC/FIXED.DAT` e `STATIC/GLOB.FLX`

*Da `map.rs`.*

- **`FIXED.DAT`** è un Flex con una voce per mappa. Ogni voce è un elenco di record da 16 byte: `u16` x, `u16` y, `u8` z, `u16` shape, `u8` fotogramma, `u16` flag, `u16` qualità, `u8` numero di NPC, `u8` mappa, `u16` successivo. I contenitori sono seguiti dal loro contenuto, con la profondità di annidamento al posto di `x`.
- **`GLOB.FLX`** contiene i gruppi prefabbricati (*glob*): record da 6 byte (`u8` x, y, z, `u16` shape, `u8` fotogramma). Un "uovo glob" sulla mappa, con il numero del gruppo nella qualità, si espande in quegli oggetti, nel blocco da 512 unità dell'uovo, 2 unità per passo più 1.
- Per le uova, i byte "NPC" e "mappa" hanno un altro significato (raggio di attivazione, numero dell'uovo, mappa di destinazione).

**Uscita**: `maps/NNN.json` con gli oggetti **così come sono nel file** (le uova glob non espanse) e `globs.json` a parte. L'espansione la fa il motore, come l'originale. Formato JSON o binario: [Fase 1, punto 6.3](05-fase-1-estrazione-risorse.md#63-mappe-json-o-binario-semplice).

### 4.6 Stato della partita: `GAMEDAT/*` e `SAVEGAME/*`

*Da `map.rs` e `save.rs`.* `NONFIXED.DAT` (oggetti mobili), `ITEMCACH.DAT` (persone e oggetti in memoria), `NPCDATA.DAT` (forza, destrezza, intelligenza, punti vita, mana, equipaggiamento), `KERNEL.DAT` (orologio del gioco), `FLAG.DAT` (variabili globali degli script), `AVATAR.DAT` (nome dell'Avatar). I salvataggi `U8SAVE.nnn` sono pacchetti di questi file; `SGHEADER.DAT` ha le descrizioni.

**Uscita**: **nessuna conversione**. Restano nel formato originale, per la compatibilità con il gioco e con il fork (regola 2 della [fase 1](05-fase-1-estrazione-risorse.md#2-due-regole)). Per controllo, `--dump-save <n>` stampa un salvataggio in JSON, senza mai riscriverlo.

## 5. Script e testi

### 5.1 Usecode: `USECODE/EUSECODE.FLX`

*Da `usecode/mod.rs`.* Il bytecode del gioco: porte, leve, dialoghi, missioni, filmati.

| Voce | Contenuto |
| --- | --- |
| 0 | Variabili globali: nome, `u16` posizione, `u16` dimensione |
| 1 | Nomi delle classi: 4 byte di intestazione, poi 13 byte per classe (9 di nome + 4) |
| `c + 2` | La classe `c`: una classe è un numero di shape (sotto 1024) o 1024 + numero di NPC. 12 byte di intestazione, 32 eventi con la posizione (`u32`) del loro codice (guardare, usare, animazione, toccare...), poi il codice |

**Tutti i testi del gioco sono dentro il codice**, come operandi dell'istruzione `0x0D` (*push string*: `u16` lunghezza, i byte, uno zero). Il fork ha la tabella delle lunghezze di tutte le istruzioni, verificata scorrendo ogni classe dall'inizio alla fine: con quella si trovano i testi senza eseguire niente.

**Uscita**:

- `usecode/NNNN.bin`: il codice di ogni classe, **binario e intatto**: il motore lo esegue così;
- `usecode/NNNN.txt`: il disassemblato, da leggere;
- `usecode-strings.json`: ogni testo con il suo **indirizzo** (classe e posizione nel codice), in UTF-8. È la base della traduzione: il motore sostituirà il testo all'indirizzo con quello italiano, senza toccare il bytecode, come in AGI Rebirth.

### 5.2 Crediti e citazioni: `STATIC/ECREDITS.DAT`, `STATIC/QUOTES.DAT`

*Da `credits.rs`.* Testo leggermente cifrato: ogni byte in XOR con un valore calcolato dalla sua posizione; righe separate da zeri; segni di impaginazione all'inizio della riga (`+` titolo, `&` giallo centrato, `}` rosso centrato, `~` giallo rientrato, `@` fine, `*` a capo).

**Uscita**: `credits.txt` e `quotes.txt` in UTF-8, una riga per riga, con i segni di impaginazione conservati.

## 6. Audio e filmati

### 6.1 Effetti sonori: `SOUND/SOUND.FLX`

*Da `sound.rs`.* Voce 0: i nomi degli effetti (8 caratteri ciascuno). Le altre voci sono campioni compressi **Sonarc**: `u32` numero di campioni, `u16` frequenza, dati da `0x20` divisi in blocchi; ogni blocco ha una somma di controllo (le parole in XOR danno `0xACED`), un modo di codifica, un ordine e i coefficienti di una predizione lineare, poi i residui a lunghezza variabile. Il risultato è PCM a 8 bit senza segno, mono.

**Uscita**: `sounds/NNN.wav` (PCM 8 bit mono, alla frequenza originale) e `sounds.json` con numero, nome e durata.

### 6.2 Parlato: `SOUND/E<shape>.FLX`

Stesso formato Sonarc, un file per personaggio parlante (Titani, statue), una voce per battuta.

**Uscita**: `speech/<shape>/NNN.wav` più `speech.json`.

### 6.3 Musica: `SOUND/MUSIC.FLX`

*Da `music.rs`.* Voce 0: indice testuale dei brani (`tenebrae.xmi 8 51 1`: il codice ASCII del secondo campo è il numero della voce). Le altre voci sono file **XMIDI** (Miles AIL): come il MIDI standard ma con le pause scritte come somme di byte sotto `0x80` e le note che portano la loro durata invece di un "nota spenta"; tempo fisso a 120 tick al secondo. La musica è scritta per il Roland MT-32: il fork ha la tabella che converte gli strumenti in General MIDI.

**Uscita**: `music/<nome>.mid`, MIDI standard tipo 0, con le note spente ricostruite, gli strumenti convertiti in General MIDI e il tempo corretto. Si ascolta con qualsiasi lettore e con un SoundFont. `music.json` con nomi e numeri.

### 6.4 Filmati: `STATIC/EINTRO.SKF`, `STATIC/ENDGAME.SKF`

*Da `skf.rs`.* Un Flex: la voce 0 è l'elenco degli eventi (6 byte ciascuno: `u16` fotogramma, `u16` azione, `u16` dato; termina con `0xFFFF`), le altre sono oggetti con un `u16` di tipo:

| Tipo | Contenuto |
| --- | --- |
| 1 | Palette (768 byte a 6 bit) |
| 2 | Immagine: un fotogramma di shape disegnato sopra il precedente |
| 13 | Battuta registrata: `u16` frequenza a 6, canali a 8, PCM a 8 bit con segno da 34 |
| 17 | Sottotitolo: `u16` posizione verticale, testo da 6 |

Le azioni degli eventi: musica, effetti, velocità, dissolvenze in nero e in bianco, attesa, battute, sottotitoli.

**Uscita**: `films/intro/NNNN.png` (ogni immagine già composta sulla precedente, con la sua palette), `films/intro/NN.wav` per le battute e `films/intro.json` con eventi, tempi e sottotitoli in UTF-8.

## 7. Scelte aperte

### 7.1 Come si salvano i pixel delle shape

Il motore dell'originale lavora con **indici della palette**: le shape traslucide usano gli indici da 8 a 14 e l'Avatar "non visto" cambia i colori dietro di sé. Un PNG normale (RGBA) perde l'indice.

| Opzione | Pro | Contro |
| --- | --- | --- |
| **A. PNG RGBA** con la traslucenza già calcolata (gli indici 8-14 delle shape `TRANSL` diventano pixel semitrasparenti) | Si guarda con qualsiasi programma; Compose lo disegna direttamente; il fork disegna già così (`to_rgba`) | Se un giorno servisse l'indice, si rifà l'estrazione |
| B. PNG in scala di grigi con alfa: il grigio è l'indice, l'alfa dice se è opaco | Conserva tutto | A occhio è un'immagine grigia; serve un passaggio per colorarla |
| C. Tutti e due | Completo | Il doppio dei file |

**Scelta: A**, decisa dal maintainer il 13 dicembre 2026, perché semplifica di più l'integrazione in Kotlin e su Android. Si conferma nel blocco 1b controllando che nel disegno del fork nessuna parte, a parte traslucenza e Avatar non visto, usi l'indice. Le dissolvenze e i temporali nel fork si applicano all'immagine finale, quindi funzionano anche con RGBA.

**Attenzione alla memoria su Android.** Un pixel RGBA occupa 4 byte invece di 1. Il gioco è 2D e piccolo, quindi non ci si aspettano problemi, ma si seguono comunque queste regole:

- le shape si caricano **quando servono** (come la cache del fork, `ShapeArchive`), non tutte all'avvio;
- la cache delle immagini decodificate ha un **limite di memoria** e libera quelle usate meno di recente;
- ogni PNG si decodifica **una volta** in un'immagine pronta da disegnare, mai a ogni fotogramma;
- nel ciclo di gioco **nessun oggetto nuovo** per fotogramma;
- l'estrattore stampa quanta memoria occupano le shape decodificate, così il numero si conosce prima di arrivare sul telefono.

### 7.2 File non descritti

Sul CD ci sono anche `STATIC/GUMPAGE.DAT` (416 byte) e `USECODE/UNKCOFF.DAT` (1.024 byte), che il fork non legge. L'estrattore li copia così come sono; si studiano solo se il porting ne avrà bisogno.

### 7.3 Versione dei file

I formati sono gli stessi prima e dopo la patch ufficiale; cambia il contenuto di `EUSECODE.FLX` e `FIXED.DAT`. Si supporta solo la 2.12: vedi [La patch 2.12](09-la-patch-2-12.md).

### 7.4 Già decise in altri documenti

Shape in atlante o per fotogramma, mappe in JSON o binario, estrazione nell'app o solo sul PC: vedi [Fase 1, punto 6](05-fase-1-estrazione-risorse.md#6-scelte-da-fare) e [Decisioni](01-decisioni.md#scelte-aperte).

## 8. Riepilogo

| File originale | Lettore Rust | Uscita |
| --- | --- | --- |
| `U8PAL.PAL` | `palette.rs` | `palette.json`, `palette.png` |
| `XFORMPAL.DAT` | `palette.rs` | `xform.json` |
| `U8SHAPES.FLX` | `shape.rs` | PNG + `shapes.json` |
| `U8GUMPS.FLX` | `shape.rs` | PNG + `gumps.json` |
| `U8MOUSE.SHP` | `shape.rs` | `cursors.png` + JSON |
| `U8FONTS.FLX` | `font.rs` | Atlanti PNG + `fonts/NN.json`, lettere mancanti |
| `TYPEFLAG.DAT` | `typeflag.rs` | `typeflag.json` |
| `ANIM.DAT` | `anim.rs` | `anim.json` |
| `WPNOVLAY.DAT` | `overlay.rs` | `weapon-overlay.json` |
| `U8.EXE` | `weapons.rs` | `weapons.json` |
| `FIXED.DAT`, `GLOB.FLX` | `map.rs` | `maps/NNN.json`, `globs.json` |
| `GAMEDAT/*`, `SAVEGAME/*` | `map.rs`, `save.rs` | Nessuna conversione |
| `EUSECODE.FLX` | `usecode/mod.rs` | `.bin` intatti, `.txt` disassemblati, `usecode-strings.json` |
| `ECREDITS.DAT`, `QUOTES.DAT` | `credits.rs` | `credits.txt`, `quotes.txt` |
| `SOUND.FLX` | `sound.rs` | `sounds/NNN.wav` + JSON |
| `E<shape>.FLX` | `sound.rs` | `speech/<shape>/NNN.wav` + JSON |
| `MUSIC.FLX` | `music.rs` | `music/<nome>.mid` + JSON |
| `EINTRO.SKF`, `ENDGAME.SKF` | `skf.rs` | PNG, WAV, `films/<nome>.json` |

## Fonti

- Lettori del fork: `crates/u8data/src/*.rs` in [open-ultima8-italian](https://github.com/MicheleLopsDev/open-ultima8-italian), e i comandi di `u8tool` (`crates/u8tool/src`).
- [ScummVM, motore ultima8](https://github.com/scummvm/scummvm/tree/master/engines/ultima/ultima8), per Sonarc, SKF e la conversione MT-32.
