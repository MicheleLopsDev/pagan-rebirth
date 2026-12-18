# Sessione 43: i comandi a tocco su Android

*Scritto il 18 dicembre 2026.* Seconda sessione Android (A3 di [docs/56](56-valutazione-android.md), anticipata alla A2 perché senza tocchi sul telefono non si gioca). Scelta 5.3 di docs/56: il maintainer ha scelto **A, comandi moderni e pochi bottoni**, e dopo una prova sul telefono ha chiesto anche lo **stick virtuale** ("senza joystick virtuale è ingiocabile"): ci sono tutti e due. La musica (scelta 5.2: **A, `MediaPlayer` coi MIDI**) è la sessione successiva.

## 1. Cosa deve succedere

Sul telefono, senza mouse né tastiera:

| Gesto | Cosa fa |
| --- | --- |
| **stick virtuale** in basso a sinistra | l'Avatar cammina nella direzione del dito, piano vicino al centro e di corsa verso il bordo, come lo stick sinistro del pad |
| tocco su una cosa | la usa (se è lontana l'Avatar ci va), come il clic dei comandi moderni (docs/48) |
| tocco a terra | l'Avatar cammina lì |
| tocco su un nemico | lo attacca (combattere a clic, docs/50) |
| dito tenuto a terra | l'Avatar segue il dito finché lo si lascia (c'è già: "tenere segue") |
| dito tenuto su una cosa, una persona o una cosa in una finestra | la **guarda** (nome e descrizione), come il destro dei comandi moderni |
| trascinare una cosa o una finestra | come col mouse (prendere, spostare, lasciare nello zaino) |
| trascinare a terra subito, senza tenere | sposta la vista, come col mouse |
| **pizzico con due dita** | zoom (anche sulla mappa grande) |
| tasto **Indietro** di Android | come Esc (chiude la finestra o apre il menu) |

Lo stick è un cerchio semitrasparente che compare solo mentre si guida l'Avatar; un dito che parte lì guida, gli altri tocchi fanno il resto (si può camminare con lo stick e toccare una cosa con l'altro pollice). Con lo stick fermo l'Avatar si ferma.

Più **una colonna di bottoni** semitrasparenti sul lato destro, grandi abbastanza per il dito: **Salta**, **Guardia** (arma fuori/dentro, come C), **Zaino** (I), **Figura** (Z), **Mappa** (O), **Missioni** (Q), **Menu** (Esc). Si nascondono durante filmati, menu, Opzioni e mappa grande. Un'opzione **"Bottoni a tocco"** (scheda Comandi, accesa) toglie bottoni e stick per chi gioca con un pad o una tastiera.

Al primo avvio su Android i **comandi moderni si accendono da soli** (anche sul telefono del maintainer, che ha già un `opzioni.txt` con la voce spenta): una chiave `comandi_tocco_di_serie` nel file ricorda che è già stato fatto, come `schermo_intero_di_serie` sul PC. Dopo si possono spegnere dalle Opzioni come sempre. Sul PC non cambia niente.

## 2. Come si fa

