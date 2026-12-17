# Sessione 16: l'italiano nel gioco (fase 3)

*Scritto il 17 dicembre 2026.* Il maintainer ha chiesto di mettere la traduzione nel gioco prima della partita lunga di prova, che diventa la sessione 17. È la prima sessione della **fase 3**. La traduzione c'è già: i 6.046 testi del foglio `games/u8/traduzione.csv` sono tutti tradotti dal 13 dicembre ([sessione 4](14-sessione-4-usecode-e-testi.md), memoria del progetto). Manca il motore che la usa.

Richieste del maintainer (17 dicembre): **si sceglie la lingua**, e **dove manca la traduzione si usa l'inglese**.

## 1. Cosa deve succedere

Alla fine della sessione, nella **finestra**:

- con il foglio tradotto in `games/u8/`, il gioco parla **italiano**: frasi, domande e risposte, nomi delle cose, libri, pergamene, lapidi e targhe;
- nelle **Opzioni** c'è la voce **Lingua** (Italiano o English). Si tiene in `games/u8/opzioni.txt`. Senza il foglio c'è solo English;
- un testo **senza traduzione** (cella vuota, o un testo che il foglio non ha) resta **in inglese**, pezzo per pezzo: un dialogo tradotto a metà si legge lo stesso;
- i **sottotitoli del filmato iniziale** e i pochi testi del gioco che non stanno negli script (la domanda del nome, "The Beginning...", la lapide della morte) sono anch'essi nel foglio e si traducono;
- le **voci registrate** (Titani, Guardiano) continuano a partire: si riconoscono dal testo inglese;
- gli **script fanno esattamente quello che facevano**: tutte le prove di confronto con il fork restano uguali.

Resta fuori:

- **titoli di coda e citazioni** restano in inglese (sono nomi e firme; neanche le edizioni tedesca e francese li traducevano);
- il **parlato** resta in inglese (i sottotitoli che lo accompagnano no);
- il **telefono** (fase 4).

## 2. Come si fa: la scelta tecnica

Il testo negli script è scritto dentro il codice (l'istruzione 0x0D mette una stringa sulla pila). Gli script poi **uniscono pezzi** (`"5"` più `" coins."`) e **confrontano stringhe** (la risposta scelta contro `"Goodbye. "`, togliere una risposta dall'elenco). Ci sono tre modi:

| Modo | Pro | Contro |
| --- | --- | --- |
| A. Tradurre solo quello che si mostra (frase intera) | Gli script non cambiano | Le frasi fatte di pezzi non si trovano nel foglio: "5 monete" non c'è, c'è " coins." |
| B. Tradurre la stringa quando lo script la mette sulla pila | I pezzi si traducono uno per uno | **94 testi inglesi diversi hanno la stessa traduzione** ("Goodbye." e "Farewell." diventano tutti e due "Addio."): i confronti degli script possono sbagliare; le tracce non sono più quelle del fork |
| **C. Ogni stringa ha due lati**: quello inglese, che usano gli script, e quello da mostrare | I pezzi si traducono uno per uno e si uniscono anche nel lato mostrato; gli script confrontano l'inglese, quindi fanno quello che facevano; le tracce restano uguali al fork; l'inglese c'è sempre per le voci registrate e come ripiego | Un po' più di lavoro nella memoria delle stringhe (una seconda mappa) |

**Scelta dell'assistente: C**, perché è la più affidabile (scopo: facilità e velocità, nessuna differenza di comportamento). In pratica:

