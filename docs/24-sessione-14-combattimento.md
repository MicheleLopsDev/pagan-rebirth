# Sessione 14: combattimento

*Scritto il 16 dicembre 2026.* È l'ottava sessione della [fase 2](06-fase-2-porting-rust-kotlin.md#3-ordine-del-porting), il blocco 2h (passo 2.7 della fase 2). Parte da quello che c'è dopo la [sessione 13](23-sessione-13-inventario-e-menu.md): l'Avatar prende, posa, indossa e lancia le cose, e il menu ha tutte le sue voci. **Non si combatte ancora.** L'Avatar sa già mettersi in guardia, colpire, calciare e parare (sessione 11), ma il colpo non arriva a nessuno. Gli script che colpiscono (`receiveHit`) non fanno niente, i mostri non escono dalle uova e nessuno attacca.

In questa sessione arriva il combattimento. Nella sessione 15 arriva il resto che serve per finire il gioco: morte e resurrezione dell'Avatar, le magie fatte dal motore (palle di fuoco, Grant Peace), esplosioni e fuochi, la scelta del bersaglio delle magie, il filmato finale, il salvataggio rapido e i tasti che mancano. Dopo, una prova lunga su una partita intera.

## 1. Cosa deve succedere

Alla fine della sessione, nella **finestra**:

- con **C** (o con un doppio clic destro sull'Avatar) l'Avatar estrae l'arma o la ripone, come nell'originale. Il puntatore diventa rosso e **l'arma impugnata si vede** in mano all'Avatar, disegnata con WPNOVLAY.DAT come nell'originale;
- in guardia, un **doppio clic sinistro colpisce**, un **doppio clic destro calcia**, il **tasto sinistro tenuto para**; il tasto destro dietro l'Avatar lo fa indietreggiare (comandi del fork, che sono quelli dell'originale);
- il colpo **arriva**: alla prima persona davanti, altrimenti alla prima cosa che non è fissa, con il danno calcolato come nel fork. Il fork segue la lettura che ScummVM fa dell'originale: arma, forza, destrezza, armatura, i tipi di danno (lama, botta, fuoco, non morti, magia, Slayer, perforante) e le difese. Le cose colpite vengono spinte via;
- chi è colpito **reagisce**: barcolla, para, sanguina, muore con la sua animazione e lascia quello che porta. Chi è vicino e dalla sua parte **accorre** (`call_for_help`);
- chi è in guardia e non è l'Avatar **combatte da solo**, come nel fork (CombatProcess di ScummVM): sceglie il nemico secondo lo schieramento, si avvicina con il pathfinder dell'originale, si gira, colpisce quando arriva e riprende fiato prima del colpo dopo. I mutaforma si nascondono da albero e prendono la figura dell'Avatar;
- i **mostri escono dalle uova** quando gli script li fanno schiudere. Prendono un posto libero tra i personaggi, come nei salvataggi dell'originale, con vita e destrezza tirate a sorte dalla loro specie. Escono di scena quando lasciano la zona vicina o l'Avatar cambia mappa. Morendo lasciano il loro bottino, e i non morti si rialzano dove l'originale li fa rialzare;
- l'Avatar **si cura piano**: un punto di vita al minuto e uno di mana ogni mezzo minuto, con la fame che sale e il cibo che la cala (`feedAvatar`). La forza, la destrezza e l'intelligenza **crescono** con l'uso (`grow`);
- l'indicatore di vita e mana e i numeri della paperdoll seguono tutto questo.

Resta fuori, per la sessione 15:

- la **morte dell'Avatar**, con la schermata e il ritorno al menu, e la resurrezione;
- le magie che il motore fa da solo (palle di fuoco di `TonysBalls`, Grant Peace), le esplosioni e i fuochi (`Explode`, `Ignite`), la scelta del bersaglio (`UiEvent.Target`) e i terremoti;
- il filmato finale e la vittoria, il salvataggio rapido (F7, F8), i tasti I e Z (zaino e paperdoll);
- i trucchi e i "contenuti restaurati" del fork, che sono opzioni sue e non dell'originale.

