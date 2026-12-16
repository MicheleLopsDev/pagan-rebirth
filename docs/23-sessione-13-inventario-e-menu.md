# Sessione 13: inventario e menu

*Scritto il 16 dicembre 2026.* Settima sessione della [fase 2](06-fase-2-porting-rust-kotlin.md#3-ordine-del-porting): è il blocco 2g. Parte da quello che ha fatto la [sessione 12](22-sessione-12-mondo-intero.md): l'Avatar cambia mappa, le persone seguono i loro orari, il salvataggio tiene tutte le mappe. Però l'Avatar **non può prendere niente**: le finestre delle borse e il paperdoll non si aprono, le cose non si spostano, non si indossano e non si usano dallo zaino. Nel menu funzionano solo diario ed Esci.

Questa sessione porta l'inventario e le altre voci del menu. Poi il combattimento (sessione 14), la traduzione italiana dentro il gioco (fase 3) e Android (fase 4).

## 1. Cosa deve succedere

Alla fine della sessione, nella **finestra**:

- un doppio clic su una borsa, un baule o un cadavere **apre la sua finestra** (lo fa lo script dell'oggetto, come nell'originale), con dentro le cose al loro posto; un doppio clic sull'Avatar apre il **paperdoll**, con quello che indossa e lo zaino sulla schiena; il bottone delle statistiche apre il piccolo indicatore di vita e mana;
- le cose si **trascinano** con il tasto sinistro tenuto: dalla mappa o da una finestra alla mappa, a un'altra finestra, sull'Avatar (indossate o nello zaino) o sul paperdoll; mentre si trascina si vede dove andrebbe, oppure il mirino se andrebbe **lanciata** (lontano, fuori portata) o la **croce rossa** se non si può;
- un mucchio (monete, frecce, reagenti) si **divide** con la barra della quantità, e due mucchi uguali si **uniscono**;
- quello che non si raggiunge, che pesa troppo o che non entra **resta dov'era**, con il motivo nella riga in alto;
- chi è vicino e vede l'Avatar prendere una cosa altrui lo **nota** (l'evento `avatarStole` dello script, come nell'originale);
- nelle finestre un clic **guarda** una cosa e un doppio clic la **usa** (mangiare, leggere un libro dello zaino, accendere una torcia);
- nel menu del gioco funzionano anche **Filmato iniziale**, **Opzioni** e **Titoli di coda** (vedi le scelte 3.3).

Restano fuori, per le prossime sessioni:

- **combattimento**, armi impugnate che colpiscono, magie, mostri, morte e resurrezione (sessione 14); un'arma si indossa e si toglie già in questa sessione, ma non si usa per colpire;
- i **testi in italiano** dentro il gioco (fase 3).

## 2. Cosa c'è nel fork

| File del fork | Righe | Cosa fa | Cosa si porta |
| --- | --- | --- | --- |
| `u8engine/src/game/items.rs` | 718 | Spostare le cose (`move_item`, `drop_kind`, `Place`), prendere (`can_pick_up`, portata `REACH` 160, `within_reach`, peso e carico `load`), lasciare (`let_go`, con `avatarStole` per chi vede), dividere e unire i mucchi (`split_to`, `split_onto`, `merge`, al massimo 666), indossare e mettere nello zaino (`equip`, `stow`, `onto_avatar`), lanciare (`missile`) | Tutto |
| `u8engine/src/equip.rs` | 318 | Pesi, spazio nei contenitori, posti del corpo, aspetto del paperdoll | C'è già quasi tutto (`Equip.kt`, sessione 9); si aggiunge `paperdoll_look` |
| `u8view/src/gumps.rs` | 514 | Le finestre delle cose (contenitori e paperdoll): aprire, chiudere, ricordare dove erano, disegnare il contenuto, il bottone e l'indicatore di vita e mana, trovare cosa c'è sotto il mouse e dove si può posare | Tutto, in `shared-ui` |
| `u8view/src/controls.rs` (una parte) | ~300 | Trascinare: prendere, l'ombra di dove andrebbe, il puntatore (posare, lanciare, croce rossa), spostare le finestre | La parte del trascinare |
| `u8view/src/slider.rs` | 240 | La barra della quantità (finestra 20 di U8GUMPS) | Tutto |
| `u8view/src/films.rs` | 187 | Il filmato iniziale e quello finale, con parlato e sottotitoli | Il filmato iniziale (i fotogrammi, il parlato e i sottotitoli sono già estratti, sessione 6) |
| `u8view/src/credits.rs` | 206 | I titoli di coda che scorrono, con la loro musica | Tutto (`credits.txt` è già estratto) |
| `u8view/src/panel.rs`, `settings.rs` | 579 + 295 | Il pannello delle opzioni e il file dove si salvano | Secondo la scelta 3.3.1 |
| `u8view/src/menu.rs` (una parte) | ~60 | La pagina del nome ("Give thy name:") della partita nuova | Secondo la scelta 3.3.2 |

In Kotlin oggi gli script mandano già `OpenGump`, `CloseGump` e `CloseItemGumps` (sessione 9), ma la finestra non li mostra; `Equip.kt` sa pesi, posti e spazio.

## 3. Scelte

### 3.1 Scelte dell'assistente (facilità e velocità)

- **Il motore sposta le cose, la finestra le mostra**: `game/Items.kt` in `:engine-u8` fa tutto quello che cambia il mondo (con gli stessi controlli ed eventi del fork), così si confronta con il fork senza la finestra; `GumpWindows` e il trascinare stanno in `:shared-ui`.
- **Le finestre si disegnano nel buffer del gioco**, come frasi, libri e menu (scelta A della sessione 9), con la grafica di U8GUMPS.
- **Trascinare come l'originale** (tasto sinistro tenuto, come il fork): posare entro la portata, lanciare oltre, croce rossa se non si può.
- **Dove si riaprono le finestre**: dove erano state chiuse, come il fork (l'originale le riapriva sempre al centro); le cose dell'Avatar si ricordano per shape, perché cambiano numero da una mappa all'altra.

### 3.2 Il confronto con il fork

Come nelle sessioni precedenti, un programma Rust solo nel container fa la stessa parte del gioco e scrive una traccia; le impronte devono essere uguali.

- **`--run-items`**: dalla mappa 3, una serie fissa di spostamenti intorno all'Avatar: prendere cose dalla mappa e metterle nello zaino, posarle di nuovo, indossarne una e toglierla, dividere un mucchio e riunirlo, una cosa troppo lontana (lanciata) e una che non si può prendere (rifiutata). Per ognuno la traccia scrive il risultato e gli eventi partiti; alla fine il salvataggio, confrontato come in `--save-check`.
- La **prova completa** passa da 16 a **17 righe**.

### 3.3 Da scegliere per il maintainer

**3.3.1 Cosa c'è nelle Opzioni.**

- **A (consigliata): poche voci.** Musica, effetti, voci (sì o no ciascuna), volume, schermo intero e la scala della finestra; si salvano in `games/u8/opzioni.txt` e valgono anche alla partenza successiva. È quello che serve per giocare.
- **B: come il fork.** Circa venti voci: anche il tipo di ridimensionamento, i caratteri leggibili per i dialoghi, la luminosità, il mouse per mancini, i trucchi dell'originale, l'arrampicata classica o migliorata, le borse "comode". Molte toccano parti che in Kotlin non ci sono ancora (ridimensionamento, trucchi).
- **C: niente Opzioni in questa sessione.** La voce resta spenta; si fa più avanti.

**Scelto dal maintainer (16 dicembre): B, come il fork.**

**3.3.2 La partita nuova.**

- **A (consigliata): come l'originale.** Alla partita nuova (e caricando "The Beginning..." dal diario) parte il filmato iniziale, poi il libro chiede il nome dell'Avatar ("Give thy name:"), poi la scena di Devon. Il nome è quello che dicono gli script e che resta nei salvataggi.
- **B: si salta.** La partita comincia subito con la scena di Devon e il nome resta "Avatar"; il filmato si vede solo dal menu.

**Scelto dal maintainer (16 dicembre): A, come l'originale.**

## 4. Classi e risorse

| # | Classe o file | Modulo | Cosa fa | Nuovo o cambiato |
| --- | --- | --- | --- | --- |
| 1 | `game/Items.kt` | `:engine-u8` | `Place`, `DropKind`, `moveItem`, `dropKind`, `canPickUp`, `withinReach`, `load`, `letGo`, `splitTo`, `splitOnto`, `merge`, `ontoAvatar`, `equip`, `stow`, `backpack`, `missile`, porting di `items.rs` | Nuovo |
| 2 | `world/Equip.kt` | `:engine-u8` | `paperdollLook` (come si disegna una cosa indossata) | Cambiato |
| 3 | `GumpWindows.kt` | `:shared-ui` | Le finestre aperte dagli script: contenuto, paperdoll, bottone e indicatore di vita e mana, cosa c'è sotto il mouse, dove si posa, dove si riaprono | Nuovo |
| 4 | `Dragging.kt` | `:shared-ui` | Trascinare una cosa: ombra, puntatore, rilascio | Nuovo |
| 5 | `QuantitySlider.kt` | `:shared-ui` | La barra della quantità per dividere un mucchio | Nuovo |
| 6 | `FilmPlayer.kt`, `CreditsRoll.kt` | `:shared-ui` | Il filmato iniziale e i titoli di coda nel buffer | Nuovi |
| 7 | `OptionsBook.kt`, `GameOptions.kt` | `:shared-ui` | Le opzioni (secondo la scelta 3.3.1) e il file dove si tengono | Nuovi |
| 8 | `MenuBook.kt`, `WorldView.kt`, `WorldScreen.kt`, `GameSession.kt` | `:shared-ui` | Le voci nuove del menu, la pagina del nome (scelta 3.3.2), mouse e tasti per finestre e trascinare | Cambiati |
| 9 | `RunItemsCommand.kt` | `:tools-extractor` | `--run-items`, la configurazione **prova oggetti**, una riga in più nella **prova completa** | Nuovo |

## 5. Formati

Nessun formato nuovo del gioco. Le opzioni (se la scelta 3.3.1 non è C) stanno in `games/u8/opzioni.txt`, righe `chiave = valore`, come il file del fork; le chiavi sconosciute si ignorano e quelle mancanti prendono il valore normale.

## 6. Test

| Test | Modulo | Gioco vero |
| --- | --- | --- |
| `ItemsTest`: portata, peso, spazio, mucchi divisi e uniti (al massimo 666), indossare in un posto libero | `:engine-u8` | No |
| `RealItemsTest`: `--run-items` uguale al fork; dopo gli spostamenti il salvataggio si rilegge uguale | `:tools-extractor` | Sì |
| `GumpWindowsTest`: una finestra si apre con le cose al loro posto, si sposta, si chiude e si riapre dov'era; il paperdoll mostra quello che l'Avatar indossa | `:shared-ui` | Sì |
| `DraggingTest`: trascinare dallo zaino alla mappa, dalla mappa all'Avatar, oltre la portata (lancio) e dove non si può (croce rossa) | `:shared-ui` | Sì |
| `MenuBookTest`: le voci nuove del menu aprono filmato, opzioni e titoli di coda | `:shared-ui` | No |

## 7. Casi limite

- **Una cosa che si trascina mentre il suo contenitore si chiude**: si lascia dove era.
- **Lo zaino dentro lo zaino**, o una borsa dentro sé stessa: rifiutato.
- **Troppo peso**: rifiutato con il motivo, come il fork ("That's too heavy.").
- **Un mucchio diviso in una finestra piena**: la parte nuova va dove c'è posto, altrimenti resta unita.
- **Cambiare mappa con finestre aperte**: si chiudono (già così dal blocco 2f-1, `GUMP_OPEN`).
- **Salvare con una cosa in mano**: torna dov'era prima di salvare.

## 8. Blocchi

| Blocco | Cosa si fa | Cosa si vede alla fine |
| --- | --- | --- |
| 2g-1 | `Items.kt`: spostare, prendere, lasciare, dividere e unire, indossare, zaino, lancio, con gli eventi del fork | Nei test: le regole di portata, peso, spazio e mucchi |
| 2g-2 | `--run-items` e la configurazione **prova oggetti** uguali al fork; prova completa con 17 righe | La traccia e il salvataggio sono uguali a quelli del fork |
| 2g-3 | Le finestre: contenitori e paperdoll aperti dagli script, bottone e indicatore di vita e mana, guardare e usare dentro le finestre, spostarle | Nella finestra: doppio clic su una borsa o sull'Avatar |
| 2g-4 | Trascinare, lanciare, croce rossa, barra della quantità (diviso in 2g-4a trascinare e 2g-4b barra della quantità) | Nella finestra: le cose si spostano tra mappa, finestre e Avatar |
| 2g-5 | Menu: filmato iniziale, titoli di coda, Opzioni (scelta 3.3.1), nome dell'Avatar (scelta 3.3.2); diviso in 2g-5a filmati e titoli di coda, 2g-5b partita nuova con filmato e nome, 2g-5c il file delle opzioni e quello che cambiano, 2g-5d il pannello delle Opzioni | **Prova del maintainer**: **prova completa** e **finestra** |

Se un blocco viene grosso si divide in due pezzi (a e b), come nelle sessioni 11 e 12.

## Blocco 2g-1: fatto

- **`game/Items.kt`** (nuovo), porting di `game/items.rs` del fork: `dropKind` (posare, lanciare o croce rossa), `moveItem` verso un contenitore, la mappa o la figura dell'Avatar (`Place`), `splitTo` e `splitOnto` per i mucchi, `merge`, `ontoAvatar` (indossato se il posto è libero, se no nello zaino; senza zaino l'Avatar ne riceve uno), `equip` (quello che c'era va nello zaino), `stow`, `backpack`, `load` (il peso come lo mostra la bambola), `canPickUp`, `withinReach`, `nearAvatar`, `windowClosed`. Fuori portata la cosa si lancia (forza 64 − peso in decimi + forza, mira sbagliata secondo la destrezza) e vola con la gravità; chi è vicino vede quello che l'Avatar prende (`avatarStole`); posando partono gli eventi di contatto, `justMoved`, e quello che stava sopra cade. Le frasi di rifiuto sono quelle del fork ("You can't reach that.", "That's too heavy."...). L'Hackmover del fork (spostare tutto) non c'è.
- **`World.testFlight`** in `Collision.kt`: il lancio di prova che decide se un lancio arriva.
- **Test**: `RealItemsTest` (6) nella casa di Devon: cose fisse e lontane rifiutate, zaino e ritorno sul pavimento, baule e Avatar, indossare con il vecchio nello zaino, mucchio diviso e riunito, lancio fuori portata che atterra vicino al punto. Le tracce di inizio, Avatar, viaggi e salvataggi non cambiano (il tick non usa ancora `Items.kt`). 342 test.

## Blocco 2g-2: fatto

- **`RunItemsCommand.kt`** (nuovo): `--run-items`, `ItemsScript` e `itemsRun`. Dalla partita salvata sulla mappa 3, prima del primo tick sceglie le cose vicino all'Avatar (una leggera, una pesante, un baule pieno), poi a tick fissi: dice per ognuna delle 89 cose intorno se si può prendere e perché no, mette la cosa leggera nello zaino e la riposa dov'era, porta all'Avatar una cosa del baule e la rimette nel baule (e prova a metterla dentro sé stessa: rifiutato), indossa due elmi (il primo finisce nello zaino), divide un mucchio di 10 in 7 e 3 e lo riunisce, cerca dove lanciare la cosa pesante (da nessuna parte: è troppo pesante) e lancia quella leggera. Ogni esito è una riga `I` della traccia; alla fine le righe `W` e il salvataggio. Traccia (548151f0...) e salvataggio (39966308...) uguali al fork al primo colpo.
- **Configurazione** **prova oggetti** (20 configurazioni); la **prova completa** ha 10 passi e **17 righe**.
- **Test**: `RealItemsTest` con le mosse fisse confrontate col fork (7 prove). Al posto di `ItemsTest` senza gioco (tabella 6) bastano le prove sul gioco vero, che coprono portata, peso, posto e mucchi. 343 test, prova completa 17 `[OK]`.

## Blocco 2g-3a: fatto

Il blocco 2g-3 è stato diviso in due: **2g-3a** le finestre, **2g-3b** il bottone delle statistiche, l'indicatore di vita e mana e lo spostamento delle finestre.

- **`GumpWindows.kt`** (nuovo, `:shared-ui`), porting di `u8view/src/gumps.rs`: le finestre dei contenitori e la paperdoll, aperte e chiuse dagli script (`OpenGump`, `CloseGump`, `CloseItemGumps`), disegnate nel buffer della vista con la grafica di U8GUMPS e le cose dentro al loro posto (l'area di GUMPAGE.DAT). Nella paperdoll solo le cose indossate, scudo sopra e zaino sulla schiena della figura (che fa da zaino); i segni dell'editor (le trappole dei bauli) non si vedono. Una finestra si apre dov'era quando si è chiusa, se no accanto a quella in cui sta (a destra, a sinistra, sotto) o a scaletta vicino al centro; su una mappa nuova restano solo i posti delle cose dell'Avatar (per shape).
- **`GameSession`**: le finestre, la misura della vista dove si aprono, la chiusura delle finestre di cose sparite o lontane (1024 di traverso, 256 in altezza) con `windowClosed` per gli script, `windowHit` e `windowClick` (porta davanti; doppio clic usa la cosa, e il suo script la richiude).
- **`WorldView`**: disegna le finestre sopra il mondo e sotto frasi e domande; un clic dentro una finestra guarda la cosa (doppio clic la usa), sulla cornice la porta davanti (doppio clic la richiude); chi parla dentro una borsa ha la frase sopra di sé nella finestra.
- **`OriginalFiles`** copia anche `STATIC/GUMPAGE.DAT` in `original/`; **`ExtractedGame.gumpArea`** lo legge (senza il file: 8, 8, 80, 60 come il fork). Bisogna rifare l'estrazione (lo fa la prova completa).
- **Test**: `GumpWindowsTest` (3): il baule si apre con un doppio clic, un clic dentro guarda, un doppio clic sulla cornice lo richiude (flag della finestra tolta); doppio clic sull'Avatar apre la paperdoll e dallo zaino la sua finestra accanto; una finestra chiusa si riapre dov'era e la mappa nuova tiene solo i posti dell'Avatar. 346 test.

## Blocco 2g-3b: fatto

- **`GumpWindows`**: accanto alla paperdoll i numeri (forza, intelligenza, destrezza, armatura, vita, mana, peso) nei caratteri 0 e 12 del gioco, e il bottone (U8GUMPS 38); il bottone mostra l'indicatore di vita e mana (U8GUMPS 33) nell'angolo in basso a sinistra, con le barre nei colori del gioco. L'indicatore è grande come nell'originale (il fork lo raddoppia perché disegna l'interfaccia fuori dallo zoom del mondo; qui tutto è nel buffer della vista e cresce con lo zoom). Le finestre e l'indicatore si spostano (`moveBy`).
- **`GameSession`**: `windowClick` (bottone, cornice, indicatore: un doppio clic lo chiude e apre la paperdoll se non è aperta e nessuno script tiene fermo l'Avatar), `grabWindow`, `paperdollStats` (per l'Avatar l'armatura indossata, per un'altra persona quella della sua specie), `drawWindows`.
- **`WorldView`** e **`WorldScreen`**: trascinare con il tasto sinistro dalla cornice di una finestra (o dall'indicatore) sposta la finestra invece della vista (`grab`, `dragBy`, `release`).
- **`Equip.kt`**: `armourValue` (la tabella di ScummVM come il fork) e `World.armourClass`. **`ExtractedGame`**: `colours` (palette.json) e `weaponArmour` (weapons.json).
- **Test**: `ArmourTest` (1) e una prova nuova in `GumpWindowsTest`: i numeri della paperdoll, il bottone che mostra l'indicatore, la paperdoll spostata trascinandola, il doppio clic sull'indicatore che la riapre. 348 test.


## Blocco 2g-4a: fatto

Il blocco 2g-4 è stato diviso in due: **2g-4a** trascinare le cose con il mouse, **2g-4b** la barra della quantità (per i mucchi e per gli script che la chiedono).

- **`ItemDrag.kt`** (nuovo, `:shared-ui`), porting del trascinamento di `u8view` del fork: si prende una cosa dalla mappa (solo se la partita ha l'Avatar, non le persone vive) o da una finestra, con le regole di `canPickUp`; mentre la si porta si vede dove andrebbe (la sua figura trasparente dove cadrebbe, il puntatore del bersaglio se va lanciata, la croce rossa se non si può); lasciandola va su un mucchio uguale (si uniscono), dentro una finestra, sulla figura dell'Avatar (indossata o nello zaino), dentro un contenitore sulla mappa o per terra (posata o lanciata, con `Items.kt`). A gioco fermo (script che tengono fermo l'Avatar, guardando le altre mappe) non si prende niente.
- **`ScriptOverlay.notice`**: un avviso breve in alto al centro nei caratteri del gioco (2,5 secondi) con il motivo del rifiuto ("You can't move that.", "It won't go there."...).
- **`WorldView`**: trascinare con il tasto sinistro da una cosa la porta (`grab`, `dragBy`, `release`); dalla cornice di una finestra sposta la finestra; altrimenti sposta la vista come prima. `drawCarried` disegna quello che si porta, `mapThingAt` dice cosa c'è sotto un punto della mappa.
- **`GumpWindows`**: `itemAt` e `dropTarget` (in quale finestra e dove cadrebbe la cosa). **`ExtractedGame.cursors`** legge i puntatori estratti.
- **Test**: `DraggingTest` (2) nel gioco vero: dalla pentola di Devon all'Avatar (finisce nello zaino), poi dallo zaino aperto al pavimento accanto all'Avatar; una cosa fissa resta dov'è e compare l'avviso. 350 test.

## Blocco 2g-4b: fatto

- **`QuantitySlider.kt`** (nuovo, `:shared-ui`), porting di `u8view/src/slider.rs`: la barra "quanti?" dell'originale con la grafica di U8GUMPS (41 la finestra, 42 OK, 43 e 44 meno e più, 45 il cursore), al centro della vista, con il numero nel riquadro a sinistra nei caratteri del gioco. I bottoni, le frecce (o A e D) cambiano il numero, il cursore si trascina a scatti del passo, Home/PagGiù e Fine/PagSu vanno agli estremi, OK o Invio lo prendono, Esc o il tasto destro chiudono senza spostare niente. Finché è aperta il gioco è fermo e i tasti vanno solo a lei.
- **Mucchi**: lasciando un mucchio (monete, reagenti) la barra chiede quanti portarne, all'inizio tutti; chi ha visto è avvisato prima (`letGo`), poi la parte va dove è stata lasciata (`splitTo`, `splitOnto` su un altro mucchio, nello zaino se lasciata sulla paperdoll). `ItemDrag.drop` restituisce la barra da aprire, `ItemDrag.put` sposta e dice il motivo se non va.
- **Script**: `getSliderInput` (UiEvent.Slider) apre la barra con il minimo, il massimo e il passo dello script; lo script riceve il numero mostrato (anche con Esc, come ScummVM). Prima la partita viva lo ignorava e lo script restava fermo.
- **`GameSession`**: `slider` e `answerSlider`. **`WorldView`**: `slider`, `press`, `sliderTake`, `sliderCancel`; disegno sopra finestre e frasi. **`WorldScreen`**: tasti e mouse alla barra quando è aperta.
- **Test**: `QuantitySliderTest` (2, senza gioco: passi e limiti, la barra di uno script) e una prova nuova in `DraggingTest`: 10 monete nello zaino trascinate sul pavimento, la barra chiede quanti (10), il gioco è fermo, tre volte "meno" e OK: 7 per terra, 3 nello zaino. 353 test.

## Blocco 2g-5a: fatto

Il blocco 2g-5 è stato diviso in tre: **2g-5a** filmato iniziale e titoli di coda dal menu, **2g-5b** la partita nuova con il filmato e il nome dell'Avatar (scelta 3.3.2), **2g-5c** le Opzioni come il fork (scelta 3.3.1).

- **`FilmPlayer.kt`** (nuovo, `:shared-ui`), porting di `u8engine/src/film.rs` e `u8view/src/films.rs` sui file estratti nella sessione 6 (`films/intro.json`, le immagini PNG, le battute WAV): un'immagine resta `speed`/70 di secondo, le attese contano quindicesimi, dissolvenze verso il nero o il bianco, musica, effetti, le battute del Guardiano con i sottotitoli (carattere 6, centrati in 200 pixel da x 60, con il bordo). Un tasto, un clic, Esc o il tasto destro lo saltano. Dura circa un minuto e mezzo, come nel fork.
- **`CreditsRoll.kt`** (nuovo), porting di `u8view/src/credits.rs`: `credits.txt` (e `quotes.txt`, per quando ci saranno le voci del gioco finito) sale su uno schermo nero sotto il titolo della sua parte e una riga rossa, i nomi in giallo e i ruoli in rosso, con il brano 51 (113 per le citazioni). Alla fine, o saltati, si torna al libro.
- **`MenuBook`**: le voci 1 (filmato iniziale) e 5 (titoli di coda) danno `Action.Intro` e `Action.Credits`. **`WorldView`**: `film`, `roll`, `playFilm`, `rollCredits`, `skipShow`; mentre si vedono il gioco è fermo e alla fine torna la musica di prima. **`GameAudio`**: `film` (quello che chiede il filmato), `playTrack`, `playing`. **`ExtractedGame`**: `film(name)` e `rollLines(file)`.
- **Test**: `FilmAndCreditsTest` (3): il filmato va fino in fondo con le otto battute, il sottotitolo "world of Pagan" e il brano 49, in 80-100 secondi, come il test del fork; i titoli scorrono e finiscono; dal menu partono tutti e due e un tasto li salta tornando al libro. 356 test.

## Blocco 2g-5b: fatto

- **Partita nuova come l'originale** (scelta 3.3.2 A): nella **finestra**, se la partita è nuova e l'Avatar non ha un nome, prima parte il filmato iniziale, poi il libro chiede "Give thy name:" (`MenuBook.Page.NAME`: il logo a sinistra, la domanda e il nome con il trattino a destra, carattere 6, lettere che il gioco sa scrivere finché ci stanno). Esc non chiude la pagina: per cominciare serve un nome; Invio lo dà. Finché non c'è, il gioco è fermo. Lo stesso succede caricando "The Beginning..." dal diario. Se il filmato non è stato estratto si va subito al nome.
- **Il nome**: `SaveGame.avatarName` e `withAvatarName` (AVATAR.DAT, dal byte 6, 32 byte con lo zero finale, come `u8data/src/save.rs`); `GameSession.needsName` e `nameAvatar` (gli script lo dicono da subito con `MainActor::getName`); il salvataggio lo scrive in AVATAR.DAT, e una partita caricata con un nome non lo chiede più. Le partite senza nome scritto (le prove confrontate con il fork) restano identiche al byte.
- **`WorldView`** ha il parametro `askName` (la finestra lo accende, i test che giocano la scena di Devon no); `GameTick.newGame` ora si legge da fuori.
- **Test**: `NewGameTest` (1): filmato, poi la pagina del nome che non si chiude con Esc né con un nome vuoto, il nome scritto e corretto con Backspace, gli script e il libro che lo dicono, il salvataggio che lo tiene e la partita ricaricata che non lo chiede più. 357 test.

## Blocco 2g-5c: fatto

Le Opzioni (scelta 3.3.1 B, come il fork) sono state divise in due: **2g-5c** il file delle opzioni e quello che cambiano nel gioco, **2g-5d** il pannello nel libro.

- **`GameOptions.kt`** (nuovo, `:shared-ui`), porting della parte di `u8view/src/settings.rs` che in Kotlin fa già qualcosa: zoom, schermo intero, luminosità (gamma 0,3-3), musica, effetti, passi, voci, volume (0-1), sottofondo (0-1), tasti del mouse scambiati (mancini), arrampicata classica o migliorata. Si tengono in `games/u8/opzioni.txt` con le chiavi del fork (`music = true`, `climbing = classic`...): chiavi sconosciute ignorate, quelle mancanti col valore normale, i numeri strani riportati nei limiti. Le altre voci del fork (ridimensionamento, caratteri leggibili, trucchi, telecamera morbida, controller, tocco, Discord, lingua...) si aggiungono quando arrivano le parti che toccano. Il volume parte da 1 (il fork da 0,5), così il suono resta forte come prima.
- **Cosa cambiano**: `GameAudio.apply` (musica spenta che si ferma e riprende lo stesso brano, effetti e voci spenti, passi, volume su effetti, voci e filmati, sottofondo che scala i suoni che si ripetono); `JvmAudio.musicVolume` (il "master volume" General MIDI al sintetizzatore del JDK, ora aperto da noi e collegato al sequencer); la luminosità su tutta l'immagine (`WorldView`, una tabella di 256 valori); lo zoom alla partenza; lo schermo intero (la finestra del PC, `WindowPlacement.Fullscreen`); i tasti scambiati nella `WorldScreen`; l'arrampicata su `World.classic`.
- **`WorldView`**: `options`, `changeOptions` (valgono subito e si scrivono nel file), `onFullscreen`; `PaganApp` e `Main` passano la cartella `games/u8` e lo schermo intero.
- **Correzione**: trascinando con il tasto che guida l'Avatar (il destro) una cosa sotto il puntatore veniva presa e poi lasciata altrove; ora quel tasto non prende niente.
- **Test**: `GameOptionsTest` (2): il file si rilegge uguale e tiene i valori nei limiti, la tabella della luminosità; musica spenta e riaccesa, volume, effetti spenti, arrampicata migliorata, il file scritto e riletto da una vista nuova. 359 test.

## Blocco 2g-5d: fatto

- **`OptionsPanel.kt`** (nuovo, `:shared-ui`), porting di `u8view/src/panel.rs`: il pannello delle Opzioni sopra il gioco fermo, aperto dalla voce 4 del libro (chiuso, si torna al libro) o con F1 dal gioco. Ha le schede Grafica (zoom, schermo intero, luminosità), Suono (musica, volume, effetti, passi, voci, suoni di sottofondo), Comandi (tasti del mouse), Gioco (arrampicata) e Tasti (i comandi di questa versione). Le misure e i colori sono quelli del fork, le scritte usano i caratteri del gioco dentro il buffer. Frecce su e giù scelgono la riga, sinistra e destra cambiano il valore, Invio o Spazio lo fanno girare, Tab, PagSu, PagGiù o i numeri da 1 a 5 cambiano scheda. Esc, F1, Backspace, il tasto destro o un clic fuori lo chiudono; un clic sulle frecce o sulla riga cambia il valore. Le scritte del pannello sono in italiano, come gli avvisi del diario. Il carattere del gioco non ha `%` né `/`, quindi i volumi si leggono come numeri da 0 a 100.
- **`WorldView`**: `panel`, `openOptions`, `closeOptions`, `panelOut`, `changeSetting` (a passi come il fork: luminosità di 0,1, volume del 5%, sottofondo del 10%, zoom tra i passi della telecamera); `MenuBook` ha `Action.Options`; `WorldScreen` manda F1 e i tasti al pannello.
- **Test**: `OptionsPanelTest` (2): schede e righe; dal libro alle Opzioni, i valori che cambiano (volume che con Invio ricomincia da 0, luminosità, arrampicata), il clic fuori che torna al libro, F1 dal gioco che torna al gioco. `MenuBookTest` aggiornato (la voce 4 apre le Opzioni). 361 test, prova completa 17 `[OK]`.

## Fine della sessione 13

La sessione 13 è finita nel codice. La prova del maintainer, una sola:

1. Allineare la cartella del PC all'ultimo commit (`git fetch` e `git reset --hard origin/main`, oppure lo fa l'assistente).
2. Lanciare la configurazione **prova completa**: tutti i test (361) passano e il riepilogo ha **17 righe `[OK]`**. La nuova è "Oggetti: 9 mosse riuscite (zaino, baule, indossare, mucchi, lancio), 0 errori, traccia e salvataggio uguali al fork". La prova completa rifà anche l'estrazione, che ora copia `GUMPAGE.DAT`: serve alle finestre.
3. Lanciare la configurazione **finestra**:
   - parte il **filmato iniziale** (un tasto lo salta), poi il libro chiede **"Give thy name:"**: scrivere un nome e premere Invio; parte la scena di Devon, e quando gli script dicono il nome dell'Avatar usano quello;
   - **doppio clic sull'Avatar**: si apre la paperdoll; doppio clic sullo zaino: la sua finestra; il bottone sotto i numeri mostra l'indicatore di vita e mana; le finestre si spostano trascinandole dalla cornice;
   - **trascinare con il tasto sinistro** una cosa dalla casa di Devon (la pentola, un piatto) sull'Avatar o nello zaino, poi dallo zaino al pavimento; una cosa fissa non si prende e in alto compare il motivo; lontano si vede il mirino del lancio, dove non va la croce rossa;
   - un mucchio (se se ne trova uno) trascinato chiede **quanti** con la barra;
   - **Esc**: nel libro le voci 1 (filmato), 4 (Opzioni, anche con F1) e 5 (titoli di coda); nelle Opzioni provare musica, volume, luminosità e schermo intero, poi chiudere e riaprire la finestra: le opzioni restano (`games/u8/opzioni.txt`);
   - salvare con J e ricaricare: il nome dell'Avatar resta.
4. Dire all'assistente cosa non va come nel gioco.

Dopo: sessione 14 (combattimento).
