# Sessione 15: magie del motore, morte dell'Avatar e fine del gioco

*Scritto il 17 dicembre 2026.* È la nona sessione della [fase 2](06-fase-2-porting-rust-kotlin.md#3-ordine-del-porting), il blocco 2i (passo 2.8 della fase 2). Parte da quello che c'è dopo la [sessione 14](24-sessione-14-combattimento.md): si combatte, i mostri escono dalle uova, l'Avatar si cura e ha fame. Restano fuori le cose che il motore fa da solo per alcune magie e alcuni oggetti, la morte dell'Avatar, la fine del gioco e qualche tasto. Dopo questa sessione il gioco si può giocare dall'inizio alla fine. La sessione 16 sarà una prova lunga su una partita intera.

## 1. Cosa deve succedere

Alla fine della sessione, nella **finestra**:

- le cose che **esplodono** (i barili di polvere, le bombe, le trappole: `Item::explode` degli script, o una cosa esplosiva colpita) fanno lo scoppio, il botto e un colpo di fuoco e botta a chi è vicino; `igniteChaos` accende le fiasche d'olio intorno a un punto;
- le **palle di fuoco** di `TonysBalls` (la trappola delle palle che rimbalzano) volano, rimbalzano, si dividono e bruciano come nel fork;
- **Grant Peace**: l'Avatar alza le mani, lancia, e il giocatore **sceglie il bersaglio** con il puntatore del mirino; un non morto fa riposare tutti i non morti vicini, gli altri muoiono una volta su dieci, con fulmine e tuono;
- ogni script che chiede di **scegliere qualcosa** (`TargetGump::target`, anche alcune magie e oggetti) mostra il puntatore del mirino: un clic sceglie, Esc o il tasto destro rinuncia;
- chi cammina nella zona vicina fa partire le **piastre e le ragnatele** come l'Avatar (`people_contacts` del fork);
- quando l'Avatar **muore** cade, parte la musica della morte, poi compare la **lapide** dell'originale e infine il libro del menu, che resta aperto: si carica una partita o si esce. Nell'originale non c'è resurrezione: si ricarica;
- un nemico che muore mentre l'Avatar combatte fa partire la **musica della vittoria**;
- quando gli script dicono che il gioco è finito (`playEndgame`) parte il **filmato finale**, poi il menu;
- **F7** salva al volo e **F8** ricarica quel salvataggio (come il fork, posto 999); **I** apre lo zaino, **Z** la paperdoll, **K** usa il portachiavi, **B** il sacco a pelo e **R** l'oggetto del richiamo (tasti della versione 2.12, decisi in [docs/09](09-la-patch-2-12.md)), **Backspace** chiude la finestra in cima;
- i salvataggi tengono anche quello che l'originale non ha posto per salvare: la crescita di forza, destrezza e intelligenza, la cura e la fame, chi sta combattendo con chi, i mutaforma, l'Avatar appeso o a terra. Vanno in un file accanto al salvataggio, come nel fork (`U8SAVE.nnn.ou8`).

Resta fuori:

- i trucchi e i "contenuti restaurati" del fork, che sono opzioni sue e non dell'originale;
- il controller e il tocco, che arrivano con Android (fase 4).

## 2. Cosa c'è nel fork

| File del fork | Righe | Cosa fa | Cosa si porta |
| --- | --- | --- | --- |
| `u8engine/src/gravity.rs` (una parte) | ~50 | `explode` (scoppio, botto, colpo a chi è vicino), `explosive`, `ignite` | Tutto |
| `u8engine/src/fireball.rs` | 224 | Le palle di fuoco di BALLS.C: volo, rimbalzi, divisione, scoppio | Tutto |
| `u8engine/src/peace.rs` | 106 | Grant Peace: le mosse dell'Avatar, la scelta, i non morti, fulmine e tuono | Tutto |
| `u8engine/src/touch.rs` (una parte) | ~15 | `people_contacts`: i contatti di chi cammina nella zona vicina | Tutto |
| `u8engine/src/extra.rs` | 174 | Il file accanto al salvataggio | Tutto tranne i contenuti restaurati |
| `u8engine/src/usecode/intrinsics/misc.rs` (una parte) | ~15 | `target`, `playEndgame` | Tutto |
| `u8view/src/frame.rs` (una parte) | ~40 | La morte dell'Avatar: caduta, musica, lapide, menu | Tutto |
| `u8view/src/commands.rs`, `controls.rs` (una parte) | ~60 | F7, F8, I, Z, K, Backspace; il mirino | Tutto |

Sono circa 700 righe Rust, meno delle sessioni prima.

## 3. Scelte

### 3.1 Scelte dell'assistente (facilità e velocità)

- **Come nelle sessioni prima**: il motore in `:engine-u8` (`game/Explode.kt`, `game/Fireball.kt`, `game/Peace.kt`, `game/Extra.kt`), con le stesse regole e lo stesso ordine dei numeri a sorte del fork, così si confronta con il fork senza la finestra.
- **Il file accanto al salvataggio** ha lo stesso testo del fork (`open-ultima8 1`, `growth`, `recovery`, `target`, `changeling`, `avatar`), così un salvataggio fatto qui si carica nel fork e viceversa. Le righe dei contenuti restaurati del fork si leggono e si riscrivono uguali, senza usarle.
- **Il salvataggio rapido** è il posto 999 come nel fork, nella cartella dei salvataggi (`games/u8/salvataggi/`).
- **B e R**: come il tasto K, usano la prima cosa con quella shape tra quelle che porta l'Avatar (anche dentro lo zaino): il sacco a pelo e l'oggetto del richiamo. Le shape si cercano nel gioco in questa sessione.

### 3.2 Il confronto con il fork

- **`--run-combat`** si allunga: dopo quello che fa già, a tick fissi uno script fa esplodere un barile vicino all'Avatar, parte una palla di fuoco e l'Avatar lancia Grant Peace su una persona scelta dalla prova. La traccia scrive scoppi, colpi, palle e scelte; traccia e salvataggio devono essere uguali a quelli del fork, e anche il file accanto al salvataggio.
- La **prova completa** resta con **18 righe**: la riga "Combattimento" dice anche esplosioni, palle di fuoco e Grant Peace.

### 3.3 Da scegliere per il maintainer

Niente da scegliere: i tasti sono quelli del fork e della versione 2.12 (già decisi), il resto segue l'originale.

## 4. Classi e risorse

| # | Classe o file | Modulo | Cosa fa | Nuovo o cambiato |
| --- | --- | --- | --- | --- |
| 1 | `game/Explode.kt` | `:engine-u8` | `explode`, `ignite`; le cose esplosive colpite scoppiano | Nuovo |
| 2 | `game/Fireball.kt` | `:engine-u8` | Le palle di fuoco, porting di `fireball.rs` | Nuovo |
| 3 | `game/Peace.kt` | `:engine-u8` | Grant Peace, porting di `peace.rs` | Nuovo |
| 4 | `game/Extra.kt` | `:engine-u8` | Il file accanto al salvataggio, porting di `extra.rs` | Nuovo |
| 5 | `game/GameTick.kt` | `:engine-u8` | Le richieste `Explode`, `Ignite`, `Fireball`, `GrantPeace`; palle e Grant Peace a ogni tick; i contatti di chi cammina | Cambiato |
| 6 | `usecode/MiscIntrinsics.kt` | `:engine-u8` | `target` e `playEndgame` come il fork | Cambiato |
| 7 | `GameSession.kt`, `WorldView.kt`, `WorldScreen.kt` | `:shared-ui` | Il mirino, la morte con la lapide, il filmato finale, la musica della vittoria, F7, F8, I, Z, K, B, R, Backspace | Cambiati |
| 8 | `SaveSlots`, `FileSaveFolder` | `:shared-ui` | Il posto rapido e il file `.ou8` accanto al salvataggio | Cambiati |
| 9 | `RunCombatCommand.kt` | `:tools-extractor` | La prova del combattimento con scoppi, palle e Grant Peace | Cambiato |

## 5. Formati

Un solo formato nuovo, il file di testo accanto al salvataggio, uguale a quello del fork: una riga di intestazione, l'impronta del salvataggio a cui va (FNV-1a a 64 bit dei suoi byte), poi una riga per cosa (`growth s d i`, `recovery tick fame`, `target id preda fissa`, `changeling id forma attese`, `avatar dir hanging|down`). Se l'impronta non è quella del salvataggio (salvato di nuovo dal gioco originale), i numeri non si usano.

## 6. Test

| Test | Modulo | Gioco vero |
| --- | --- | --- |
| `RealExplodeTest`: lo scoppio colpisce chi è vicino e non chi è lontano; la fiasca d'olio si accende; una cosa esplosiva colpita scoppia | `:tools-extractor` | Sì |
| `RealFireballTest`: la palla vola verso il bersaglio, rimbalza su un muro, brucia una persona e scoppia | `:tools-extractor` | Sì |
| `RealPeaceTest`: le mosse dell'Avatar, la scelta, i non morti vicini colpiti | `:tools-extractor` | Sì |
| `ExtraTest`: il file si scrive e si rilegge uguale; con un'impronta diversa non si usa | `:engine-u8` | No |
| `--run-combat` uguale al fork (traccia, salvataggio e file accanto) | `:tools-extractor` | Sì |
| `TargetAndDeathTest`: il mirino sceglie e rinuncia; la morte porta alla lapide e al menu; F7 e F8 | `:shared-ui` | Sì |

## 7. Casi limite

- **Il mirino aperto e Esc**: rinuncia (lo script riceve 0), non apre il menu.
- **Morire con il menu aperto**: la lapide aspetta che il menu si chiuda, come nel fork.
- **F8 senza salvataggio rapido**: un avviso in alto, niente altro.
- **Salvare durante una magia**: Grant Peace e le palle non si salvano (non lo fa neanche l'originale); al caricamento non ci sono.
- **Un salvataggio senza file accanto** (fatto dall'originale o prima di questa sessione): crescita, cura e fame ripartono da zero, come prima.

## 8. Blocchi

| Blocco | Cosa si fa | Cosa si vede alla fine |
| --- | --- | --- |
| 2i-1 | `Explode.kt` e i contatti di chi cammina | Nei test: scoppi e fiasche come nel fork |
| 2i-2 | `Fireball.kt` | Nei test: le palle volano e rimbalzano come nel fork |
| 2i-3 | `Peace.kt`, `target` e `playEndgame` nel motore | Nei test: Grant Peace con una scelta data dal test |
| 2i-4 | `Extra.kt`: il file accanto al salvataggio | Nei test: si scrive e si rilegge |
| 2i-5 | `--run-combat` allungato, uguale al fork | La traccia, il salvataggio e il file accanto sono uguali a quelli del fork |
| 2i-6 | Nella finestra: mirino, morte e lapide, filmato finale, vittoria, F7, F8, I, Z, K, B, R, Backspace | **Prova del maintainer**: **prova completa** e **finestra** |

Se un blocco viene grosso si divide in due pezzi (a e b).

## Blocco 2i-1: fatto

- `game/Explode.kt`: `explode` (lo scoppio, shape 578 fotogrammi 20-34, uno dei due botti 31 o 158, la cosa distrutta se richiesto, un colpo di botta e fuoco da 6 a 11 a chi è entro 160) e `ignite` (le fiasche d'olio 592 entro 160 si usano). Le richieste `Explode` e `Ignite` degli script ora fanno qualcosa; una cosa esplosiva colpita scoppia; il teschio che scoppia esplode.
- I contatti: ognuno ha il suo appoggio (`GameTick.footing` è ora una mappa per personaggio) e, dopo i combattimenti, tutti quelli nella zona vicina fanno partire piastre e ragnatele come l'Avatar (`people_contacts` del fork).
- Il programma di confronto del fork ha le stesse cose; le tracce e i salvataggi di tutte le prove restano uguali (nessuna delle prove fa esplodere qualcosa né porta una persona su una piastra).
- **Test**: `RealExplodeTest` (2): lo scoppio ferisce chi è vicino e non chi è lontano e toglie la cosa; senza distruggere la cosa resta e lo scoppio si vede. 387 test; prova completa 18 `[OK]`.

## Blocco 2i-2: fatto

- `game/Fireball.kt`: le palle di fuoco di `TonysBalls` come BALLS.C nel fork. La palla (260, il fotogramma è il tipo) nasce nel primo punto libero intorno al punto dato, con la scia di fiamme (261) se la varietà lo chiede, e insegue l'Avatar accelerando di uno per tick fino a 25. Contro una persona: i tipi 1 e 4 bruciano (da 5 a 10 di fuoco) e scoppiano, il tipo 2 si ferma 3 secondi e poi si divide, gli altri rimbalzano. Due palle che si incontrano scoppiano se una è calda; contro il resto rimbalzano, e una volta su 20 scoppiano. Lo scoppio dura 7 tick, poi palla e fiamme spariscono.
- La richiesta `Fireball` degli script ora fa partire la palla; un cambio di mappa le toglie tutte. Le palle volano dopo la cura e prima dei bagliori, nello stesso punto del tick del fork.
- Il programma di confronto del fork ha le palle (`inc/fireball.rs`); tracce e salvataggi delle prove restano uguali.
- **Test**: `RealFireballTest` (1): la palla con la scia insegue l'Avatar, lo brucia o scoppia, e alla fine non resta niente. 388 test; prova completa 18 `[OK]`.

## Blocco 2i-3: fatto

- `game/Peace.kt`: Grant Peace come nel fork. La richiesta `GrantPeace` fa alzare le mani all'Avatar (CAST1), poi lanciare (CAST3), poi abbassarle (CAST2) mentre chiede il bersaglio con `TargetGump::target`; il processo aspetta la scelta. Su un non morto colpisce tutti i non morti entro 768 con la vita del bersaglio (vicino al trono di Khumash-Gor i suoi fantasmi si accendono e il trono cambia), sugli altri uccide una volta su dieci; se colpisce, fulmine e tuono.
- `target` e `playEndgame` c'erano già nel motore (mettono in coda `UiEvent.Target` e `UiEvent.Endgame`); la finestra li userà nel blocco 2i-6. `UiEvent.Victory` (la musica della vittoria) c'era dalla sessione 14.
- Il programma di confronto del fork ha Grant Peace (`inc/peace.rs`; `wait_on` e `woken` della macchina resi pubblici); tracce e salvataggi delle prove restano uguali.
- **Test**: `RealPeaceTest` (1): le mosse dell'incantesimo, la richiesta del bersaglio, il fantasma scelto riposa e quello vicino è colpito. 389 test; prova completa 18 `[OK]`.

## Blocco 2i-4: fatto

- `game/Extra.kt`: il file accanto al salvataggio con lo stesso testo del fork (`open-ultima8 1`, `save` con l'impronta FNV-1a a 64 bit dei byte del salvataggio, `growth`, `recovery`, `avatar dir hanging|down`, `target`, `changeling`). `applyExtra` prende i numeri solo se l'impronta è quella del salvataggio; le righe `restored` del fork si tengono sempre e si riscrivono uguali.
- `Avatar.restoreHanging` e `restoreDown`: l'Avatar torna appeso o a terra com'era (restore di `avatar.rs`).
- `SaveSlots` scrive `U8SAVE.nnn.ou8` accanto a ogni salvataggio e lo rilegge; ha anche il posto rapido 999 (senza descrizione, per F7 e F8 del blocco 2i-6). Il diario salva e carica con il file accanto.
- **Test**: `RealExtraTest` (2): il file si scrive, non si usa con un'altra impronta, con la sua sì e si riscrive uguale; l'impronta è quella FNV-1a del fork. 391 test.

## Blocco 2i-5: fatto

- **`--run-combat`** si allunga: al tick 300 un barile (shape 579) messo a 128 a ovest dell'Avatar esplode (`Request.Explode`), al tick 330 parte una palla di fuoco (`Request.Fireball` tipo 1, varietà 2: con la scia), al tick 400 l'Avatar lancia Grant Peace e al mirino si risponde con la persona colpita all'inizio; all'ultimo tick una riga `I` dice la vita dell'Avatar e della persona.
- `OpeningRunner.run` ha il parametro `target` (chi si sceglie quando il gioco chiede un bersaglio; 0 come prima). Il programma di confronto ha lo stesso campo.
- Nella prova l'Avatar muore per lo scheletro prima del tick 300, come nel fork: la prova copre così anche la morte. Lo scoppio ferisce la persona (da 40 a 33); Grant Peace su di lei non fa nulla (una volta su dieci uccide chi non è un non morto).
- Nuove impronte: traccia `5f672457…`, salvataggio `febffec2…` e file accanto `6ba4c170…` (il programma di confronto ora scrive anche il `.ou8` come `extra.rs`), tutte uguali al fork. Riga del riepilogo aggiornata.
- **Test**: 391, 0 falliti; prova completa 18 `[OK]`.

## Blocco 2i-6: diviso in due

Il blocco della finestra è grosso: **2i-6a** mirino, morte con la lapide, filmato finale e musica del combattimento; **2i-6b** F7 e F8, i tasti I, Z, K, B, R e Backspace, poi la prova del maintainer.

## Blocco 2i-6a: fatto

- **Mirino**: quando uno script chiede di scegliere qualcosa (`TargetGump::target`, anche Grant Peace) `GameSession.targeting` tiene il processo e il puntatore diventa il mirino (U8MOUSE 34). Un clic sceglie la cosa sotto (in una finestra o sulla mappa) se è nello schermo 320x200 dell'originale intorno all'Avatar, altrimenti il mirino resta; Esc o il tasto destro rinunciano (lo script riceve 0) e Esc non apre il menu. Col mirino non si prendono cose e non si combatte.
- **Morte dell'Avatar** (`GameSession.Death`, come `frame.rs` del fork): mentre cade parte il lamento (MUSIC.FLX 44); 10 secondi dopo la caduta i colori tornano normali (`Fade.reset`) e compare la **lapide** (U8GUMPS 27, carattere 11, "HERE LIES*THE AVATAR*REST IN PEACE"), che va via solo con un tasto; poi il libro del menu, che resta aperto finché non si carica o comincia una partita. Con il menu aperto la lapide aspetta.
- **Filmato finale**: con `playEndgame` i colori tornano normali e parte `films/endgame`, poi il menu.
- **Musica**: in guardia suona la musica del combattimento (98) e quella degli script aspetta; un nemico che cade fa suonare la vittoria (109) una volta, poi di nuovo il combattimento (`AudioOut.music(midi, then)`, su Java Sound con il meta evento di fine brano).
- **Correzione**: nel blocco 2h-5b i tasti **C, F, G** erano finiti per sbaglio dentro la gestione del pannello delle Opzioni, quindi nella finestra non facevano niente (i test chiamavano direttamente la funzione e non se ne accorgevano). Ora vanno con il mondo libero, come previsto.
- **Test**: `TargetAndDeathTest` (3: mirino sceglie e rinuncia; morte, lapide che non va via con un clic, menu che resta; filmato finale) e un test nuovo in `GameAudioTest` (combattimento, vittoria, morte). 395 test.

## Blocco 2i-6b: fatto

- **F7** salva al volo nel posto rapido (`U8SAVE.999` con il file `.ou8` accanto, come il fork), non durante una scena, con una domanda o una pagina aperta, col mirino o con l'Avatar morto ("Non adesso."). **F8** ricarica quel salvataggio, anche dopo la morte con il menu aperto; se non c'è, un avviso.
- **I** apre lo zaino, **Z** la paperdoll (lo script dell'Avatar), **K**, **B** e **R** usano la prima cosa con la shape del portachiavi (79), del sacco a pelo (534) e dell'oggetto del richiamo (833) tra quelle che porta l'Avatar, guardando dentro le borse (le shape sono quelle delle classi KEYRING, BEDROLL e RECALL degli script). Valgono solo con il mondo libero e nessuno script che tiene fermo l'Avatar, come WORLD.C.
- **Backspace** mette via pagine e frasi (le domande restano) e chiude le finestre.
- La scheda **Tasti** delle Opzioni e la riga in alto hanno i tasti nuovi.
- **Test**: due test nuovi in `TargetAndDeathTest` (F7 e F8 anche dopo la morte; I, Z, il tasto di una cosa portata, Backspace). 397 test, prova completa 18 `[OK]`.

## Fine della sessione 15

La sessione 15 è finita nel codice. Con questa il gioco si dovrebbe poter giocare dall'inizio alla fine sul PC; la sessione 16 sarà una prova lunga di una partita intera. La prova del maintainer, una sola, che vale anche per la sessione 14:

1. Allineare la cartella del PC all'ultimo commit (`git fetch` e `git reset --hard origin/main`, oppure lo fa l'assistente).
2. Lanciare la configurazione **prova completa**: tutti i test (397) passano e il riepilogo ha **18 righe `[OK]`**. La riga "Combattimento" ora dice anche "esplosione, palla di fuoco e Grant Peace" e "traccia, salvataggio e file accanto uguali al fork".
3. Lanciare la configurazione **finestra** e, finita la scena di Devon:
   - le prove della sessione 14 ([Fine della sessione 14](24-sessione-14-combattimento.md#fine-della-sessione-14)): **C**, **F**, **G**, **Ctrl**, doppi clic, freccia rossa (C, F e G ora vanno davvero);
   - in guardia la **musica cambia** (combattimento); se un nemico muore suona la **vittoria**, poi di nuovo il combattimento; riposta l'arma torna la musica di prima;
   - **F7**: in alto "Salvato al volo"; muoversi un po', poi **F8**: si torna dov'era;
   - **I** apre lo zaino, **Z** la paperdoll, **Backspace** chiude tutto; **K**, **B**, **R** usano portachiavi, sacco a pelo, oggetto del richiamo se l'Avatar li ha;
   - farsi uccidere (per esempio colpendo le guardie): l'Avatar cade con il **lamento**, dopo una decina di secondi la **lapide** "Here lies the Avatar", un tasto la toglie e viene il **menu**, che non si chiude con Esc; **F8** (o il diario) ricarica;
   - quando si incontra uno script che chiede di scegliere (per esempio una magia), il puntatore diventa il **mirino**: clic sceglie, Esc o tasto destro rinuncia.
4. Dire all'assistente cosa non va come nel gioco.

Dopo: sessione 16, una partita lunga per trovare quello che manca; poi fase 3 (l'italiano nel gioco) e fase 4 (Android).
