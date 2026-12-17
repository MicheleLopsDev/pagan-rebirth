# Sessione 22: correzioni delle mappe, chiavi nascoste, domanda del richiamo

*Scritto il 17 dicembre 2026.* Le migliorie #9 e #10 dell'[elenco](30-migliorie-da-paganrebuild.md) di PaganRebuild. Riferimento: `src/mapfix.rs` (269 righe), `src/scriptfix.rs` (97), `src/hidden.rs` (177), `src/barks.rs` (24).

## 1. Cosa deve succedere

| Opzione (scheda Gioco, chiave) | Di serie | Cosa fa |
| --- | --- | --- |
| **Correzioni delle mappe** (`correzioni_mappe`) | accesa | tre errori nei dati delle mappe dell'originale si correggono quando la mappa si carica: nelle grotte sotto il vulcano (mappa 62) cinque pezzi di pavimento mancanti accanto al lago di lava (un buco nel vuoto) e uno spostato di 32; nelle Catacombe Superiori (mappa 50) il pavimento laterale di due corridoi sopra la lava, che nei loro modelli sta 40 più in alto e resta appeso in aria; sempre nella mappa 50, dopo aver parlato con i morti, la fila di pavimento che l'uovo che rifà la stanza lascia scoperta |
| **Chiavi nascoste** (`chiavi_nascoste`) | accesa | una chiave quasi nascosta dietro qualcosa di più grande (sotto uno scheletro), a portata dell'Avatar, mostra un contorno d'oro chiaro attraverso quello che la copre; un clic sulla cosa che la copre, proprio sopra la chiave o a 2 pixel, prende la chiave |
| **Domanda del richiamo** (`richiamo_avatar`) | accesa | la domanda del teletrasporto di richiamo ("What is your destination?") compare sopra l'Avatar, dove compaiono le risposte, invece che sopra l'oggetto |

Nessun tasto nuovo: niente da mappare sul pad.

**Lasciate fuori**, con il motivo:

