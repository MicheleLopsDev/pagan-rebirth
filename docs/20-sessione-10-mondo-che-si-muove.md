# Sessione 10: il mondo che si muove

*Scritto il 15 dicembre 2026.* Quarta sessione della [fase 2](06-fase-2-porting-rust-kotlin.md#3-ordine-del-porting). Chiude il passo 2.3 e apre il 2.4: è il blocco 2d. Parte da quello che ha fatto la [sessione 9](19-sessione-9-funzioni-native-e-mondo-vivo.md): nella finestra si guarda, si usa, si parla e si legge, ma tutto è fermo. I personaggi non fanno gesti, il fuoco non brucia, non si sente niente, e gli script che muovono la telecamera o cambiano i colori vengono saltati.

## 1. Cosa deve succedere

Alla fine della sessione, nella **finestra**:

- la **partita nuova comincia come nel gioco**: parte l'uovo "FIRST" vicino alla spiaggia, l'Avatar è fermo (stasi), la telecamera scivola verso Devon, Devon saluta e fa la sua domanda, poi la telecamera torna sull'Avatar;
- i **personaggi fanno le azioni** che chiedono gli script (le animazioni di ANIM.DAT): Devon gesticola quando parla, chi viene usato si gira, chi muore cade;
- lo **scenario si anima** da solo: il fuoco, l'acqua, le bandiere, le torce, come in ScummVM;
- le **uova** intorno all'Avatar partono quando è nel loro raggio (l'Avatar però non si muove ancora: si muove nel passo 2.4);
- gli **effetti** compaiono e spariscono: scintille, spruzzi, fumo;
- la **telecamera** segue chi dicono gli script e scivola dove vogliono;
- i **colori** cambiano come vogliono gli script: dissolvenze al nero, temporali, lampi. Così la tabella delle funzioni native arriva a **192 su 192**;
- si **sente** il gioco: effetti sonori, musica, e la voce registrata dove c'è.