## 2. Cosa c'è nel fork

| File del fork | Righe | Cosa fa | Cosa si porta |
| --- | --- | --- | --- |
| `u8engine/src/combat.rs` | 565 | Il colpo che arriva (`swing`, `swing_target`), le ferite (`receive_hit`: danno, armatura, difese, sangue, morte, spinta alle cose), la chiamata d'aiuto, il tipo di difesa, la crescita delle caratteristiche | Tutto |
| `u8engine/src/fight.rs` | 490 | Chi combatte da solo: bersaglio, avvicinarsi, girarsi, colpire, riprendere fiato; mutaforma; finta morte | Tutto |
| `u8engine/src/spawn.rs` | 483 | Mostri dalle uova (`hatch_monster`, `make_monster`), posti liberi tra i personaggi, uscita di scena, morte di un mostro (bottino, `monster_died`), non morti che si rialzano (`rise`), chiamate delle animazioni (fantasmi, teschi) | Tutto tranne il vagare (`loiter`), che c'è già dalla sessione 12 |
| `u8engine/src/heal.rs` | 61 | La cura lenta e la fame | Tutto |
| `u8engine/src/monsters.rs` | 105 | I dati dei mostri per shape | C'è già (`Monsters.kt`, sessione 10) |
| `u8engine/src/npc.rs` (una parte) | ~120 | Il pathfinder dell'originale passo per passo (`Dos`), usato da chi si avvicina al nemico | La parte che serve a `fight.rs` |
| `u8engine/src/game/events.rs` (una parte) | ~10 | `Hit`, `SetDead`, `Hatch`, `Grow`, `Feed`, `Created` dalle richieste degli script | Tutto |
| `u8engine/src/avatar.rs` (una parte) | ~40 | Dove si disegna l'arma impugnata (`weapon_overlay`) | Tutto |
| `u8view/src/controls.rs` (una parte) | ~120 | I comandi del combattimento: C, doppio clic destro sull'Avatar, parata, colpo, calcio, indietreggiare, puntatore rosso | Tutto |
| `u8render/src/painter.rs` (una parte) | ~40 | L'arma disegnata sopra l'Avatar | Tutto |

In Kotlin ci sono già:

- dalla sessione 11, l'Avatar in guardia (`Avatar.kt`: arma estratta o riposta, colpo, calcio, parata, il colpo che "esce" con `takeSwing`);
- dalla sessione 10, i dati dei mostri (`Monsters.kt`) e le funzioni native che chiedono queste cose: `receiveHit`, `MonsterEgg::hatch`, `setInCombat`, `feedAvatar`. Oggi però le richieste `Hit`, `SetDead`, `Hatch`, `Grow`, `Feed` e `Created` arrivano a `GameTick` e nessuno le esegue;
- dalla fase 1, `weapon-overlay.json`, che è già estratto.

## 3. Scelte

### 3.1 Scelte dell'assistente (facilità e velocità)

- **Come nelle sessioni prima**: il motore in `:engine-u8` (`game/Combat.kt`, `game/Fight.kt`, `game/Spawn.kt`, `game/Heal.kt`), con le stesse regole e lo stesso ordine di estrazione dei numeri a sorte del fork. Così si confronta con il fork senza la finestra. La finestra mette solo i comandi e l'arma disegnata.
- **Numeri a sorte**: quelli del mondo (`World.random`), già allineati al fork. Ogni chiamata nuova si fa nello stesso punto del fork, altrimenti le tracce divergono.
- **Il confronto** con un programma Rust che resta nel container, come sempre (vedi 3.2).

### 3.2 Il confronto con il fork

