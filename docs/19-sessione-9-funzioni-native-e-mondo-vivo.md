# Sessione 9: funzioni native e mondo vivo

*Scritto il 15 dicembre 2026.* Terza sessione della [fase 2](06-fase-2-porting-rust-kotlin.md#3-ordine-del-porting): il passo 2.3, **funzioni native, eventi e uova**. È il blocco 2c. Parte da quello che ha fatto la [sessione 8](18-sessione-8-macchina-usecode.md): la macchina degli script gira e fa le stesse chiamate del fork, ma ogni funzione nativa risponde 0.

## 1. Cosa deve succedere

Alla fine della sessione, nella **finestra**:

- un clic su una cosa la **guarda**: compare il suo nome sopra di lei, come nel gioco;
- un doppio clic la **usa**: le porte si aprono e si chiudono, le leve si muovono, i cartelli e le lapidi si leggono, i libri si aprono;
- un doppio clic su un personaggio fa partire il suo **dialogo**: le sue frasi compaiono sopra di lui, e le domande hanno le risposte da scegliere con il mouse;
- le **uova** di script vicino all'Avatar (che non si muove ancora) partono da sole, come nel gioco;
- il mondo **cambia mentre si guarda**: quello che gli script spostano, creano o distruggono si ridisegna subito.

Per farlo servono tre cose che oggi non ci sono:

1. un **mondo che si può cambiare**. Oggi `CachedArea` e `MapLayers` si leggono e basta;
2. il **collegamento tra la macchina e il mondo** (`WorldHost`) e le **richieste all'interfaccia** (`UiEvent`, rinviate dalla sessione 8);
3. la **tabella delle funzioni native**, con il loro codice.

L'Avatar che cammina, le animazioni, la gravità e il combattimento sono il passo 2.4. In questa sessione l'Avatar resta fermo dove comincia la partita, e le funzioni che hanno bisogno di quelle parti rispondono come il fork quando quelle parti mancano.

## 2. Cosa c'è nel fork

| File del fork | Righe | Cosa fa | In questa sessione |
| --- | --- | --- | --- |
| `usecode/intrinsics/mod.rs` | 357 | La tabella: 192 funzioni, numero, nome, codice (188 scritte, 4 solo per nome) | Tutta |
| `usecode/intrinsics/item.rs` | 554 | 71 funzioni sulle cose: posizione, shape, fotogramma, qualità, contenitori, creare, distruggere, spostare | Tutta |
| `usecode/intrinsics/misc.rs` | 251 | 39 funzioni: tempo, numeri a caso, processi, stasi, liste | Tutta |
| `usecode/intrinsics/ui.rs` | 69 | 7 funzioni: frasi (bark), domande, letture, barra dei numeri | Tutta |
| `usecode/intrinsics/egg.rs` | 40 | 8 funzioni sulle uova | Tutta |
| `usecode/intrinsics/actor.rs` | 374 | 49 funzioni sui personaggi | Solo quelle che leggono (mappa, direzione, morto o vivo, numeri): circa 20. Le altre (animazioni, combattimento) nella sessione 10 |
| `usecode/intrinsics/audio.rs`, `palette.rs`, `camera.rs` | 149 | Suoni e musica, colori e dissolvenze, telecamera | Sessione 10 |
| `usecode/host.rs` | 502 | L'interfaccia `Host` intera e `WorldHost`, che la implementa sopra il mondo | Tutta l'interfaccia; `WorldHost` senza le parti del passo 2.4 |
| `usecode/vm/messages.rs` | 151 | `UiEvent` (cosa mostrare) e `Request` (lavoro per il gioco) | Tutta |
| `world.rs` | 699 | Il mondo vivo: le cose per numero, una griglia da 256 unità per cercarle, le modifiche segnate per ridisegnare | Tutto tranne i personaggi |
| `world/contents.rs` | 255 | Contenitori, cose portate, il vuoto etereo | Tutto |
| `world/search.rs` | 173 | Ricerche per zona e per superficie, distanze | Tutto |
| `world/collision.rs` | 586 | Collisioni | Solo le domande ("ci sta qui?", "cosa c'è sotto?"): circa 250 righe. Gli spostamenti nel passo 2.4 |
| `world/scenery.rs` | 87 | Le cose animate dello sfondo (fuochi, acqua) | Tutto |
| `eggs.rs` | 97 | Quando un uovo parte | Tutto |
| `u8render/painter.rs` (`hit`, `pick`) | circa 60 | Quale cosa c'è sotto il mouse, al pixel | Tutto |
| `u8render/text.rs` e `u8view/src/ui.rs` (la parte delle frasi) | circa 300 | Le frasi e le domande disegnate con i caratteri del gioco | Vedi scelta 3.3 |

In tutto sono circa 3.300 righe di Rust da portare.

## 3. Scelte

### 3.1 Scelte dell'assistente (facilità e velocità)

| Domanda | Scelta | Perché |
| --- | --- | --- |
| Il mondo vivo | **Una classe `World`** in `:engine-u8`, come nel fork: le cose in una mappa per numero (personaggi da 1 a 255, le altre da 256), una griglia da 256 unità per le ricerche, l'elenco delle cose cambiate | È la struttura che le funzioni native si aspettano; la griglia rende veloci le ricerche |
| Da dove parte il mondo | Dalla cartella estratta, come la finestra: le mappe di `ExtractedGame` più la zona in memoria della partita nuova (`original/U8SAVE.000`) | Niente di nuovo da estrarre |
| Il disegno dopo una modifica | `WorldPainter` riceve le cose cambiate e aggiorna solo quelle nell'indice | Ridisegnare tutto a ogni porta aperta sarebbe uno spreco |
| Il tempo | La finestra fa un tick della macchina 30 volte al secondo, come l'originale | È il ritmo che gli script si aspettano (attese, timer) |
| Le funzioni del passo 2.4 | `WorldHost` risponde come il fork quando quelle parti mancano (per esempio "ci sta sempre", "nessuna animazione") | Gli script vanno avanti senza bloccarsi; nel passo 2.4 si sostituiscono |

### 3.2 Il confronto con il fork

Come nella sessione 8, ma con il **mondo vero** al posto di quello finto:

- si prende la partita nuova, mappa 3, con la zona in memoria;
- per **ogni cosa e ogni personaggio della zona** si fanno partire gli eventi `look` e `use`, uno alla volta, ciascuno su un mondo appena caricato;
- la traccia ha le chiamate alle funzioni native con i loro **risultati**, gli `UiEvent` (frasi, domande con le loro risposte, letture) e le **cose cambiate** alla fine;
- alle domande si risponde sempre con la prima risposta, come fa `vm_fuzz.rs`;
- il programma Rust resta solo nel container; nel repository va solo l'impronta.

Le due tracce devono essere uguali. Così si controllano insieme le funzioni native, il mondo e le ricerche.

### 3.3 Da scegliere per il maintainer

**Come si scrivono frasi, domande e letture nella finestra.** Ci sono due modi:

| | A. Con i caratteri del gioco (consigliata) | B. Con il testo di Compose |
| --- | --- | --- |
| Come appare | Come nell'originale e nel fork: i caratteri estratti nella sessione 2 (`fonts/NN.png`), disegnati nel buffer di pixel insieme al mondo | Un testo moderno sopra il mondo, nitido a ogni zoom |
| Cosa si porta | `text.rs` del fork e la parte delle frasi di `ui.rs` | Niente dal fork: si scrive da zero |
| Traduzione (fase 3) | Si vede subito se una frase italiana entra nel fumetto e se usa solo lettere che il gioco ha | Si vede la frase, ma non come la vedrà il giocatore |
| Android (fase 4) | Uguale al PC, perché è nel buffer | Uguale, ma con un aspetto diverso dal gioco |
| Lavoro | Un po' di più (circa mezzo blocco) | Un po' di meno |

Consiglio la **A**: resta fedele al gioco, usa quello che la fase 1 ha già estratto e serve proprio per controllare la traduzione.

**Scelta del maintainer (15 dicembre 2026): A, con i caratteri del gioco.**

**Come si divide il passo 2.3.** Propongo **due sessioni**: questa (mondo, cose, uova, dialoghi, clic nella finestra) e la sessione 10 (le funzioni dei personaggi che muovono e animano, suoni e musica, colori, telecamera), che si appoggia sull'inizio del passo 2.4. Una sessione sola sarebbe troppo lunga per una prova sola. La do per buona salvo obiezioni.

## 4. Classi e risorse

| N. | Classe | Modulo | Cosa fa | Dal fork | Difficoltà |
| --- | --- | --- | --- | --- | --- |
| 1 | `World`, `WorldEntry` | `:engine-u8` | Le cose per numero, la griglia, aggiungere, togliere, cambiare, le cose cambiate | `world.rs` | Media |
| 2 | `World` (contenitori) | `:engine-u8` | Dentro e fuori dai contenitori, cose portate, vuoto etereo | `world/contents.rs` | Media |
| 3 | `World` (ricerche) | `:engine-u8` | Zona, superficie, distanze; `Host.searchArea` e `searchSurface` veri | `world/search.rs` | Media |
| 4 | `Collision` | `:engine-u8` | Le domande: ci sta, cosa c'è sotto, c'è posto | Parte di `world/collision.rs` | Difficile |
| 5 | `Scenery` | `:engine-u8` | Le cose animate dello sfondo | `world/scenery.rs` | Facile |
| 6 | `Host` (intera), `WorldHost` | `:engine-u8` | Quello che le funzioni native vedono del mondo | `usecode/host.rs` | Media |
| 7 | `UiEvent`, `Request` | `:engine-u8` | Cosa mostrare e cosa fare | `usecode/vm/messages.rs` | Facile |
| 8 | `IntrinsicTable` e le famiglie `ItemIntrinsics`, `MiscIntrinsics`, `UiIntrinsics`, `EggIntrinsics`, `ActorIntrinsics` (solo lettura) | `:engine-u8` | Le funzioni native, una tabella sola come nel fork | `usecode/intrinsics/*.rs` | Media, ma lunga |
| 9 | `Eggs` | `:engine-u8` | Quando un uovo parte | `eggs.rs` | Facile |
| 10 | `Picker` | `:engine-u8` | La cosa sotto il mouse, al pixel | `painter.rs` (`hit`, `pick`) | Facile |
| 11 | `TextPainter` (scelta A) | `:engine-u8` | Frasi e domande con i caratteri del gioco | `text.rs`, parte di `ui.rs` | Media |
| 12 | `GameSession` | `:shared-ui` | Tiene insieme mondo, macchina, tick a 30 al secondo e `UiEvent` da mostrare | Nuovo, sul modello di `u8view` | Media |
| 13 | `WorldScreen` | `:shared-ui` | Clic e doppio clic, frasi, domande, letture | Esiste: si allarga | Media |
| 14 | `--run-world` | `:tools-extractor` | Il confronto del punto 3.2: stampa eventi, frasi, domande, cose cambiate e l'impronta | Nuovo | Facile |

I file grandi si dividono per argomento, come nel fork (una famiglia di funzioni native per file), così nessun file supera le 500 righe circa.

## 5. Formati

Nessun formato nuovo. Si leggono dalla cartella estratta le mappe, `typeflag.json`, `globs.json`, le shape, i caratteri (`fonts/`), le finestre (`gumps/`, per libri e lapidi) e i due file originali (`U8SAVE.000`, `EUSECODE.FLX`).

## 6. Test

| Test | Modulo | Con i file veri |
| --- | --- | --- |
| I test del fork sul mondo, i contenitori, le ricerche, le collisioni (solo le domande), lo sfondo e le uova, portati | `:engine-u8` | No |
| I test del fork delle funzioni native di questa sessione, portati (con un mondo piccolo scritto nel test) | `:engine-u8` | No |
| Il mondo della partita nuova si carica con le stesse cose di `CachedArea` e `MapLayers` | `:tools-extractor` | Sì |
| **`look` e `use` di tutte le cose della zona iniziale: stessa traccia del fork** (impronta SHA-256) | `:tools-extractor` | Sì |
| Il clic trova la cosa giusta, anche specchiata e sotto i tetti | `:engine-u8` | No |
| Una frase e una domanda si disegnano nel buffer (scelta A) | `:engine-u8` | No |

## 7. Casi limite

- **Una funzione che manca** (le 4 senza codice, più quelle della sessione 10): risponde 0 e si conta, come adesso.
- **Uno script che cambia mappa** (le uova di teletrasporto): in questa sessione si segnala e non si fa; cambiare mappa con l'Avatar è del passo 2.4.
- **Una domanda senza risposta**: dopo 30,8 secondi lo script riceve una risposta vuota, come nel DOS (`ASK_TIMEOUT` del fork).
- **Troppe cose create** (numeri finiti): la creazione fallisce e lo script riceve 0, come nel fork.
- **Una cosa fuori dalla zona in memoria**: gli script la vedono come nel fork (la cercano anche nelle altre mappe conosciute).

## 8. Blocchi

| Blocco | Cosa | Si vede |
| --- | --- | --- |
| 2c-1 | `World` (cose, griglia, contenitori, ricerche), `Collision` (le domande), `Scenery`, `Eggs`, con i test del fork | Test verdi; il mondo della partita nuova si carica come la zona in memoria |
| 2c-2 | `Host` intera, `WorldHost`, `UiEvent`, `Request`, la tabella e le funzioni delle cose (`item.rs`) | Test verdi |
| 2c-3 | Le altre funzioni (`misc`, `ui`, `egg`, `actor` che leggono), `--run-world` e il confronto con il fork | Stessa traccia del fork su `look` e `use` di tutta la zona iniziale |
| 2c-4 | `Picker`, `TextPainter`, `GameSession`, clic e doppio clic nella finestra, frasi, domande e letture | **Prova del maintainer**: **prova completa** e la **finestra** (aprire una porta, leggere un cartello, parlare con qualcuno) |

Come al solito l'assistente scrive tutto il codice, a blocchi, con un commit e un push alla fine di ognuno, e lascia una sola prova a fine sessione.

## Blocco 2c-1: fatto

Fatto in due parti, con una pausa chiesta dal maintainer in mezzo.

| File | Cosa fa |
| --- | --- |
| `data/ItemWithContents.kt` | `ItemWithContents` (una cosa con i record di quello che contiene) e `Contained` (una cosa dentro qualcos'altro, dalla cache degli oggetti) |
| `data/WorldLayers.kt` | Tutto quello che serve per costruire il mondo di una mappa, contenuto compreso |
| `data/ItemCache.kt`, `CachedArea.kt`, `MapReader.kt` | Il contenuto dei contenitori: quello che portano i personaggi, quello che c'è nei bauli della zona in memoria e nei file. `MapLayers` per il disegno resta com'era e ora si ricava da `WorldLayers` |
| `world/World.kt` | Il mondo vivo: le cose per numero, la griglia da 256 unità, aggiungere, togliere, cambiare, le cose cambiate per ridisegnare |
| `world/WorldEntry.kt`, `Bounds.kt`, `WorldShapes.kt` | Una cosa con la sua scatola e le sue caratteristiche; quello che il mondo deve sapere delle shape |
| `world/WorldContents.kt` | Dentro e fuori dai contenitori, le cose portate, distruggere con il contenuto che cade, il vuoto e la pila eterea |
| `world/WorldSearch.kt` | Ricerche per zona e per superficie nell'ordine delle liste dei blocchi, distanze, `canReach` |
| `world/Collision.kt` | Le domande: `canExistAt`, `fits`, `roomFor`, `clearAt`, `freeAt`, `landSupport`, `floorUnder`, `onATop`, `groundBelow`, `ceiling`, `sameFloor`, `contacts` |
| `world/Scenery.kt`, `Eggs.kt`, `FastArea.kt` | Lo scenario animato, quando parte un uovo, l'area veloce intorno all'Avatar |
| `ExtractedGame` | `worldLayers(map)`, `worldShapes`, `world(map)` |

Test nuovi: 12 in `WorldTest` (con un mondo piccolo scritto a mano, compresi i test del fork sul raggio delle uova e
sull'area veloce) e `RealWorldTest`. Questo carica il mondo della mappa 3 della partita nuova e lo confronta con il fork
(`World::build` con `U8SAVE.000`, un programma Rust solo nel container). Risultato: 20.940 voci, 20.911 sulla mappa, 29 dentro
qualcosa, 18.940 venute da un glob, 31 uova, 31 cose animate, una somma di controllo di posizioni, shape, fotogrammi, numeri e
contenitori, e la ricerca intorno all'Avatar con le stesse 13 cose nello stesso ordine. **Tutto è uguale al fork.** Il mondo si
carica in circa 170 ms. Nel container passano tutti i 224 test dei quattro moduli, senza avvisi del compilatore.

## Blocco 2c-2: fatto

| File | Cosa fa |
| --- | --- |
| `world/Geom.kt` | La direzione verso un punto come l'originale (`dirTowards`), la forza di un urto (`force`), la mira di un lancio (`missile`) |
| `world/Stats.kt` | `Npc` e `Stats`: forza, destrezza, intelligenza, vita, mana e stato dei personaggi, letti da NPCDATA e riscritti uguali |
| `world/Equip.kt` | Pesi (con le quantità e i reagenti), posto nei contenitori (`canAdd`, `hasRoom`), cose indossate (`Slot`, `slotFree`, `wornZ`). Armi, armature e bambola arrivano con il combattimento |
| `world/Collision.kt` | In più gli spostamenti che servono agli script: `sweep` (va fin dove può, collideMove di ScummVM) e `ascend` (i montacarichi con quello che ci sta sopra) |
| `usecode/Host.kt` | L'interfaccia intera, con tutte le risposte di riserva del fork, più `Pop`, `Collide` e `AnimFrame` |
| `usecode/WorldHost.kt` | L'`Host` vero sopra il mondo vivo e i numeri dei personaggi. Le parti dei personaggi che si muovono e combattono (animazioni, code, bersagli, `createActor`) restano alle risposte di riserva fino al passo 2.4. Per ora una mappa sola: le altre mappe arrivano con i cambi di mappa |
| `usecode/Messages.kt` | `UiEvent` (frasi, domande, letture, finestre, suoni) e `Request` (il lavoro che gli script passano al gioco) |
| `usecode/Intrinsics.kt`, `IntrinsicTable.kt` | La chiamata con i suoi aiuti per leggere gli argomenti, e la tabella di tutte le 196 funzioni native che conosce il fork, in ordine di numero |
| `usecode/ItemIntrinsics.kt` | Le 70 funzioni `Item::` di `item.rs` (71 righe: `popToContainer` vale anche per `popToEnd`) |
| `usecode/UsecodeEvent.kt` | I numeri degli eventi (`LOOK`, `USE`, `JUST_MOVED`...) |
| `ExtractedGame` | `usecode` (lo script del gioco) e `stats()` (i numeri dei personaggi della partita nuova) |

La macchina ora ha le code `events` (per l'interfaccia) e `requests` (per il gioco).

Test nuovi: `IntrinsicTableTest`, `GeomTest`, `StatsTest` e `RealIntrinsicsTest`, che porta 10 test del fork
(`tests/intrinsics.rs`, quelli che il fork confronta con ScummVM) sul mondo vero della mappa 3: `destroy` che rovescia il
contenuto e risparmia l'Avatar, `destroyContents`, `move` fuori dalle borse, qualità secondo la famiglia, `create`,
`legalMoveToPoint` che si ferma ai muri, contenitori secondo posto e peso, portata, distanza, peso sopra, `grab` e area
veloce, `ascend` con un montacarichi, `openGump` e `closeGump`. I test sul gioco vero ora fanno una sola estrazione per tutti
(`ExtractedForTests`). Nel container passano tutti i 241 test dei quattro moduli, senza avvisi del compilatore.

Le funzioni che usano i personaggi in movimento (`setEquip` delle funzioni `Actor::`, `createActor`) si provano nel 2c-3 e
nella sessione 10.

## Blocco 2c-3: fatto

| File | Cosa fa |
| --- | --- |
| `usecode/MiscIntrinsics.kt` | Le funzioni globali di `misc.rs` (caso, ore e minuti di gioco, numeri in testo, nome dell'Avatar, stasi, `resetRef`, `canExistAt`, effetti, mirino, teletrasporto a un uovo...), più `AudioIntrinsics` e `CameraIntrinsics` (`audio.rs`, `camera.rs`), che mettono in coda solo `UiEvent` e `Request` e quindi sono arrivate prima del previsto |
| `usecode/UiIntrinsics.kt` | Frasi, domande, cursore dei numeri e letture (`ui.rs`), e le funzioni delle uova (`egg.rs`) |
| `usecode/ActorIntrinsics.kt` | Tutte le funzioni `Actor::` di `actor.rs`: numeri, vita e morte, parti, cose indossate, `teleport`, `doAnim`, camminate. Le animazioni e i movimenti passano dall'`Host`, che per ora risponde con le riserve del fork |
| `usecode/WorldRunner.kt` | La prova sul mondo del punto 3.2 |
| `world/Actors.kt` | Dove guarda un personaggio, dal suo fotogramma (`facing` del fork) |
| `WorldShapes`, `ExtractedGame` | Le animazioni di `anim.json`, che servono a `facing` |
| `UsecodeVm` | Lo stato che le funzioni leggono e scrivono: seme del caso, minuti, orologio, stasi, nome dell'Avatar, terremoto, posti liberi per i personaggi, suoni in corso. `killAll` ora svuota anche le code, come il fork |
| `RunWorldCommand.kt` | `--run-world`, la configurazione **prova mondo** e una riga in più nella **prova completa** (5 passi, 12 righe) |

La tabella ha ora 185 funzioni su 192: mancano solo le 7 della palette (dissolvenze, lampi, schermo capovolto), che arrivano
con la sessione 10 insieme alla palette.

**Il confronto con il fork è riuscito.** `--run-world` fa "guarda" e poi "usa" su tutte le 192 cose entro 2048 unità
dall'Avatar nella mappa 3 della partita nuova (alberi, pesci, la rete, il cesto, il fuoco, l'Avatar, Devon...): 384 eventi,
61 frasi, la domanda di Devon, 2 finestre aperte e chiuse, il mirino. La traccia (1.399 righe: ogni chiamata con il suo
risultato, ogni frase e domanda, ogni lavoro per il gioco, ogni cosa cambiata) è **uguale riga per riga** a quella del fork,
con la stessa impronta. Rispetto a quanto scritto al punto 3.2 ho cambiato tre cose, per facilità e velocità:

- gli eventi girano uno dopo l'altro **nello stesso mondo**, non ognuno su un mondo nuovo: ricaricare il mondo 384 volte
  costerebbe più di un minuto, e così si prova anche che i cambiamenti si sommano allo stesso modo;
- alle domande si dà l'**ultima** risposta (di solito "Arrivederci"), come fa l'aiuto dei test del fork, così i dialoghi finiscono;
- il lavoro che il gioco finirebbe a cose fatte (scivolate della telecamera, camminate, effetti, voli) si dà per finito
  subito, così gli script vanno avanti fino alle domande.

Le parti dei personaggi che si muovono (animazioni, code, combattimento, `createActor`) e la palette restano fuori da
tutte e due le parti del confronto: nel programma Rust il `WorldHost` del fork risponde con le stesse riserve.

Test nuovi: `RealWorldRunTest` (la traccia del fork) e 5 test in più in `RealIntrinsicsTest` (morti, suoni e musica,
`setDead` dietro un colpo, numeri e cose indossate, numeri a caso, testi e frasi). Nel container passano tutti i 247 test
dei quattro moduli, senza avvisi del compilatore.

## Blocco 2c-4: fatto

| File | Modulo | Cosa fa |
| --- | --- | --- |
| `render/Picker.kt` | `:engine-u8` | La cosa sotto il mouse: quelle disegnate nel punto, dalla più in alto, solo dove lo sprite ha un pixel (anche specchiato), saltando quelle segnate IGNORE come fa il fork (`hit`, `pick_all`, `targets`). Usa la stessa scena e lo stesso spaccato del disegno |
| `render/SpriteSheet.kt` | `:engine-u8` | In più `opaque`: un pixel dello sprite si vede? |
| `render/GameFont.kt` | `:engine-u8` | I caratteri del gioco (`fonts/NN.png`): larghezze, altezze, spazio tra le righe dell'originale, e `typeset`, l'impaginazione dell'originale con `~`, `*`, `%` e `^` (porting di `font.rs`) |
| `render/TextPainter.kt` | `:engine-u8` | Disegna le scritte nel buffer, con o senza bordo scuro, e scurisce i pannelli (`text.rs`) |
| `usecode/InstantRequests.kt` | `:engine-u8` | Il lavoro degli script che per ora si dà per fatto subito (telecamera, camminate, effetti, voli): lo usano `WorldRunner` e la finestra |
| `ExtractedGame` | `:content-pack` | `font(n)` e `gump(n)`: caratteri e finestre del gioco dalla cartella estratta |
| `ui/ScriptOverlay.kt` | `:shared-ui` | Quello che gli script mostrano (porting semplificato di `ui.rs` e `ui/readable.rs`): frasi sopra chi parla, nel colore di chi parla, a pagine di cinque righe, messe dove le mette l'originale (`findPlace` di BARK.C) e che se ne vanno da sole; domande con le risposte numerate su un pannello scuro; targhe e lapidi nella loro finestra, libri e pergamene a pagine nel carattere 9 dell'originale |
| `ui/GameSession.kt` | `:shared-ui` | La partita sulla mappa che si vede: mondo vivo, macchina degli script con le funzioni native vere, 30 tick al secondo, scena rifatta quando il mondo cambia (circa 13 ms sulla mappa 3) |
| `ui/WorldView.kt`, `ui/WorldScreen.kt` | `:shared-ui` | Clic, doppio clic (entro 450 ms, come il fork), mouse sopra le risposte, tasti da 1 a 9, il tempo del gioco a ogni immagine dello schermo |

Come si usa la **finestra** adesso:

- un **clic** su una cosa la guarda: compare il suo nome (o quello che dice) sopra di lei;
- un **doppio clic** la usa: le porte si aprono, le targhe e i libri si leggono, con i personaggi parte il dialogo;
- le **risposte** si scelgono con il mouse (quella sotto si illumina) o con i tasti da 1 a 9;
- un clic su una frase la fa andare avanti; un clic su una pagina la volta, e dopo l'ultima la chiude.

Due cose diverse da quanto scritto all'inizio, per facilità:

- il mondo è vivo **sulla mappa che si vede**, non solo su quella dell'Avatar: cambiando mappa con PagSu e PagGiù si
  ricomincia su quella mappa dalla partita nuova. Serve perché nella mappa 3 non ci sono targhe, lapidi o libri da leggere:
  le targhe sono nelle mappe 12, 14, 37, 40, 41, 50, 51 e 57, il registro di Salkind nella 41;
- libri e pergamene usano il carattere 9 dell'originale, non il carattere moderno del fork: la scelta A dice "i caratteri
  del gioco", e così non serve un file di caratteri in più.

Restano per la sessione 10 i personaggi che camminano e si animano, suoni e musica, la palette e la telecamera che segue
gli script. Restano per dopo anche il menu, il salvataggio e le finestre dei contenitori.

Test nuovi: `PickerTest` (4), `GameFontTest` (8, i test di impaginazione del fork), `TextPainterTest` (2),
`ScriptOverlayTest` (3) e `GameSessionTest` (2, sul gioco vero: clic e doppio clic su Devon con la sua domanda, una
targa nella mappa 12 e il registro di Salkind nella mappa 41 sfogliato fino alla fine; non fanno niente se manca la
cartella estratta). Nel container passano tutti i 266 test dei quattro moduli. La finestra è stata provata anche dal
vero (Xvfb): clic su Devon, doppio clic, domanda, risposta con il mouse e la sua frase.

## Fine della sessione 9

Come al solito una sola prova, sul PC:

1. In Android Studio fai **git pull** (o, dal terminale, `git fetch` e `git reset --hard origin/main`).
2. Lancia la configurazione **prova completa**: alla fine il riepilogo deve avere 12 righe tutte **[OK]**, compresa
   la riga nuova del mondo.
3. Lancia la configurazione **finestra**. Parti dalla spiaggia con Devon:
   - un **clic** su Devon: compare "man" in verde sopra la sua testa;
   - un **doppio clic** su Devon: dice "Hello there." e sotto compaiono le risposte; passa il mouse sopra (si illuminano)
     e clicca "Who are you?": Devon risponde. Poi scegli "Goodbye." (o premi il tasto 2);
   - un doppio clic sul fuoco, sulla rete o sul pesce: guarda cosa succede.
4. Leggi una targa: premi **PagGiù** sei volte (in alto deve esserci "Mappa 12"), poi **freccia su** nove volte e
   **freccia sinistra** sei volte. Al centro c'è una targa gialla appesa al muro: un doppio clic la apre ("ACOLYTE
   BANE" o un altro nome), un clic la chiude.
5. Apri una porta: poco a sinistra della targa ci sono due porte. Un doppio clic e si aprono, un altro doppio clic e si
   chiudono. Qualche porta della mappa è chiusa a chiave: allora lo dice e resta chiusa.

Se qualcosa non va, mandami cosa vedi (anche una foto dello schermo).
