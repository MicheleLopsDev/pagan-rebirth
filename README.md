# Pagan Rebirth

Porting open source in Kotlin del motore di **Ultima VIII: Pagan** (Origin Systems, 1994), per giocare con i propri file originali prima su PC e poi su Android, con una buona giocabilità, prestazioni fluide e la traduzione in italiano.

*An open source Kotlin port of an Ultima VIII: Pagan engine, to play your own copy of the original game on PC and later on Android, with an Italian translation. No game files included.*

> **Stato del progetto:** la fase 1 (estrazione delle risorse) è finita; la fase 2 (il motore in Kotlin) è in corso: la partita nuova comincia in una finestra del PC, con scene, musica e suoni.
> A che punto siamo: [Stato del progetto](docs/00-stato.md). La documentazione completa è nella cartella [`docs/`](docs/README.md).

---

## Cos'è

Ultima VIII non è un programma che si può "tradurre" da solo: il mondo, i personaggi, i dialoghi e le missioni sono **dati e script** (shape, mappe, animazioni, suoni e il bytecode *Usecode*) letti dal programma originale `U8.EXE`.

Pagan Rebirth parte dal fork [open-ultima8-italian](https://github.com/MicheleLopsDev/open-ultima8-italian), un motore nuovo scritto in **Rust** che fa già girare quasi tutto il gioco con i dati originali, e lo porta in **Kotlin**, con l'approccio degli altri progetti *Rebirth*:

- **nessuna emulazione** del PC o di MS-DOS: si reimplementa il motore, non il processore;
- **mondo, script, grafica e suoni sono quelli originali**, presi dai file del giocatore e mai modificati;
- **le risorse si estraggono una volta** in formati semplici da leggere in Kotlin (PNG, WAV, MIDI, JSON, testo UTF-8), sul computer o sul telefono di chi gioca;
- **traduzione in italiano**, con pacchetti amatoriali separati dall'app: i testi del gioco si traducono dentro il motore, per indirizzo, come in [AGI Rebirth](https://github.com/MicheleLopsDev/agi-rebirth) e [Z-Machine Rebirth](https://github.com/MicheleLopsDev/zmachine-rebirth);
- **salvataggi compatibili** con il formato originale, come nel fork in Rust;
- **prima il PC, poi Android**, con comandi pensati per il telefono.

## Le fasi

| Fase | Cosa | Documento |
| --- | --- | --- |
| 1 | **Estrazione delle risorse**: tutti i file originali di Pagan trasformati in formati nativi o semplici da leggere in Kotlin, con un catalogo e le impronte SHA-256 | [Fase 1: estrazione delle risorse](docs/05-fase-1-estrazione-risorse.md) |
| 2 | **Porting del motore** da Rust a Kotlin, crate per crate, verificato con i test del fork | [Fase 2: porting da Rust a Kotlin](docs/06-fase-2-porting-rust-kotlin.md) |
| 3 | Traduzione italiana dentro il motore e pacchetti da scaricare | Da scrivere |
| 4 | Android: cartella del gioco, comandi touch, prestazioni sul telefono | Da scrivere |
| 5 | Rifiniture e versioni di prova su GitHub | Da scrivere |

Ogni fase parte da un documento di analisi; il codice arriva dopo. Prima delle fasi c'è la [valutazione di fattibilità](docs/04-fattibilita-tutto-kotlin.md): **tutto si può fare in Kotlin**, senza codice nativo.

## Cosa NON contiene

Questo progetto **non include nessun file del gioco**: né shape, né mappe, né script, né suoni, né musica, né filmati, né `U8.EXE`. Contiene solo il codice del motore, scritto o portato da codice libero, gli strumenti e i documenti. Anche le risorse estratte nella fase 1 restano sul dispositivo di chi gioca e non vanno mai nel repository.

Per giocare devi procurarti il gioco originale e indicare all'app la cartella con i suoi file **già scompattati o installati**: le cartelle `STATIC`, `USECODE`, `SOUND`, `SAVEGAME` e il file `U8.EXE`, da cui si legge la tabella delle armi. La versione GOG è già così. Se hai il CD, prima scompatta con [7-Zip](https://www.7-zip.org/) l'archivio `ULTIMA8.001` della tua lingua e poi, nella stessa cartella, `U8SPEECH.001` per il parlato.

"Ultima" è un marchio di Electronic Arts. "Ultima VIII: Pagan" è stato creato da Origin Systems. Pagan Rebirth è un progetto amatoriale indipendente, non affiliato né approvato da Electronic Arts. Dettagli in [Licenze e marchi](docs/03-licenze-e-marchi.md) e in [NOTICE](NOTICE.md).

> **Esclusione di responsabilità.** Pagan Rebirth non distribuisce file del gioco e non si assume alcuna responsabilità sui file che ti procuri, né sulla loro provenienza, liceità o sicurezza. Il controllo SHA-256 serve solo a garantire che il motore e le traduzioni lavorino sulla versione attesa: non è una garanzia legale né un controllo antivirus.

## Dove trovare il gioco originale

Il modo consigliato è comprare la versione commerciale: **Ultima 8 Gold Edition** si trova su [GOG](https://www.gog.com/en/game/ultima_8_gold_edition), con la versione MS-DOS originale. Va bene anche il CD originale.

## Giochi supportati

| Gioco | Versione | Lingue |
| --- | --- | --- |
| Ultima VIII: Pagan, versione 2.12 (con la [patch ufficiale](docs/09-la-patch-2-12.md)) | CD in tre lingue del maintainer, file del 18 novembre 1995 ([impronte](docs/08-la-copia-del-maintainer.md#6-impronte-sha-256)); poi GOG | Inglese; italiano in programma |

## Piattaforme

| Piattaforma | Stato |
| --- | --- |
| Windows a 64 bit | Prima piattaforma, in programma |
| Android | Dopo il PC, in programma |
| macOS, Linux | Non previsti come prodotto; si potranno avviare dal sorgente |

## Tecnologie previste

- **Kotlin Multiplatform**, con il motore in un modulo di Kotlin puro
- **Compose Multiplatform** per l'interfaccia (Jetpack Compose su Android, Compose Desktop su PC)
- **Gradle Kotlin DSL** e *version catalog* (`gradle/libs.versions.toml`), con le stesse versioni degli altri progetti Rebirth, aggiornate all'inizio della fase 2
- Progetto pensato per **Android Studio**
- **Codice semplice e massima compatibilità**: poche dipendenze, meccanismi standard quando bastano

## Struttura prevista

Gli stessi moduli degli altri progetti Rebirth:

| Modulo | Ruolo |
| --- | --- |
| `:engine-u8` | Motore in Kotlin puro: formati, mondo, regole, macchina virtuale Usecode, disegno isometrico in un framebuffer |
| `:content-pack` | Riconoscimento della copia del gioco, catalogo delle risorse estratte, pacchetti di traduzione |
| `:shared-ui` | Interfaccia Compose comune: schermata di gioco, finestre (*gump*), impostazioni |
| `:desktop` | App per PC |
| `:app` | App Android |
| `:tools-extractor` | Strumenti per il PC: verifica dei file, estrazione delle risorse, testi da tradurre, pacchetti |

Dettagli in [Fase 2: porting da Rust a Kotlin](docs/06-fase-2-porting-rust-kotlin.md).

## Aprire il progetto

1. Clona il repository.
2. In Android Studio scegli **File > Open** e seleziona la cartella del progetto.
3. Attendi la sincronizzazione di Gradle (serve JDK 17 o superiore; quello incluso in Android Studio va bene).
4. Per i test con i file veri del gioco, aggiungi a `local.properties` (che non va su git) la cartella del gioco, per esempio:
   `u8.game.dir=C:/PERSONALE/Ultima VIII - Pagan (1997) (M3) (DOS)/ENGLISH`

In alto a destra ci sono ventuno configurazioni pronte: **prova completa** (tutti i test, poi l'estrazione di tutto come **estrai tutto**, il disegno della mappa 3, il foglio di traduzione, la prova degli script, quella del mondo, quella dell'inizio della partita, quella dell'Avatar, quella dei salvataggi, quella dei viaggi, quella degli oggetti e quella del combattimento, con un riepilogo finale: è la prova da fare a fine sessione), **finestra** (apre il mondo del gioco dalla cartella estratta; alla partita nuova parte il filmato iniziale e il libro chiede il nome dell'Avatar, poi nella mappa 3 parte la scena iniziale, con Devon, con musica, effetti e voci; finita la scena l'Avatar si guida con il tasto destro del mouse tenuto (vicino al personaggio passi cauti, lontano corre) o con frecce e WASD (Maiuscolo per correre), Spazio o tutti e due i tasti del mouse per saltare, C (o doppio clic destro sull'Avatar) per estrarre o riporre l'arma (in guardia il puntatore diventa rosso e l'arma si vede in mano all'Avatar; doppio clic sinistro o F colpisce, sinistro tenuto o Ctrl para, doppio clic destro o G calcia), Esc per il menu del gioco (Filmato iniziale e Titoli di coda si saltano con un tasto o un clic; Opzioni, anche con F1, si tengono in `games/u8/opzioni.txt`; nella scheda Gioco la Lingua sceglie tra italiano, preso dal foglio `games/u8/traduzione.csv`, e inglese, che si vede anche dove manca la traduzione), J per il diario (Scrivi salva in `games/u8/salvataggi/`, Leggi nel libro carica), F7 e F8 per salvare e ricaricare al volo, I per lo zaino, Z per la paperdoll, K, B e R per usare portachiavi, sacco a pelo e oggetto del richiamo, Backspace per chiudere pagine e finestre, e Alt-X per uscire; con un pad lo stick sinistro e la croce camminano, lo stick destro muove il puntatore, A e RT fanno i tasti del mouse, X usa, LT salta, B chiude, Y zaino, LB paperdoll, RB l'arma, Start menu, Back diario (tutto nella scheda Tasti delle Opzioni); quando uno script chiede di scegliere qualcosa compare il mirino (clic sceglie, Esc o tasto destro rinuncia); se l'Avatar muore compaiono la lapide e poi il menu, da cui si carica una partita; trascinare con il mouse per guardare in giro (nelle altre mappe anche frecce e WASD), rotella o + e - per lo zoom, PagSu e PagGiù per guardare le altre mappe com'è adesso la partita, a gioco fermo (Home o Esc tornano all'Avatar; quando l'Avatar cambia mappa la vista va con lui), T per i tetti; un clic guarda una cosa, un doppio clic la usa (un doppio clic su un contenitore o sull'Avatar apre la sua finestra con la grafica del gioco: dentro, clic guarda e doppio clic usa; doppio clic sulla cornice la richiude; le finestre si spostano trascinandole dalla cornice; le cose si trascinano con il tasto sinistro tra mappa, finestre e figura dell'Avatar, e se non si può un avviso in alto dice perché; lasciando un mucchio una barra chiede quanti portarne (bottoni, cursore o frecce, Invio o OK per prendere, Esc per lasciare stare); il bottone sotto i numeri della paperdoll mostra l'indicatore di vita e mana, che con un doppio clic riapre la paperdoll), le risposte ai dialoghi si scelgono con il mouse o con i tasti da 1 a 9), **estrai tutto** (riconosce la copia, estrae grafica, mondo, testi, audio, filmati e armi in `games/u8/estratto/` e scrive `catalog.json` con l'elenco dei file e le loro impronte), **test** (tutti i test), **verifica** (riconosce la copia di `u8.game.dir`), **estrai grafica** (scrive palette, shape, finestre, puntatori e caratteri in PNG e JSON in `games/u8/estratto/`), **estrai mondo** (mappe, glob, animazioni e armi in mano in JSON, nella stessa cartella), **disegna mappa** (la mappa 3 intera in `games/u8/map-003.png`), **conta testi** (quanti testi ci sono da tradurre, per tipo e per personaggio), **esporta foglio** (il foglio di traduzione `games/u8/traduzione.csv`, che si apre con LibreOffice o Excel), **controlla foglio** (quanto è tradotto, errori e avvisi), **estrai audio** (effetti e parlato in WAV, musica in MIDI), **prova script** (fa girare tutti gli script del gioco con le funzioni native finte e controlla che facciano le stesse chiamate del fork), **prova mondo** (fa "guarda" e "usa" su tutte le cose intorno all'Avatar nella mappa 3 con le funzioni native vere e controlla che succeda quello che succede nel fork), **prova inizio** (fa girare i primi 30 secondi della partita nuova e controlla che vadano come nel fork), **prova avatar** (guida l'Avatar con comandi fissi nella mappa 3, camminando, correndo, saltando, arrampicandosi e cadendo, e controlla che si muova come nel fork), **prova salvataggi** (salva nel formato dell'originale dopo l'inizio della partita e dopo la prova dell'Avatar, controlla che i salvataggi siano uguali a quelli del fork e li rilegge), **prova viaggi** (allo scoccare delle 10 tutte le persone fanno il loro orario, anche sulle altre mappe, e l'Avatar va e torna con i teletrasporti; controlla che traccia e salvataggio finale siano uguali a quelli del fork), **prova oggetti** (prende, mette nello zaino e in un baule, indossa, divide e riunisce un mucchio e lancia le cose vicino all'Avatar nella casa di Devon; controlla che traccia e salvataggio finale siano uguali a quelli del fork), **prova combattimento** (l'Avatar colpisce una persona messa accanto a lui, un uovo fa nascere un mostro, l'Avatar ha fame e mangia, poi un barile esplode, parte una palla di fuoco e l'Avatar lancia Grant Peace; controlla che traccia, salvataggio finale e file accanto siano uguali a quelli del fork) ed **estrattore** (lo strumento da riga di comando, che senza argomenti stampa l'uso). Dal terminale: `.\gradlew.bat build` e `.\gradlew.bat :tools-extractor:run --args="--verify"`; al posto di `--verify` si possono usare `--hashes`, `--flex STATIC/U8SHAPES.FLX`, `--extract`, `--extract-only graphics`, `--extract-only world`, `--extract-only usecode`, `--extract-only audio`, `--extract-only films`, `--extract-only weapons`, `--strings`, `--export-csv`, `--import-csv`, `--map 3`, `--run-events`, `--run-world`, `--run-opening`, `--run-avatar`, `--save-check`, `--run-travel`, `--run-items`, `--run-combat` e `--full-check`. Una cartella diversa da `u8.game.dir` si passa tra virgolette: `--args="--verify 'D:/giochi/u8'"`.

## Documentazione

| Documento | Contenuto |
| --- | --- |
| [Stato del progetto](docs/00-stato.md) | A che punto siamo, prossimi passi, decisioni aperte |
| [Decisioni](docs/01-decisioni.md) | Le scelte già prese e quelle ancora aperte |
| [Stile del codice](docs/02-stile-del-codice.md) | Come scriviamo il codice e i commenti |
| [Licenze e marchi](docs/03-licenze-e-marchi.md) | Cosa è libero, cosa no, e cosa ne consegue |
| [Fattibilità: tutto in Kotlin?](docs/04-fattibilita-tutto-kotlin.md) | Cosa si porta, cosa si riscrive, le tre parti senza equivalente pronto |
| [Fase 1: estrazione delle risorse](docs/05-fase-1-estrazione-risorse.md) | Ogni file originale, il formato di arrivo, il catalogo, la verifica |
| [Fase 2: porting da Rust a Kotlin](docs/06-fase-2-porting-rust-kotlin.md) | Dai crate Rust ai moduli Kotlin, ordine, rischi, verifica |
| [Analisi dei formati originali](docs/07-analisi-dei-formati.md) | Com'è fatto ogni file del gioco e il formato di uscita leggibile in Kotlin |
| [La copia del maintainer](docs/08-la-copia-del-maintainer.md) | Il CD, gli archivi ARJ, le impronte SHA-256 |
| [La patch ufficiale 2.12](docs/09-la-patch-2-12.md) | Le 14 modifiche della patch, nei dati e nel motore |
| [Stima dei tempi](docs/10-stima-dei-tempi.md) | Giorni per fase, misurati sui progetti precedenti |
| [Sessione 1](docs/11-sessione-1-scheletro-e-flex.md) | Scheletro, riconoscimento della 2.12 e archivi Flex |

## Contribuire

Il codice vuole essere **un esempio per chi inizia a programmare in Kotlin**: semplice da seguire, con poche astrazioni e pochi commenti, solo dove spiegano un perché o segnalano qualcosa che merita attenzione. Vedi [Stile del codice](docs/02-stile-del-codice.md).

Le proposte sono benvenute tramite *issue*. Prima di proporre codice, leggi [Decisioni](docs/01-decisioni.md).

Il progetto è portato avanti da una sola persona, a costo zero: ogni risorsa (icone, suoni, caratteri) deve essere gratuita e libera.

## Licenza

**GPL-3.0-or-later**, come il fork in Rust da cui deriva, ScummVM e gli altri progetti Rebirth. Vedi [LICENSE](LICENSE), [NOTICE](NOTICE.md) e [Licenze e marchi](docs/03-licenze-e-marchi.md).

## Ringraziamenti

- Origin Systems, per aver creato Ultima VIII: Pagan.
- **fswolf** e i collaboratori di **Open Ultima8**, il motore in Rust da cui parte il fork [open-ultima8-italian](https://github.com/MicheleLopsDev/open-ultima8-italian) e quindi questo porting.
- I progetti **Pentagram** e **ScummVM**, che hanno documentato i formati dei file e il motore originale.