Restano fuori, come già scritto in [fase 2](06-fase-2-porting-rust-kotlin.md#3-ordine-del-porting): l'Avatar guidato dal giocatore, salti, cadute e voli (gravità), il combattimento (passo 2.4); i percorsi a piedi dei personaggi, l'orologio e gli orari (passo 2.5); i cambi di mappa, i salvataggi, inventario e menu (passo 2.6).

Ho controllato con una prova nel container: l'inizio della partita nuova usa animazioni, telecamera, un suono e due frasi con la domanda di Devon, **ma nessuna camminata**. Quindi l'inizio si può fare tutto in questa sessione.

## 2. Cosa c'è nel fork

| File del fork | Righe | Cosa fa | Cosa si porta |
| --- | --- | --- | --- |
| `world/actors.rs` | 725 | Le azioni di ANIM.DAT fatte per gli script: `play`, `queue`, `stopActing`, `waitOnActing`, il fotogramma di un'azione, l'ultima azione, i passi | Tutto tranne armi disegnate sopra i personaggi e bersagli del combattimento (circa 500 righe) |
| `usecode/host.rs` | 502 | Le parti di `WorldHost` lasciate alle risposte di riserva nella sessione 9 | Le 14 funzioni dei personaggi (`play`, `queue`, `busy`, `animFrame`...) |
| `world/scenery.rs`, `eggs.rs`, `fast_area.rs` | 306 | Scenario animato, uova, area veloce | Già portati nella sessione 9: qui si fanno **girare** a ogni tick |
| `game.rs` (parte di `tick`) e `game/events.rs` | circa 200 | Il tick del gioco: uova, area veloce, scenario, azioni, script, nell'ordine dell'originale; l'inizio della partita nuova | Solo le parti di questa sessione |
| `sprites.rs` | 133 | Gli effetti (SpriteProcess di ScummVM) | Tutto |
| `camera.rs` | 168 | Dove guarda la vista: segue una cosa, o scivola dove la mette uno script | Tutto |
| `fade.rs`, `usecode/intrinsics/palette.rs` | 271 | Dissolvenze e lampi (una matrice di colori), le 7 funzioni native che mancano | Tutto |
| `u8view/src/audio.rs` | 743 | Musica, effetti e voce, con volume e posizione secondo la telecamera | Da riscrivere sulla piattaforma (vedi 3.3) |

In tutto circa 1.500 righe da portare e 400-500 da scrivere per la finestra e l'audio.

## 3. Scelte

### 3.1 Scelte dell'assistente (facilità e velocità)

| Cosa | Scelta | Perché |
| --- | --- | --- |
| Dove sta il tick del gioco | Una classe `GameTick` in `:engine-u8` (mondo, macchina, uova, scenario, azioni, effetti, telecamera, colori) che `GameSession` chiama 30 volte al secondo | Si prova nei test senza finestra, e servirà uguale su Android |
| Animazioni dei personaggi | Il fotogramma lo cambia il mondo (come nel fork); la finestra ridisegna e basta | Un solo posto dove si muovono le cose |
| Ridisegno | La scena si aggiorna solo per le cose cambiate, non si rifà tutta | Con fuoco e acqua che si animano la scena cambia a ogni tick: rifarla tutta (13 ms) sarebbe troppo |
| Colori | La matrice si applica al buffer finito, pixel per pixel, prima di mostrarlo | Gli atlanti restano come sono; un buffer da 640 x 400 si fa in meno di un millisecondo |
| Camminate degli script | Come adesso: finite subito, il personaggio resta dov'è | L'inizio della partita non ne ha; i percorsi veri sono del passo 2.5 |

### 3.2 Il confronto con il fork

Come nelle sessioni 8 e 9, un comando nuovo, `--run-opening`, fa partire l'inizio della partita nuova nella mappa 3 e lo fa girare per 900 tick (30 secondi), con le stesse risposte automatiche di `--run-world` (frasi lette subito, ultima risposta alle domande). Ogni tick scrive le cose cambiate (posizione, shape, fotogramma, flag), quello che vede il giocatore, il lavoro per il gioco, la telecamera e la matrice dei colori. Il programma di confronto in Rust (solo nel container) fa lo stesso con il mondo, la macchina, `tick_acting`, `animate`, uova ed effetti del fork, nello stesso ordine di `Game::tick`. Le due impronte devono essere uguali.

Anche `--run-world` cambia: con le azioni vere dei personaggi nel `WorldHost` (anche nel programma Rust, che torna quello originale del fork) la traccia ha una nuova impronta, che si ricontrolla.

L'audio non si confronta: si prova a orecchio.

### 3.3 Da scegliere per il maintainer

**1. Come suona sul PC.**

| | A. Java Sound (consigliata) | B. Una libreria audio (per esempio OpenAL con LWJGL) |
| --- | --- | --- |
| Dipendenze | Nessuna: è già nel JDK | Una in più, con librerie native per ogni sistema |
| Effetti e voce | `Clip` per i WAV estratti, mescolati dal sistema | Mescolati dalla libreria, con più controllo su volume e posizione |
| Musica | Il sintetizzatore MIDI del JDK (General MIDI): suona come un MIDI, non come la scheda AdLib del 1994 | Serve comunque un sintetizzatore o un SoundFont a parte |
| Su Android (fase 4) | Si riscrive con `SoundPool` e `MediaPlayer`, come già deciso nella sessione 7 | Uguale |

Consiglio **A**: niente da installare, ed è abbastanza per sentire il gioco. Se più avanti la musica non piace, si può aggiungere un SoundFont scelto da te, senza cambiare il resto.

**Scelto il 15 dicembre 2026: A**, Java Sound (il maintainer ha detto di proseguire con la proposta).

**2. Quanto è grande la sessione.** Propongo **una sessione sola con quattro blocchi** (sotto), con l'audio per ultimo. Se preferisci arrivare prima alla prova, l'audio può diventare la sessione 11. La do per buona salvo obiezioni. **Tenuta così**: l'audio è il blocco 2d-4.

## 4. Classi e risorse

| # | Classe | Modulo | Cosa fa | Dal fork |
| --- | --- | --- | --- | --- |
| 1 | `Acting` (in `world/`) | `:engine-u8` | Le azioni in corso dei personaggi, la coda, chi aspetta, i fotogrammi di ANIM.DAT, i passi | `world/actors.rs` |
| 2 | `WorldHost` | `:engine-u8` | Le 14 funzioni dei personaggi, ora vere | `usecode/host.rs` |
| 3 | `Sprites` | `:engine-u8` | Gli effetti, con il processo che gli script aspettano | `sprites.rs` |
| 4 | `GameCamera` | `:engine-u8` | Segui, fermati, scivola; il punto da guardare | `camera.rs` |
| 5 | `Fade` e `PaletteIntrinsics` | `:engine-u8` | La matrice dei colori e le 7 funzioni native | `fade.rs`, `palette.rs` |
| 6 | `GameTick` | `:engine-u8` | Un tick del gioco, nell'ordine dell'originale, e l'inizio della partita nuova | `game.rs`, `game/events.rs` |
| 7 | `MapScene` | `:engine-u8` | In più: cambiare una cosa sola senza rifare la scena | Nuovo |
| 8 | `RunOpeningCommand` | `:tools-extractor` | `--run-opening`, la configurazione **prova inizio** e una riga in più nella **prova completa** | Nuovo |
| 9 | `GameSession`, `WorldView` | `:shared-ui` | Il tick vero, la telecamera del gioco, i colori sul buffer | Esistono: si allargano |
| 10 | `GameAudio` e `JvmAudio` | `:shared-ui` | Cosa suonare (dagli `UiEvent` di suono e musica e dalle frasi con voce) e come suonarlo sul PC | `u8view/src/audio.rs`, riscritto |

## 5. Formati

Nessun formato nuovo. Si leggono dalla cartella estratta `anim.json` (già letto per `facing`), `sounds/` e `sounds.json`, `music/` e `music.json`, `speech/` e `speech.json`.

## 6. Test

| Cosa | Dove | Con il gioco vero |
| --- | --- | --- |
| Azioni: fotogrammi, coda, fine, chi aspetta viene svegliato, azioni che non si fermano | `:engine-u8` | No (test del fork con dati scritti a mano) |
| Effetti, telecamera, matrice dei colori | `:engine-u8` | No (test del fork) |
| `--run-opening` uguale al fork | `:tools-extractor` | Sì |
| `--run-world` con le azioni vere uguale al fork | `:tools-extractor` | Sì |
| La finestra: l'inizio della partita arriva alla domanda di Devon | `:shared-ui` | Sì (se c'è la cartella estratta) |
| Suoni e musica | A orecchio, nella prova finale | Sì |

