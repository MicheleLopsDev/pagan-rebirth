# Sessione 4: usecode e testi da tradurre

*Scritto il 13 dicembre 2026.* Quarta sessione di sviluppo: il blocco 1d della [fase 1](05-fase-1-estrazione-risorse.md#8-piano-a-blocchi). Si legge lo script del gioco (`USECODE/EUSECODE.FLX`), si tirano fuori **tutti i testi** con il loro indirizzo, si contano e si scrive il **foglio di traduzione**. Alla fine della sessione la traduzione può cominciare.

Come nelle sessioni precedenti, l'assistente scrive tutte le classi, a blocchi brevi. All'inizio di ogni blocco spiega cosa farà. Il maintainer fa **una sola prova a fine sessione**, con la configurazione **prova completa**.

## 1. Cosa deve succedere

1. `--extract-only usecode` scrive in `games/u8/estratto/`:
   - il codice di ogni classe, intatto;
   - il disassemblato da leggere;
   - tutti i testi con il loro indirizzo.
2. `--strings` stampa **quanto c'è da tradurre**: testi, parole e caratteri, divisi per tipo (dialoghi, libri, oggetti), per personaggio o libro, e con le ripetizioni.
3. `--export-csv` scrive il foglio di traduzione, che si apre con LibreOffice o Excel. `--import-csv` lo rilegge e controlla che sia giusto: niente righe perse, segni speciali al loro posto, solo lettere che i caratteri del gioco sanno disegnare.
4. Escono anche i crediti (`ECREDITS.DAT`) e le citazioni (`QUOTES.DAT`) in testo semplice.

## 2. I numeri dei file veri

Letti sul CD inglese del maintainer con uno script di prova (non nel repository), con la tabella delle istruzioni del fork (`u8data/src/usecode/mod.rs`).

| Cosa | Numero |
| --- | --- |
| Classi con codice in `EUSECODE.FLX` | 516, tutte lette dall'inizio alla fine senza errori |
| Classi che contengono testo | 402 |
| Testi nel codice (istruzione *push string*) | **11.312** |
| ...diversi tra loro | **6.048** |
| Parole, contando le ripetizioni | 114.545 |
| Parole nei testi diversi | **circa 95.000** |
| Caratteri nei testi diversi | circa 505.000 |
| Testo più lungo | 7.861 caratteri (un libro) |
| Lunghezza tipica | 30 caratteri |

### 2.1 Per tipo

La divisione viene dal nome della classe ed è approssimata: per esempio `LOGO` finisce tra i libri.

| Tipo | Testi diversi | Parole | Caratteri |
| --- | --- | --- | --- |
| **Dialoghi** (67 personaggi e le guardie) | 4.675 | circa 66.500 | 346.000 |
| **Libri, pergamene, diari, incantesimi** (30 classi) | 374 | circa 23.000 | 129.000 |
| **Oggetti, lapidi, targhe** (nomi e descrizioni) | 999 | circa 5.500 | 30.000 |

### 2.2 I più lunghi

In parole, senza ripetizioni.

| Classe | Cos'è | Parole |
| --- | --- | --- |
| `BOOK1` | libri | 8.882 |
| `ORLOK` | dialogo | 7.047 |
| `VIVIDOS` | dialogo | 4.132 |
| `MYTHRAN` | dialogo | 3.433 |
| `BOOKMARK` | libri | 3.134 |
| `BEREN` | dialogo | 3.091 |
| `XAVIER` | dialogo | 2.884 |
| `KORICK` | dialogo | 2.623 |
| `BANE` | dialogo | 2.510 |
| `CORINTH` | dialogo | 2.508 |

### 2.3 Fuori dallo script

| File | Cosa | Parole |
| --- | --- | --- |
| `STATIC/ECREDITS.DAT` | crediti, 161 righe | 710 |
| `STATIC/QUOTES.DAT` | citazioni degli autori, 105 righe | 1.393 |
| `STATIC/EINTRO.SKF` | sottotitoli dell'introduzione, 8 | 54 |
| `STATIC/ENDGAME.SKF` | sottotitoli del finale | 0: sono vuoti |

Le citazioni non le traducevano neanche le edizioni tedesca e francese: lo dice il file stesso. I sottotitoli dei filmati si estraggono nel blocco 1e, con i filmati.

### 2.4 Cose da sapere per la traduzione

- **Le ripetizioni sono tante.** "Farewell." compare 131 volte, "bye" 125, "Goodbye." 100. Tradurre una volta ogni testo diverso dimezza il lavoro: da 11.312 righe a 6.048.
- **Frammenti**: 1.259 testi (circa 9.200 parole) sono pezzi di frase che il gioco unisce ad altro. Per esempio `" coins."` va dopo un numero e `" Airday, "` è un giorno della settimana. Nel foglio sono segnati, perché vanno tradotti tenendo conto di cosa c'è prima e dopo.
- **Segni di impaginazione**: `*` va a capo (162 testi, soprattutto libri e lapidi) e `~` serve all'impaginazione (108 testi). Nella traduzione devono restare.
- **Le scelte dei dialoghi** sono testi brevi come `"bye "`, `"Who are you? "` e `"What do you do? "`. Una traduzione molto più lunga può non entrare nel riquadro: lo si controllerà giocando (fase 3).
- **Lettere accentate**: 10 dei 16 caratteri del gioco hanno à, è, é, ì, ò, ù. I caratteri 2, 3, 10, 11, 12 e 13 ne hanno solo 123 o meno. Prima della fase 3 si controlla quali usano i libri, e se serve si disegnano le lettere che mancano.
- **Testi in tedesco e francese**: 4 testi dell'edizione inglese contengono già frasi in tedesco e francese (per esempio "Enchanté"). Sono battute volute di un personaggio.
- **Il parlato** (`E*.FLX`, i Titani e poche altre voci) resta in inglese. Il testo che compare insieme alla voce si traduce come gli altri.

## 3. Scelte da fare

### 3.1 Il foglio di traduzione: una riga per testo diverso o per indirizzo

| Opzione | Pro | Contro |
| --- | --- | --- |
| **A. Una riga per testo diverso** (6.048 righe). Ogni riga dice dove compare il testo (classi e indirizzi) e quante volte | Metà delle righe; "Farewell." si traduce una volta sola; il motore cerca la traduzione dal testo inglese, come AGI Rebirth | Lo stesso testo inglese in due posti diversi ha per forza la stessa traduzione |
| B. Una riga per indirizzo (11.312 righe) | Ogni punto si può tradurre in modo diverso | Il doppio delle righe, quasi tutte ripetute |

**Consigliata: A, con un'eccezione per indirizzo.** Se un giorno un testo uguale va tradotto in due modi (per esempio "bye" detto da due personaggi diversi), si aggiunge una riga con l'indirizzo preciso, che vince sulla riga generale. Il foglio resta di 6.048 righe e non si perde niente.

### 3.2 Il formato del foglio

| Opzione | Pro | Contro |
| --- | --- | --- |
| **A. CSV in UTF-8** con le colonne `id`, `tipo`, `classe`, `volte`, `frammento`, `inglese`, `italiano`, `note` | Si apre con LibreOffice ed Excel; è il formato degli altri Rebirth; si ordina e si filtra per personaggio | Per i testi lunghi dei libri la cella è grande (Excel regge fino a 32.767 caratteri, il più lungo ne ha 7.861) |
| B. JSON | Comodo per il programma | Scomodo da tradurre a mano |

**Consigliata: A.** Il pacchetto di traduzione che userà il motore (fase 3) si genera dal CSV con `--import-csv`.

## 4. Classi e risorse

| N. | Classe | Modulo | Cosa fa | Dal fork | Difficoltà |
| --- | --- | --- | --- | --- | --- |
| 1 | `GameText` | `:engine-u8` | Byte del gioco (code page 437) ↔ testo Unicode, con la tabella delle 128 lettere alte; `canEncode` dice se una lettera esiste | `text.rs` | Facile |
| 2 | `Usecode` | `:engine-u8` | Legge `EUSECODE.FLX`: variabili globali, nomi delle classi, i 32 eventi di ogni classe, il codice | `usecode/mod.rs` | Facile |
| 3 | `Opcodes` | `:engine-u8` | Lunghezza degli operandi di ogni istruzione e nomi leggibili | `operand_len`, `mnemonic` | Facile |
| 4 | `UsecodeStrings` | `:engine-u8` | Scorre ogni classe e trova i testi con il loro indirizzo (classe, posizione, lunghezza) | Nuovo: il fork lo fa solo nel disassemblato | Facile |
| 5 | `Disassembler` | `:engine-u8` | Il disassemblato di una classe, evento per evento | `disasm` | Facile |
| 6 | `Credits` | `:engine-u8` | Decifra crediti e citazioni in righe di testo | `credits.rs` | Facile |
| 7 | `TextJson` | `:content-pack` | Le classi del JSON dei testi | Nuovo | Facile |
| 8 | `TextExtractor` | `:content-pack` | Scrive `usecode/`, `usecode-strings.json`, `credits.txt`, `quotes.txt` e il riepilogo dei conteggi | Nuovo | Media |
| 9 | `TranslationSheet` | `:content-pack` | Scrive e rilegge il CSV (con le virgolette e gli a capo dentro le celle), raggruppa i testi uguali, segna i frammenti, controlla la traduzione | Nuovo, come negli altri Rebirth | Media |
| 10 | `Main` | `:tools-extractor` | `--extract-only usecode`, `--strings`, `--export-csv [file]`, `--import-csv <file>`; `--full-check` aggiunge i testi e i loro numeri al riepilogo | Si allarga | Facile |

La divisione per tipo (dialoghi, libri, oggetti) viene da una piccola tabella di nomi di classe in `TextExtractor`, che si corregge a mano dove sbaglia.

## 5. Formati di uscita

| File | Contenuto |
| --- | --- |
| `usecode/NNNN.bin` | Il codice della classe, byte per byte come nel file: il motore lo eseguirà così |
| `usecode/NNNN.txt` | Il disassemblato, con il nome della classe e degli eventi |
| `usecode-globals.json` | Le variabili globali: nome, posizione, dimensione |
| `usecode-strings.json` | Ogni testo con classe, nome della classe, posizione, tipo e testo in UTF-8 |
| `credits.txt`, `quotes.txt` | Una riga per riga del file, con i segni di impaginazione |
| `games/u8/traduzione.csv` (solo con `--export-csv`) | Il foglio di traduzione; fuori dalla cartella dell'estrazione, così una nuova estrazione non lo cancella |

Esempio di riga di `usecode-strings.json` (un testo vero, alla posizione vera):

```json
{ "class": 1083, "name": "GUARD_EW", "at": 959, "kind": "dialogo", "text": "Aye, stranger? " }
```

Esempio di riga del foglio (CSV):

```text
id,tipo,classe,volte,frammento,inglese,italiano,note
1,dialogo,GUARD_EW,1,,"Aye, stranger? ",,
```

Il **testo inglese** resta solo nella cartella dell'estrazione e nel foglio sul PC del maintainer, mai nel repository: è parte del gioco.

## 6. Test

| Test | Modulo | File del gioco? |
| --- | --- | --- |
| `GameText`: lettere italiane e tedesche andata e ritorno; una lettera che non c'è diventa `?` | `:engine-u8` | No |
| Una classe costruita nel test: eventi, testi con posizione, istruzione sconosciuta segnalata senza cadere | `:engine-u8` | No |
| Byte a caso non fanno cadere `Usecode`, `UsecodeStrings` e `Disassembler` | `:engine-u8` | No |
| Crediti cifrati nel test si decifrano | `:engine-u8` | No |
| CSV: virgolette, virgole e a capo dentro le celle tornano uguali; righe mancanti o doppie, `*` persi, lettere che il gioco non ha: tutti segnalati | `:content-pack` | No |
| I file veri: 516 classi senza errori, 11.312 testi, 6.048 diversi, i numeri dei crediti | `:engine-u8` | Sì |
| Il foglio vero si scrive e si rilegge senza differenze | `:tools-extractor` | Sì |

## 7. Casi limite

- **Istruzione sconosciuta** in una classe: si ferma la lettura di quella classe e si segnala, come nel fork. Sul CD non succede.
- **Testo senza lo zero finale** o più lungo della classe: si segnala e si salta.
- **Testo vuoto** (76 volte nel file): non va nel foglio.
- **Lettera che i caratteri del gioco non hanno** (per esempio `€` o le virgolette tipografiche “ ”): `--import-csv` la segnala con la riga.
- **Traduzione con `*` in meno o in più** dell'inglese: `--import-csv` lo segnala; non blocca, perché a volte serve davvero.
- **CSV salvato da Excel** con il punto e virgola o in un'altra codifica: si riconosce il separatore e si accetta UTF-8 con o senza BOM. Se la codifica non è UTF-8, un messaggio spiega come risalvare.

## 8. Blocchi

| Blocco | Cosa | Si vede |
| --- | --- | --- |
| 1d-1 | `GameText`, `Usecode`, `Opcodes`, `UsecodeStrings`, `Credits` con i loro test | Test verdi, anche i numeri veri |
| 1d-2 | `Disassembler`, `TextJson`, `TextExtractor`, `--extract-only usecode` e `--strings` | Il conteggio dei testi stampato per tipo e per personaggio |
| 1d-3 | `TranslationSheet`, `--export-csv`, `--import-csv` | Il foglio si apre in LibreOffice o Excel |
| 1d-4 | `--full-check` con i testi, configurazioni **conta testi**, **esporta foglio** e **controlla foglio**, documenti | **Prova completa** a fine sessione |

Alla fine di ogni blocco l'assistente manda un resoconto breve e prosegue; la prova del maintainer è una sola, alla fine.

## Blocco 1d-1: fatto

- **File in `:engine-u8`**:
  - `engine/data/GameText.kt`: `decode`, `encode`, `byteOf`, `canEncode` per la code page 437 del gioco.
  - `engine/data/Credits.kt`: `Credits.decode` per crediti e citazioni, e `key(i)`, il valore di cifratura di ogni byte.
  - Pacchetto nuovo `engine/usecode/`:
    - `Usecode.kt`: `Usecode(flex)` con `globals` (`UsecodeGlobal`), `classCount`, `classBytes`, `className`, `event`, e i nomi degli eventi in `EVENTS`.
    - `Opcodes.kt`: `operandLength(codice, posizione)` e `name(istruzione)`. Un testo che esce dalla classe è trattato come un'istruzione tagliata.
    - `UsecodeStrings.kt`: `UsecodeStrings.scan(usecode)` dà i testi (`UsecodeString`: classe, posizione, lunghezza, testo) e i problemi trovati.
- **Test**:
  - `commonTest`:
    - `GameTextTest` 3: lettere italiane e tedesche; tutti i 256 byte vanno e tornano; `€` e `“` non esistono nel gioco.
    - `CreditsTest` 2.
    - `UsecodeTest` 5: globali, nomi ed eventi; testi con la loro posizione; istruzione sconosciuta; testo tagliato; 300 file di byte a caso.
  - `jvmTest`, `RealUsecodeFilesTest` 2:
    - 516 classi senza problemi, 11.312 testi, 6.048 diversi, in 402 classi;
    - il testo dell'esempio al punto 5 è alla posizione indicata;
    - crediti di 161 righe e citazioni di 105.
- **Provato**: `gradlew :engine-u8:jvmTest` passa, 85 test su 85, senza avvisi del compilatore.

## Blocco 1d-2: fatto

- **File in `:engine-u8`**: `engine/usecode/Disassembler.kt`, `Disassembler.classText(usecode, classe)`. Disassembla tutta la classe, non solo fino al primo `end` come il fork, così si vedono anche le funzioni chiamate da altre classi. Mette un'etichetta `evento look:` dove comincia ogni evento.
- **File in `:content-pack`**, pacchetto nuovo `content/text/`:
  - `TextJson.kt`: le classi di `usecode-strings.json` e `usecode-globals.json`.
  - `TextCatalog.kt`:
    - `TextKind` (dialogo, libro, oggetto, dal nome della classe);
    - `TextEntry`, un testo diverso con tutti i posti dove compare;
    - `TextCatalog`, che raggruppa i testi uguali, toglie i vuoti, conta le parole e riconosce i frammenti.
  - `TextStats.kt`: `TextCount` e `TextStats`, i conteggi per `--strings` e per il riepilogo.
  - `TextExtractor.kt`: `count()` conta soltanto; `extract()` scrive anche i file del punto 5.
  - `ExtractOutput` ha un metodo in più, `writeBytes`, per i file binari.
- **Estrattore**:
  - `--extract-only usecode` scrive 1.036 file in `games/u8/estratto/`: 516 `.bin` e 516 `.txt` (9,5 MB), `usecode-strings.json` (2,3 MB), `usecode-globals.json`, `credits.txt` e `quotes.txt`.
  - `--strings` stampa i conteggi senza scrivere niente.
  - Configurazione nuova **conta testi**.
- **I numeri di `--strings`** sul CD:
  - **6.046** testi diversi da tradurre (i 2 in meno rispetto al punto 2 sono `""` e `" "`), **95.042 parole**, 504.962 caratteri;
  - dialoghi: 4.674 testi e 66.487 parole;
  - libri: 369 testi e 22.981 parole;
  - oggetti: 1.003 testi e 5.574 parole;
  - frammenti: 1.259 testi e 9.210 parole.
- **Test**:
  - `UsecodeTest`: si aggiunge il disassemblato (eventi, testi, fine), anche sui byte a caso.
  - `RealUsecodeFilesTest`: tutte le 516 classi si disassemblano senza istruzioni sconosciute.
  - `TextExtractorTest` 3 (in `commonTest` di `:content-pack`):
    - i testi uguali diventano uno, con tipo e frammenti;
    - si scrivono tutti i file, con il codice intatto;
    - le parole si contano anche con gli accenti.
- **Provato**: tutti i test passano (86 in `engine-u8`, 32 in `content-pack`, 9 in `tools-extractor`), senza avvisi del compilatore.

## Blocco 1d-3: fatto

Scritto con l'opzione consigliata del punto 3 (CSV, una riga per testo diverso); il maintainer deve ancora confermarla.

- **File in `:content-pack`** (`content/text/`):
  - `Csv.kt`: scrive e legge il CSV come LibreOffice ed Excel. Gestisce le virgolette, i separatori e gli a capo dentro le celle. Mette tra virgolette le celle con spazi all'inizio o alla fine, perché quegli spazi contano. Riconosce il separatore (virgola, punto e virgola, tabulazione) e il BOM.
  - `TranslationSheet.kt`:
    - `SheetRow`, una riga del foglio con la colonna `indirizzo`: vuota per la riga generale, `classe:posizione` per un'eccezione.
    - `export(catalogo, foglio precedente)`: riesportare tiene le traduzioni, le note e le eccezioni.
    - `parse` rilegge il foglio.
    - `check` controlla il foglio e dà un `SheetCheck`.
      - Errori: testo inglese che non è nel gioco, riga doppia, indirizzo sbagliato, lettere che il gioco non sa scrivere, testi mancanti.
      - Avvisi: `*` o `~` in numero diverso; spazi all'inizio o alla fine diversi dall'inglese, che servono ai frammenti.
- **Estrattore** (`SheetCommand.kt`):
  - `--export-csv [foglio]` scrive `games/u8/traduzione.csv`, in UTF-8 con BOM così Excel riconosce gli accenti. Se il foglio c'è già, tiene le traduzioni.
  - `--import-csv [foglio]` stampa quanto è tradotto (testi, parole, percentuale), gli errori e gli avvisi. Un foglio salvato in una codifica diversa da UTF-8 dà un messaggio che spiega come risalvarlo.
- **Il foglio vero**: 6.046 righe, 690 KB.
  - Colonne: `id`, `tipo`, `classe`, `indirizzo`, `volte`, `frammento`, `inglese`, `italiano`, `note`.
  - L'ordine è quello del file: prima gli oggetti, poi i personaggi uno dopo l'altro, poi i libri.
- **Test**:
  - `CsvTest` 3: andata e ritorno; punto e virgola; a capo di Linux e di Windows.
  - `TranslationSheetTest` 4: una riga per testo; riesportare tiene traduzioni ed eccezioni; errori e avvisi; un file che non è il foglio.
  - `RealSheetTest` 1 (in `:tools-extractor`): il foglio vero si scrive, si rilegge senza errori (6.046 righe, 95.042 parole) e si riscrive identico.

## Blocco 1d-4: fatto, da provare con "prova completa"

- `--full-check` ha due passi in più:
  - 5: estrazione dello script e dei testi;
  - 6: scrittura o aggiornamento del foglio di traduzione (senza perdere le traduzioni), poi il suo controllo.
- Il riepilogo ha sei righe `[OK]`/`[KO]`.
- **Configurazioni nuove**:
  - **esporta foglio** (`--export-csv`);
  - **controlla foglio** (`--import-csv`), da lanciare dopo aver tradotto un pezzo per vedere errori e percentuale.
- **Provato sul CD inglese**: prova completa riuscita, sei righe `[OK]`.
- Tutti i test passano (86 in `engine-u8`, 39 in `content-pack`, 10 in `tools-extractor`), senza avvisi del compilatore. **Fine della sessione 4.**
