# Sessione 39: l'inventario migliore e le pozioni impilate

*Scritto il 17 dicembre 2026.* Miglioria **#30** di [docs/30](30-migliorie-da-paganrebuild.md), con dentro la **#11** (pozioni impilate). Riferimento: `inventory.rs` e `potions.rs` di PaganRebuild. Il maintainer ha scelto con la scheda la versione **"zaino a caselle, pile solo a vista"**: tutto quello che si vede nel riferimento, ma le cose restano cose a sé come nell'originale, quindi i salvataggi non cambiano formato.

## 1. Cosa deve succedere

Con la nuova opzione **Inventario migliore** (`inventario_migliore`, scheda Gioco, accesa di serie come nel riferimento):

- **Lo zaino dell'Avatar** si apre più grande, con il disegno dello zaino originale allargato (bordi, fibbia, cinghie e tasca restano com'erano). Dentro ci sono 6 x 4 caselle fisse. Gli altri contenitori e la paperdoll restano come nell'originale.
- **Pagine**: sulla tasca ci sono due frecce dorate e il numero di pagina ("1 - 2"). Con il clic su una freccia si gira pagina. Le pagine arrivano fino all'ultima cosa, più una se sono tutte piene.
- **Ogni cosa tiene la sua casella.** Trascinata su una casella libera ci resta; su una casella occupata va nella prima libera. Una cosa arrivata da fuori (presa da terra, data da uno script) va nella prima casella libera.
- **Pile a vista**: le cose uguali in tutto (stessa specie, figura, qualità e segni) stanno in una casella sola, con il numero in basso a destra. Restano cose a sé: trascinandole se ne prende una, il doppio clic ne usa una. Le cose a quantità (monete, reagenti) mostrano la loro quantità.
- **Posti fissi**: la prima casella è per le monete. La riga in basso della prima pagina è per le cinque pozioni con il tasto, nell'ordine dei tasti: gialla (un po' di salute), rossa (molta salute), arancione (mana), viola (protezione), nera (invisibilità). Una casella fissa vuota mostra in trasparenza a cosa serve. Le caselle delle pozioni mostrano sempre quante sono (anche 0) e il tasto in alto a sinistra.
- **Tasti 1-5**: bevono una pozione di quel colore presa da quelle che l'Avatar porta (se non c'è una domanda aperta, dove i numeri restano le risposte). Sul pad c'è un'azione nuova, **"Pozione di salute"**, da mettere su un tasto nella scheda Comandi: beve la gialla, se non c'è la rossa.
- Spenta l'opzione, lo zaino torna quello originale. Le cose ci stanno disposte a griglia (la casella è scritta nella loro posizione), non ammucchiate.

## 2. Come si fa

- **Dove si ricorda la casella.** Nella posizione della cosa dentro lo zaino, come per l'originale, così il salvataggio resta quello di sempre. L'area dello zaino originale è larga 77 e alta 39. La casella *s* (pagina *p*, colonna *c*, riga *r*) è la posizione x = 12·c + p, y = 9·r + 4. Una posizione con y che non finisce così (per esempio quella delle cose appena messe, 20,20) è "senza casella". Una posizione la cui casella è già presa vale come senza casella. Fino a 12 pagine (288 caselle).
- **Disposizione** (`shared-ui/BackpackGrid.kt`, solo calcolo, senza toccare il mondo):
  1. monete e pozioni con il tasto nei posti fissi;
  2. ogni altra cosa sulla pila di una cosa uguale, se c'è;
  3. se no nella sua casella, se è libera;
  4. le altre nella prima casella libera, nell'ordine del contenitore.
  
  Le cose senza casella non vengono riscritte: la loro casella si ricalcola a ogni disegno. Una posizione si scrive solo quando il giocatore lascia una cosa nello zaino.