- **`--run-combat`**: dalla partita salvata sulla mappa 3, a tick fissi:
  - l'Avatar estrae l'arma e colpisce una persona e una cosa;
  - uno script fa schiudere un uovo di mostri vicino all'Avatar, il mostro combatte da solo e muore;
  - una persona colpita chiama aiuto;
  - l'Avatar mangia e si cura.

  La traccia scrive ogni colpo (chi, chi è colpito, danno, vita che resta), ogni morte, ogni mostro che esce o esce di scena; alla fine il salvataggio, come nelle altre prove. Traccia e salvataggio devono essere uguali a quelli del fork.
- La **prova completa** passa da 17 a **18 righe**, con la configurazione **prova combattimento** (21 configurazioni).

### 3.3 Da scegliere per il maintainer

**3.3.1 Comandi del combattimento.** Scelta del maintainer (16 dicembre): **B**.

- **A (consigliata): come l'originale e il fork.** C per l'arma, poi tutto con il mouse: doppio clic sinistro colpisce, doppio clic destro calcia, sinistro tenuto para, destro tenuto cammina (dietro: indietreggia).
- **B: come A, più tre tasti.** Per chi gioca con la tastiera (frecce o WASD per muoversi): F colpisce, G calcia, Ctrl tenuto para. Non sono tasti dell'originale, quindi si aggiungono anche nella scheda Tasti delle Opzioni.

## 4. Classi e risorse

| # | Classe o file | Modulo | Cosa fa | Nuovo o cambiato |
| --- | --- | --- | --- | --- |
| 1 | `game/Combat.kt` | `:engine-u8` | `swing`, `swingTarget`, `receiveHit`, `callForHelp`, `defenceType`, `grow`, porting di `combat.rs` | Nuovo |
| 2 | `game/Fight.kt` | `:engine-u8` | Chi combatte da solo, mutaforma, finta morte, porting di `fight.rs` | Nuovo |
| 3 | `game/Spawn.kt` | `:engine-u8` | Mostri dalle uova, posti liberi, uscita di scena, bottino, non morti che si rialzano, porting di `spawn.rs` | Nuovo |
| 4 | `game/Heal.kt` | `:engine-u8` | Cura lenta e fame, porting di `heal.rs` | Nuovo |
| 5 | `world/Pathfinder.kt` o `game/Walk.kt` | `:engine-u8` | Il passo del pathfinder dell'originale per chi insegue un nemico | Cambiato |
| 6 | `game/GameTick.kt` | `:engine-u8` | Le richieste `Hit`, `SetDead`, `Hatch`, `Grow`, `Feed`, `Created`; il colpo dell'Avatar; combattimento, cura e mostri a ogni tick; il salvataggio tiene fame e cura | Cambiato |
| 7 | `WorldPainter` | `:engine-u8` | L'arma impugnata disegnata sopra l'Avatar (`weapon-overlay.json`) | Cambiato |
| 8 | `Controls.kt`, `WorldView.kt`, `WorldScreen.kt` | `:shared-ui` | C, doppi clic, parata, puntatore rosso, scheda Tasti | Cambiati |
| 9 | `RunCombatCommand.kt` | `:tools-extractor` | `--run-combat`, la configurazione **prova combattimento**, una riga in più nella **prova completa** | Nuovo |

## 5. Formati

Nessun formato nuovo. Fame e cura vanno nel salvataggio dove le mette il fork (il nostro file in più, `OPENU8.DAT`). I posti dei mostri sono quelli dei personaggi in NPCDATA.DAT, come nell'originale.

## 6. Test

| Test | Modulo | Gioco vero |
| --- | --- | --- |
| `RealCombatTest`: un colpo con e senza armatura, i tipi di danno, la morte, la chiamata d'aiuto, la crescita, la cura (un punto al minuto), la fame e il cibo | `:tools-extractor` | Sì |
| `RealFightTest`: due persone in guardia si cercano, si avvicinano e si colpiscono finché una muore, come nel fork | `:tools-extractor` | Sì |
| `RealSpawnTest`: un uovo fa uscire il mostro giusto in un posto libero, che esce di scena lontano e rientra; il bottino alla morte | `:tools-extractor` | Sì |
| `--run-combat` uguale al fork (traccia e salvataggio) | `:tools-extractor` | Sì |
| `CombatControlsTest`: C, doppio clic, parata, l'arma disegnata | `:shared-ui` | Sì |

