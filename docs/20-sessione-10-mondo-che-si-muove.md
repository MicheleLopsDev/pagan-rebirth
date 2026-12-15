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

**2. Quanto è grande la sessione.** Propongo **una sessione sola con quattro blocchi** (sotto), con l'audio per ultimo. Se preferisci arrivare prima alla prova, l'audio può diventare la sessione 11. La do per buona salvo obiezioni.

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
