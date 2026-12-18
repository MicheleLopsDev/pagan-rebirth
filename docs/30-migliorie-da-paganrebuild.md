# Le migliorie di PaganRebuild: elenco e ordine

*Scritto il 17 dicembre 2026.* Il maintainer, mentre gioca, ha chiesto di guardare tutte le migliorie di **PaganRebuild** (scareglow23, GPL-3.0-or-later; nostro riferimento: il fork [PaganRebuildIItalian](https://github.com/MicheleLopsDev/PaganRebuildIItalian), versione 0.7.0) e di farle **dalla più semplice alla più difficile**, partendo da quelle che aveva chiesto: filtri, illuminazione, vista ruotabile. **L'editor non si fa** (scelta del maintainer).

Questo documento è l'elenco. Ogni miglioria, quando arriva il suo turno, ha il suo documento di sessione prima del codice, come sempre. Ogni miglioria è un'**opzione** che si accende e si spegne, come nel riferimento; il gioco originale resta com'è con le opzioni spente.

Le misure (righe del Rust) servono solo a dare un'idea della fatica; il porting in Kotlin è di solito un po' più corto.

## 1. Le tre chieste per prime

| # | Miglioria | Nel riferimento | Stato |
| --- | --- | --- | --- |
| 1 | Filtri grafici Pixel, xBR, CRT (F2) | `xbr.rs`, `gpuscale.rs` | **fatto**, [sessione 18](29-sessione-18-filtri-grafici.md) |
| 2 | Illuminazione: giorno e notte, sottoterra più buio, lampade, fuochi, lava; ombre delle pareti | `lighting.rs` (1.492) | **fatto**, [sessione 19](31-sessione-19-illuminazione.md) |
| 3 | Vista ruotabile di un quarto (sperimentale) | `turnview.rs` (1.691) | **fatto**, [sessione 20](32-sessione-20-vista-ruotabile.md) |

## 2. Le altre, dalla più semplice

Le #4-#8 sono **fatte** nella [sessione 21](33-sessione-21-migliorie-piccole.md); le #9-#10 nella [sessione 22](34-sessione-22-correzioni-e-chiavi.md); la #14 e la #20 nella [sessione 24](36-sessione-24-sotto-il-puntatore.md) (erano anche nella lista dei problemi del maintainer); le #12, #15 e #16 sono nella [sessione 26](38-sessione-26-avatar-allenamento-sonno.md), la #13 e la #26 nella [sessione 34](46-sessione-34-armatura-e-bagliore.md); la #27 (vista larga) c'era già: la nostra vista riempie la finestra di qualunque misura, senza bande nere, come il fork; la #28 nella [sessione 35](47-sessione-35-movimento-morbido.md) (versione semplice); la #29 per il mouse nella [sessione 36](48-sessione-36-comandi-moderni-mouse.md) e per pad e tastiera nella [sessione 37](49-sessione-37-comandi-moderni-pad.md), il combattimento a clic nella [sessione 38](50-sessione-38-combattimento-a-clic.md); la #30 e la #11 nella [sessione 39](51-sessione-39-inventario-migliore.md) (zaino a caselle, pile solo a vista); la #31 nella [sessione 40](53-sessione-40-diario-delle-missioni.md) (tasto Q, la T resta ai tetti); la #17 e la #19 nella [sessione 27](39-sessione-27-mostri-fiamme-sentiero.md); la #18 nella [sessione 28](40-sessione-28-pentacoli-e-rompicapi.md); la #21 e la #22 nella [sessione 29](41-sessione-29-suono-piu-pulito.md); la #23 nella [sessione 30](42-sessione-30-suono-nello-spazio.md); la #24 nella [sessione 31](43-sessione-31-minimappa.md); la #25 nella [sessione 32](44-sessione-32-ombre.md); la #33 nella [sessione 33](45-sessione-33-salto-mirato.md); la #32 nella [sessione 41](54-sessione-41-mappa-con-guida.md) (solo la mappa dove si è, senza teletrasporti: scelta del maintainer). Tutte le migliorie della lista sono fatte.

| # | Miglioria | Cosa fa | Nel riferimento |
| --- | --- | --- | --- |
| 4 | Tasti lungo le strade | le frecce girate di un ottavo: un tasto solo cammina lungo strade e muri, che nella vista vanno di sbieco | `play.rs` (poche righe) |
| 5 | Fanfara della vittoria | si può spegnere la fanfara quando cade un nemico | `combat.rs` (poche righe) |
| 6 | Colori della tempesta | dopo Hydros: grigio come l'originale, più leggero, o niente | `palette.rs`, `effects.rs` |
| 7 | Barra della salute dei nemici | una barretta sopra chi combatte con l'Avatar | `combat.rs` |
| 8 | Nemici che vedono più lontano, tregua nei dialoghi | i nemici notano l'Avatar un po' più lontano; non attaccano mentre si parla | `combat.rs` |
| 9 | Correzioni dei dati e degli script | errori delle mappe e degli script dell'originale corretti al caricamento | `mapfix.rs` (269), `scriptfix.rs` (97) |
| 10 | Chiavi nascoste e domanda del richiamo | chiavi quasi invisibili dietro altre cose si trovano; la domanda del teletrasporto al posto giusto | `hidden.rs` (177), `barks.rs` (24) |
| 11 | Pozioni impilate | pozioni uguali in un mucchio solo; si fanno con la #30, di cui nel riferimento fanno parte | `potions.rs` (92) |
| 12 | Contorno dell'Avatar | quando qualcosa gli sta davanti se ne vede il contorno | `silhouette.rs` (147) |
| 13 | Bagliore delle cose magiche | i pezzi magici indossati brillano di blu al bordo | `game.rs` |
| 14 | Nomi sotto il puntatore | il nome di quello che c'è sotto il mouse, in tre misure | `hover.rs` (256) |
| 15 | Allenamento | nella finestra dell'Avatar quanto manca al prossimo punto di forza, intelligenza, destrezza | `gumps.rs`, `vitals.rs` |
| 16 | Dormire fino a un'ora | il letto chiede fino a che ora dormire | `sleep.rs` (135) |
| 17 | Mostri che appaiono piano, fuggire dalle fiamme | creature che sfumano entrando; le persone evitano il fuoco | `effects.rs`, `actor.rs` |
| 18 | Pentacoli e punti dei rompicapi | candele e reagenti vanno al loro posto, si raggiunge tutto il pentacolo; i punti difficili da vedere hanno un nome e brillano | `puzzles.rs` (254) |
| 19 | Il sentiero invisibile | sul piano della terra il sentiero sopra la lava si vede | `pathreveal.rs` (192) |
| 20 | Dimensione del testo | frasi e scritte grandi uguali a ogni zoom | `game.rs`, `font.rs` |
| 21 | Suono più pulito | effetti e voci rifatti a 44,1 kHz senza il fruscio degli 8 bit | `soundfix.rs` (178) |
| 22 | Musica con SoundFont | la musica suonata con un SoundFont (GeneralUser GS) invece del sintetizzatore del sistema | `audio.rs` |
| 23 | Suono dalla sua parte | gli effetti vengono dal lato e dalla distanza di chi li fa | `audio.rs` |
| 24 | Minimappa | una piccola mappa in alto a destra (tasto M) | `minimap.rs` (324) |
| 25 | Ombre delle figure | Avatar, persone e creature fanno ombra a terra | `shadows.rs` (445) |
| 26 | Armatura sull'Avatar | la tunica e l'elmo dell'Avatar prendono i colori di quello che indossa | `outfit.rs` (485) |
| 27 | Vista larga | su schermi più larghi si vede più mondo ai lati | `view.rs`, `play.rs` |
| 28 | Movimento morbido | figure e vista scivolano da un passo all'altro invece di saltare | `game.rs`, `pacing.rs` |
| 29 | Comandi moderni | un clic usa quello che tocca, un clic a terra cammina, tenere premuto segue il puntatore, due tasti scorrono le cose vicine, piccolo menu usa/prendi | `controls.rs` (873), `usemenu.rs` (220), `windowpick.rs` (363) |
| 30 | Inventario migliore | contenitori in una finestra più grande a caselle fisse, a pagine | `inventory.rs` (707), `slots.rs` (511) |
| 31 | Diario delle missioni | quello che l'Avatar ha saputo e fatto (tasto T) | `journal.rs` (297), `quests.rs` (488) |
| 32 | Mappa con guida | una mappa grande con l'elenco dei luoghi; la strada per il luogo scelto si vede a terra (tasto O) | `guide.rs` (523), `worldmap.rs` (509), `places.rs` (126) |
| 33 | Salto mirato | un salto da fermo atterra proprio sul punto sotto il puntatore (se è a portata e libero), col mouse (due tasti) e col pad; era una patch ufficiale dell'originale, il motore lo ha già dal fork: manca solo dargli il punto | `jump.rs` (335) |

## 3. Lasciate fuori

| Miglioria | Perché |
| --- | --- |
| Editor (tasto E) | scelta del maintainer |
| Musica dell'album orchestrale | serve l'album comprato a parte e un lettore Ogg Vorbis: si può fare dopo, se il maintainer lo vuole |
| Passanti a Tenebrae, libro degli incantesimi, guardie del palazzo | nel riferimento stesso sono spenti o tolti dal menu (davano problemi o erano incompleti) |
| Menu dei trucchi dall'Avatar | nel riferimento non è nel menu; c'è già nell'originale per chi lo vuole |

## 4. Ipotesi

Da valutare più avanti, se il maintainer le vuole; per ora solo descritte.

| Miglioria | Cosa farebbe | Com'è nel riferimento | Quanto costerebbe |
| --- | --- | --- | --- |
| Libro degli incantesimi | con un tasto (N) si apre nel libro del gioco l'elenco delle magie che l'Avatar ha imparato, per scuola, con parole di potere, reagenti e come si usano. Una magia conta come imparata quando un libro, una pergamena o un maestro ne ha mostrato il testo (si riconosce dalle parole di potere, uguali in ogni lingua); nel salvataggio si tengono solo i nomi | `spellnotes.rs` (289): spento e tolto dal menu, perché ha solo le 11 magie della Terra (Negromanzia); le altre scuole mancano | circa una sessione: la tabella di tutte le scuole (nomi, parole, reagenti e uso in italiano e inglese, presi dai libri del gioco), il riconoscimento dei testi mostrati, i nomi nel salvataggio `.ou8`, il libro col tasto e sul pad. Le magie vere funzionano già: questo è solo un promemoria |

## 5. Regole

- Ogni miglioria è un'opzione nelle Opzioni (scheda giusta), con la chiave in `opzioni.txt`; spenta, il gioco è come l'originale e le prove con il fork Rust restano uguali.
- Dove si può, il risultato si confronta con il Rust del riferimento, come per xBR.
- Una sola prova del maintainer a fine sessione; le migliorie piccole si raggruppano in una sessione sola (per esempio 4-11 insieme).