## 7. Casi limite

- **Un'azione che lo shape non ha** (manca in ANIM.DAT): finisce subito, come nel fork.
- **Uno script che aspetta un personaggio che non c'è più**: viene svegliato, come nel fork.
- **Un uovo di teletrasporto** nel raggio: si segnala e non si fa (i cambi di mappa sono del passo 2.6).
- **Un suono che non c'è** nella cartella estratta: si salta in silenzio.
- **La finestra si chiude a metà di una dissolvenza**: niente da salvare, si riparte dalla partita nuova.

## 8. Blocchi

| Blocco | Cosa | Cosa si vede |
| --- | --- | --- |
| 2d-1 | `Acting`, `WorldHost` intero, `Sprites`, `MapScene` che cambia una cosa sola; `--run-world` ricontrollato | Nella finestra Devon gesticola quando parla |
| 2d-2 | `GameTick` (uova, area veloce, scenario, azioni, effetti), `GameCamera`, inizio della partita nuova, `--run-opening` e **prova inizio** | Il fuoco brucia, l'acqua si muove, la partita comincia come nel gioco |
| 2d-3 | `Fade` e le 7 funzioni della palette (192 su 192), colori sul buffer | Dissolvenze e lampi |
| 2d-4 | `GameAudio` e `JvmAudio`: effetti, musica, voce | Si sente il gioco. **Prova del maintainer**: **prova completa** e la **finestra** (l'inizio della partita, Devon, suoni e musica) |

Come al solito l'assistente scrive tutto il codice, a blocchi, con un commit e un push alla fine di ognuno, e lascia una sola prova a fine sessione.

## Blocco 2d-1: fatto

**Codice** (tutto in `:engine-u8`, salvo dove detto):

| File | Cosa c'è |
| --- | --- |
| `world/Moves.kt` | `Point`, `WALK_STEP` e le mosse che controllano gli urti: `tryMoveAir`, `tryMove`, `tryWalk`, `frameStep`, `stepFrom` (da `collision.rs`) |
| `world/Acting.kt` | `ActorState` (chi combatte, azioni in corso e in coda, chi le aspetta, ultima azione e direzione, suoni dei passi) e le funzioni del mondo: `play`, `playPart`, `playBackwards`, `queue`, `queued`, `waitOnActing`, `stopActing`, `tickActing`, `animFrame`, combattimento e bersagli (da `world/actors.rs`) |
| `world/Monsters.kt` | I 29 mostri del gioco (punti ferita, destrezza, schieramento...) che `createActor` usa per i personaggi creati dagli script |
| `world/Sprites.kt` | Gli effetti a tempo: `startSprite` mette una cosa usa e getta, `tickSprites` ne cambia il fotogramma e la toglie alla fine, svegliando lo script che aspetta (da `sprites.rs`, senza le fiamme del Flame Sting, che sono del combattimento) |
| `world/World.kt`, `world/Actors.kt` | `people` e `sprites` nel mondo; la direzione di un personaggio tiene quella della sua ultima azione quando il fotogramma non la dice |
| `usecode/WorldHost.kt` | Le 14 funzioni dei personaggi ora vere: `createActor`, `inCombat`, `setInCombat`, `target`, `setTarget`, `fightingNear`, `busy`, `lastAnim`, `stopActing`, `play`, `waitOnActing`, `queued`, `queue`, `animFrame` |
| `usecode/WorldRunner.kt` | A ogni tick, prima degli script, le azioni vanno avanti di un passo e chi le aspettava viene svegliato, come `Game::tick` del fork |
| `render/MapScene.kt`, `render/SceneIndex.kt` | `MapScene.update(posto, cosa, sparita)`: cambia una cosa sola (anche nuova, in fondo) e solo le sue celle dell'indice; gli spaccati dei tetti si rifanno solo se cambia un tetto |
| `:shared-ui` `GameSession.kt`, `WorldView.kt` | La scena ha un posto per ogni voce del mondo e si aggiorna solo dove il mondo è cambiato (prima si rifaceva tutta, circa 13 ms); a ogni tick azioni ed effetti vanno avanti; gli effetti chiesti dagli script partono davvero. Camminate e telecamera restano "fatte subito" fino al blocco 2d-2 |

**Confronto con il fork**: il programma Rust è tornato al `host.rs` originale del fork, con lo stesso passo delle azioni prima degli script. Le due tracce di `--run-world` (192 cose, 384 eventi, 1.400 righe) sono uguali; la nuova impronta è in `FORK_WORLD_TRACE_SHA256`.

**Test**: 278 in tutto (`:engine-u8` 182, `:content-pack` 53, `:tools-extractor` 36, `:shared-ui` 7). Nuovi:

- `ActingRangeTest` (5): i fotogrammi delle azioni semplici, che girano in tondo e a due passi; lo spostamento di un fotogramma.
- `MapSceneUpdateTest` (3): spostare, togliere e aggiungere una cosa dà lo stesso disegno di una scena rifatta da capo.
- `RealActingTest` (4, con il gioco vero, dai test del fork `tests/people.rs`): una guardia di Tenebrae cammina e resta girata dove cammina; una posa da incantesimo tiene la sua direzione; un'azione in coda sveglia lo script che la aspetta; un effetto mostra i fotogrammi giusti per il tempo giusto e poi sparisce.

**Nella finestra** (provata nel container): la mappa 3 si disegna come prima, il doppio clic su Devon apre il suo saluto.

## Blocco 2d-2: fatto

**Codice**:

| File | Cosa c'è |
| --- | --- |
| `:engine-u8` `game/GameCamera.kt` | La telecamera degli script: segue una cosa (l'Avatar, chi parla), si ferma in un punto, scivola in 25 tick partendo e arrivando piano; arrotonda come il fork |
| `:engine-u8` `game/GameTick.kt` | Un tick del gioco nell'ordine di `Game::tick`: al primo la partita nuova (l'Avatar della partita nuova come l'originale, l'uovo FIRST con l'Avatar fermo, l'evento `cachedIn` di ogni cosa), poi orologio, azioni, scenario animato, uova, area veloce ogni 10 tick, effetti, script con quello che chiedono (telecamera, effetti, fine delle azioni; camminate, voli e chiamate date per fatte), telecamera e gesti di chi parla |
| `:engine-u8` `game/OpeningRunner.kt` | Fa girare l'inizio della partita per 900 tick e ne scrive la traccia |
| `:engine-u8` `usecode/TraceText.kt` | Le righe `Q` e `U` delle tracce, ora in comune tra `--run-world` e `--run-opening` |
| `:tools-extractor` `RunOpeningCommand.kt` | `--run-opening`, la configurazione **prova inizio** e la sesta riga della **prova completa** |
| `:shared-ui` `GameSession.kt`, `WorldView.kt` | La finestra usa `GameTick`: nella mappa 3 parte la scena iniziale, e la vista va dove la porta la telecamera del gioco (in mezzo si può guardare in giro con i tasti) |

**Non ancora** (passo 2.4): orari dei personaggi, camminate, girovagare, cure, combattimento, voli, terremoti e cambi di mappa (le uova di teletrasporto si segnalano soltanto). L'opzione "restore" del fork (cose rimesse al loro posto) resta fuori: nel fork è spenta per una partita nuova.

**Confronto con il fork**: un programma Rust nuovo (solo nel container) fa la stessa parte di `Game::tick` con il mondo, la macchina degli script, le uova, l'area veloce e la telecamera del fork. Le due tracce dei primi 900 tick (5.676 righe: Devon che saluta, la domanda, la telecamera che va a guardare la folla sul molo e torna sull'Avatar) sono uguali, impronta `FORK_OPENING_TRACE_SHA256`.

