# Dividere WorldView.kt

*Scritto il 17 dicembre 2026.* `shared-ui/WorldView.kt` è arrivato a circa 1.870 righe: ogni miglioria ci aggiunge un pezzo e leggerlo (o farlo leggere) costa sempre di più. Il maintainer ha detto di dividerlo prima del diario delle missioni (#31) e prima di Android. **Il comportamento non cambia**: si spostano solo pezzi di codice, gli stessi test devono passare.

## 1. Cosa deve succedere

`WorldView` resta la classe che tiene lo stato della finestra del gioco (partita, vista, telecamera, mouse, finestre aperte) e disegna. Escono tre gruppi di funzioni che stanno bene da soli:

| File nuovo | Cosa ci va | Righe circa |
| --- | --- | --- |
| `OptionSettings.kt` | il valore scritto di ogni riga delle Opzioni e come cambia con un passo (`settingValue`, `changedOptions`), con i nomi di tempesta, ritmo delle frasi e "sotto il puntatore" | 170 |
| `WorldViewModern.kt` | i comandi moderni: clic che usa o cammina, sinistro tenuto, scorrere/usare/prendere le cose, tasti delle pozioni | 150 |
| `WorldViewMenu.kt` | il libro del menu, il diario (salvare e caricare, al volo), le cose portate con un tasto (zaino, paperdoll, portachiavi, sacco a pelo, richiamo), chiudere tutto | 190 |

Dopo: `WorldView.kt` sotto le 1.400 righe.

## 2. Come si fa

La cosa più semplice in Kotlin, senza classi nuove:

- `OptionSettings.kt`: **funzioni pure** che ricevono le opzioni (e lo zoom di adesso) e restituiscono il testo o le opzioni nuove. `WorldView` le chiama da `panelOut` e dal pannello.
- `WorldViewModern.kt` e `WorldViewMenu.kt`: **funzioni di estensione** di `WorldView` (`fun WorldView.useThing()`...). Chi le chiama non cambia (`view.useThing()` si scrive uguale). I campi `private` che usano diventano `internal` (visibili solo nel modulo `shared-ui`), lo stato resta nella classe.
- Niente cambia di nome, niente cambia di comportamento.

## 3. Test

Tutti i test di prima (511) e la prova completa (18 [OK]), senza toccarli: se passano, la divisione non ha cambiato niente.

## 4. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 52-1 | i tre file, test, prova completa, commit |

## Blocco 52-1 (fatto)

- `OptionSettings.kt` (165 righe): `settingValue`, `changedOptions`, `STORM_NAMES`, `PACE_NAMES`, `HOVER_NAMES`. In `WorldView` restano `panelValue` e `changeSetting` di una riga.
- `WorldViewModern.kt` (213 righe): `modern`, `clickFights`, `modernClick`, `windowThings`, `pickThing`, `useThing`, `takeThing`, `quickPotion`, `keepPicked`, `leftPress`, `checkHold`.
- `WorldViewMenu.kt` (260 righe): `escape`, `diary`, `askQuit`, le funzioni `menu*`, `save`, `writeSave`, `quickSave`, `quickLoad`, `handsFree`, `backpack`, `paperdoll`, `useCarried`, `skipBarks`, `waitingBark`, `closeAll`, `load`.
- In `WorldView` alcuni campi e funzioni sono passati da `private` a `internal` (solo il modulo `shared-ui` li vede): `liveSession`, `worldFree`, `worldShown`, `nowMs`, `grabbed`, `notice` (scrittura), `choosing`, `game`, `newGame`, `slots`, `start`, `beginNewGame`, `HOLD_MS`, e lo stato dei comandi moderni.
- `WorldView.kt` da 1.868 a 1.384 righe. 511 test (nessuno toccato), prova completa 18 [OK].