## 7. Casi limite

- **Colpire mentre si parla**: gli script dei dialoghi mettono via l'arma (`clrAvatarInCombat`), come nell'originale.
- **Un mostro che esce in un posto pieno**: non esce, come nel fork.
- **Finiti i posti dei personaggi**: l'uovo non fa uscire niente.
- **Salvare con mostri in giro**: restano nei loro posti, come nei salvataggi dell'originale.
- **L'Avatar a vita zero**: per ora resta in piedi con zero punti; la morte vera arriva nella sessione 15. Il motore segna già "morto" come il fork, ma la finestra non lo mostra.

## 8. Blocchi

| Blocco | Cosa si fa | Cosa si vede alla fine |
| --- | --- | --- |
| 2h-1 | `Combat.kt` e `Heal.kt`: il colpo che arriva, le ferite, la morte, la chiamata d'aiuto, la crescita, la cura e la fame; le richieste degli script | Nei test: i colpi fanno il danno del fork |
| 2h-2 | `Fight.kt` e il passo del pathfinder dell'originale: chi combatte da solo | Nei test: due persone combattono come nel fork |
| 2h-3 | `Spawn.kt`: mostri dalle uova, uscita di scena, bottino, non morti | Nei test: gli uova fanno uscire i mostri del fork |
| 2h-4 | `--run-combat` e **prova combattimento** uguali al fork; prova completa con 18 righe | La traccia e il salvataggio sono uguali a quelli del fork |
| 2h-5 | Nella finestra: comandi (scelta 3.3.1 = B: mouse dell'originale più F, G, Ctrl), puntatore rosso, arma disegnata | **Prova del maintainer**: **prova completa** e **finestra** |

Se un blocco viene grosso si divide in due pezzi (a e b).

## Blocco 2h-1: fatto

- **`game/Combat.kt`** (nuovo), porting di `combat.rs`: `swing` e `swingTarget` (la prima persona viva davanti, altrimenti la prima cosa non fissa), `receiveHit` (danno di chi colpisce, tipi di danno e difese, Slayer, armatura al 3% a punto, dimezzata contro il fuoco e da storditi, parata, tiro di destrezza per colpire, sangue sull'Avatar, salvato una volta da `withstandDeath`, barcollare, stordimento da calcio, risposta a chi colpisce e chiamata d'aiuto), `die` (caduta con l'animazione della specie o il rialzarsi all'indietro, fanfara se era un nemico dell'Avatar, cercatori che vanno in pezzi), `callForHelp`, le cose colpite (`gotHit`, si rompono o volano via), `grow` (spostato qui da `Gravity.kt`), gli effetti delle armi (Bone Crusher, il fulmine di Slayer, il fuoco della Flame Sting con `tickFlares`) e i numeri delle armi (`weapon`: la tabella di U8.EXE, altrimenti i numeri approssimati del fork).
- **`game/Heal.kt`** (nuovo), porting di `heal.rs`: `Recovery` (tick e fame), `heal` a ogni tick (un punto di vita al minuto, uno di mana a metà, la fame che sale fino a 200), `feed`.
- **`game/Fight.kt`** (nuovo, la prima parte): `Fighter`, `joinFight` (smette di camminare e girare, finiscono i suoi script, parte lo script `cast`), `resumeFight`, `fairGame`. Chi combatte da solo arriva nel blocco 2h-2.
- **`Monsters.kt`** ha il tipo di danno e le difese di ogni specie e l'oggetto `Dmg`; `Equip.kt` ha `kickBonus` e `armourDefence`; `Avatar` ha `parry`; `WorldShapes.frameWidth`; `ExtractedGame.weapons` e `play` le passa a `GameTick.weapons`.
- **`GameTick`**: esegue le richieste `Hit`, `SetDead`, `Grow` e `Feed`; il colpo dell'Avatar arriva (`takeSwing` → `swing`, e i fotogrammi dopo non colpiscono più); urti e cadute passano da `receiveHit` come nel fork (le cadute ora feriscono tutti, non solo l'Avatar); cura e fuochi a ogni tick nel posto del fork. `hurtAvatar` e `avatarDies` di `Gravity.kt` non servono più.
- Restano per dopo: quello che lasciano i mostri morti, i non morti che si rialzano, il teschio che scoppia e `Hatch`/`Created` (blocco 2h-3), le esplosioni delle cose colpite (sessione 15), l'arma disegnata sopra chi muore (blocco 2h-5).
- **Test**: `RealCombatTest` (8): colpo perforante e risposta, difesa magica, morte, immortale e `withstandDeath`, chiamata d'aiuto, il colpo che arriva alla persona davanti, la caduta dell'Avatar, la crescita, cura, mana, fame e cibo. 369 test; la prova completa resta con 17 `[OK]` (le tracce del fork non cambiano: il loro confronto con il combattimento arriva nel blocco 2h-4).

## Blocco 2h-2: fatto

- **`game/Fight.kt`** completato, porting di `fight.rs`: `fight` a ogni tick per chi è in guardia nell'area veloce (tranne l'Avatar), con lo script `cast` aspettato prima di combattere; la pausa dopo il colpo secondo la destrezza; il colpo che arriva con il fotogramma che raggiunge (`strikeRange`); la preda (`quarry`: quella data, altrimenti la prima, altrimenti il nemico più vicino entro 768); girarsi un passo alla volta; avvicinarsi con il pathfinder dell'originale (`Walk.script(...).capped(12)`, che c'era già dalla sessione 11); i gesti (`wander`) delle specie che si agitano; chi non si vede non si insegue (tranne fantasmi e teschi); il fantasma che colpisce da lontano; i mutaforma (albero, figura dell'Avatar, ritorno, `Morph`); `feign` (chi si finge morto si rialza, gli storditi rinvengono); `resumeFights` (chi combatteva al salvataggio o quando si è lasciata la mappa riprende) all'inizio della partita e a ogni cambio di mappa.
- **`Acting.kt`**: `restoreTarget` e `retarget`. **`GameTick`**: `feign` e `fight` a ogni tick dopo i voli, come il fork; `Travel.enter` azzera combattimenti e fuochi e fa riprendere chi combatteva.
- Il contatto dei personaggi che camminano (`people_contacts` di `touch.rs`) resta per il blocco 2h-4, insieme al confronto.
- **Test**: `RealFightTest` (2): una guardia si avvicina alla preda; due guardie si colpiscono finché una cade. 371 test, prova completa 17 `[OK]`.

## Blocco 2h-3: fatto

- **`game/Spawn.kt`** (nuovo), porting di `spawn.rs` (tranne il vagare): `hatchMonster` (la shape dalla qualità dell'uovo, l'attività dal byte della mappa: girovaga, combatte o sta ferma; niente se il posto è pieno), `makeMonster` (il posto libero più basso tra i personaggi, vita e destrezza tirate dalla specie), `freeNpcs` (come il fork: mai usati o creature messe via, guardando anche le altre mappe e il salvataggio; dati anche a `createActor` degli script, una volta al secondo), `madeActor`, `animCalls` (il fantasma che si stacca un teschio, il teschio che scoppia vicino all'Avatar), `monsterDied` (il bottino di ogni specie: monete, fiaschi d'olio, armi, reagenti e focus degli stregoni, il tesoro del fantasma sulla mappa 54), `rise` (gli scheletri non bruciati si rialzano dopo 2-25 secondi, con numeri nuovi, contro chi combattevano), `useItem` (il doppio clic su un corpo apre la finestra 12 per frugarlo; chi combatte non si usa).
- **`GameTick`**: richieste `Hatch` e `Created`; `animCalls` e `rise` a ogni tick nel posto del fork; `putAway` (ora pubblica) toglie anche combattimento e risveglio. `die` chiama `monsterDied` e lascia muoversi chi si rialzerà; il teschio che va a segno scoppia.
- **Il confronto col fork cambia da qui**: nella prova dell'Avatar uno script fa schiudere un ragno (personaggio 20), che il programma di confronto del fork non fa nascere perché non ha ancora il combattimento. Per questo da questo blocco la prova completa ha due righe `[KO]` (Avatar e Salvataggi) e un test rosso (`RealAvatarTest`, salvataggio dopo la prova dell'Avatar): il programma del fork si aggiorna nel blocco 2h-4 con combattimento, mostri e cura, e le impronte tornano uguali.
- **Test**: `RealSpawnTest` (5): il mostro giusto in un posto libero, niente dentro l'Avatar, messo via e posto di nuovo libero, scheletro che si rialza (bruciato no), il bottino della guardia. 376 test, 1 rosso in attesa del 2h-4.

