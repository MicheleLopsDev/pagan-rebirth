# Sessione 12: il mondo intero

*Scritto il 16 dicembre 2026.* Sesta sessione della [fase 2](06-fase-2-porting-rust-kotlin.md#3-ordine-del-porting): è il blocco 2f. Parte da quello che ha fatto la [sessione 11](21-sessione-11-avatar-e-menu.md): l'Avatar si guida, salta e cade, gli script fanno camminare le persone, il menu e il diario salvano e caricano. Però il gioco vive su **una mappa sola**: le uova di teletrasporto e le porte tra le mappe non portano da nessuna parte, le persone non seguono i loro orari e chi dovrebbe girovagare resta fermo.

Il 16 dicembre il maintainer ha chiesto di arrivare fino al gioco finito ("arriviamo a finire il gioco"). Quello che nella sessione 11 era stato messo da parte per la "sessione 12" è troppo per una sessione sola, quindi l'assistente lo divide in due:

- **sessione 12** (questa): il mondo intero, cioè cambi di mappa, orari delle persone e girovagare;
- **sessione 13**: inventario (zaino, borse, paperdoll, prendere, posare e indossare) e le altre voci del menu (filmato iniziale, titoli di coda, opzioni).

Poi il combattimento (sessione 14), la traduzione italiana dentro il gioco (fase 3) e Android (fase 4).

## 1. Cosa deve succedere

Alla fine della sessione, nella **finestra**:

- l'Avatar **cambia mappa** come nel gioco: le uova di teletrasporto, le porte e le scale tra le mappe e gli script (per esempio quando Devon o un sacerdote lo porta altrove) lo portano sull'altra mappa, con tutto quello che ha addosso;
- ogni mappa visitata **resta com'era** quando si è usciti: se si torna indietro le cose spostate sono dove le si è lasciate;
- le **persone sulle altre mappe** sono vive per gli script: uno script può chiedere di qualcuno che sta altrove, spostarlo, farlo arrivare (per esempio chi viene teletrasportato dove sta l'Avatar);
- l'**orologio** del gioco gira, e a ogni ora del gioco ogni persona (su qualunque mappa) fa il suo **orario**: va al lavoro, a mangiare, a dormire, come nell'originale;
- chi deve **girovagare** gironzola intorno al suo posto, con pause;
- il **salvataggio** tiene tutte le mappe visitate, e caricando si riparte dalla mappa dove è l'Avatar.

Restano fuori, per le prossime sessioni:

- **inventario**, zaino, paperdoll, prendere e posare le cose, libri a pagina intera (sessione 13);
- le voci del menu **Filmato iniziale**, **Opzioni** e **Titoli di coda** (sessione 13);
- **combattimento**, mostri che nascono dalle uova, colpi, morte e resurrezione (sessione 14): la richiesta `Hatch` resta segnalata e basta.

## 2. Cosa c'è nel fork

| File del fork | Righe | Cosa fa | Cosa si porta |
| --- | --- | --- | --- |
| `u8engine/src/game/travel.rs` | 266 | Le mappe visitate tenute com'erano (`visited`), entrare in una mappa (`enter`: gli script legati alla mappa si fermano, l'area veloce e la telecamera ripartono), chi arriva da un'altra mappa (`arrivals`), portare qui una persona (`fetch`), teletrasporto dell'Avatar (`teleport`, `move_avatar`) con quello che porta, `refresh_fast`, `avatar_jumped` | Tutto, tranne `resume_fights` (combattimento: sessione 14) |
| `u8engine/src/game/clock.rs` | 100 | L'ora del gioco, l'evento `schedule` di ogni persona viva a ogni ora (su qualunque mappa), le camminate | Orari e `redraw_sleepers` (le camminate ci sono già) |
| `u8engine/src/spawn.rs` (una parte) | ~60 | Il girovagare (`start_loitering`, `loiter`, `stop_loitering`): una strada breve con il pathfinder, una pausa, un'altra strada | Solo il girovagare; i mostri delle uova vanno nella sessione 14 |
| `u8engine/src/usecode/host.rs` (una parte) | ~80 | `WorldHost.others`: le persone sulle altre mappe (leggerle, cambiarle, il mondo dell'altra mappa costruito quando serve) | Tutto |
| `u8engine/src/game/events.rs` (una parte) | ~60 | Le richieste `Teleported`, `AvatarTo`, `TeleportToEgg`, `Fetch`, `Loiter`, `SetHour` | Tutte e sei |
| `u8engine/src/world.rs` (una parte) | ~30 | `entered`, `left`: un mondo lasciato e ripreso | Tutto |
| `u8engine/src/persist.rs` | 314 | Salvare più mappe | C'è già (blocco 2e-5a): si passa la lista delle mappe visitate |

In Kotlin oggi `GameTick` ha un mondo solo e `WorldHost` vede solo quello; le richieste di cambio mappa arrivano e non fanno niente.

## 3. Scelte

### 3.1 Scelte dell'assistente (facilità e velocità)

- **Un `Travel` accanto a `GameTick`**: tiene le mappe visitate (`Map<Int, World>`) e sa entrare in una mappa. `GameTick.world` diventa la mappa attuale (cambia quando l'Avatar cambia mappa). Così il resto del tick non cambia.
- **I mondi si costruiscono solo quando servono**, come nel fork: una mappa mai vista si costruisce quando l'Avatar ci entra o quando uno script tocca qualcuno che sta lì. Serve una funzione che dà il mondo di una mappa (`ExtractedGame.world`), passata a `GameTick` all'inizio.
- **Gli orari partono a ogni cambio di ora del gioco**, come lo Scheduler dell'originale; caricando un salvataggio si aspetta l'ora successiva (come il fork), mentre la partita nuova li fa partire subito.
- **La finestra segue il gioco**: quando l'Avatar cambia mappa, `WorldView` rifà la scena della nuova mappa (senza fare una partita nuova come adesso con PagSu e PagGiù).
- **Salvataggio**: `SaveWriter.snapshot` riceve già una lista di mondi: la mappa attuale per prima, poi quelle visitate.

### 3.2 Il confronto con il fork

Come nelle sessioni precedenti, un programma Rust solo nel container fa la stessa parte del gioco e scrive una traccia; le impronte devono essere uguali.

- **`--run-travel`**: parte dalla mappa 3 senza l'uovo dell'inizio, con l'orologio a pochi secondi dallo scoccare di un'ora, e:
  1. allo scoccare dell'ora tutte le persone di tutte le mappe fanno il loro `schedule` (molte vengono spostate su altre mappe, alcune cominciano a girovagare);
  2. l'Avatar viene mandato su un'altra mappa con un teletrasporto (`TeleportToEgg`), ci cammina un po' e torna indietro;
  3. si scrivono anche le righe delle mappe visitate (chi c'è e dove, chi è nel vuoto) e alla fine il salvataggio, confrontato con quello del fork come in `--save-check`.

  Il programma Rust fa lo stesso con `travel.rs`, `clock.rs` e il girovagare del fork.
- La **prova completa** passa da 15 a **16 righe**.

### 3.3 Da scegliere per il maintainer

**3.3.1 PagSu e PagGiù nella finestra.** Adesso servono a guardare le altre mappe e fanno ogni volta una partita nuova su quella mappa. Con le mappe che si visitano davvero non va più bene. Tre modi:

- **A (consigliata): solo guardare.** PagSu e PagGiù mostrano un'altra mappa com'è adesso nella partita, a gioco fermo; Home (o Esc) torna all'Avatar e il gioco riparte. Non si cambia niente della partita. Utile per controllare i cambi di mappa e per curiosare.
- **B: come il fork.** La partita passa sull'altra mappa senza l'Avatar: gli script girano lì, l'Avatar resta dov'era. È uno strumento di prova del fork, e nel gioco vero può confondere.
- **C: tolti.** La finestra mostra solo la mappa dell'Avatar, come il gioco originale.

**Scelta del maintainer (2026-12-16): A, solo guardare.**

## 4. Classi e risorse

| # | Classe o file | Modulo | Cosa fa | Nuovo o cambiato |
| --- | --- | --- | --- | --- |
| 1 | `game/Travel.kt` | `:engine-u8` | Mappe visitate, `enter`, `arrivals`, `fetch`, `teleport`, `moveAvatar`, `avatarJumped` | Nuovo |
| 2 | `game/GameTick.kt` | `:engine-u8` | `world` diventa la mappa attuale; le richieste di cambio mappa, `Fetch` completo, `Loiter`, `SetHour`; orari a ogni ora; girovagare | Cambiato |
| 3 | `game/Schedules.kt` | `:engine-u8` | L'evento `schedule` a ogni ora, `redraw_sleepers` | Nuovo |
| 4 | `world/Loiter.kt` | `:engine-u8` | Il girovagare: strada breve, pausa, altra strada | Nuovo |
| 5 | `usecode/WorldHost.kt` | `:engine-u8` | Le persone sulle altre mappe (`others`) | Cambiato |
| 6 | `world/World.kt` | `:engine-u8` | `entered`, `left` | Cambiato |
| 7 | `save/SaveWriter.kt` | `:engine-u8` | `save` passa tutte le mappe visitate | Cambiato |
| 8 | `ExtractedGame.kt` | `:content-pack` | `play` dà a `GameTick` il modo di costruire le altre mappe | Cambiato |
| 9 | `GameSession.kt`, `WorldView.kt`, `WorldScreen.kt` | `:shared-ui` | La finestra segue la mappa dell'Avatar; PagSu e PagGiù secondo la scelta 3.3.1 | Cambiati |
| 10 | `RunTravelCommand.kt` | `:tools-extractor` | `--run-travel`, la configurazione **prova viaggi**, una riga in più nella **prova completa** | Nuovo |

## 5. Formati

Nessun formato nuovo. I salvataggi con più mappe sono quelli dell'originale (NONFIXED.DAT ha una voce per mappa; le persone stanno nella cache degli oggetti con la loro mappa), già scritti da `SaveWriter`.

## 6. Test

| Test | Modulo | Gioco vero |
| --- | --- | --- |
| `RealTravelTest`: un teletrasporto porta l'Avatar sull'altra mappa con quello che ha addosso; tornando, la prima mappa è com'era; chi uno script manda dall'Avatar arriva | `:tools-extractor` | Sì |
| `RealScheduleTest`: allo scoccare di un'ora ogni persona viva fa il suo `schedule`, anche sulle mappe non ancora viste; caricando un salvataggio aspetta l'ora dopo | `:tools-extractor` | Sì |
| `LoiterTest`: chi girovaga si muove intorno al suo posto e fa le pause; si ferma se il suo script finisce | `:engine-u8` | No |
| `--run-travel` uguale al fork | `:tools-extractor` | Sì |
| Salvare dopo un viaggio e ricaricare: tutte e due le mappe come erano | `:tools-extractor` | Sì |
| Nella finestra: l'Avatar passa su un'altra mappa e la vista lo segue | `:shared-ui` | Sì |

## 7. Casi limite

- **Uno script porta l'Avatar via e continua**: lo script che ha chiesto il viaggio resta vivo, gli altri legati alla vecchia mappa si fermano (i numeri degli oggetti valgono per mappa).
- **Una persona mandata su una mappa non ancora costruita**: va nel vuoto della sua mappa con la mappa di arrivo segnata, e arriva quando l'Avatar ci entra (`arrivals`).
- **Il teletrasporto verso una destinazione che non c'è**: non succede niente, come nel fork (si scrive un avviso).
- **Le finestre aperte** (`GUMP_OPEN`) si chiudono uscendo da una mappa.
- **Le creature nate dalle uova** e quello che gli script hanno lasciato nel vuoto spariscono cambiando mappa (servirà davvero con i mostri, sessione 14).
- **Il salvataggio fatto su una mappa diversa da quella di partenza**: si ricarica sulla mappa dell'Avatar (già così dal blocco 2e-5b).

## 8. Blocchi

| Blocco | Cosa si fa | Cosa si vede alla fine |
| --- | --- | --- |
| 2f-1 | `Travel` e `WorldHost.others`: mappe visitate, entrare, arrivi, `fetch`, persone sulle altre mappe; `GameTick` con la mappa attuale | Nei test: le persone sulle altre mappe rispondono agli script |
| 2f-2 | Teletrasporti dell'Avatar (`TeleportToEgg`, `AvatarTo`, `Teleported`, `avatarJumped`) con quello che porta; il salvataggio con tutte le mappe | Nei test: l'Avatar va e torna, e il salvataggio tiene le due mappe |
| 2f-3 | Orari (`Schedules`, `SetHour`) e girovagare (`Loiter`) | Nei test: allo scoccare dell'ora le persone partono |
| 2f-4 | `--run-travel` e la configurazione **prova viaggi** uguali al fork; prova completa con 16 righe | La traccia è uguale a quella del fork |
| 2f-5 | La finestra segue l'Avatar sulle altre mappe; PagSu e PagGiù secondo la scelta 3.3.1 | **Prova del maintainer**: **prova completa** e **finestra** (cambiare mappa, tornare, salvare su un'altra mappa e ricaricare) |

Se un blocco viene grosso si divide in due pezzi (a e b), come nella sessione 11.

## Blocco 2f-1: fatto

- **`world/Elsewhere.kt`** (nuovo): `WorldSource` (da dove vengono le mappe non ancora costruite, le persone come sono salvate, quello che portano, la loro ultima azione) ed `Elsewhere`, le altre mappe in ordine di numero, con `built` e `whereIs`.
- **`World`**: `entered`, `left()` (niente più vivo, via le azioni in corso, gli effetti e le cose usa e getta) e `remove` che toglie anche combattimento, azioni e ultima azione, come il fork.
- **`WorldHost`**: `world` cambia con la mappa; con `others` gli script leggono e cambiano le persone delle altre mappe (`item`, `setItem`, `home`, `setEthereal`), come `host.rs` del fork.
- **`UsecodeVm.killForMapChange`**: entrando in una mappa vanno avanti solo gli script di scena, dell'Avatar e quello che lo ha portato lì.
- **`game/Travel.kt`** (nuovo): `enter`, `arrivals`, `fetch`, `teleport`, `moveAvatar`, porting di `travel.rs`.
- **`GameTick`**: `world` è la mappa attuale, `elsewhere` le altre, `cachedIn` dopo ogni cambio di mappa, area veloce ricalcolata subito, `Fetch` completo (con l'evento dell'area veloce che gira subito). `ExtractedGame.worldSource` e `OpeningRunner(source = ...)`.
- **Confronto col fork**: il programma di confronto passa adesso le altre mappe agli script come il gioco vero; inizio partita, prova dell'Avatar, mondo e salvataggi restano uguali al fork, con le stesse impronte.
- **Test**: `RealTravelTest` (2): l'Avatar va su un'altra mappa con le sue cose e torna sulla stessa mappa di prima; gli script vedono una persona di un'altra mappa e `fetch` la porta qui. 329 test, prova completa 15 `[OK]`.
- I teletrasporti chiesti dagli script e dalle uova si collegano nel blocco 2f-2.

## Blocco 2f-2: fatto

- **`GameTick`**: le uova di teletrasporto portano davvero l'Avatar (prima si segnalavano soltanto); le richieste degli script `TeleportToEgg`, `AvatarTo` (lo script che lo manda va avanti sulla mappa nuova) e `Teleported`: per l'Avatar `avatarJumped` sposta subito l'area veloce dove arriva, per gli altri `redrawSleepers` ridisegna il letto da cui sono stati tolti (letto 567, persona 7), come il fork.
- **`SaveWriter.save`**: salva la mappa attuale e tutte quelle visitate; chi combatte lo dicono tutte le mappe.
- **Test**: `RealTravelTest` ora ha 4 prove: in più, un uovo di teletrasporto porta sull'altra mappa (ma non appena arrivati con un teletrasporto sopra di lui), e il salvataggio fatto sull'altra mappa si rilegge con tutte e due le mappe uguali. Le tracce di inizio partita e Avatar non hanno teletrasporti, quindi restano uguali al fork. 331 test, prova completa 15 `[OK]`.
- Il confronto col fork di un viaggio intero (andare, tornare, salvare) arriva con `--run-travel` nel blocco 2f-4.

## Blocco 2f-3: fatto

- **`game/Schedules.kt`** (nuovo): `schedule` (a ogni ora di gioco l'evento `schedule` di tutte le persone vive e non messe via, qui o sulle altre mappe; chi combatte lontano dall'area veloce smette prima), `Loiter`, `startLoitering`, `stopLoitering`, `stopWalking` e `loiter` (camminata breve fino a 10 passi da 32, poi pausa di 4-7 secondi), porting di `clock.rs` e `spawn.rs`.
- **`GameTick`**: `scheduled` (la partita nuova fa il primo giro subito, una salvata allo scoccare dell'ora, come il fork), `loiters` in ordine di numero; richieste `Loiter` e `SetHour`; un ordine di camminata ferma il girovagare; chi viene messo via smette di girovagare e di camminare. Entrando in una mappa riparte lo Scheduler.
- **Confronto col fork**: il programma di confronto fa anche orari e girovagare; la prova dell'Avatar non cambia (in 20 secondi non scocca l'ora), l'inizio partita sì: nuove impronte `FORK_OPENING_TRACE_SHA256` (d859fc22...) e `FORK_SAVE_OPENING_SHA256` (a01e7ece..., il salvataggio tiene anche le mappe costruite dagli orari), uguali tra Kotlin e fork.
- **Test**: `RealScheduleTest` (2): allo scoccare dell'ora `schedule` parte per tutti, Avatar compreso e anche chi sta su un'altra mappa; chi girovaga si muove. 333 test, prova completa 15 `[OK]`.

## Blocco 2f-4: fatto

- **`RunTravelCommand.kt`** (nuovo): `--run-travel` e `TravelScript`. Partita salvata sulla mappa 3 a 30 tick dalle 10; allo scoccare dell'ora tutti fanno il loro `schedule` (le persone toccano 12 mappe); al tick 60 un `TeleportToEgg` porta l'Avatar sulla mappa 40, lì camminando entra nell'uovo che lo riporta sulla 3; al tick 300 di nuovo, e di nuovo torna. Alla fine le righe `W` (chi c'è su ogni mappa e dove) e il salvataggio con tutte le mappe. Traccia (4681546f...) e salvataggio (6b7f63be...) uguali al fork.
- **`OpeningRunner`**: `startClock`, `before` (per chiedere lavoro al gioco come uno script) e le righe della mappa dove si è adesso.
- **`GameTick`**: i passi dell'Avatar si prendono dall'Avatar di adesso (dopo un teletrasporto è nuovo), come il fork: era l'unica differenza trovata dal confronto.
- **Configurazione** **prova viaggi** (19 configurazioni); la **prova completa** ha 9 passi e 16 righe.
- **Test**: `RealTravelTest` con il viaggio intero confrontato col fork (5 prove). 334 test, prova completa 16 `[OK]`.

## Blocco 2f-5: fatto

- **`GameSession`**: una sola partita per tutta la sessione della finestra (si rifà solo caricando dal diario). Il mondo che si vede è quello dove gioca l'Avatar; quando lui cambia mappa la sessione passa con lui e rifà la scena (`takeMapChange`). `show(map)` fa guardare un'altra mappa com'è adesso nella partita (una visitata com'è stata lasciata, le altre come sono salvate, senza costruirle per la partita), con il gioco fermo e niente clic; `game` si legge da fuori (per i test).
- **`WorldView`**: la vista segue l'Avatar sulle altre mappe; PagSu e PagGiù guardano le altre mappe a gioco fermo (scelta 3.3.1 A), arrivando alla mappa dell'Avatar si torna a giocare; Home o Esc tornano all'Avatar; guardando un'altra mappa frasi e domande non si mostrano, frecce e WASD spostano la vista, la riga in alto lo dice. **`WorldScreen`**: tasto Home.
- **Test**: `GameSessionTest` con due prove nuove (PagSu e PagGiù a gioco fermo con ritorno all'Avatar; la vista segue l'Avatar sulla mappa 12); la prova di targhe e libri ora porta l'Avatar sulle mappe 12 e 41 invece di farci una partita nuova. 336 test.
- Provato nella finestra nel container: PagGiù mostra la mappa 4 a gioco fermo, senza le frasi della mappa 3; Esc torna sulla mappa 3 e la scena di Devon riprende da dove era.

## Fine della sessione 12

La sessione 12 è finita nel codice. La prova del maintainer, una sola:

1. Allineare la cartella del PC all'ultimo commit (`git fetch` e `git reset --hard origin/main`, oppure lo fa l'assistente).
2. Lanciare la configurazione **prova completa**: tutti i test (336) passano e il riepilogo ha **16 righe `[OK]`**. La nuova è "Viaggi: 15 secondi tra 12 mappe con orari e teletrasporti, 0 errori, traccia e salvataggio uguali al fork": è il controllo automatico dei cambi di mappa.
3. Lanciare la configurazione **finestra**:
   - PagGiù e PagSu mostrano le altre mappe com'è adesso la partita, con il gioco fermo (la riga in alto lo dice); Home o Esc tornano all'Avatar e il gioco riparte da dove era;
   - finita la scena di Devon, salvare con J, spostarsi, ricaricare dal diario: tutto come nella sessione 11;
   - chi vuole provare un cambio di mappa a mano: il passaggio più vicino all'inizio è a circa x 11.500, y 1.700 della mappa 3 (le coordinate sono nella riga in alto), verso nord; la strada è lunga e non è stata provata a piedi.
4. Dire all'assistente cosa non va come nel gioco.

Dopo: sessione 13 (inventario e le altre voci del menu), poi sessione 14 (combattimento).