**Test**: 283 in tutto (`:engine-u8` 183, `:content-pack` 53, `:tools-extractor` 39, `:shared-ui` 8). Nuovi: `GameCameraTest` (arrotondamento), `RealOpeningTest` (traccia uguale al fork, Avatar fermo fino alla domanda di Devon, telecamera che segue e scivola), `GameSessionTest` (la scena iniziale nella finestra, fino alla fine; il clic su Devon dopo la scena).

**Nella finestra** (provata nel container): aperta la mappa 3, la vista scivola verso Devon, che saluta e fa la sua domanda.

## Blocco 2d-3: fatto

**Codice**:

| File | Cosa c'è |
| --- | --- |
| `:engine-u8` `usecode/Fade.kt` | `Fade`: la matrice dei colori (tre righe di rosso, verde, blu e costante, 0x800 = 1), le dissolvenze con la loro priorità, le 7 tinte (grigio, senza rosso, pioggia, tempesta di fuoco, saturato, due scambi di canali) e i colori pieni. `Inverter`: lo schermo che si capovolge, un passo ogni due tick, e l'intreccio delle righe a metà giro |
| `:engine-u8` `usecode/PaletteIntrinsics.kt` | Le 7 funzioni native: `fadeToBlack`, `fadeFromBlack`, `fadeToWhite`, `fadeFromWhite`, `fadeToPaletteTransform`, `lightningBolt`, `invertScreen`. Ora le funzioni native sono **192 su 192** (le altre 4 righe della tabella non hanno funzione nemmeno nel fork) |
| `:engine-u8` `usecode/UsecodeVm.kt` | La macchina tiene `fade` e `inverter` e li fa avanzare a ogni tick, prima dei timer, come il fork |
| `:engine-u8` `render/FadePainter.kt` | Ricolora il buffer già disegnato con la matrice, come lo shader del fork, e lo capovolge |
| `:shared-ui` `GameSession.kt`, `WorldView.kt` | La finestra applica colori e capovolgimento su tutto (mondo, frasi, domande e pagine) |
| `:engine-u8` `game/OpeningRunner.kt` | La traccia di `--run-opening` ha anche le righe `P` (matrice dei colori) e `V` (capovolto) quando cambiano |

