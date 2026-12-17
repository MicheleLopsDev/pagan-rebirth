# Sessione 23: i problemi trovati giocando (prima parte)

*Scritto il 17 dicembre 2026.* Il maintainer ha giocato con la versione per il PC e il pad e si è segnato i problemi. L'ordine l'ha approvato il 17 dicembre: questa sessione fa i primi sei punti; contorno e nome sotto il puntatore e grandezza del testo vanno nella sessione 24, la rimappatura dei tasti dopo. Le migliorie di PaganRebuild riprendono dopo (il blocco 22-2 aspetta).

## 1. Cosa deve succedere

| # | Problema | Cosa si fa |
| --- | --- | --- |
| 1 | La finestra non ricorda com'era | Alla chiusura si scrivono posizione, dimensione e se era massimizzata; alla partenza la finestra torna così. Lo schermo intero resta l'opzione che c'è già |
| 2 | All'avvio parte sempre la partita nuova | Se nel diario c'è almeno un salvataggio (nei posti da 1 a 11: il salvataggio rapido da solo non basta), all'avvio si apre il diario per caricare: si sceglie un salvataggio, oppure "The Beginning..." (il posto 0) per una partita nuova con filmato e nome. Senza salvataggi, come oggi |
| 3 | Le frasi non si leggono sul mondo (sono piccole e senza sfondo) | Opzione **Sfondo delle frasi** (scheda Gioco, `sfondo_frasi`, accesa): dietro ogni frase lo stesso riquadro scuro delle risposte |
| 4 | Le frasi passano troppo in fretta | Opzione **Frasi** (scheda Gioco, `frasi`): *Normali* (i tempi dell'originale), *Lente* (il doppio, di serie), *A tasto* (la frase resta finché non si fa clic sulla frase, si preme Invio o il tasto A del pad) |
| 5 | Cliccando il pavimento per spostare la vista compare "Non puoi spostarlo." | Il trascinare comincia solo sulle cose che si possono spostare: sul pavimento e sulle cose fisse non succede niente e non si scrive niente. Gli altri avvisi restano (troppo lontano, troppo pesante) |
| 6 | Il pad in combattimento: il calcio non va, il salto è scomodo; nelle risposte il cursore copre il testo | Nuovo schema del pad (sotto); nelle risposte il puntatore va sul numero a sinistra della riga |

### Il nuovo schema del pad (punto 6)

Come l'ha proposto il maintainer, con una sola aggiunta: il tasto per estrarre e riporre l'arma, che oggi è RB, passa a LT.

| Tasto | In esplorazione | In combattimento (arma estratta) |
| --- | --- | --- |
| A | clic sinistro (come oggi) | come oggi |
| X | usa (doppio clic, come oggi) | **colpisce**; tenuto **para** |
| RB | **salta** | **calcia** |
| LT | **estrae o ripone l'arma** (prima era il salto) | ripone l'arma |
| RT | niente (prima faceva camminare verso il puntatore, che lo stick fa già; resta libero per la rimappatura) | niente |

Il resto non cambia: stick per camminare e per il puntatore, Y zaino, LB paperdoll, Start menu, Back diario e le combinazioni con Back (Back + LB/RB gira la vista, Back + Y luci, Back + X filtro).

## 2. Come si fa

1. **Finestra** (`desktop/Main.kt`): un file `games/u8/finestra.txt` accanto a `opzioni.txt` con `x`, `y`, `larghezza`, `altezza`, `massimizzata`; letto prima di `rememberWindowState`, scritto quando si esce (chiusura della finestra o Esci dal menu). Solo il programma per il PC: Android non ha finestre.
2. **Avvio** (`WorldView.start`): con `askName` (la partita che parte all'apertura) e un diario con salvataggi, `menu.open(MenuBook.Page.READ)` al posto del filmato. Il posto 0 fa già partire la partita nuova; il filmato e il nome li fa la partita nuova stessa.
3. **Sfondo delle frasi** (`ScriptOverlay.draw`): `TextPainter.shade` dietro la frase, 4 pixel di margine, come per le risposte.
4. **Frasi**: `ScriptOverlay.pace` (1 normali, 2 lente, 0 a tasto). Il tempo di ogni pagina si moltiplica per il ritmo; a tasto la frase non scade. `WorldScreen`: Invio passa la frase (`skipBarks`); `PadInput`: A, con una frase che aspetta e nessuna domanda, la passa.
5. **"Non puoi spostarlo"** (`ItemDrag.start`): se il motivo è che la cosa non si sposta (fissa, senza peso, un uovo), si restituisce "niente da prendere" invece del motivo.
6. **Pad**: `BINDS` con il nuovo schema; in `PadInput` X e RB guardano se l'Avatar è in guardia (combattimento: X come il sinistro in guardia, cioè colpo con la pressione e parata tenendo; RB come G, il calcio); fuori dal combattimento RB come Spazio. `ScriptOverlay.answerStep` mette il punto 2 pixel dentro la riga, sul numero. La scheda Pad delle Opzioni mostra lo schema nuovo.

## 3. Test

- `WindowPlaceTest`: il file della finestra si scrive e si rilegge uguale; valori strani restano nei limiti.
- `NewGameTest`: con un salvataggio nel diario la partenza apre il diario; senza, il filmato.
- `ScriptOverlayTest`: con lo sfondo ci sono pixel scuri intorno alla frase; con il ritmo *Lente* la frase dura il doppio; *A tasto* non scade, Invio la passa.
- `DraggingTest`: premere sul pavimento non dà nessun avviso.
- `PadPlayTest`: RB salta fuori dal combattimento e calcia in guardia; X in guardia colpisce e tenuto para; LT estrae l'arma; nelle risposte il puntatore è sul numero.
- Prova completa 18 [OK].

## 4. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 23-1 | Finestra ricordata, avvio con il diario, niente "Non puoi spostarlo" |
| 23-2 | Sfondo delle frasi e ritmo delle frasi (opzioni, Invio, A del pad) |
| 23-3 | Il nuovo schema del pad e il cursore sul numero; prova completa; "Fine della sessione 23" |

## Blocco 23-1 (fatto)

- `WindowPlace.kt` (shared-ui): posto della finestra (x, y, larghezza, altezza, massimizzata) scritto in `finestra.txt` accanto alla cartella dei salvataggi; valori strani riportati nei limiti (320..10000). `WindowPlaceTest`.
- `desktop/Main.kt`: all'avvio legge `finestra.txt` e apre la finestra com'era; all'uscita (croce della finestra o Esci dal menu) la scrive. Massimizzata tiene le misure di prima; a schermo intero non cambia nulla.
- `WorldView`: alla prima partenza, se il diario ha almeno un salvataggio nei posti da 1 a 11, si apre il diario per caricare; chiudendolo senza scegliere parte la partita nuova (filmato e nome). Senza salvataggi, come prima. Test in `NewGameTest`.
- `Items.kt`: `CANT_MOVE` al posto del testo ripetuto; `ItemDrag.start` non dà più l'avviso "Non puoi spostarlo" quando si preme su pavimento o cose fisse (gli altri motivi restano). `DraggingTest` aggiornato.

## Blocco 23-2 (fatto)

- `GameOptions`: `sfondo_frasi` (acceso) e `frasi` (0 a tasto, 1 normali, 2 lente, di serie 2). Scheda Gioco delle Opzioni: **Sfondo delle frasi** e **Frasi** (*A tasto*, *Normali*, *Lente*).
- `ScriptOverlay`: `shaded` mette `TextPainter.shade` dietro ogni frase (4 pixel di margine); `pace` divide il tempo che passa (lente: il doppio) e a tasto la frase non scade; `barking` dice se c'è una frase. Il motore senza finestra resta ai tempi dell'originale.
- `WorldView.skipBarks` (Invio, in `WorldScreen`) passa le frasi; `waitingBark`: con il ritmo *A tasto* il tasto A del pad passa la frase che aspetta. Il clic sulla frase la passa come prima.
- Test: `ScriptOverlayTest` (ritmi e riquadro); `GameSessionTest` aspetta 10 secondi invece di 5 perché le frasi di serie sono lente.