- **Correzioni degli script** (`scriptfix.rs`): l'unica corregge una frase di Stellos nella versione **tedesca**; noi leggiamo la versione inglese 2.12, che non ha l'errore.
- **Oggetti caduti nei salvataggi** (`FALLEN` in `mapfix.rs`) e **bordo della stanza delle catacombe** (`WIPE_EDGE`): correggono salvataggi fatti con versioni vecchie di PaganRebuild, errori che da noi non ci sono mai stati.
- **Pozioni impilate** (#11): nel riferimento fanno parte dell'opzione "inventario migliore" (impilare e disfare le pile ogni tanto); da sole cambierebbero quello che vedono gli script e i salvataggi dell'originale. Si fanno insieme all'**inventario migliore** (#30), come nel riferimento.

## 2. Come si fa

### Correzioni delle mappe

Un file nuovo `engine/world/MapFixes.kt`, una funzione `fix(map, items: List<MapItem>, original): List<MapItem>` chiamata da `ExtractedGame.world(map)` quando `ExtractedGame.mapFixes` è acceso (la finestra lo accende dalle Opzioni; il motore senza finestra e le prove col fork lo tengono spento, così le impronte non cambiano). Le correzioni, con gli stessi numeri del riferimento (verificati sui dati estratti: i cinque pezzi della mappa 62 mancano, quello a x 15967 c'è; nella mappa 50 i pezzi laterali a z 48 nei quattro modelli sono 32):

- **mappa 62**: il pavimento 301 da (15967, 6015, 48) va a (15999, 6015, 48) se lì non c'è niente; i cinque pezzi mancanti si aggiungono (con il loro fotogramma) se non ci sono;
- **mappa 50**: il pavimento 556 a z 48 nei quattro modelli dei due corridoi (blocchi da 512 in (29696, 19456/20480/21504/22528)) va a z 8. I corridoi che il gioco stende copiando il modello quando arrivano in vista prendono così il pavimento giusto;
- **mappa 50, dopo l'uovo**: in `GameTick` (solo nella mappa 50, ogni 30 tick, guardando le poche cose lì): se c'è il primo pezzo di pavimento 349 steso dall'uovo in (16992, 1504, 48) e mancano i quattro della fila prima (x 17023, 17151, 17279, 17407; y 1407; z 48), si aggiungono con i fotogrammi 12-15.

Un corridoio già steso in un salvataggio fatto prima della correzione resta com'era finché il gioco non lo stende di nuovo (il riferimento corregge anche quello; da noi non serve, la correzione non è mai mancata).

### Chiavi nascoste

In `WorldView`, dopo il mondo, le luci e le barre della salute (non girata, come nel riferimento):

- per ogni voce dei `PaintMarks` che è una chiave (shape 82), che si può prendere e a portata (`withinReach`, la stessa regola di quando la si trascina): i suoi pixel dal fotogramma (`SpriteSheet.framePixels`, specchiato se serve) messi nel punto della voce; quelli dove gli `ids` dicono un'altra cosa sono **nascosti**;
- è **nascosta** se se ne vede al massimo la metà; allora i pixel nascosti del bordo (con un vicino che non è suo) si mescolano verso l'oro chiaro (255, 225, 150) per 130/256, come `draw_hidden_things`;
- **clic**: se la cosa sotto il puntatore non è una persona e c'è una chiave nascosta il cui disegno tocca il punto o sta entro 2 pixel, ed è più piccola della cosa sopra, il clic (e il doppio clic, e il trascinare) prende la chiave (`pick_hidden`).

I segni servono anche a luci spente: si chiedono al pittore quando l'opzione è accesa.

### Domanda del richiamo

In `GameSession`, quando arriva una frase (`UiEvent.Bark`) dell'oggetto con shape 833 il cui testo inglese comincia con "What is your destination", la frase si mostra sopra l'Avatar. Il testo inglese c'è sempre (la traduzione è a parte), quindi vale in tutte e due le lingue.

## 3. Test

- `MapFixesTest` (con i dati estratti): nella mappa 62 i cinque pezzi ci sono e quello spostato è al suo posto; nella mappa 50 nessun pezzo 556 a z 48 nei modelli; spenta, la mappa è com'era; applicata due volte non aggiunge niente.
- Un test per la fila dopo l'uovo: con il primo pezzo 349 messo a mano, dopo un tick nella mappa 50 la fila c'è.
- `HiddenKeyTest` (shared-ui, con i dati): una chiave messa sotto uno scheletro accanto all'Avatar ha il contorno (pixel d'oro chiaro dove è coperta) e un clic sullo scheletro sopra la chiave la prende; lontana dall'Avatar niente.
- Un test per la domanda del richiamo: la frase dell'oggetto 833 va sopra l'Avatar, le altre no.
- Prova completa: 18 [OK] con le stesse impronte.

## 4. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 22-1 | `MapFixes.kt`, `ExtractedGame.mapFixes`, la fila dopo l'uovo in `GameTick`, opzione **Correzioni delle mappe**; test |
| 22-2 | Chiavi nascoste (contorno e clic) e domanda del richiamo, opzioni; test; prova completa; "Fine della sessione 22" |

## Blocco 22-1 (fatto)

- `engine/world/MapFixes.kt`: `fix(layers)` per le mappe 62 (pezzi mancanti con i flag degli altri pezzi del pavimento, pezzo spostato) e 50 (pavimento 556 dei modelli da z 48 a 8); `wiped(world)` per la fila dopo l'uovo delle catacombe.
- `ExtractedGame.mapFixes` (spento di serie) usato da `world(map)`; `GameTick.mapFixes` guarda la fila ogni 30 tick. La finestra li accende dalle Opzioni, prima di caricare la prima mappa; cambiando l'opzione vale per le mappe caricate da quel momento.
- Opzione **Correzioni delle mappe** (scheda Gioco, `correzioni_mappe`, accesa).
- Test: `RealMapFixesTest` (grotte: buco chiuso, due volte uguale; catacombe: 32 pezzi a 48 nei dati, 0 dopo; la fila si stende una volta sola).

## Blocco 22-2 (fatto)

*Ripreso dopo le sessioni 23-25 (i problemi trovati giocando).*

- `shared-ui/HiddenKeys.kt` (porting di `hidden.rs`): `find` sui `PaintMarks` (chiavi a portata viste per al massimo metà), `draw` (bordo verso l'oro chiaro dove sono coperte), `pick` (il clic sulla cosa che copre, entro 2 pixel, prende la chiave se è più piccola).
- `WorldView`: le chiavi si cercano dopo luci e barre, non girata e solo dove si gioca; `hiddenUnder` per clic, doppio clic e trascinare (`ItemDrag.Where.hidden`).
- `GameSession.shownAt`: la frase "What is your destination..." dell'oggetto 833 (`RECALL`) va sopra l'Avatar con l'opzione accesa.
- Opzioni nella scheda Gioco: **Chiavi nascoste** (`chiavi_nascoste`, accesa) e **Domanda del richiamo** (`richiamo_avatar`, *Sull'Avatar* di serie).
- `HiddenKeyTest`: la chiave si cerca dietro le cose intorno all'Avatar (non persone) finché una la copre davvero; il bordo si vede, spenta l'opzione no, il clic sulla cosa che copre prende la chiave, lontana niente; la domanda del richiamo va sopra l'Avatar, le altre frasi no. 462 test, prova completa 18 [OK].

## Fine della sessione 22

Prova per il maintainer (una sola, con la configurazione **finestra** o con la versione per il PC):

1. **Grotte del vulcano** (mappa 62) e **catacombe** (mappa 50): il buco nel pavimento è chiuso, i corridoi hanno il pavimento giusto, la fila dopo l'uovo c'è. Opzione **Correzioni delle mappe** nella scheda Gioco.
2. **Chiavi nascoste**: una chiave quasi coperta (per esempio sotto uno scheletro) e vicina all'Avatar ha un bordo d'oro chiaro attraverso quello che la copre; un clic lì sopra prende la chiave. Opzione **Chiavi nascoste**.
3. **Domanda del richiamo**: usando l'oggetto del richiamo, "Dove vuoi andare?" compare sopra l'Avatar. Opzione **Domanda del richiamo**.