- `UsecodeHeap` tiene accanto a ogni stringa il suo **testo da mostrare** (solo se c'è una lingua diversa dall'inglese). Unire due stringhe unisce anche i due testi da mostrare; copiare copia tutti e due; confronti, elenchi e tracce usano solo l'inglese.
- L'istruzione 0x0D chiede la traduzione a una **tabella** (`Translation`): prima per indirizzo esatto (classe e posizione, le eccezioni del foglio), poi per testo inglese; se non c'è, il testo da mostrare è l'inglese.
- Le frasi, le domande e le letture che vanno al giocatore (`UiEvent.Bark`, `Ask`, `Read`) portano il testo da mostrare, e la frase porta anche l'inglese per le voci registrate. Quando il giocatore sceglie una risposta, lo script riceve la stringa con tutti e due i lati, come se l'avesse scritta lui.
- Le stringhe fatte dalle funzioni native (numeri, il nome dell'Avatar) sono uguali nei due lati.

Il foglio si legge **all'avvio dalla finestra**, direttamente da `games/u8/traduzione.csv`: niente passo in più, e una correzione nel foglio si vede alla prossima apertura. Il foglio non entra mai nel repository (contiene il testo del gioco).

## 3. Scelte

### 3.1 Scelte dell'assistente

- **Modo C** del punto 2.
- **Il foglio letto direttamente** dalla finestra; la lingua si sceglie nelle Opzioni e si applica alla prossima partita caricata (le frasi già sullo schermo restano come sono).
- **Titoli di coda e citazioni in inglese** (punto 1).
- **I testi fuori dagli script** (sottotitoli dell'introduzione, domanda del nome, "The Beginning...", lapide della morte) diventano righe nuove del foglio, con tipo `filmato` o `motore`, scritte da `--export-csv` (che tiene le traduzioni già fatte). Li traduce l'assistente, con le regole della traduzione (lettere del carattere CP437, niente maiuscole accentate).
- **Il limite noto del plurale** ("monete d'ossidiana" con il pezzo "s" tradotto ".") resta com'è: si sistema giocando, se dà fastidio.

### 3.2 Da scegliere per il maintainer

**3.2.1 Lapidi e targhe senza lettere accentate.** I caratteri delle lapidi (11) e delle targhe (10) non hanno à, è, é, ì, ò, ù.

| Opzione | Pro | Contro |
| --- | --- | --- |
| **A. L'accento diventa apostrofo** (è → e', à → a'), solo in quei due caratteri | Semplice; è come si scrive in maiuscolo sulle lapidi vere | Si vede l'apostrofo |
| B. Disegnare le lettere che mancano (la lettera senza accento più l'accento copiato da un altro carattere) | Si vede la lettera giusta | Più lavoro, e il disegno può venire diverso dal resto |

**Consigliata: A.**

**3.2.2 Le scritte disegnate nelle immagini del menu.** Le voci del libro del menu, del diario e della domanda per uscire sono **immagini dell'originale con le parole in inglese** (l'originale ha fotogrammi per inglese, tedesco e francese, non per l'italiano).

| Opzione | Pro | Contro |
| --- | --- | --- |
| **A. Restano in inglese** per ora | Nessun lavoro; il menu è piccolo e si capisce | Un pezzo d'inglese in un gioco italiano |
| B. Si scrivono le voci in italiano con i caratteri del gioco sopra l'immagine pulita | Tutto in italiano | Bisogna togliere le parole dalle immagini e rifare l'impaginazione |

**Consigliata: A** adesso, B eventualmente dopo la partita lunga.

**Scelte del maintainer (17 dicembre 2026): A per tutte e due**, perché si fa sempre la cosa più semplice a meno di vantaggi evidenti.

## 4. Classi e risorse

| # | Classe o file | Modulo | Cosa fa | Nuovo o cambiato |
| --- | --- | --- | --- | --- |
| 1 | `text/Translation.kt` | `:content-pack` | La tabella dal foglio: per indirizzo, poi per testo inglese; vuota = inglese | Nuovo |
| 2 | `text/TranslationSheet.kt`, `SheetCommand.kt` | `:content-pack`, `:tools-extractor` | Le righe `filmato` e `motore` nel foglio | Cambiati |
| 3 | `usecode/UsecodeHeap.kt`, `Interpreter.kt` | `:engine-u8` | Il lato da mostrare delle stringhe; 0x0D chiede la traduzione | Cambiati |
| 4 | `usecode/Messages.kt` e le funzioni native che fanno `Bark`, `Ask`, `Read` | `:engine-u8` | Il testo da mostrare; l'inglese per le voci | Cambiati |
| 5 | `GameOptions`, `OptionsPanel` | `:shared-ui` | La voce Lingua | Cambiati |
| 6 | `WorldView`, `ScriptOverlay`, `FilmPlayer`, `MenuBook`, `GameSession` | `:shared-ui` | Lingua alla partita, accenti di lapidi e targhe, sottotitoli e testi del motore tradotti | Cambiati |
| 7 | `GameAudio` | `:shared-ui` | Le voci registrate dal testo inglese | Cambiato |

## 5. Formati

Nessun formato nuovo: il foglio è quello della sessione 4, con qualche riga in più (tipo `filmato` e `motore`). `opzioni.txt` ha una chiave in più, `lingua` (`it` o `en`).

## 6. Test

| Test | Modulo | Gioco vero |
| --- | --- | --- |
| `TranslationTest`: per indirizzo prima che per testo; cella vuota = inglese; testo sconosciuto = inglese | `:content-pack` | No |
| `UsecodeHeapTest`: unire e copiare tengono i due lati; i confronti usano l'inglese | `:engine-u8` | No |
| Tutte le prove di confronto (script, mondo, inizio, Avatar, salvataggi, viaggi, oggetti, combattimento) **uguali al fork anche con la traduzione accesa** | `:tools-extractor` | Sì |
| `ItalianTest`: la scena di Devon in italiano, la risposta "Addio." chiude il dialogo, un pezzo senza traduzione resta inglese, la lapide con l'apostrofo | `:shared-ui` | Sì (con il foglio tradotto) |

Il foglio tradotto non è nel repository: i test che lo usano lo cercano in `games/u8/traduzione.csv` e senza non fanno niente, come quelli che usano il gioco.

## 7. Casi limite

- **Il foglio con un errore** (colonne sbagliate, file rovinato): un avviso in alto e il gioco in inglese, mai un errore.
- **Una traduzione con una lettera che il carattere non ha**: si mostra la lettera senza accento (il controllo del foglio lo segnala già).
- **Cambiare lingua con una partita aperta**: vale dalla prossima partita caricata o cominciata (le stringhe già nella memoria degli script restano come sono).
- **Due testi inglesi con la stessa traduzione** (94): nessun problema, gli script confrontano l'inglese.
- **Una risposta lunga** che non entra: si va a capo come oggi; si controlla giocando.

## 8. Blocchi

| Blocco | Cosa si fa | Cosa si vede alla fine |
| --- | --- | --- |
| 3a-1 | `Translation` dal foglio; righe `filmato` e `motore` nel foglio, tradotte | Nei test: la tabella trova le traduzioni e ricade sull'inglese |
| 3a-2 | Le stringhe con due lati negli script; `Bark`, `Ask`, `Read` con il testo da mostrare | Nei test: la scena di Devon in italiano; tutte le prove uguali al fork |
| 3a-3 | Nella finestra: Lingua nelle Opzioni, accenti di lapidi e targhe, sottotitoli e testi del motore, voci dal testo inglese | **Prova del maintainer**: la finestra in italiano |

Se un blocco viene grosso si divide in due pezzi (a e b).

## Blocco 3a-1: fatto

- `engine/usecode/Translator`: l'interfaccia che gli script useranno nel blocco 3a-2 (classe, posizione, testo inglese → testo da mostrare o null).
- `content/text/Translation`: la tabella dal foglio, per indirizzo e poi per testo; cella vuota o testo sconosciuto = nessuna traduzione (si mostra l'inglese). `Translation.ENGLISH` è la tabella vuota.
- `content/text/EngineTexts`: i testi fuori dagli script (domanda del nome, "The Beginning...", lapide, gli 11 avvisi quando una cosa non si sposta).
- `--export-csv` aggiunge in fondo al foglio i **5 sottotitoli** dell'introduzione (tipo `filmato`; gli 8 contati nella sessione 6 erano 5 testi diversi) e i **14 testi del motore** (tipo `motore`), e li tiene riesportando; `--import-csv` li riconosce. Il foglio ha ora 6.065 righe.
- L'assistente ha tradotto le 19 righe nuove (lotto 041 in `traduzione-u8/`), con le regole di sempre. Il foglio completo è in `/mnt/project-files/traduzione-u8/traduzione.csv`; quello sul PC si aggiorna a fine sessione.
- **Test**: due test nuovi in `TranslationSheetTest` (righe fuori dagli script; indirizzo, testo, inglese); `RealSheetTest` conta le righe nuove. 399 test, prova completa 18 `[OK]`.

## Blocco 3a-2: fatto

- `UsecodeHeap`: accanto a ogni stringa il testo da mostrare, se diverso (`newString(s, show)`, `shownString`, `shownList`); unire e copiare lo portano con sé, liberare lo toglie; confronti, elenchi e tracce usano solo l'inglese.
- `UsecodeVm.translator`: l'istruzione 0x0D chiede la traduzione per classe e posizione; il libro della Resurrezione (il testo preso da un'altra classe) pure.
- `UiEvent.Bark`, `Ask`, `Read` hanno il campo `shown` (il testo da mostrare; per le domande le risposte da mostrare). `text` e `options` restano l'inglese: le tracce non cambiano e le voci registrate si trovano. `vm.answer(pid, options, scelta, shown)` restituisce allo script la risposta inglese con il suo testo da mostrare.
- Le prove di confronto (`--run-events`, `--run-world`, `--run-opening`, `--run-avatar`, `--save-check`, `--run-travel`, `--run-items`, `--run-combat`) girano **con la traduzione accesa** quando c'è il foglio tradotto (`sheetTranslation()`): la prova completa resta di 18 `[OK]`, tutte uguali al fork.
- **Test**: `UsecodeHeapTest` (due lati, inglesi diversi con la stessa traduzione restano diversi per gli script), `RealItalianTest` (la scena di Devon: frase e risposte da mostrare in italiano, la risposta torna in inglese, nessun errore). 401 test.

## Blocco 3a-3: fatto

- **Lingua nelle Opzioni** (scheda Gioco): *Italiano* o *Inglese*, tenuta in `games/u8/opzioni.txt` con la chiave `lingua` (`it` o `en`). Se il foglio tradotto non c'è, la finestra mostra l'inglese anche con *Italiano*.
- La finestra legge il foglio da `games/u8/traduzione.csv` (accanto a `opzioni.txt`) e lo dà agli script: frasi sopra le teste, domande e risposte, libri, pergamene, lapidi e targhe usano il testo da mostrare. Una cella vuota mostra l'inglese.
- Le **voci registrate** si trovano sempre dal testo inglese, quindi i dialoghi parlati restano in inglese con i sottotitoli in italiano.
- **Lapidi e targhe**: le lettere accentate diventano apostrofo (è → e'), come nella scelta 3.2.1 A del maintainer (`foldAccents`).
- **Testi del motore** tradotti: la domanda del nome, "The Beginning..." del primo salvataggio, la scritta della lapide e gli avvisi quando una cosa non si sposta. Anche i **sottotitoli del filmato iniziale**.
- Le scritte nelle **immagini del menu** restano in inglese (scelta 3.2.2 A del maintainer). Titoli di coda e citazioni restano in inglese.
- **Test**: `ItalianTest` (le risposte di Devon da mostrare in italiano e, con *Inglese*, in inglese; testi del motore tradotti e lingua tenuta nelle opzioni; apostrofi di lapidi e targhe). 404 test, prova completa 18 `[OK]`.

## Fine della sessione 16

La sessione 16 è finita nel codice. La prova del maintainer:

1. Il **foglio tradotto** (6.065 righe, tutte tradotte) è già stato copiato dall'assistente in `C:\PERSONALE\pagan-rebirth\games\u8\traduzione.csv` al posto di quello vecchio (6.046 righe, tutte uguali nel nuovo); la copia del vecchio è nei file del progetto in `traduzione-u8/backup/`.
2. Allineare il repository (`git fetch` e `git reset --hard origin/main`) e lanciare **prova completa**: 404 test e 18 `[OK]`.
3. Lanciare **finestra** con una partita nuova: i sottotitoli del filmato e la domanda del nome sono in italiano; nella scena di Devon frasi e risposte sono in italiano, la voce resta inglese.
4. Esc → Opzioni → Gioco → **Lingua**: passare a *Inglese* e parlare con qualcuno (doppio clic): i testi tornano inglesi; ripassare a *Italiano*.
5. Facoltativo: guardare una lapide o una targa (gli accenti diventano apostrofi) e leggere un libro.

Se manca il foglio, o una riga non è tradotta, si vede l'inglese.
