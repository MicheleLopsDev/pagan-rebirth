# Sessione 20: la vista ruotabile

*Scritto il 17 dicembre 2026.* Terza miglioria di [PaganRebuild](30-migliorie-da-paganrebuild.md): il mondo si può guardare da tutti e quattro i lati, e la vista gira dolcemente di un quarto alla volta. Nel riferimento è **sperimentale** e normalmente spenta. Riferimento: `src/turnview.rs` (1.691 righe), più i pezzi di `game.rs`, `play.rs` e `controls.rs` che lo chiamano.

## 1. Cosa deve succedere

Con l'opzione **Vista ruotabile** accesa (Opzioni, scheda Grafica; chiave `vista_ruotabile` in `opzioni.txt`, spenta di serie come nel riferimento):

- **Virgola** gira la vista di un quarto in senso antiorario, **Punto** in senso orario. Il giro dura 450 millisecondi, piano all'inizio e alla fine.
- Dal lato originale (nessun giro) il gioco si disegna come sempre, con lo stesso codice di oggi: la vista ruotabile non costa niente finché non si gira.
- Girata, la grafica originale (disegnata da un lato solo) si ricostruisce così, come nel riferimento:
  - **muri, edifici, pavimenti, mobili** diventano blocchi di cubetti (la scatola dell'oggetto), ognuno col colore del pixel dell'immagine originale su cui cade;
  - **alberi, cespugli, rocce, lanterne** restano immagini piatte in piedi, girate verso chi guarda; le chiome stanno sui tronchi;
  - **persone e creature** mostrano il loro fotogramma per la direzione girata;
  - **sedie e cose disegnate in otto direzioni** prendono il fotogramma girato;
  - **tetti spioventi** diventano un tetto intero.
- **Comandi**: frecce, WASD, stick e clic per camminare valgono per lo schermo (su è sempre su), quindi la direzione si gira all'indietro prima di passarla all'Avatar. Clic e doppio clic sulle cose trovano quello che c'è sotto il puntatore nell'immagine girata.
- **Luci**: girata, la luce delle lampade c'è ancora, senza stanze e senza ombre delle pareti (come nel riferimento). Le ombre del sole non ci sono (da noi non ci sono comunque).
- Cambiando mappa o caricando, la vista torna al lato originale.

## 2. Come si fa

Un package nuovo `engine/render/turn` (commonMain, vale anche per Android):

| File | Cosa fa | Dal Rust |
| --- | --- | --- |
| `Xform.kt` | camera, angolo, `toScreen`, `toWorld`, `quarter`; `TurnView` per l'animazione (`angle`, `turn`, `settle`, `reset`); `unturnDir` | `Xform`, `TurnView::angle/turn/settle`, `unturn_dir` |
| `TurnModels.kt` | il modello di ogni shape e fotogramma: `Grid.sample` (i cubetti dentro la scatola col colore del pixel), `cubes`, `uprightModel`, `standIn`, `turnsWithView`, i pavimenti accostati senza i lati nascosti | `build_model`, `Grid`, `turns_with_view`, `inner_model` |
| `TurnRoofs.kt` | tetti spioventi interi, chiome sui tronchi, soffitti | `roofs`, `roof_model`, `over_room`, `tree_tops`, `ceilings` |
| `TurnRenderer.kt` | `render(...)`: le cose vicine, i cubetti messi una volta per angolo e tenuti, profondità per pixel, immagini in piedi, a bande sui core, riempire i buchi tra i cubetti; per ogni pixel la cosa disegnata (`ids`) | `render`, `visible`, `DrawList`, `Band`, `paint_bands`, `fill_gaps` |

In `WorldView.drawWorld`: se l'opzione è accesa e l'angolo non è zero si chiama `TurnRenderer.render` al posto di `WorldPainter.paint`. Il renderer scrive gli `ids` nei `PaintMarks` che usa già la luce, così **luce e clic** funzionano con lo stesso meccanismo. Il fotogramma girato delle persone si calcola come `person_frame` del riferimento, dall'animazione che stanno facendo e dalla loro direzione più due ottavi per quarto.

I modelli si costruiscono la prima volta che servono e si tengono (come nel riferimento: il primo giro può scattare un attimo, poi no).

## 3. Test

- `XformTest`: `toScreen` e `toWorld` a 0, 90, 45 gradi, andata e ritorno; senza giro uguali alla proiezione di oggi; `quarter`; `unturnDir`; animazione (a metà tempo l'angolo è a metà).
- `TurnModelsTest` (con i dati del gioco): per alcune shape note (un muro, un pavimento, un albero, una sedia, un tavolo) il tipo di modello e il numero di cubetti **uguali al Rust** (impronte calcolate nel container con `turnview.rs`); la sedia riconosciuta come cosa in otto direzioni.
- `TurnRendererTest` (con i dati del gioco): la scena di Devon girata di 90 gradi disegna qualcosa in quasi tutta l'immagine, l'Avatar si trova con gli `ids` dove `toScreen` dice; girata di 0 gradi non si usa.
- Schermate (nei file del progetto, non nel repository): Devon e Tenebrae dai quattro lati, e a metà giro.

L'immagine girata intera non si confronta col Rust pixel per pixel: usa numeri a virgola e bande in parallelo, e basta un arrotondamento diverso del seno per spostare un cubetto. Si confrontano esatti i pezzi che decidono la forma (proiezione e modelli), il resto si guarda.

## 4. Casi limite

- **Opzione spenta**: Virgola e Punto non fanno niente, nessun costo.
- **Tempi**: il riferimento disegna su tutti i core; se da noi una città girata va sotto i 30 immagini al secondo si riduce la distanza a cui si disegna.
- **Filtri e zoom**: vengono dopo, sull'immagine già fatta, come oggi.
- **Cose che dipendono dal lato originale** (segni dei punti nascosti, scritte sopra le teste): girata, le scritte usano `toScreen`; le migliorie future che disegnano sul mondo (#4 in poi) si spengono con la vista girata, come nel riferimento.
- **Pad** (scelta di Michele, 17 dicembre): tutti i tasti del pad sono già usati, quindi i tasti in più vanno con **Back tenuto**: Back + LB o RB gira la vista, Back + Y accende o spegne le luci, Back + X cambia il filtro. Back da solo, lasciato, apre il diario come prima.
- **Editor**: il riferimento passa `show_editor_items`; da noi non c'è editor, sempre falso.

## 5. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 20-1 | `Xform.kt` con `TurnView` e `unturnDir`; opzione **Vista ruotabile**, tasti Virgola e Punto, direzioni girate per camminare e colpire; `XformTest` (girata non si disegna ancora: l'opzione resta nascosta fino al 20-3) |
| 20-2 | `TurnModels.kt`: cubetti e immagini in piedi, cose in otto direzioni, pavimenti accostati; harness nel container e `TurnModelsTest` uguale al Rust |
| 20-3 | `TurnRenderer.kt` e il collegamento in `WorldView`: il mondo girato si vede, persone girate, clic con gli `ids`, luci; prime schermate |
| 20-4 | `TurnRoofs.kt`: tetti interi, chiome, soffitti; le scritte sopra le teste con `toScreen`; tempi; schermate dai quattro lati; **prova del maintainer** |

Stima: circa 1.300 righe Kotlin, quattro blocchi.

## Blocco 20-1 (fatto)

- `engine/render/turn/Xform.kt`: `Xform` (`toScreen`, `toWorld`, `projected`, origine a pixel interi, `quarter`, `unturnDir`, `turnDir`, `away` = arrotondamento del Rust) e `TurnView` (giro di 450 ms piano ai lati, `turn`, `settle`, `reset`, `quarter`, `fixed` per le prove); il tempo arriva da fuori in millisecondi.
- `GameOptions.turnView` (chiave `vista_ruotabile`, spenta). La riga nelle Opzioni e i tasti nella scheda Tasti arrivano col 20-3, quando il mondo girato si vede.
- `WorldView`: `turn`, `turnView(by)`, `turnQuarter()`; le direzioni di tastiera, mouse e pad si girano all'indietro prima di darle all'Avatar (e la direzione dell'Avatar in avanti per il puntatore in guardia); cambiando mappa o caricando la vista torna al lato originale.
- `WorldScreen`: Virgola e Punto (senza Opzioni o menu aperti).
- `PadInput`: Back tenuto + LB/RB/Y/X; Back da solo apre il diario quando si lascia. Scheda Pad: righe "Back + Y" e "Back + X".
- `XformTest` (4 test): proiezione e ritorno a vari angoli e camere **uguali al Rust** (impronta `64469a29…` dal programma di prova nel container con `Xform` di `turnview.rs`), direzioni, animazione. `PadPlayTest`: Back tenuto con Y, X, RB fa luci, filtro e giro, senza diario né zaino. 438 test.

## Blocco 20-2 (fatto)

- `engine/render/turn/TurnModels.kt`: `Model` (`Cubes` con spostamenti e colori in array, `Upright`), `TurnModels.build` (cubetti per muri, pavimenti, mobili e cose che riempiono la scatola; immagine in piedi per il resto), `standIn` (le rocce nere di un colore prendono un fotogramma vicino), `oneColour`, `blackBetween` (il nero tra le ossa non diventa una lastra), `turnsWithView` e `turnedFrame` (sedie in otto direzioni), `inner` (pavimenti accostati senza i lati nascosti), `boardOffset`; `Grid` con `sample`, `seen`, `mirrored` (il dietro mai disegnato come il davanti allo specchio), `cubes` (bordi chiari della cima tolti).
- `SpriteSheet.framePixels` e `FramePixels`: i pixel ARGB di un fotogramma. I colori sono ARGB al posto degli indici della palette del Rust; nelle shape traslucide gli indici 8-14 sono i colori semitrasparenti di sempre.
- `RealTurnModelsTest` (con la cartella estratta): **tutti i modelli di tutte le shape**, ogni fotogramma diritto e specchiato (42.900 righe: tipo, numero, posti e colori dei cubetti, otto direzioni, pavimento accostato) **uguali al Rust** (impronta `174808b6…` dal programma di prova nel container con `turnview.rs`). 439 test.
- La cache dei modelli (costruiti la prima volta che servono) va con il disegno, nel 20-3.

## Blocco 20-3 (fatto)

- `engine/render/turn/TurnRenderer.kt`: `render(target, xf, scene, maxZ, person, marks)`: le cose vicine alla camera col loro modello (costruito la prima volta e tenuto), i cubetti di ogni modello messi sullo schermo una volta per angolo e tenuti (in ordine di riga), profondità per pixel, le cose solide più vicine prima (quello che sta dietro tutto coperto si salta), poi quelle traslucide (a puntini come l'originale); immagini in piedi specchiate un quarto sì e uno no, cose in otto direzioni girate; i pavimenti accostati senza i lati nascosti; i buchi mai disegnati riempiti in ombra (`fillGaps`). Righe a bande su tutti i core. Per ogni pixel la cosa disegnata va nei `PaintMarks`.
- `engine/render/turn/TurnPeople.kt`: il fotogramma girato di una persona, cercando il fotogramma che si vede nelle sue animazioni (nella sua direzione) e prendendo lo stesso passo nella direzione girata. `ExtractedGame.anim` dà le animazioni.
- `WorldView`: girata (opzione accesa e angolo diverso da zero) il mondo lo disegna `TurnRenderer` con la camera nel mezzo della vista all'altezza dell'Avatar; clic, doppio clic e mirino trovano le cose dai segni del disegno; le frasi sopra le teste e R3 del pad usano `Xform.toScreen`; le luci delle lampade con `toScreen` (`LightFinder.lights(..., turned)`), senza stanze né ombre delle pareti. Mentre gira si ridisegna a ogni immagine.
- Opzioni, scheda Grafica: **Vista ruotabile** (spenta). Scheda Tasti: "Virgola, Punto"; scheda Pad: "Back + LB, RB".
- Limite: con la vista girata non si trascinano le cose (il trascinamento usa la geometria del lato originale); la vista si sposta come prima. L'arma in mano nella vista girata non si disegna (le sue posizioni sono per il fotogramma di sempre).
- `TurnViewTest` (con la cartella estratta): la scena di Devon a 0, 45, 90, 180 e 270 gradi; dal lato originale identica a prima, girata piena, l'Avatar si trova col clic, con le luci accese. Tempi nel container: la prima volta a un angolo 70-120 ms (si costruiscono i modelli), poi 10-40 ms. 440 test.
- Schermata: `immagini/vista-ruotabile-devon-quattro-lati.png` (Devon dai quattro lati; alberi ancora senza chiome sui tronchi, al 20-4).

## Blocco 20-4 (fatto)

- `engine/render/turn/TurnRoofs.kt`: **tetti spioventi interi** (i pezzi piatti segnati come tetto, sopra una stanza, che si toccano alla stessa altezza diventano un tetto che sale verso il colmo, coi colori delle immagini messe insieme); **chiome e lampade** sui loro tronchi e pali (57 e 199 sui tronchi 56, lampade 690 sui pali 67, e i pezzi di lato delle chiome); **soffitti** sopra le persone (un'alabarda non spunta dal tetto).
- Una differenza dal riferimento: il tetto intero lo porta il pezzo più davanti **tra quelli disegnati**. Nel riferimento è il più davanti di tutti, e quando quel pezzo era fuori dalla vista (per esempio girata di un quarto) il tetto spariva e si vedeva dentro la casa.
- `TurnRenderer.lastRoofs` e `lastCrowns`: quanti tetti interi e chiome nell'ultima immagine (per le prove).
- `RealTurnViewTest` (con la cartella estratta): un lampione di Tenebrae con le lampade sul palo, e una casa della città (mappa 41) col tetto intero, a 45, 90, 180 e 270 gradi. 441 test.
- Confronto a vista col riferimento compilato nel container (`--screenshot` con `turn:1`): stessa costruzione; i tetti nel riferimento si nascondono quando l'Avatar ci sta sotto o sopra, come da noi.
- Schermate: `immagini/vista-ruotabile-devon-quattro-lati.png` (ora con le chiome sui tronchi) e `immagini/vista-ruotabile-tenebrae-casa-lampione.png`.

## Fine della sessione 20

Prova di Michele, una sola, con la configurazione **finestra** (o con la versione interna rifatta dopo un pull):

1. Opzioni (F1), scheda Grafica: **Vista ruotabile** su Sì.
2. Nel gioco: **Punto** gira la vista di un quarto in senso orario, **Virgola** al contrario; il giro è morbido. Sul pad: **Back tenuto + RB** o **+ LB**.
3. Girata: muri e pavimenti sono blocchi, alberi e lampade in piedi con le chiome sui tronchi, le persone si vedono dal lato giusto; le case hanno il tetto intero.
4. Camminare con frecce, WASD, stick o mouse: "su" resta su sullo schermo anche girata.
5. Clic e doppio clic sulle cose girata: guardare e usare funzionano; le frasi compaiono sopra chi parla.
6. Di notte con le luci accese le lampade illuminano anche girata.
7. Cambiando mappa o caricando una partita la vista torna al lato originale.
8. Limiti noti: girata non si trascinano le cose e l'arma in mano non si vede; il primo giro in un posto nuovo può scattare un attimo.
9. Sul pad: **Back + Y** luci, **Back + X** filtro; Back da solo apre ancora il diario.
