# Sessione 27: mostri che appaiono piano, fuggire dalle fiamme, il sentiero invisibile

*Scritto il 17 dicembre 2026.* Continuano le migliorie di PaganRebuild ([docs/30](30-migliorie-da-paganrebuild.md)), dalla più semplice, fino a prima della versione Android. Questa sessione fa la **#17** (mostri che appaiono piano, le persone evitano le fiamme) e la **#19** (il sentiero invisibile del piano della terra). La #18 (pentacoli e punti dei rompicapi) va nella sessione 28: è più lunga e tocca il trascinare.

## 1. Cosa deve succedere

| # | Miglioria | Come si vede | Opzione (di serie come il riferimento) |
| --- | --- | --- | --- |
| 17a | **Mostri che appaiono piano** | Una creatura che esce da un uovo di mostri non compare di colpo: in 24 tick (0,8 secondi) passa da trasparente a piena | **Mostri che appaiono piano** (scheda Gioco, `mostri_sfumati`, acceso) |
| 17b | **Fuggire dalle fiamme** | Le persone e le creature non entrano nelle fiamme che fanno male: lo scudo di fuoco (shape 569) e il campo di fuoco acceso (shape 400, fotogrammi fino a 9). Le strade le girano intorno; un passo che entrerebbe nelle fiamme non si fa (chi è già dentro può uscire). L'Avatar va dove lo si manda | **Evitare le fiamme** (scheda Gioco, `evita_fiamme`, acceso) |
| 19 | **Il sentiero invisibile** | Sul piano della terra (mappa 47) sopra la lava corre un sentiero che non si vede (22 mattonelle, shape 797). Una cosa lanciata o posata che si ferma su una mattonella la mostra, con le mattonelle intorno (anche di là da un buco, che va saltato): pietra scura sopra il bagliore della lava con un bordo chiaro, che compare piano (20 tick) e resta, anche nel salvataggio. Una cosa lanciata verso la lava sotto il sentiero cade sul sentiero (il giocatore mira alla lava perché il sentiero non si vede) | **Sentiero invisibile** (scheda Gioco, `sentiero`, acceso) |

Senza finestra (le prove col fork) le tre opzioni sono spente: le tracce restano uguali.

## 2. Come si fa