**Confronto con il fork**: il programma Rust non lascia più fuori le funzioni della palette. `--run-world` ha una nuova impronta (alcune cose della mappa 3 aspettano una dissolvenza), di nuovo uguale al fork riga per riga. I primi 30 secondi della partita non usano la palette: la traccia di `--run-opening` resta la stessa.

**Test**: 289 in tutto (`:engine-u8` 189, `:content-pack` 53, `:tools-extractor` 39, `:shared-ui` 8). Nuovi: `FadeTest` (dissolvenza a nero e ritorno con il lampo che aspetta, dal fork; le tinte; lo schermo capovolto e di nuovo dritto) e `FadePainterTest` (identità, nero, bianco, grigio, righe capovolte).

## Blocco 2d-4: fatto

**Codice** (tutto in `:shared-ui`):

| File | Cosa c'è |
| --- | --- |
| `GameAudio.kt` | Cosa suonare, come il fork (`u8view/src/audio.rs` e `frame.rs`): effetti (`sounds/NNN.wav`), passi più bassi (0,5 camminando, 0,8 correndo), suoni di sottofondo a un quarto (quelli che si ripetono, la clessidra, le gocce), volume degli script, musica per numero (`music.json`, 0 ferma, un brano che suona già resta), voci registrate dei Titani, delle statue e del Guardiano (le frasi di `speech.json` più lunghe che compongono tutta la frase, unite con un respiro). Un suono che non c'è si salta. `AudioOut` è il "come", con `AudioOut.Silent` per i test |
| `JvmAudio.kt` | Il "come" sul PC con Java Sound: un `Clip` per suono, il sintetizzatore MIDI del JDK per la musica, tutto su un filo a parte; senza scheda audio resta in silenzio |
| `GameSession.kt`, `WorldView.kt`, `WorldScreen.kt`, `Platform.kt` | Gli eventi di suono degli script e i suoni dei fotogrammi vanno a `GameAudio`; cambiando mappa si ferma tutto; la finestra apre l'audio e lo chiude alla fine |