- **Disegno** (`BackpackGrid`): lo zaino allargato come nel riferimento (`stretched`: due strisce di colonne e una di righe ripetute), le caselle incavate, le cose rimpicciolite se non ci stanno, i numeri con i caratteri della paperdoll, le frecce e il numero di pagina.
- **`GumpWindows`**: per la finestra dello zaino dell'Avatar, con l'opzione accesa, usa `BackpackGrid` per misura, disegno, `hit` (la prima cosa della pila nella casella), `itemRect`/`itemAt` (la casella), `dropTarget` (la casella sotto il puntatore, o la prima libera) e le frecce (`turnPage`). La pagina mostrata si ricorda per finestra.
- **`GameSession.windowClick`**: un clic sulle frecce gira pagina.
- **Pozioni**: `WorldView.quickPotion(n)` cerca fra le cose dell'Avatar una pozione (shape 766) della figura giusta e la usa. Tasti 1-5 in `WorldScreen` quando non c'è una domanda. `PadAction` "Pozione di salute".

Lasciato fuori (più semplice): spostare una pila intera con il trascinamento, lo scambio fra due caselle occupate, la rotella del mouse sulle pagine, il peso scritto sopra le caselle (c'è già nella paperdoll), le pozioni impilate davvero nel campo qualità.

## 3. Test

`BackpackGridTest` (senza gioco):
- casella e posizione si convertono avanti e indietro;
- le cose uguali vanno in una pila, monete e pozioni nei posti fissi;
- le cose senza casella, o su una casella già presa, vanno nella prima libera;
- le pagine sono giuste.

Con il gioco estratto (`InventoryGridTest`, in `shared-ui`): lo zaino aperto con l'opzione è grande quanto lo zaino allargato, una cosa lasciata su una casella ci resta, e il tasto 1 beve una pozione gialla messa nello zaino. Una schermata in `immagini/inventario-migliore.png`.

Prova completa 18 [OK].

## 4. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 39-1 | `BackpackGrid` (caselle, pile, posti fissi, pagine, disegno) e `BackpackGridTest` |
| 39-2 | `GumpWindows`, trascinare e frecce, opzione, tasti 1-5 e pad, `InventoryGridTest`, schermata, prova completa, "Fine della sessione 39" |

## Blocco 39-1 (fatto)

- `shared-ui/BackpackGrid.kt`: `slotOf`/`spotOf` (la casella nella posizione), `keptSlot`, `piles`, `freeSlot`, `pages`, `stretch` (lo zaino allargato), `hit`, `draw` (caselle, cose rimpicciolite, posti fissi in trasparenza, numeri, frecce).
- `BackpackGridTest` (3).

## Blocco 39-2 (fatto)

- `GumpWindows`: `gridFor` (lo zaino dell'Avatar con l'opzione), misura, disegno, `hit`, `itemRect`/`itemAt`, `dropTarget` (`gridDrop`: in una borsa nella casella, nella casella libera, se no nella prima libera), `turnPage`; la pagina mostrata per finestra. Le pile mettono insieme le cose uguali (specie, figura che dice cos'è, qualità, segni che contano), non i contenitori né le cose a quantità.
- `GameSession.windowClick`: le frecce girano pagina.
- Opzione **Inventario migliore** (`inventario_migliore`, accesa) nella scheda Gioco. Tasti **1-5** (`WorldView.quickPotion`), scritti anche nella scheda Tasti; azione del pad **"Pozione di salute"** (gialla, se no rossa).
- Il numero di pagina si scrive con i caratteri dei nomi della paperdoll (quelli dei numeri non hanno il trattino).
- `InventoryGridTest`; schermata `immagini/inventario-migliore.png`. 511 test, prova completa 18 [OK].

## Fine della sessione 39

Per la prova del maintainer:

1. **Prova completa**: deve dare 18 [OK].
2. **I** apre lo zaino grande a caselle: le monete nella prima casella, le pozioni con il tasto nella riga in basso con il numero e il tasto.
3. Due cose uguali stanno in una casella con il numero; trascinata su una casella libera, la pila ci va e ci resta anche dopo aver salvato e caricato.
4. Quando le 18 caselle libere della prima pagina sono piene, le frecce sulla tasca girano pagina.
5. **1-5** bevono le pozioni; sul pad metti "Pozione di salute" su un tasto nella scheda Comandi.
6. Spenta l'opzione **Inventario migliore** (scheda Gioco), lo zaino torna quello originale, con le cose disposte a griglia.
