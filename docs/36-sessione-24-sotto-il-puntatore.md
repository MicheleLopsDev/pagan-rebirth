# Sessione 24: contorno e nome sotto il puntatore, grandezza del testo

*Scritto il 17 dicembre 2026.* Seconda parte dei problemi trovati giocando: il punto 3 della lista del maintainer (contorno giallo leggero e nome sotto il puntatore, migliorie #14 di [docs/30](30-migliorie-da-paganrebuild.md)) e il punto 6 (grandezza del testo, migliorie #20). Il riferimento è PaganRebuild (`hover.rs`, `game.rs` `text_scale`). Il 17 dicembre il maintainer ha chiesto di finire la lista e le migliorie e di fermarsi prima della versione Android.

## 1. Cosa deve succedere

| # | Cosa | Come si vede |
| --- | --- | --- |
| 1 | **Contorno** | La cosa sotto il puntatore (del mouse o del pad), se serve a qualcosa, ha un bordo giallo leggero sui pixel dove si vede. Le cose che servono: persone e creature (non l'Avatar), cose che si possono prendere, cose che si possono usare (hanno uno script per l'uso). Il pavimento, i muri e le cose fisse senza uso no |
| 2 | **Nome** | Sopra la cosa sotto il puntatore c'è il suo nome, scritto come una frase (gli stessi colori). Il nome è quello che direbbe guardarla (un clic): una pila di monete dice quante sono, una persona il suo nome solo se l'Avatar lo conosce. Se la cosa sta già parlando, niente nome. Con l'arma estratta niente nome su persone e creature (le barre della salute bastano, e il nome lampeggerebbe mentre si muovono) |
| 3 | **Grandezza del testo** | Frasi, nomi, risposte e avvisi in due misure: *Originale* e *Grande* (il doppio). I libri, le pergamene e le targhe restano come sono (hanno la loro pagina) |

Opzioni, scheda Gioco:

- **Sotto il puntatore** (`sotto_puntatore`): *Niente*, *Contorno*, *Contorno e nome* (di serie *Contorno e nome*, come chiesto dal maintainer; nel riferimento è spento).
- **Testo** (`testo`): *Originale* (di serie) o *Grande*.

Perché solo due misure e non 1, 1,5 e 2: il testo si disegna nei pixel del gioco, che poi lo zoom ingrandisce. Una misura e mezza, a pixel interi, viene irregolare (il riferimento usa solo fattori interi per lo stesso motivo: "in-between factors look washed out"). Due misure pulite, e lo zoom che c'è già per tutto il resto.

## 2. Come si fa

1. **Contorno** (`shared-ui/Hover.kt`, nuovo): la cosa sotto il puntatore si trova come oggi con i `PaintMarks` (`itemAt`). Per i `PaintMarks` il pittore li riempie già quando servono luci o barre: si chiedono anche quando l'opzione è accesa. Il bordo: ogni pixel della cosa che ha accanto (sopra, sotto, a destra o a sinistra) un pixel che non è della cosa si avvicina al giallo di metà strada. "Serve a qualcosa" (`GameTick.noteworthy(id)` nel motore, in `Items.kt`): un actor diverso dall'Avatar, oppure `canPickUp(id) == null`, oppure la classe della cosa ha l'evento USE.
2. **Nome** (`engine/usecode/LookName.kt`, nuovo): porting di `look_name` di `hover.rs`. Si fa partire lo script LOOK della cosa "di lato": prima si salvano globali, contatore dei pid, seme casuale, heap (stringhe e liste) e quanti processi, eventi e richieste ci sono; mentre lo script gira, le funzioni native passano da un filtro: quelle che chiedono soltanto (elenco `HARMLESS` del riferimento) vanno, `0xCB` e `0xCD` non fanno niente, la frase (`0x49`) si prende come nome e chiude lo script, tutte le altre fermano la prova (niente nome). Al massimo 16 passate; poi si rimette tutto com'era. Il nome si chiede una volta quando cambia la cosa sotto il puntatore, non a ogni immagine. La traduzione italiana passa come per le frasi (il foglio).
3. **Nome sullo schermo** (`ScriptOverlay`): una "frase" del puntatore (`hoverName(item, testo)`), che non scade e non va allo script; la toglie il puntatore che si sposta. Si disegna come le frasi, con lo sfondo se l'opzione è accesa.
4. **Testo** (`ScriptOverlay.textScale` 1 o 2): le immagini di frasi, nomi, risposte e avvisi si fanno con il carattere del gioco e poi si ingrandiscono di `textScale` a pixel interi; le righe delle frasi si spezzano a `BARK_WIDTH / textScale` perché non escano dallo schermo. Le frasi già sullo schermo restano come sono.

## 3. Test

- `HoverTest` (shared-ui, mondo vero): sulla mappa 3, il puntatore su Devon dà il contorno (pixel gialli al bordo, non dentro) e il nome; sul pavimento niente.
- `RealLookNameTest` (tools-extractor, dati veri): il nome di alcune cose della casa di Devon; dopo la prova globali, heap, processi ed eventi sono uguali a prima; una cosa con uno script che cambia il mondo non dà nome e non cambia niente.
- `ScriptOverlayTest`: con il testo *Grande* l'immagine della frase è il doppio; il nome del puntatore non scade e non tocca lo script.
- `GameOptionsTest`: le due chiavi nuove si rileggono.
- Prova completa 18 [OK].

## 4. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 24-1 | Nome "di lato" nel motore: `LookName.kt`, salvataggio e ripristino di heap e VM, `noteworthy`; `RealLookNameTest` |
| 24-2 | Contorno e nome nella finestra: `Hover.kt`, opzione **Sotto il puntatore**, frase del puntatore, mouse e pad; `HoverTest` |
| 24-3 | Grandezza del testo: opzione **Testo**, `textScale`; test; prova completa; "Fine della sessione 24" |

## Blocco 24-1 (fatto)

- `engine/usecode/LookName.kt` (nuovo): `UsecodeVm.lookName(id)` fa girare lo script LOOK di lato con il filtro `LookProbe` (funzioni che chiedono soltanto: passano; `0xCB`, `0xCD`: niente; la frase: diventa il nome; le altre fermano la prova) per al massimo 16 passate, poi rimette globali, heap, pid, seme, processi, eventi, richieste, suoni ed errori com'erano.
- `UsecodeHeap.save/restore`; `UsecodeVm`: `intrinsic` passa dal filtro quando c'è una prova, `hasEvent(id, event)`, `run` e `nextPid` interni.
- `Items.kt`: `GameTick.noteworthy(id)` (actor diverso dall'Avatar, cosa che si sposta anche se lontana, o cosa con l'evento USE).
- `RealLookNameTest`: nella casa di Devon escono nomi come tree, campfire, boat, rope, pot, fish, flask, bedroll, man; dopo le prove la VM è uguale a prima, senza errori. 455 test, prova completa 18 [OK] (le tracce col fork non cambiano).

## Blocco 24-2 (fatto)

- `shared-ui/Hover.kt` (nuovo): il punto del puntatore nel buffer, la cosa sotto (`change`, il nome chiesto solo quando cambia), `entryAt` e `outline` (i pixel della cosa con accanto un pixel non suo vanno a metà verso il giallo).
- `WorldView`: con l'opzione accesa, il mondo libero e niente in mano, il pittore riempie i segni; dopo luci e barre `pointed` trova la cosa sotto il puntatore (non sotto una finestra), la tiene se `noteworthy`, disegna il bordo e mette il nome (`lookName`, con la traduzione della lingua scelta) nella frase del puntatore; in guardia niente nome su persone e creature. `hover()` (mouse e pad) segna il punto. `pointedThing` per le prove.
- `ScriptOverlay.hoverName`: il nome come una frase (stessi colori e sfondo), che non scade e non va allo script; non si mostra se quella cosa sta già parlando.
- Opzione **Sotto il puntatore** (scheda Gioco, `sotto_puntatore`): *Niente*, *Contorno*, *Contorno e nome* (di serie).
- `HoverTest`: sopra Devon contorno e nome ("man", che con l'italiano passa dal foglio), sopra l'Avatar niente, con *Contorno* niente nome. 456 test.

## Blocco 24-3 (fatto)

- `ScriptOverlay.textScale` (1 o 2): frasi, nome sotto il puntatore, risposte e avvisi si scrivono con il carattere del gioco e si ingrandiscono a pixel interi (`big`); le frasi e i nomi vanno a capo a `BARK_WIDTH / textScale`.
- Opzione **Testo** (scheda Gioco, `testo`): *Originale* (di serie) o *Grande*. `applyOptions` la passa alla partita di adesso e fa rifare il nome sotto il puntatore.
- `HoverTest`: con *Grande* l'avviso ha quattro volte i pixel (il doppio per lato); con `PAGAN_SHOT=file.png` salva l'immagine di Devon con contorno e nome. 457 test, prova completa 18 [OK].

## Fine della sessione 24

Prova per il maintainer (una sola, con la configurazione **finestra** o con la versione per il PC):

1. Passa il puntatore (mouse o stick destro del pad) su Devon, su una cesta, sul fuoco: hanno un bordo giallo leggero e sopra il nome, come lo direbbe un clic ("uomo" finché non sai come si chiama). Sul pavimento, sui muri e sull'Avatar niente.
2. Con l'arma estratta, sopra le persone e le creature c'è il bordo ma non il nome.
3. Opzioni, scheda Gioco: **Sotto il puntatore** cambia tra *Niente*, *Contorno* e *Contorno e nome*; **Testo** *Grande* fa frasi, nomi, risposte e avvisi grandi il doppio (le frasi già sullo schermo restano come sono).

Immagine: `immagini/contorno-e-nome.png` nella cartella del progetto (non nel repo).