**Non ancora**: la posizione dei suoni (destra, sinistra, lontano), il volume regolabile dal giocatore, la musica del combattimento e la fanfara (arrivano con le parti del gioco che le usano).

**Test**: 294 in tutto (`:engine-u8` 189, `:content-pack` 53, `:tools-extractor` 39, `:shared-ui` 13). Nuovi in `GameAudioTest`: le frasi registrate, i WAV uniti, musica, fuoco che si sostituisce, passi e volumi, suono mancante, la voce di un Titano, e l'inizio della partita che fa partire la musica del molo e il fuoco del campo.

## Fine della sessione 10

La sessione 10 è finita nel codice. La prova del maintainer, una sola:

1. Allineare la cartella del PC all'ultimo commit (come al solito: `git fetch` e `git reset --hard origin/main`, oppure lo fa l'assistente).
2. Lanciare la configurazione **prova completa**: tutti i test (294) passano e il riepilogo ha **13 righe `[OK]`**. L'ultima, nuova, è "Inizio partita: ... uguale al fork".
3. Lanciare la configurazione **finestra**. Nella mappa 3:
   - parte la musica del molo e si sente il fuoco del campo;
   - la vista scivola verso Devon, che si sveglia, saluta gesticolando e fa la sua domanda;
   - si risponde con il mouse o con i tasti 1 e 2; dopo "Goodbye." Devon parla della folla sul molo, la vista va a guardarla e poi torna sull'Avatar.
4. Dire all'assistente come suonano musica ed effetti (volume, qualità del MIDI del JDK) e se qualcosa nella scena non va come nel gioco.