## Blocco 2h-4: fatto

Diviso in due pezzi.

- **2h-4a** (commit 971d4f8): il programma di confronto del fork (solo nel container) ora ha combattimento, lotta, cura e mostri dalle uova, con lo stesso ordine del tick del programma. Il ragno che nasce nella prova dell'Avatar finisce nello stesso posto libero del fork: per trovarlo il programma ora guarda anche le righe dei personaggi messi in (0,0), come fa il fork (`WorldSource.savedRow`, `ItemCache.actor(atOrigin = true)`). Le impronte della prova dell'Avatar e del suo salvataggio sono cambiate e sono di nuovo uguali al fork; la prova completa torna a 17 `[OK]` e `RealAvatarTest` torna verde.
- **2h-4b**: `--run-combat` e la configurazione **prova combattimento** (21 configurazioni). Nella mappa 3, per 900 tick: la persona viva più vicina per numero viene messa accanto all'Avatar, l'Avatar la colpisce due volte (tick 12 e 200), un uovo fa nascere un mostro (tick 30), l'Avatar ha fame e mangia (tick 0 e 40). Traccia e salvataggio finale sono uguali a quelli del fork (impronte in `RunCombatCommand.kt`).
- La prova completa ha 11 passi e **18 righe `[OK]`**: l'ultima è "Combattimento".
- **Test**: 376 test, tutti verdi.

