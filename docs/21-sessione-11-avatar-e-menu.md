# Sessione 11: l'Avatar che si muove e il menu

*Scritto il 16 dicembre 2026.* Quinta sessione della [fase 2](06-fase-2-porting-rust-kotlin.md#3-ordine-del-porting): è il blocco 2e. Parte da quello che ha fatto la [sessione 10](20-sessione-10-mondo-che-si-muove.md): nella finestra la partita nuova comincia come nel gioco, Devon parla, il fuoco brucia e si sente la musica, ma l'Avatar resta fermo e non c'è nessun menu. Il maintainer ha provato la finestra il 16 dicembre e ha scelto di fare **insieme** l'Avatar e il menu.

Per farlo la sessione prende pezzi di tre passi della fase 2: il 2.4 (l'Avatar, la gravità), un pezzo del 2.5 (le camminate chieste dagli script, che partono appena l'Avatar si sposta e passa vicino alle uova) e un pezzo del 2.6 (il menu del libro, il diario per salvare e caricare).

## 1. Cosa deve succedere

Alla fine della sessione, nella **finestra**:

- l'**Avatar si muove** come nel gioco: cammina, corre, fa passi cauti, si gira, si ferma, con le animazioni di ANIM.DAT e i passi che si sentono;
- **salta** (sul posto, in avanti, sopra le cose, verso il puntatore), si **arrampica** su quello che è abbastanza basso, sbatte contro i muri, **cade** dai bordi e, se cade da troppo in alto, si fa male;
- la **telecamera** lo segue mentre si muove;
- le **uova** partono quando ci passa vicino, e se uno script fa camminare un personaggio, quel personaggio **cammina davvero** fino al punto (con il cercapercorsi dell'originale) invece di "arrivare subito";
- con **Esc** si apre il **menu** del gioco, il libro con le sue voci disegnate con la grafica originale;
- dal menu (o con **J**) si apre il **diario**: si **salva** la partita in una delle pagine e si **carica** una partita salvata, anche se è su un'altra mappa;
- dal menu si **esce** dal gioco, con la domanda "sei sicuro?" dell'originale (anche con **Alt-X**).

Restano fuori, per le prossime sessioni:

- il **combattimento** (posa di guardia, colpi, calci, parate) e le armi disegnate sopra l'Avatar;
- gli **orari** dei personaggi (dove va ognuno a ogni ora) e il **girovagare**: la città comincia a vivere nella sessione 12;
- i **cambi di mappa** dalle uova di teletrasporto e dalle porte tra le mappe: si segnalano e basta, come adesso (caricare una partita su un'altra mappa invece funziona);
- **inventario**, zaino, portachiavi, paperdoll, libri da leggere a pagina intera;
- le voci del menu **Filmato iniziale**, **Opzioni** e **Titoli di coda** (vedi la scelta 3.3.2).

## 2. Cosa c'è nel fork

| File del fork | Righe | Cosa fa | Cosa si porta |
| --- | --- | --- | --- |
| `avatar.rs` | 743 | Il giocatore guida l'Avatar (WORLD.C, ANIM.C): camminare, correre, passi cauti, girarsi guardando oltre la spalla, barcollare su un bordo, i salti, la rincorsa, urtare i muri, aggrapparsi a una sporgenza | Tutto tranne la posa di guardia e i colpi (circa 550 righe) |
| `avatar/acts.rs` | 462 | Ogni fotogramma di un'azione mostrato per il suo tempo, lo spostamento che porta, cosa succede se la strada è chiusa o finisce (ANIMPRIM.C) | Tutto |
| `gravity.rs` | 330 | Le cose che volano e cadono (GravityProcess di ScummVM): rimbalzi, danni da caduta, esplosioni | Cadute e voli (circa 280 righe); le esplosioni restano per il combattimento |
| `game.rs` (parte di `update`) | circa 100 | L'Avatar guidato prima del tick: urti che fanno male, caduta da un bordo, fatica che fa crescere forza e destrezza, suoni dei passi | Tutto tranne colpi e calci |
| `npc.rs`, `path.rs` | 493 | Le camminate degli script (`pathfindToItem`, `pathfindToPoint`), con il cercapercorsi di PATHFIND.C: un passo alla volta, gira intorno agli ostacoli seguendo il muro | Le camminate degli script; il girovagare resta per la sessione 12 |
| `game/clock.rs` (`walk`) | circa 30 | A ogni tick le camminate vanno avanti, e chi aspetta sa se il personaggio è arrivato | Tutto (`schedule` resta per la sessione 12) |
| `persist.rs` | 314 | Salvare la partita nel formato dell'originale: le cose che si spostano di ogni mappa visitata, dove sono i personaggi, cosa portano, le statistiche, i flag, l'orologio | Tutto |
| `u8data/save.rs` | circa 190 | Il file `U8SAVE.nnn` e le descrizioni in `SGHEADER.DAT` | La scrittura (la lettura c'è già, dalla sessione 3) |
| `u8view/src/mouse.rs`, `controls.rs`, `input.rs` | circa 500 | Il mouse dell'originale (il puntatore è una freccia che parte dall'Avatar: vicino = cauto, lontano = corsa, tutti e due i tasti = salto), i tasti, i tasti tenuti premuti | Rifatti in Compose (vedi 3.3.1) |
| `u8view/src/menu.rs` | 650 | Il libro del menu (gump 35, voci 37), il diario con 12 pagine (la prima, "The Beginning...", non si sovrascrive), la domanda per uscire | Rifatto sul nostro buffer di pixel, con la grafica già estratta |

Il fork ha anche i test: `tests/moving.rs` (522 righe), `tests/climbing.rs` (480), `tests/saves.rs` (543). Si portano le parti che non riguardano il combattimento.

In tutto circa 1.800 righe da portare e 600-700 da scrivere per i comandi, il menu e il diario nella finestra.

## 3. Scelte

### 3.1 Scelte dell'assistente (facilità e velocità)

| Cosa | Scelta | Perché |
| --- | --- | --- |
| Quando si muove l'Avatar | Una volta per tick del gioco (30 al secondo), con il tempo fisso di 1/30 di secondo, subito prima del tick come nel fork | Il fork lo muove a ogni fotogramma dello schermo con il tempo vero; con un tempo fisso tutto è ripetibile, si confronta col fork riga per riga, e su Android si comporta uguale. Le animazioni dell'originale vanno comunque a tick |
| Dove sta l'Avatar | Una classe `Avatar` in `:engine-u8` che riceve un `AvatarInput` (direzione, corsa, cauto, salto, punto mirato) e muove il mondo | Si prova nei test senza finestra; la finestra traduce solo mouse e tasti in `AvatarInput` |
| Durante le scene | Se uno script tiene l'Avatar fermo (stasi), i comandi non contano, come nel fork | Durante l'inizio della partita l'Avatar non scappa da Devon |
| Camminate degli script | Il cercapercorsi dell'originale (PATHFIND.C), come il fork, al posto del "fatto subito" | Serve appena l'Avatar si muove e fa partire le uova; il risultato è lo stesso del fork |
| Menu e diario | Disegnati sul buffer di pixel con la grafica estratta (gump, caratteri del gioco), come le frasi e le domande della sessione 9 | Stessa strada già scelta per le frasi (scelta A della sessione 9): si vede come l'originale e servirà uguale su Android |
| Formato dei salvataggi | Quello dell'originale (`U8SAVE.nnn` e `SGHEADER.DAT`), come il fork | Già deciso: un salvataggio si può aprire anche con il fork, e viceversa |
| Caricare una partita | `ExtractedGame` costruisce il mondo da qualunque salvataggio, non solo da `U8SAVE.000` | Lo stesso codice per la partita nuova e per quelle salvate |

### 3.2 Il confronto con il fork

Come nelle sessioni precedenti, due comandi nuovi e un programma di confronto in Rust (solo nel container):

- **`--run-avatar`**: parte dalla mappa 3 senza l'uovo dell'inizio, e guida l'Avatar con una sequenza di comandi scritta nel programma (camminare, correre, passi cauti, girarsi, saltare, salire su una cassa, sbattere contro un muro, scendere da un bordo e cadere) per circa 600 tick. Ogni tick scrive posizione, azione, fotogramma e direzione dell'Avatar, le uova che partono, le camminate degli script. Il programma Rust fa lo stesso con `Avatar::update` del fork, con lo stesso tempo fisso. Le due impronte devono essere uguali.
- **`--save-check`**: carica la partita nuova, fa girare qualche centinaio di tick, salva nel formato dell'originale, ricarica il salvataggio e controlla che il mondo sia lo stesso. Il file salvato si confronta con quello che scrive `persist.rs` del fork dallo stesso stato: stessa impronta.

Tutte e due finiscono nella **prova completa**, che passa da 13 a 15 righe.

### 3.3 Da scegliere per il maintainer

**1. Come si guida l'Avatar sul PC.**

| | A. Mouse dell'originale e tastiera (consigliata) | B. Solo mouse, come l'originale | C. Solo tastiera |
| --- | --- | --- | --- |
| Mouse | Tasto destro tenuto: l'Avatar va verso il puntatore; vicino = passi cauti, lontano = corsa. Tutti e due i tasti = salto. Il sinistro resta per guardare e usare (clic e doppio clic, come adesso) | Uguale ad A | Il mouse resta solo per guardare e usare |
| Tastiera | Frecce o WASD per camminare, Maiuscolo tenuto per correre, Spazio per saltare, come nel fork (i passi cauti solo col mouse) | Nessuna | Come in A, più un tasto per i passi cauti |
| Somiglianza all'originale | Completa, più la tastiera del fork | Completa | Diversa |
| Su Android (fase 4) | Il tocco fa come il tasto destro (il fork lo fa già così) | Uguale | Servono tasti a schermo |

Consiglio **A**: è quello che fa il fork, chi conosce il gioco lo guida come nel 1994 e chi non lo conosce usa le frecce.

**Scelto il 16 dicembre 2026: A.**

**2. Quali voci del menu funzionano in questa sessione.** Il libro dell'originale ha: Filmato iniziale, Leggi il diario (carica), Scrivi nel diario (salva), Opzioni, Titoli di coda, Esci (più Citazioni e Finale, che compaiono solo a gioco finito).

| | A. Diario ed Esci adesso, il resto dopo (consigliata) | B. Tutte le voci adesso |
| --- | --- | --- |
| In questa sessione | Leggi il diario, Scrivi nel diario, Esci. Le altre voci si vedono ma non fanno niente | Anche il filmato iniziale (i fotogrammi e le battute sono già estratti), i titoli di coda (`credits.txt`) e una pagina di opzioni (volume di musica ed effetti) |
| Durata della sessione | 5 blocchi | 6-7 blocchi |
| Le altre voci | Nella sessione 12, insieme a inventario e libri | Subito |

Consiglio **A**: si arriva prima a una partita che si muove e si salva; filmato, titoli e opzioni sono pezzi a sé che si aggiungono senza toccare il resto.

**Scelto il 16 dicembre 2026: A.**

**3. Dove vanno i salvataggi.**

| | A. Una cartella nostra (consigliata) | B. La cartella SAVEGAME del gioco originale |
| --- | --- | --- |
| Dove | `games/u8/salvataggi/` (accanto alla cartella estratta), con `U8SAVE.nnn` e `SGHEADER.DAT` | `SAVEGAME` nella cartella del gioco installato |
| Formato | Quello dell'originale | Quello dell'originale |
| Rischi | Nessuno: il gioco originale non si tocca | Si scrive nella copia del gioco; su Android la cartella del gioco non c'è (si usa solo quella estratta) |
| Per usarli con il gioco DOS o il fork | Si copiano a mano nella loro cartella SAVEGAME | Subito |

Consiglio **A**: il programma legge già solo la cartella estratta, e così resta; i file sono comunque compatibili.

**Scelto il 16 dicembre 2026: A.**

## 4. Classi e risorse

| # | Classe | Modulo | Cosa fa | Dal fork |
| --- | --- | --- | --- | --- |
| 1 | `Avatar`, `AvatarInput` (in `game/`) | `:engine-u8` | L'Avatar guidato: camminare, correre, cauto, girarsi, barcollare, saltare, arrampicarsi, urtare, aggrapparsi | `avatar.rs` |
| 2 | `AvatarActs` | `:engine-u8` | Un fotogramma di un'azione dell'Avatar: tempo, spostamento, strada chiusa o finita | `avatar/acts.rs` |
| 3 | `Gravity` (in `game/`) | `:engine-u8` | Cadute e voli: velocità, rimbalzi, danni da caduta; le richieste `Hurl` degli script diventano voli veri | `gravity.rs` |
| 4 | `Pathfinder`, `Walks` (in `world/`) | `:engine-u8` | Le camminate degli script con il cercapercorsi dell'originale; le richieste `Walk` e `Fetch` non sono più "fatte subito" | `npc.rs`, `path.rs`, `game/clock.rs` |
| 5 | `GameTick` | `:engine-u8` | In più: l'Avatar prima del tick, la fatica che fa crescere forza e destrezza, gli urti che fanno male, le cadute | `game.rs` (`update`) |
| 6 | `SaveWriter`, `SaveGame` | `:engine-u8` | Lo stato della partita nel formato dell'originale, e il mondo costruito da un salvataggio | `persist.rs`, `u8data/save.rs` |
| 7 | `ExtractedGame` | `:engine-u8` | In più: aprire qualunque salvataggio, l'elenco delle pagine del diario | Esiste: si allarga |
| 8 | `RunAvatarCommand`, `SaveCheckCommand` | `:tools-extractor` | `--run-avatar` e `--save-check`, le configurazioni **prova avatar** e **prova salvataggi**, due righe in più nella **prova completa** | Nuovi |
| 9 | `Controls` | `:shared-ui` | Mouse e tasti diventano `AvatarInput`; il puntatore a freccia dell'originale (da `cursors.png`) | `mouse.rs`, `controls.rs`, `input.rs`, rifatti |
| 10 | `MenuBook`, `DiaryBook`, `QuitAsk` | `:shared-ui` | Il menu, il diario (salva e carica) e la domanda per uscire, disegnati sul buffer con la grafica estratta | `menu.rs`, rifatto |
| 11 | `GameSession`, `WorldView` | `:shared-ui` | La telecamera che segue l'Avatar, i comandi, Esc, J, Alt-X; caricare una partita cambia mappa | Esistono: si allargano |

## 5. Formati

Nessun formato nuovo da estrarre. Si leggono dalla cartella estratta i gump del menu e del diario (`gumps/032`, `034`, `035`, `036`, `037`, `046`) e della domanda per uscire (`017`, `018`, `047`, `050`), i puntatori (`cursors.png` e `cursors.json`), i caratteri (`fonts/`) e `original/U8SAVE.000`.

Si **scrive** un formato: il salvataggio dell'originale, già descritto in [Analisi dei formati](07-analisi-dei-formati.md). `U8SAVE.nnn` raccoglie i file della cartella GAMEDAT (testata "Ultima 8 SaveGame File.", numero di file, poi per ognuno nome, lunghezza e dati); `SGHEADER.DAT` ha 104 byte per pagina, con la descrizione scritta dal giocatore. Le parti che il motore non conosce ancora (finestre aperte, processi dell'originale) restano come erano nel file caricato, come fa il fork.

## 6. Test

| Cosa | Dove | Con il gioco vero |
| --- | --- | --- |
| Camminare, correre, cauto, girarsi, fermarsi; urto contro un muro; bordo e caduta; salti; arrampicarsi | `:engine-u8` | Sì (dai test del fork `moving.rs` e `climbing.rs`) |
| Cadute: velocità, rimbalzo, danni da 80 unità in su | `:engine-u8` | Sì |
| Cercapercorsi: arriva, gira intorno a un ostacolo, si arrende se non c'è strada | `:engine-u8` | No (mondi scritti a mano) e Sì |
| Salvare e ricaricare: stesso mondo, stessi flag, stesso orologio; la pagina 0 non si sovrascrive | `:engine-u8` | Sì (dai test del fork `saves.rs`) |
| `--run-avatar` uguale al fork | `:tools-extractor` | Sì |
| `--save-check` uguale al fork | `:tools-extractor` | Sì |
| Mouse e tasti diventano i comandi giusti (direzione, corsa, cauto, salto) | `:shared-ui` | No |
| Il menu si apre con Esc, il diario salva e carica, Esci chiede conferma | `:shared-ui` | Sì (se c'è la cartella estratta) |

## 7. Casi limite

- **L'Avatar entra in un uovo di teletrasporto** o in una porta verso un'altra mappa: si segnala e non si cambia mappa (sessione 12). L'Avatar resta dov'è.
- **Uno script tiene l'Avatar fermo** (stasi): i comandi non contano finché lo script non lo libera.
- **Uno script muore a metà di una scena**: la stasi si toglie e la telecamera torna sull'Avatar, come nel fork.
- **Una camminata senza strada**: il personaggio si ferma e lo script che aspetta riceve "non arrivato", come nel fork.
- **Salvare durante una scena o una domanda**: il diario non si apre finché gli script tengono l'Avatar fermo o c'è una domanda aperta (l'originale fa lo stesso).
- **Un salvataggio rotto o di un'altra versione**: non si carica, la pagina mostra l'errore e la partita in corso resta com'è.
- **La pagina 0** ("The Beginning...") è la partita nuova: si carica ma non si sovrascrive.
- **Esc con il diario aperto** torna al menu; Esc con il menu aperto lo chiude. Mentre il menu è aperto il gioco è fermo.

## 8. Blocchi

| Blocco | Cosa | Cosa si vede |
| --- | --- | --- |
| 2e-1 | `Avatar`, `AvatarActs` per camminare, correre, cauto, girarsi; `Controls` nella finestra; la telecamera segue l'Avatar; `--run-avatar` (prima parte) | L'Avatar cammina e corre nella mappa 3, con i passi |
| 2e-2 | Salti, arrampicate, urti, bordi; `Gravity` per cadute e voli; `--run-avatar` completo e **prova avatar** | L'Avatar salta, sale sulle casse, cade dai bordi |
| 2e-3a | `Pathfinder` (da `path.rs`): la ricerca della strada sui passi veri della camminata; strade confrontate con il fork, test con il gioco vero (diviso in due il 16 dicembre su richiesta del maintainer) | Niente di nuovo: è il pezzo che serve alle camminate |
| 2e-3b | `Walk` (da `npc.rs`): le camminate degli script vere nel tick; `--run-world` e `--run-opening` ricontrollati | Le uova fanno camminare i personaggi |
| 2e-4 | `MenuBook` e `QuitAsk`: Esc, il libro, la domanda per uscire, Alt-X | Il menu del gioco |
| 2e-5a | `SaveWriter`, `SaveGame` che si riscrive, `ExtractedGame` che apre qualunque salvataggio; `--save-check` e **prova salvataggi**; prova completa con 15 righe | I salvataggi si scrivono nel formato dell'originale e si rileggono |
| 2e-5b | `DiaryBook`: Leggi e Scrivi nel diario, tasto J, cartella `games/u8/salvataggi`, caricare una partita | Si salva e si carica dalla finestra. **Prova del maintainer**: **prova completa** e la **finestra** (camminare, saltare, menu, salvare, uscire e ricaricare) |

Come al solito l'assistente scrive tutto il codice, a blocchi, con un commit e un push alla fine di ognuno, e lascia una sola prova a fine sessione.

## Blocco 2e-1: fatto

**Codice**:

| File | Cosa c'è |
| --- | --- |
| `:engine-u8` `game/Avatar.kt` | `AvatarInput` (direzione, corsa, cauto, salto, punto mirato e i comandi del combattimento), `Aim`, `Effort` e `Avatar`: il tasto premuto, tenuto e lasciato come WORLD.C, camminare, correre (solo già in movimento), passi cauti che barcollano su un bordo, girarsi guardando oltre la spalla, fermarsi, e già i salti, la guardia e l'appendersi (da `avatar.rs`, senza l'arma disegnata sopra) |
| `:engine-u8` `game/AvatarActs.kt` | Le azioni dell'Avatar fotogramma per fotogramma (da `avatar/acts.rs`): la scelta della mossa che va (corsa, camminata o passo cauto, girata o spostata di lato), lo spostamento di ogni fotogramma, la strada chiusa, la fine dell'azione, i passi che si sentono |
| `:engine-u8` `world/Moves.kt`, `World.kt`, `Collision.kt` | `animFits`, `animTrial`, `shiftTo`; `World.classic` (arrampicarsi come il DOS: l'Avatar lo regge solo la terra), acceso dal gioco come la scelta predefinita del fork |
| `:engine-u8` `world/Stats.kt` | La direzione salvata in NPCDATA, che l'Avatar usa quando il suo fotogramma (sdraiato sulla spiaggia) non la dice |
| `:engine-u8` `game/GameTick.kt` | `step(input)` come Game::update del fork con il tempo di un tick: l'Avatar prima del tick (fermo durante le scene), i suoi contatti (`justMoved`, `gotHit`, `hit`, `release`, da `touch.rs`), i suoi passi davanti agli altri suoni; se gli script sono finiti tutti, l'Avatar torna libero e la telecamera torna su di lui |
| `:engine-u8` `game/OpeningRunner.kt` | La traccia ha anche le righe `A` (l'Avatar quando cambia); senza partita nuova e con i comandi fissi `AVATAR_SCRIPT` è `--run-avatar` |
| `:tools-extractor` `RunAvatarCommand.kt` | `--run-avatar`, la configurazione **prova avatar** (17 configurazioni) e la settima riga della **prova completa** (14 righe) |
| `:shared-ui` `Controls.kt` | Mouse e tasti diventano `AvatarInput`: il tasto destro tenuto va verso il puntatore, letto come U8POINT.C (vicino passi cauti, lontano corsa); frecce o WASD, Maiuscolo per correre; i tasti valgono più del mouse |
| `:shared-ui` `GameSession.kt`, `WorldView.kt`, `WorldScreen.kt` | A ogni tick i comandi vanno all'Avatar (non mentre è aperta una domanda o una pagina); nella mappa dell'Avatar frecce e WASD guidano lui, nelle altre spostano la vista; trascinare con il tasto destro non sposta la vista |

**Non ancora**: cadere (un salto o un passo oltre un bordo lascia l'Avatar sospeso finché non c'è la gravità del blocco 2e-2; per questo nella finestra salto e Spazio non ci sono ancora), sbattere che fa male, la fatica che fa crescere forza e destrezza.

**Confronto con il fork**: il programma Rust (solo nel container) fa `Avatar::update` del fork con il tempo fisso di 1/30 di secondo prima di ogni tick, con gli stessi contatti. Due tracce:

- `--run-avatar`: 620 tick di comandi fissi dalla spiaggia della mappa 3 (cammina e corre a sud, si ferma, si gira e cammina a nord, passi cauti, corre a est salendo un gradino fino a sbattere, cammina a nord-est, corre a ovest, passi cauti, cammina a nord-ovest): 4.770 righe uguali, impronta `FORK_AVATAR_TRACE_SHA256`.
- `--run-opening`: con l'Avatar fermo durante la scena la traccia è la stessa di prima più le righe `A`; nuova impronta `FORK_OPENING_TRACE_SHA256`, uguale al fork.

Trovato nel controllo: sull'altopiano della mappa 8 il pavimento non è "terra", quindi arrampicandosi "classico" l'Avatar lì non cammina, sia nel fork sia da noi. I test del fork su quella mappa girano "migliorato", e così i nostri. Da guardare quando si arriva a quella mappa (si può scegliere più avanti, come fa il fork nelle impostazioni).

**Test**: 301 in tutto (`:engine-u8` 189, `:content-pack` 53, `:tools-extractor` 43, `:shared-ui` 16). Nuovi:

- `RealAvatarTest` (4, con il gioco vero, da `tests/moving.rs` del fork): camminare e correre al ritmo dell'originale con i passi giusti, girarsi guardando oltre la spalla, correre contro il muro della casa di Mythran senza farsi male, i comandi che non contano durante la scena iniziale.
- `ControlsTest` (2): il puntatore come nel test del fork (`mouse.rs`), tasti e tasto destro.
- `GameSessionTest` (1 in più): finita la scena, l'Avatar cammina con i tasti, la vista lo segue, e corre verso il puntatore con il tasto destro.

**Nella finestra** (provata nel container): dopo "Goodbye." l'Avatar cammina con la freccia in giù fino alla barca e corre verso destra con il tasto destro tenuto, con la vista che lo segue.

## Blocco 2e-2: fatto

**Codice**:

| File | Cosa c'è |
| --- | --- |
| `:engine-u8` `game/Gravity.kt` (nuovo) | Le cose in volo (`Flight`, da `gravity.rs` del fork): `hurl` (una spinta, tirata giù dalla gravità), `fall` (cade se niente la regge; le cose fisse, senza peso o appese no), `stopFlight`, il volo di ogni tick con l'urto sui muri a metà velocità, il rimbalzo, lo scivolare via da un bordo (arrampicata classica: senza terra sotto due angoli opposti l'Avatar scivola), l'atterraggio. Da 80 in su la caduta fa male all'Avatar ((altezza - 72) / 4, da 104 uccide) con il suono 51; `hurtAvatar` è il pezzo di `receive_hit` del fork per un colpo da niente (caduta o urto); `grow` fa crescere forza e destrezza come NPC.C |
| `:engine-u8` `game/GameTick.kt` | In `step`: cadendo conta solo il tasto tenuto (per aggrapparsi a una sporgenza), sbattere fa male (sempre o 1 volta su 3), oltre un bordo a metà mossa l'Avatar vola nella direzione in cui andava, la fatica dell'arrampicata e dei colpi; nel tick i voli dopo gli effetti, chi un'azione lascia senza appoggio vola dal tick dopo, e le richieste degli script `Hurl`, `Fall` e `StopFlight` |
| `:engine-u8` `game/OpeningRunner.kt` | I comandi di `--run-avatar` hanno anche il salto (vale per un tick, come i due tasti premuti) |
| `:tools-extractor` `RunAvatarCommand.kt` | La nuova impronta `FORK_AVATAR_TRACE_SHA256` |
| `:shared-ui` `Controls.kt`, `WorldScreen.kt`, `WorldView.kt` | Spazio o tutti e due i tasti del mouse saltano: da fermo un salto in alto (o un'arrampicata se davanti c'è qualcosa da 16 a 72), camminando un salto verso dove va, correndo un salto in corsa |

**Cosa non c'è ancora**: il danno da caduta degli altri personaggi e le esplosioni arrivano con il combattimento; il salto da fermo verso il punto mirato dal puntatore (nel fork il mouse manda anche la cosa sotto il puntatore) per ora non mira, salta dritto.

**Confronto con il fork**: il programma Rust (solo nel container) fa la stessa parte di `gravity.rs` (solo l'Avatar si fa male cadendo) e accetta il salto nei comandi. I comandi fissi di `--run-avatar` sono nuovi, perché con la gravità i vecchi portavano l'Avatar giù dal molo in acqua, dove uno script lo fa annegare. Adesso, dalla spiaggia della mappa 3: corre a nord fino al muro, salta e si arrampica in cima (40), cammina sopra, salta da fermo, corre a sud e cade giù dal bordo (40), corre a est con un salto in corsa, passi cauti a ovest, cammina e corre a sud fermandosi prima dell'acqua. 4.257 righe uguali al fork, impronta `0538579182bd…`. `--run-opening` resta uguale (nessuno vola durante la scena).

**Test**: 310 in tutto (`:engine-u8` 189, `:content-pack` 53, `:tools-extractor` 51, `:shared-ui` 17). Nuovi:

- `RealClimbingTest` (8, con il gioco vero, da `tests/climbing.rs` del fork, posti misurati nel gioco DOS): l'arrampicata classica e migliorata su tronco, cancellata, fungo, ringhiera e merli; aggrapparsi cadendo a quattro sporgenze; tirarsi su da appeso; stare sopra o scivolare giù da cancellata, fungo e tronco; appeso sopra un pavimento si tira su; incastrato scivolando scende a terra; il salto contro la scogliera della mappa 7 torna giù; una caduta da 100 toglie 7 punti e butta a terra. Il fork parte dal salvataggio 2, noi dal mondo nuovo: i posti sono di cose fisse, quindi uguali; solo dove scende l'Avatar incastrato dipende dai numeri a caso, e lì il test guarda che arrivi a terra.
- `ControlsTest` (1 in più): il salto vale per un tick solo.

**Nella finestra** (provata nel container): dopo "Goodbye." lo Spazio fa saltare l'Avatar sul posto, e torna giù.

## Blocco 2e-3a: fatto

Il blocco 2e-3 è stato diviso in due il 16 dicembre su richiesta del maintainer: 2e-3a il pathfinder, 2e-3b le camminate degli script.

**Codice**:

| File | Cosa c'è |
| --- | --- |
| `:engine-u8` `world/Pathfinder.kt` (nuovo) | `Pathfinder.find` (da `path.rs` del fork): A* sui passi interi e a metà della camminata nelle 8 direzioni, ogni fotogramma provato con `frameStep` contro il mondo (sale e scende come camminando, un piede dopo l'altro), al massimo 300 posti allargati; il costo e la stima in `Float` come il fork. Restituisce `Route` (i `PathStep`, direzione e fotogrammi, e il punto d'arrivo) o null. Gli altri personaggi bloccano solo con `actors` |

Nel gioco non cambia ancora niente: il pathfinder lo userà `Walk` nel blocco 2e-3b.

**Confronto con il fork**: il programma Rust `route_find` (solo nel container) cerca la strada di ognuno dei 18 personaggi delle mappe 3 e 40 verso 12 mete fisse, con e senza gli altri personaggi: 432 strade (202 senza strada), uguali riga per riga a quelle in Kotlin, impronta `1f4a1850ae22…` nel test.

**Test**: 313 in tutto (`:tools-extractor` 54). Nuovo `RealPathfinderTest` (3, con il gioco vero): le 432 strade uguali al fork; dritto a sud in piano, e una meta esatta che nessun passo tocca, senza strada (niente camminate a metà, come ScummVM); un personaggio messo sulla strada blocca solo quando si chiede di contare gli altri.

## Blocco 2e-3b: fatto

**Codice**:

| File | Cosa c'è |
| --- | --- |
| `:engine-u8` `world/Walk.kt` (nuovo) | `Walk` (da `npc.rs` del fork). Le camminate degli script (`Walk.script`) vanno come il pathfinder dell'originale (PATHFIND.C): un passo alla volta verso la meta, o la prossima direzione libera (una, due, tre di lato, poi dietro), seguendo il muro una volta deviato; verso una cosa solida finiscono urtandola, verso un punto con un passo che arriva entro 64; prima dei passi e alla fine si gira (`turnTo`, ANIM.C turnToFace). Le camminate con la strada del `Pathfinder` (`Walk.route`, per il gironzolare della sessione 12): la rifanno fino a 3 volte se un passo non va, rinunciano dopo un minuto |
| `:engine-u8` `world/Acting.kt` | `walkMeets`: il prossimo passo urterebbe la meta? (reachedTarget di ANIMPRIM.C) |
| `:engine-u8` `game/GameTick.kt` | La richiesta `Walk` degli script crea la camminata (un ordine nuovo sostituisce il vecchio); a ogni tick, dopo l'area attiva, un passo di ognuno; lo script che aspetta riprende con 1 (arrivato) o 0 (ha rinunciato); chi combatte smette di camminare; se lo script è stato fermato il personaggio si rimette in piedi |

**Confronto con il fork**: il programma Rust `walk_check` (solo nel container) fa camminare uno dopo l'altro, sullo stesso mondo, i 18 personaggi delle mappe 3 e 40: 6 mete come le chiede uno script, le stesse lungo la strada del pathfinder e verso un altro personaggio, con le azioni che fanno. 234 righe (129 arrivati, 19 rinunce, 86 ancora in cammino: fuori dall'area attiva o contro l'acqua) uguali al fork, impronta `c31eee982759…` nel test. Nelle tracce di `--run-opening` e `--run-avatar` nessuno script chiede di camminare, quindi restano uguali; nella mappa 3 all'inizio della partita non ci sono uova che fanno camminare: si vedranno nelle città, con i cambi di mappa della sessione 12.

**Test**: 315 in tutto (`:tools-extractor` 56). Nuovo `RealWalkTest` (2): le 234 camminate uguali al fork; una camminata chiesta da uno script nel tick porta il personaggio alla meta e fa riprendere lo script.

## Blocco 2e-4: fatto

**Codice**:

| File | Cosa c'è |
| --- | --- |
| `:shared-ui` `MenuBook.kt` (nuovo) | Il menu del gioco (da `menu.rs` del fork, rifatto sul nostro buffer di pixel con i gump estratti): il libro (gump 35) un po' più su e più a destra del centro come nel DOS, il logo (32) con il nome dell'Avatar sotto, le sei voci (37) a 14 di distanza che si illuminano sotto il mouse; la domanda "are you sure you want to quit?" (17, 18) con yes e no (47, 50), disegnata sopra il libro se viene da lì. Esc torna indietro di un livello |
| `:shared-ui` `WorldView.kt`, `WorldScreen.kt`, `GameSession.kt` | Esc apre il menu (e torna indietro), Alt-X apre la domanda; con il menu aperto il gioco è fermo e i tasti vanno solo al menu: i numeri da 1 a 6 scelgono una voce, S, Y o Invio dicono sì, N dice no; un clic sceglie, il tasto destro torna indietro. Aprendo il menu l'Avatar si ferma |
| `:desktop` `Main.kt` | Sì chiude la finestra |

**Le voci**: per ora funziona Esci (6). Leggi e Scrivi nel diario (2 e 3) arrivano con il blocco 2e-5; Filmato iniziale, Opzioni e Titoli di coda (1, 4, 5) si vedono ma non fanno niente fino alla sessione 12 (scelta 3.3.2 A).

**Test**: 318 in tutto (`:shared-ui` 20). Nuovo `MenuBookTest` (3, con la cartella estratta): Esc apre il libro con sei voci una sotto l'altra a 14 di distanza e il gioco si ferma, una voce che non fa ancora niente lascia il libro aperto, Esc lo chiude; la voce Esci (con un clic) chiede, No torna al libro, Sì esce; Alt-X chiede, No o Esc tornano al gioco.

**Nella finestra** (provata nel container): dopo "Goodbye." Esc apre il libro come l'originale, con "Avatar" sotto il logo; 6 apre la domanda sopra il libro; Y chiude la finestra.

## Blocco 2e-5a: fatto

Il blocco 2e-5 è stato diviso in due, come il 2e-3: prima la scrittura e la rilettura dei salvataggi (senza toccare la finestra), poi il diario nel menu.

**Codice**:

| File | Cosa c'è |
| --- | --- |
| `:engine-u8` `data/FlexArchive.kt` | `FlexArchive.build`: un archivio Flex nuovo, con l'intestazione di quello di partenza (`flex::build` del fork) |
| `:engine-u8` `data/SaveGame.kt` | Il salvataggio si riscrive: `with` (un file cambiato, il salvataggio di partenza resta com'era), `toBytes` (U8SAVE.nnn come lo scrive l'originale), `extra` e `withExtra` (il nostro `OPENU8.DAT` con versione, orologio e mappa, che l'originale ignora); `SaveHeader` per le descrizioni del diario in `SGHEADER.DAT` (104 byte per posto, posti 0-11) |
| `:engine-u8` `data/ItemCacheEdit.kt` (nuovo) | Le funzioni di `map.rs` che scrivono ITEMCACH.DAT (personaggi, cose portate, cose della zona in memoria, liste dei blocchi, liste libere) e NPCDATA.DAT (direzione, ultima azione, parte alta del fotogramma, cose indossate) |
| `:engine-u8` `save/SaveWriter.kt` (nuovo) | Porting di `persist.rs` e della parte di `Game::snapshot` che lo prepara: le cose mobili di ogni mappa in NONFIXED.DAT, i personaggi e quello che portano nella cache, la zona intorno all'Avatar come la tiene il DOS (oggetti fissi, mobili, glob vicini, personaggi), i numeri e le cose indossate in NPCDATA.DAT, le flag globali in FLAG.DAT, l'orologio in KERNEL.DAT |
| `:engine-u8` `world/WorldContents.kt` | `movableRecords`: le cose mobili della mappa come record di NONFIXED.DAT, con il contenuto |
| `:engine-u8` `world/World.kt`, `data/WorldLayers.kt` | Il mondo carica l'ultima azione di ogni personaggio da NPCDATA.DAT, come il fork (mancava: il salvataggio la riscrive) |
| `:engine-u8` `game/OpeningRunner.kt` | `finished` riceve la partita alla fine, per salvarla |
| `:content-pack` `ExtractedGame.kt` | `withSave` apre la partita di un salvataggio qualunque al posto di U8SAVE.000; `save`, `fixedItems` e `saveWriter` |
| `:tools-extractor` `SaveCheckCommand.kt` (nuovo) | `--save-check`, la configurazione **prova salvataggi** (18 configurazioni) e l'ottava riga della **prova completa** (15 righe) |

**Confronto con il fork**: il programma Rust `run_avatar` (solo nel container) con `SAVE=file` scrive alla fine il salvataggio che farebbe `Game::snapshot`. `--save-check` gioca l'inizio della partita (900 tick) e la prova dell'Avatar (620 tick), salva e confronta: i due salvataggi (379.304 byte) sono uguali byte per byte a quelli del fork, impronte `24df8f941f8a…` e `dc40d0d12973…`. Poi rilegge ogni salvataggio e controlla che il mondo riletto abbia le stesse cose allo stesso posto (anche quelle dentro i contenitori e quelle portate) e che i personaggi abbiano gli stessi numeri. Lo scenario che si anima da solo si confronta senza fotogramma: FIXED.DAT non si salva, come nell'originale. Le tracce di `--run-opening`, `--run-avatar` e `--run-world` restano uguali al fork.

**Test**: 325 in tutto (`:tools-extractor` 58). Nuovi `SaveWritingTest` (5): un Flex e un salvataggio si riscrivono e si rileggono uguali, le descrizioni del diario, personaggi e cose portate nella cache, liste della zona e liste libere; `RealSaveTest` (2): il salvataggio dopo la prova dell'Avatar è uguale al fork e si rilegge uguale, una partita appena cominciata si salva e si rilegge con l'Avatar vestito.

## Blocco 2e-5b: fatto

**Codice**:

| File | Cosa c'è |
| --- | --- |
| `:engine-u8` `data/SaveGame.kt` | `clock`: l'orologio di un salvataggio (KERNEL.DAT per quelli dell'originale, OPENU8.DAT per i nostri; null nella partita nuova) |
| `:engine-u8` `game/GameTick.kt` | La partita riparte con le flag globali (FLAG.DAT) e l'orologio di un salvataggio |
| `:content-pack` `ExtractedGame.kt` | `play`: la partita su un mondo, nuova (con l'uovo dell'inizio) o ripresa da un salvataggio, come `Game::new` del fork |
| `:shared-ui` `SaveSlots.kt` (nuovo) | I dodici posti del diario: U8SAVE.001-011 con le descrizioni in SGHEADER.DAT, come nell'originale; il posto 1, "The Beginning...", è la partita nuova e non si sovrascrive. `SaveFolder` è la cartella |
| `:shared-ui` `DiaryBook.kt` (nuovo) | Le pagine del diario nel libro (la parte Diary di `menu.rs` del fork): "Entry" e il numero (gump 46 e 36), la descrizione sotto, in rosso quella indicata, gli angoli che girano le doppie pagine (34); si scrive la descrizione con il trattino del cursore, con le lettere che il gioco sa scrivere (anche le accentate) finché ci stanno |
| `:shared-ui` `MenuBook.kt` | Le pagine Leggi e Scrivi; le azioni Salva e Carica |
| `:shared-ui` `WorldView.kt`, `GameSession.kt`, `WorldScreen.kt` | J apre il diario per scrivere, Leggi nel libro carica; i numeri da 1 a 6 scelgono un posto, frecce e PagSu/PagGiù girano le pagine, Invio salva, Esc smette di scrivere e torna indietro. Si salva solo dalla mappa dove c'è l'Avatar. Caricando, la vista si riapre sulla mappa dell'Avatar. La riga in alto dice "Salvato nel posto N." o "Caricato il posto N." |
| `:shared-ui` `FileSaveFolder.kt` (nuovo), `:desktop` `Main.kt` | Sul PC i salvataggi vanno in `games/u8/salvataggi` (accanto alla cartella estratta), scritti prima in un file a parte e poi al loro posto |

**Test**: 327 in tutto (`:shared-ui` 22). Nuovo `DiaryBookTest` (2, con la cartella estratta e una cartella dei salvataggi in memoria): J apre il diario con due angoli e sei posti, il primo posto non si sovrascrive, si scrive "Sul molo" e Invio salva nel posto 2, riaprendo la descrizione c'è; dopo 10 secondi si salva nel posto 3, si gioca ancora, Leggi gira le pagine, un posto vuoto non si carica, il posto 3 riporta l'Avatar dov'era, il posto 1 la partita nuova.

**Nella finestra** (provata nel container): J apre il diario come l'originale, "Sul molo" scritto in rosso nel posto 2, Invio salva (`games/u8/salvataggi/U8SAVE.001` e `SGHEADER.DAT`); Esc, Leggi, 2 ricarica la partita e l'Avatar si guida di nuovo.

**Limiti, come nel fork**: gli script in corso non si salvano (la scena iniziale salvata a metà non riprende), e lo scenario che si anima da solo riparte dal primo fotogramma fuori dalla zona intorno all'Avatar.

## Fine della sessione 11

La sessione 11 è finita nel codice. La prova del maintainer, una sola:

1. Allineare la cartella del PC all'ultimo commit (`git fetch` e `git reset --hard origin/main`, oppure lo fa l'assistente).
2. Lanciare la configurazione **prova completa**: tutti i test (327) passano e il riepilogo ha **15 righe `[OK]`**. Le nuove sono "Avatar: ... uguale al fork" e "Salvataggi: 2 nel formato dell'originale, uguali al fork, riletti uguali".
3. Lanciare la configurazione **finestra**. Nella mappa 3, finita la scena di Devon:
   - guidare l'Avatar con il tasto destro tenuto (vicino al personaggio passi cauti, lontano corre) e con frecce o WASD (Maiuscolo per correre);
   - saltare con Spazio o con tutti e due i tasti del mouse; salire sulle casse, cadere da un bordo;
   - Esc apre il libro del menu; J (o Scrivi nel libro) apre il diario: scegliere un posto, scrivere una descrizione, Invio salva;
   - spostarsi, poi Esc, Leggi e il posto appena scritto: l'Avatar torna dove era;
   - Alt-X (o Esci nel libro) chiede se uscire; Sì chiude la finestra.
4. Dire all'assistente cosa non va come nel gioco.

Dopo: sessione 12 (orari dei personaggi, cambi di mappa, inventario, le altre voci del menu), poi il combattimento.
