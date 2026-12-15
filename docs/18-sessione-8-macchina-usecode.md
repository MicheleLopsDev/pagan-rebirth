# Sessione 8: la macchina virtuale dell'Usecode

*Scritto il 15 dicembre 2026.* Seconda sessione della [fase 2](06-fase-2-porting-rust-kotlin.md#3-ordine-del-porting): il passo 2.2, **la macchina virtuale dell'Usecode senza grafica**. È il blocco 2b.

## 1. Cosa deve succedere

L'Usecode è il codice compilato degli script del gioco, in `EUSECODE.FLX`. Lo legge già la fase 1 (`Usecode`, `Opcodes`, `Disassembler`), che ne ha estratto i testi. In questa sessione lo si fa **girare**:

- una macchina virtuale in Kotlin esegue le istruzioni, come `u8engine/src/usecode` del fork;
- gli script sono **processi cooperativi**: ognuno ha la sua pila, ne gira un pezzo a ogni tick, può aspettare un altro processo e può farne partire di nuovi;
- la macchina ha la sua memoria per **stringhe e liste** (heap), i **flag globali** del gioco e le **ricerche di oggetti** dell'istruzione `loop`;
- le **funzioni native** (intrinsics: muovere un oggetto, far parlare qualcuno, aprire una porta) arrivano nel passo 2.3. Per ora sono un'interfaccia: chi chiama decide cosa rispondono. Nei test le registra e risponde 0.

**La prova**: lo stesso script del gioco, eseguito dal fork e da Pagan Rebirth, deve fare **le stesse chiamate alle funzioni native, nello stesso ordine e con gli stessi argomenti**. Si confronta su tutti gli eventi di tutte le classi, con un'impronta SHA-256, come per i suoni e la musica della fase 1.

Nella finestra non cambia niente: è lavoro sotto il cofano.

## 2. Cosa c'è nel fork

| File del fork | Righe | Cosa fa |
| --- | --- | --- |
| `usecode/stack.rs` | 126 | La pila di un processo: push e pop da 1, 2, 4 byte, variabili locali, chiamata e ritorno |
| `usecode/heap.rs` | 217 | Stringhe e liste, con un numero ciascuna: crea, copia, unisci, togli, confronta |
| `usecode/vm/memory.rs` | 74 | Puntatori a 32 bit (segmento e posizione): pila di un processo, oggetto, flag globali, stringhe |
| `usecode/vm.rs` | 245 | La macchina: processi, tick, `event_class` (quale classe risponde a un evento) |
| `usecode/vm/procs.rs` | 259 | Far partire, aspettare, finire e uccidere i processi |
| `usecode/vm/exec.rs` | 427 | L'interprete: le circa 110 istruzioni |
| `usecode/vm/messages.rs` | 151 | Cosa gli script chiedono all'interfaccia (`UiEvent`) e al gioco (`Request`) |
| `usecode/search.rs` | 150 | Le ricerche di `loop`: oggetti in un'area, sopra o sotto un oggetto, in un contenitore |
| `usecode/host.rs` (solo l'interfaccia `Host`) | circa 200 | Cosa gli script vedono del mondo: oggetti, proprietà delle shape, aree |
| `tests/vm_fuzz.rs` | 182 | Programmi a caso che non devono far cadere niente, e programmi scritti a mano controllati con `UCMachine` di ScummVM |

In tutto circa 1.850 righe di Rust. Le funzioni native (`usecode/intrinsics`, circa 1.800 righe) e `WorldHost`, che collega la macchina al mondo vero, restano per il passo 2.3.

## 3. Scelte

### 3.1 Scelte dell'assistente (facilità e velocità)

| Domanda | Scelta | Perché |
| --- | --- | --- |
| Come sono fatte le funzioni native adesso | **Un'interfaccia `Intrinsics`** con un solo metodo: numero, argomenti, contesto. Il fork restituisce 0 per quelle che non ha, e qui si fa lo stesso | Nel passo 2.3 si scrive la tabella vera senza toccare la macchina |
| Dove sta il disegno del mondo per gli script | **Un'interfaccia `Host`**, come nel fork; per ora la implementano solo i test | Il collegamento al mondo vero (`WorldHost`) ha bisogno delle funzioni native e delle collisioni |
| Byte o numeri | **La pila resta un array di byte**, come nell'originale: gli script leggono e scrivono a metà delle variabili | Lo fa il fork, lo fa ScummVM; è l'unico modo per essere uguali in tutti i casi |
| Interi senza segno | Maschere esplicite (`and 0xFFFF`) in poche funzioni di lettura e scrittura della pila | È il rischio segnato nel [documento della fase 2](06-fase-2-porting-rust-kotlin.md#4-rischi-principali): si tiene tutto in un posto |
| Il confronto con il fork | Un piccolo programma Rust **solo nel container**, che non va nel repository, fa girare gli eventi con il fork e scrive l'impronta. Nel repository finisce solo l'impronta | Come per i suoni: niente Rust sul PC del maintainer, niente dati del gioco nel repository |

### 3.2 Niente da scegliere per il maintainer

Questa sessione è un porting fedele: c'è un modo solo di fare le cose, cioè quello del fork. Se durante il lavoro salta fuori una scelta vera, la chiedo con una scheda.

## 4. Classi e risorse

| N. | Classe | Modulo | Cosa fa | Dal fork | Difficoltà |
| --- | --- | --- | --- | --- | --- |
| 1 | `UsecodeStack` | `:engine-u8` | La pila di un processo | `stack.rs` | Facile |
| 2 | `UsecodeHeap` | `:engine-u8` | Stringhe e liste | `heap.rs` | Media |
| 3 | `GlobalFlags` | `:engine-u8` | I flag globali, letti a bit | `vm/memory.rs` | Facile |
| 4 | `UiEvent`, `Request` | `:engine-u8` | Cosa gli script chiedono all'interfaccia e al gioco. Spostati al passo 2.3: li producono solo le funzioni native | `vm/messages.rs` | Facile |
| 5 | `Host`, `Intrinsics` | `:engine-u8` | Le due interfacce verso il mondo e verso le funzioni native | `host.rs`, `intrinsics/mod.rs` (solo `call`) | Facile |
| 6 | `UsecodeVm` | `:engine-u8` | Processi, tick, attese, `eventClass` | `vm.rs`, `vm/procs.rs` | Media |
| 7 | `Interpreter` | `:engine-u8` | Le istruzioni, una per una | `vm/exec.rs`, `vm/memory.rs` | Difficile |
| 8 | `ItemSearch` | `:engine-u8` | Le ricerche di `loop` | `search.rs` | Media |
| 9 | `--run-events` | `:tools-extractor` | Fa girare un evento (per esempio `look`) di tutte le classi con le funzioni native finte. Stampa quanti finiscono, quanti aspettano, quanti sbagliano, le funzioni native più chiamate e l'impronta | Nuovo | Facile |

## 5. Formati

Nessun formato nuovo. La macchina legge `original/EUSECODE.FLX` dalla cartella estratta, copiata lì nella sessione 7.

## 6. Test

| Test | Modulo | Con i file veri |
| --- | --- | --- |
| `UsecodeStack`: push e pop, locali, chiamata e ritorno, pila piena | `:engine-u8` | No |
| `UsecodeHeap`: stringhe e liste, copie, unioni, confronti, numeri mai usati | `:engine-u8` | No |
| `vm_fuzz.rs` portato: programmi a caso senza cadute, troppi processi fermati, pila piena come errore, le istruzioni controllate con ScummVM | `:engine-u8` | No |
| Processi: uno aspetta l'altro, uno finisce, quelli di un oggetto si uccidono | `:engine-u8` | No |
| **Tutti gli eventi di tutte le classi: stesse chiamate alle funzioni native del fork** (impronta SHA-256) | `:tools-extractor` | Sì |

## 7. Casi limite

- **Bytecode rotto o istruzione sconosciuta**: il processo finisce con un errore contato, la macchina va avanti, come nel fork.
- **Script che girano all'infinito**: dopo 20.000 istruzioni il processo cede il turno.
- **Troppi processi** (più di 1.024) o troppo annidati (più di 64): i nuovi si rifiutano, con un errore contato.
- **Funzione nativa sconosciuta**: restituisce 0 e si conta, come nel fork.

## 8. Blocchi

| Blocco | Cosa | Si vede |
| --- | --- | --- |
| 2b-1 | `UsecodeStack`, `UsecodeHeap`, `GlobalFlags`, `Host`, `ItemSearch`, con i loro test | Test verdi |
| 2b-2 | `UsecodeVm`, `Intrinsics`, `Interpreter`, i test di `vm_fuzz.rs` portati | Programmi scritti a mano girano come in ScummVM |
| 2b-3 | `--run-events`, il confronto con il fork sui file veri, la configurazione **prova script**, una riga in più in **prova completa**, i documenti | **Prova del maintainer**: **prova completa** |

Come al solito l'assistente scrive tutto il codice, a blocchi, con un commit e un push alla fine di ognuno, e lascia una sola prova a fine sessione.

## Blocco 2b-1: fatto

Cambiato rispetto al piano: `ItemSearch` è arrivato qui perché non dipende dalla macchina; l'interfaccia `Intrinsics`
passa al blocco 2b-2, dove si vede bene cosa le serve; `UiEvent` e `Request` passano al passo 2.3, perché li producono
solo le funzioni native.

| File | Cosa fa |
| --- | --- |
| `usecode/UsecodeStack.kt` | La pila da 4 KB di un processo: push e pop controllati, letture e scritture fuori dai limiti innocue, `call` e `ret` |
| `usecode/UsecodeHeap.kt` | Stringhe e liste con numeri a 16 bit (mai 0); le liste di stringhe sono padrone delle loro stringhe |
| `usecode/GlobalFlags.kt` | Il blocco delle globali (almeno 1.024 byte), letto a byte e a bit come `global_bits` del fork |
| `usecode/Host.kt` | Quello che la macchina vede del mondo: oggetto, TYPEFLAG grezzo, contenitore, contenuto, ricerca per zona e per superficie |
| `usecode/ItemSearch.kt` | Le ricerche di `loop`: candidati per tipo (2-6) e script di filtro come `checkLoopScript` di ScummVM |
| `data/MapItem.kt` | Nuovo campo `npc` (il numero del personaggio, dato da ITEMCACH.DAT), che gli script di ricerca leggono con `#` |
| `usecode/Usecode.kt` | Nuovo `globalsSize`, come `globals_size` del fork |

Test nuovi: 10 (pila, heap, globali, ricerche), tra cui quelli del fork portati (`overflow_and_underflow_are_errors`,
`call_and_return`, `string_lists_dedupe_and_remove_by_text`, `search_scripts_read_as_scummvm_does`).
Nel container passano tutti i 200 test dei quattro moduli, senza avvisi del compilatore.

## Blocco 2b-2: fatto

| File | Cosa fa |
| --- | --- |
| `usecode/UsecodeVm.kt` | I processi (script, nativi, a tempo), il tick con turni da 20.000 istruzioni, lo spawn che gira subito (al massimo 64 livelli), le attese, `terminate`, `killItemProcesses`, `countProcesses`, al massimo 1.024 processi, i puntatori a 32 bit (pila di un processo, oggetti, globali, stringhe), `eventClass` |
| `usecode/Interpreter.kt` | Le istruzioni da 0x00 a 0x7A come `exec.rs`, con le correzioni del fork: salti che girano su 16 bit, spostamenti con gli operandi al contrario, flag degli Antichi, variabile del `loop` a 0 alla fine |
| `usecode/Intrinsics.kt` | L'interfaccia delle funzioni native: una funzione che manca vale 0 e si conta in `missing` |
| `usecode/Usecode.kt` | Le classi si leggono una volta sola (prima ogni lettura copiava i byte dall'archivio) |
| `usecode/UsecodeStack.kt` | Nuovo `copy()` per lo spawn inline |

Test nuovi: 9 in `UsecodeVmTest`. Sono portati da `vm_fuzz.rs`: 300 programmi a caso che non fanno cadere niente, gli spawn senza
fine fermati dal limite, la pila piena che diventa un errore, lo spawn inline con `implies` e le variabili da un byte con il segno.
Il test della barra di `getSliderInput` è rifatto con una funzione nativa finta. In più ci sono la funzione nativa che manca, gli
spostamenti e una ricerca `loop` completa. Nel container passano tutti i 209 test dei quattro moduli, senza avvisi del compilatore.

## Blocco 2b-3: fatto

| File | Cosa fa |
| --- | --- |
| `usecode/EventRunner.kt` (`:engine-u8`) | Fa girare ogni evento di ogni classe su una macchina nuova, in un mondo finto con un solo oggetto, al massimo 30 tick, e scrive una traccia: ogni chiamata a una funzione nativa (processo, numero, argomenti), poi errori, processi rimasti, stringhe e liste vive, globali cambiate |
| `RunEventsCommand.kt` (`:tools-extractor`) | `--run-events [evento] [estratto]`: legge `original/EUSECODE.FLX` dalla cartella estratta, fa girare gli eventi due volte (funzioni native che rispondono 0, e che rispondono (numero + chiamate già fatte) % 3, così gli script prendono anche le altre strade), stampa il resoconto e le impronte SHA-256 delle due tracce e le confronta con quelle del fork |
| `RealScriptRunTest.kt` | Il confronto con il fork sui file veri, come test |
| `.run/prova script.run.xml` | La configurazione **prova script** (`--run-events`); le configurazioni diventano 14 |
| `MapCommand.kt` | **prova completa** ha un quarto passo, gli script, e un'undicesima riga nel riepilogo |

Il confronto: un programma Rust, solo nel container, usa il fork con le funzioni native cambiate in modo da registrare le
chiamate e rispondere come sopra, e scrive la stessa traccia. Le due impronte sono nel codice (`FORK_TRACES_SHA256`).

Risultato nel container, sull'EUSECODE.FLX della 2.12 inglese:

- 923 eventi girati in tutto; con le risposte a 0 ne finiscono 768 e 155 sono ancora in corso dopo 30 tick; con le risposte varie ne finiscono 819 e 104 sono ancora in corso; nessuno finisce con un errore;
- **le due tracce sono identiche a quelle del fork**, nelle stesse chiamate, nello stesso ordine e con gli stessi argomenti;
- per controllare che il confronto si accorga degli sbagli ho cambiato apposta il resto della divisione a 16 bit: l'impronta è cambiata subito. Poi ho rimesso il codice com'era;
- **prova completa** dà 11 righe `[OK]` su 11; i test sono 211 (141 in `engine-u8`, 53 in `content-pack`, 15 in `tools-extractor`, 2 in `shared-ui`), senza avvisi del compilatore.

Le funzioni native più chiamate (rispondono 0 fino al passo 2.3) sono 0x031, 0x0D2, 0x049 e 0x0CB: saranno le prime da
scrivere nel passo 2.3.

## Fine della sessione 8

La prova del maintainer sul PC:

1. Nella cartella del progetto: `git fetch` e `git reset --hard origin/main`, poi **Sync Gradle** in Android Studio.
2. Lanciare **prova completa**: tutte le 11 righe del riepilogo devono essere `[OK]`, compresa l'ultima, "Script: 923 eventi, 0 con errori, stesse chiamate del fork".
3. Se si vuole guardare solo gli script: **prova script** stampa il resoconto, le funzioni native più chiamate e le due impronte.