- **`PaganApp` / `WorldScreen`**: il parametro `touchKeyboard` di oggi diventa `touch` (tastiera dello schermo, bottoni, comandi moderni di serie: tre cose che vanno insieme sui telefoni). Android lo passa `true`, il PC no.
- **`WorldScreen.kt` è già lungo (524 righe)**: i tocchi vanno in un file nuovo **`TouchInput.kt`** (pizzico, tocco lungo che guarda, bottoni), come `PadInput.kt` per il pad. In `WorldScreen` restano due righe che lo chiamano.
- **Tocco o mouse**: Compose dice per ogni evento se viene da un dito (`PointerType.Touch`). Il codice del mouse di oggi già tratta un tocco come un clic sinistro: resta com'è, si aggiunge solo
  - **tocco lungo**: in `WorldView.checkHold()` (dove oggi si decide se l'Avatar segue), se sotto il dito c'è una cosa usabile, una persona o una cosa in una finestra e il gesto è un tocco, si chiama lo stesso codice del destro moderno (`rightPress`) invece di non fare niente, e il dito lasciato non è più un clic;
  - **pizzico**: due dita sullo schermo; la distanza che cambia chiama `camera.zoomIn/zoomOut` (o `worldMapWheel` con la mappa aperta), e finché ci sono due dita non si trascina e non si clicca.
- **Stick virtuale**: la posizione del dito rispetto al centro del cerchio, divisa per il raggio, è uno `Stick` come quello del pad; `stickWalk()` (in `Pad.kt`, c'è già) lo traduce in direzione, camminata o corsa. Va in un campo nuovo `Controls.touchWalk`, letto come `padWalk` (che il pad vero riscrive a ogni immagine e non va toccato). Nessuna logica nuova nel motore.
- **Bottoni**: `Box` di Compose sopra l'immagine, con le funzioni di `WorldView` che usano già i tasti (`controls.jump`, `combatKey('C')`, `backpack`, `paperdoll`, `toggleWorldMap`, `openJournal`, `escape`). Nessuna logica nuova nel motore.
- **Indietro**: `BackHandler` di Compose Multiplatform (`org.jetbrains.compose.ui:ui-backhandler`, versione del catalogo di CMP 1.11.1) se compila nel modulo comune; altrimenti `onBackPressedDispatcher` in `MainActivity` che chiama `view.escape()`.
- **Opzioni**: `GameOptions.touchButtons` (`bottoni_tocco`, accesa) e `touchSetup` (`comandi_tocco_di_serie`); `WorldView(touch = true)` accende `modernControls` una volta se `touchSetup` è falsa e salva. Riga nuova nella scheda Comandi e nel manuale (docs/55).
- **Pad**: niente di nuovo (non ci sono tasti nuovi: i bottoni rifanno tasti che sul pad ci sono già).

## 3. Test

- I test di sempre (521) passano e la prova completa dà 18 [OK].
- `GameOptionsTest`: le due chiavi nuove, e un `opzioni.txt` vecchio con `comandi_moderni = false` letto da `WorldView(touch = true)` dà comandi moderni accesi una volta sola.
- `TouchTest` (JVM, su `WorldView` della mappa 3 come i test dei comandi moderni): tocco lungo su una cosa la guarda e non la usa; tocco lungo a terra fa seguire; pizzico cambia lo zoom; i bottoni chiamano le funzioni giuste; lo stick in alto a destra fa camminare l'Avatar a nord-est e lasciato lo ferma.
- `:android-app:assembleRelease` compila; l'APK interno si rifà sul PC e il maintainer lo prova sul telefono.

## 4. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 43-1 | Opzioni (`bottoni_tocco`, `comandi_tocco_di_serie`), `touch` al posto di `touchKeyboard`, comandi moderni di serie su Android, tasto Indietro |
| 43-2 | `TouchInput.kt`: stick virtuale, tocco lungo che guarda, pizzico per lo zoom; `TouchTest` |
| 43-3 | Bottoni sullo schermo, scheda Comandi, manuale; APK interno rifatto e installato sul telefono; "Fine della sessione 43" |

## Blocco 43-1 (fatto)

Commit d35072d. `GameOptions.touchButtons` (`bottoni_tocco`) e `touchSetup` (`comandi_tocco_di_serie`); `WorldView(touch = true)` accende i comandi moderni la prima volta; `PaganApp`/`WorldScreen` con `touch` al posto di `touchKeyboard`; tasto Indietro con `BackHandler` di `org.jetbrains.compose.ui:ui-backhandler` (sperimentale, solo con `touch`). Test in `GameOptionsTest`.

## Blocchi 43-2 e 43-3 (fatti)

Commit c8d7226 e il successivo. Chiesti dal maintainer durante la sessione: il tasto **Menu** tra i bottoni (c'era già, ultimo della colonna), **stick e colonna spostabili** (scheda: "Stick e colonna, dito tenuto": dito fermo mezzo secondo al centro dello stick o su un bottone, poi si trascina; posti `tocco_stick` e `tocco_bottoni` come frazioni dello spazio libero) e la **trasparenza** scelta nelle Opzioni (`tocco_trasparenza`, 0-90%, di serie 40%).

- `TouchInput.kt`: `TouchInput.pinch/end` (un passo di zoom ogni 20% di distanza tra le dita, anche sulla mappa grande); `TouchControls` (stick e colonna in un `BoxWithConstraints` sopra il mondo, fratelli dell'immagine così i loro tocchi non arrivano al mondo); `holdStill`/`dragFrom` per lo spostamento.
- `WorldViewModern.kt`: `touchStick` (`stickWalk` di `Pad.kt` in `Controls.touchWalk`), `lookAt` (anche il destro moderno lo usa), `checkHold` che sul telefono guarda la cosa usabile sotto il dito.
- `WorldScreen.kt`: al tocco il puntatore va subito sotto il dito (`hover`); due dita fanno zoom e non sono un tocco.
- Opzioni Comandi: Bottoni a tocco, Trasparenza tocco. Manuale (docs/55) con la sezione 2.4.
- Test: `TouchTest` (3) e due in `GameOptionsTest`; 526 test, prova completa 18 [OK].

## Fine della sessione 43

Sul telefono, con l'APK nuovo: stick (cammina e corre), tocchi su cose e terra, dito tenuto (guarda o segue), due dita per lo zoom, Indietro come Esc, i sette bottoni, lo spostamento di stick e colonna e la trasparenza nelle Opzioni (scheda Comandi).