1. **Mostri** (porting di `fade_in_alpha` e `hatch_monster` di `eggs.rs`): `GameTick.monsterFade` e `GameTick.fadeIns` (id della creatura -> tick in cui è nata). `hatchMonster` la segna se l'opzione è accesa (il riferimento lo fa solo se l'uovo è in vista: fuori vista la sfumatura non si vede comunque, quindi si segna sempre). `GameTick.fadeIn(id)` dà la forza (da 1/25 a 24/25 di 256) o null quando è finita; le voci vecchie si tolgono. `WorldPainter` prende `strength` (posto nella scena -> 0..256) e `SpriteSheet.draw` mescola ogni pixel col fondo per quella forza. Solo nella vista non girata.
2. **Fiamme** (porting di `flames_to_avoid` e `step_into_flames`): `World.avoidFlames`. In `frameStep` (usato dal pathfinder e dai passi delle camminate) un passo di chi non è l'Avatar che porta la sua scatola dentro una fiamma in cui non era già si rifiuta, come un ostacolo: il pathfinder gira intorno, la camminata degli script prova un'altra direzione o si ferma.
3. **Sentiero** (porting di `pathreveal.rs`): `GameTick.revealedPath` (mappa -> mattonella -> tick). Quando una cosa (non un personaggio) atterra, se sta sotto una mattonella (è arrivata di lato, il sentiero è sottile) sale sopra, poi la mattonella su cui sta e le vicine (entro una, o quella dopo se c'è un buco) si segnano. Il lancio mira alla mattonella sopra il punto, se c'è (`throw_target`). Nel file accanto al salvataggio una riga `path mappa id tick` per mattonella. Nella finestra (`shared-ui/PathReveal.kt`) il rombo di ogni mattonella segnata si colora solo sui pixel di quello che sta sotto e dietro di lei (la lava), dai segni del disegno, verso la pietra (70, 58, 50) per 0,55 e il bordo (235, 205, 150) per 0,6, per la forza della comparsa.

## 3. Test

- `MonsterFadeTest` (motore, dati veri): una creatura fatta nascere da un uovo è segnata con forza crescente e dopo 24 tick non più; opzione spenta niente. `SpriteSheetTest`: a forza 128 il pixel è a metà tra il fondo e il colore.
- `FlamesTest` (motore, dati veri): un campo di fuoco messo davanti a un personaggio: il passo dentro si rifiuta, l'Avatar ci passa, con l'opzione spenta ci passa; il pathfinder trova la strada intorno.
- `PathRevealTest` (motore, mappa 47): una cosa messa sotto una mattonella e fatta cadere sale sopra e la mostra con le vicine; il lancio mira alla mattonella; le righe del file accanto al salvataggio si rileggono. `PathRevealDrawTest` (shared-ui): con una mattonella segnata nella vista i pixel della lava cambiano colore.
- Prova completa 18 [OK].

## 4. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 27-1 | Mostri che appaiono piano: `fadeIns`, forza nel disegno, opzione; test |
| 27-2 | Fuggire dalle fiamme: `avoidFlames` in `frameStep`, opzione; `FlamesTest` |
| 27-3 | Sentiero invisibile: atterraggio, mira, salvataggio, disegno, opzione; test; prova completa; "Fine della sessione 27" |

## Blocco 27-1 (fatto)

- Motore: `GameTick.monsterFade` e `fadeIns`; `hatchMonster` segna la creatura nata, `fadeIn(id)` dà la forza (24 tick, `FADE_IN_TICKS`); cambiando mappa le voci si tolgono.
- `SpriteSheet.draw(..., strength)` mescola il fotogramma col fondo; `WorldPainter(strength = ...)` la chiede per ogni voce della scena (anche per l'arma disegnata sopra).
- `WorldView`: il disegno chiede `fadeIn` alla partita. Opzioni nella scheda Gioco: **Mostri che appaiono piano** (`mostri_sfumati`), **Evitare le fiamme** (`evita_fiamme`), **Sentiero invisibile** (`sentiero`), tutte accese; le ultime due si collegano nei blocchi 27-2 e 27-3.
- Test: `RealSpawnTest` (con l'opzione la forza cresce e dopo 24 tick finisce, senza niente), `WorldPainterTest` (a metà forza il rosso sul nero è a metà).

## Blocco 27-2 (fatto)

- `World.avoidFlames` (passa alla mappa nuova come `classic`); `World.intoFlames(id, from, to)`: lo scudo di fuoco (569) e il campo di fuoco acceso (400, fotogrammi fino a 9) in cui chi non è l'Avatar entrerebbe e non era già.
- `frameStep` (a terra e nell'aria) rifiuta quel passo: il pathfinder gira intorno, i passi delle camminate (`walkFits`) non si fanno.
- `WorldView` collega l'opzione **Evitare le fiamme**.
- `RealFlamesTest` (mappa 3): con l'opzione il passo nel fuoco non si fa, senza si fa; l'Avatar ci passa; la strada di là dal fuoco c'è ed è più lunga di quella dritta.

## Blocco 27-3 (fatto)

- Motore `game/PathReveal.kt`: `GameTick.pathReveal` e `revealedPath` (mappa -> mattonella -> tick); `pathLanding(id)` (una cosa sotto una mattonella sale sopra, poi `pathHit` mostra lei e le vicine, di là da un buco quella dopo), chiamata quando una cosa lanciata atterra (`Gravity`) e quando il giocatore la posa (`Items.setDown`); `throwTarget` fa mirare il lancio alla mattonella sopra il punto.
- File accanto al salvataggio: una riga `path mappa id tick` per mattonella; rileggendo le mattonelle sono già mostrate.
- `shared-ui/PathShade.kt`: il rombo di ogni mattonella mostrata colorato solo sui pixel di quello che sta sotto e dietro di lei, verso la pietra (70, 58, 50) per 0,55 e il bordo (235, 205, 150) per 0,6, per la forza della comparsa (20 tick). Non girata. `WorldView` collega l'opzione **Sentiero invisibile**.
- Non fatto dal riferimento: col puntatore sopra una mattonella mostrata si indica ancora la lava sotto (per posare una cosa sul sentiero la si posa sulla lava, e sale sopra da sola).
- Test: `RealPathRevealTest` (mappa 47: una chiave sotto una mattonella sale e mostra il pezzo di sentiero, spenta niente, il lancio mira alla mattonella, il file accanto al salvataggio), `PathShadeTest` (una mattonella mostrata colora il pavimento sotto di lei, spenta no). 476 test, prova completa 18 [OK].

## Fine della sessione 27

Per la prova del maintainer (dalla versione completa o da Android Studio):

1. **Prova completa**: deve dare 18 [OK].
2. **Mostri che appaiono piano**: dove un uovo fa uscire una creatura (per esempio gli scheletri delle catacombe), la creatura compare piano in meno di un secondo invece che di colpo. Spegnendo l'opzione (Opzioni, scheda Gioco, *Mostri che appaiono piano*) compare di colpo come nell'originale.
3. **Fuggire dalle fiamme**: con un anello o un campo di fuoco (magia) vicino a qualcuno, le persone e le creature non ci camminano dentro ma girano intorno; l'Avatar ci passa se lo si manda. Opzione *Evitare le fiamme*.
4. **Sentiero invisibile**: sul piano della terra, lanciando una cosa verso la lava dove passa il sentiero, la cosa si ferma sul sentiero e intorno a lei compaiono piano le mattonelle (pietra scura col bordo chiaro); restano dopo un salvataggio e un caricamento. Opzione *Sentiero invisibile*.