## Blocco 2h-5a: arma disegnata, fatto

Il blocco 2h-5 è diviso in due pezzi: 2h-5a l'arma disegnata, 2h-5b i comandi nella finestra.

- `game/Wield.kt`: una volta per tick, dopo che l'Avatar si è mosso, l'arma che impugna si disegna sopra di lui dove WPNOVLAY.DAT la mette per la posa (porting di `hold` di `avatar.rs` e `weapon_overlay` di `equip.rs`). Solo in guardia o mentre la ripone, non nelle pose messe da uno script. La shape disegnata viene dalle impugnature di `weapons.json` (mazza 241, spada 243, ascia 244, pugnale 245); senza il file, da quelle del fork.
- Il mondo tiene l'arma disegnata (`Overlay`, `World.overlay`/`setOverlay`); chi muore la perde, chi viene tolto anche.
- `WorldPainter` disegna l'arma subito dopo il personaggio; `ExtractedGame` legge `weapon-overlay.json` (`OverlayTable`, che anche `WeaponOverlays` di WPNOVLAY.DAT rispetta).
- Non cambia niente di quello che si confronta col fork: le tracce e i salvataggi restano uguali.
- **Test**: `RealWieldTest` (2): con una spada in mano, in guardia la spada si vede, riposta no. 378 test; la prova completa resta con 18 `[OK]`.

## Blocco 2h-5b: comandi nella finestra, fatto

Scelta 3.3.1 = B: i comandi dell'originale e del fork, più tre tasti.

- **Mouse**, come `controls.rs` e `frame.rs` del fork:
  - doppio clic destro sull'Avatar: estrae o ripone l'arma (anche con **C**);
  - in guardia, doppio clic sinistro: colpisce; sinistro tenuto: para; doppio clic destro lontano dall'Avatar: calcia;
  - con il puntatore da un'altra parte rispetto a dove guarda l'Avatar, una pressione lo gira invece di parare o calciare; un colpo prima lo gira;
  - in guardia il sinistro non guarda, non prende le cose e non sposta la vista; sulle finestre e con una domanda aperta funziona come sempre;
  - sull'Avatar o in guardia il destro tenuto aspetta il tempo di un doppio clic (14 tick) prima di far camminare, così il secondo clic non diventa un passo. Rispetto al fork manca il passo corto di un clic singolo in guardia.
- **Tasti**: F colpisce, G calcia, Ctrl tenuto para, sempre verso dove guarda l'Avatar. Sono nella scheda Tasti delle Opzioni, con una parte "In guardia".
- **Puntatore**: mentre si guida l'Avatar è quello del gioco (U8MOUSE.SHP): la freccia blu verso dove andrebbe, corta, media o lunga; in guardia la freccia rossa. Fuori dal gioco (menu, Opzioni, filmati) resta quello del sistema. È un puntatore del sistema fatto con la grafica del gioco, grande come i pixel del gioco nella finestra.
- Entrando in guardia la paperdoll si chiude, come nel DOS. La riga in alto dice i comandi della guardia.
- Classi: `Controls` (combattimento, attesa del destro, `pointerFrame`), `WorldView` (`combatPress`, `leftRelease`, `rightPress`, `combatKey`, `fighting`, `pointerFrame`), `WorldScreen` (C, F, G, Ctrl, puntatore), `gamePointerIcon` in `Platform`, `OptionsPanel.KEYS`.
- **Test**: `CombatControlsTest` (6: doppio destro e C, parata e colpo, girarsi, attesa del destro, freccia rossa, scheda Tasti dentro le sue colonne) e un test in `GameSessionTest` (finita la scena di Devon: C, freccia rossa, doppio clic che colpisce, C che ripone). 385 test.

## Fine della sessione 14

La sessione 14 è finita nel codice. La prova del maintainer, una sola:

1. Allineare la cartella del PC all'ultimo commit (`git fetch` e `git reset --hard origin/main`, oppure lo fa l'assistente).
2. Lanciare la configurazione **prova completa**: tutti i test (385) passano e il riepilogo ha **18 righe `[OK]`**. La nuova è "Combattimento: 30 secondi di colpi, mostro dall'uovo, fame e cibo, 0 errori, traccia e salvataggio uguali al fork".
3. Lanciare la configurazione **finestra** e, finita la scena di Devon:
   - il puntatore è la **freccia blu** del gioco, che cambia con la direzione e la distanza;
   - **C** (o doppio clic destro sull'Avatar): l'Avatar estrae l'arma, la freccia diventa **rossa**, la paperdoll se aperta si chiude;
   - in guardia: **doppio clic sinistro** o **F** colpisce, **sinistro tenuto** o **Ctrl** para, **doppio clic destro** lontano dall'Avatar o **G** calcia; un clic dall'altra parte lo fa girare;
   - con un'arma in mano (una spada o una mazza, se se ne trova una) l'arma **si vede** in mano all'Avatar in guardia;
   - colpire una persona (attenzione: risponde, e chiama aiuto); chi muore cade e lascia il corpo, che si fruga con un doppio clic;
   - **C** di nuovo: ripone l'arma, la freccia torna blu;
   - **F1**, scheda **Tasti**: ci sono C e la parte "In guardia".
4. Dire all'assistente cosa non va come nel gioco.

*Nota del 17 dicembre*: fino al blocco 2i-6a della sessione 15 i tasti C, F e G nella finestra non facevano niente (erano finiti per sbaglio nella gestione delle Opzioni); il doppio clic destro sull'Avatar e il doppio clic sinistro andavano. Conviene fare questa prova insieme a quella della sessione 15.

Dopo: sessione 15 (morte e resurrezione dell'Avatar, magie del motore, esplosioni, bersaglio delle magie, filmato finale, salvataggio rapido, tasti che mancano).

