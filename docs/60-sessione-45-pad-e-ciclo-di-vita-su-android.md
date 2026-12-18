# Sessione 45: pad, app in secondo piano, CRT e velocità su Android

*Scritto il 18 dicembre 2026.* Sessione A4 di [docs/56](56-valutazione-android.md). Nessuna scelta nuova per il maintainer: si rifà su Android quello che il PC ha già.

## 1. Cosa deve succedere

- **Pad** (Bluetooth o USB): sul telefono funziona come sul PC (docs/27, docs/37): stick, tasti, croce, rimappatura nelle Opzioni. Con un pad acceso stick e bottoni a tocco restano (si tolgono con "Bottoni a tocco").
- **App in secondo piano** (telefonata, tasto Home, schermo spento): il gioco si ferma, effetti e musica tacciono, e la partita si **salva da sola nel salvataggio rapido** (come F7) se si stava giocando. Tornando all'app suoni e musica riprendono da dove erano e il gioco riparte.
- **Filtro CRT** (F2 sul PC, Opzioni Grafica): su Android 13 e oltre si vede come sul PC; sui telefoni più vecchi resta Pixel, come oggi.
- **Velocità**: l'app scrive nel log di Android (logcat, etichetta `pagan`) ogni 10 secondi quante immagini al secondo fa e quanti millisecondi ci mette a disegnarne una, così si vede se un telefono è lento. Il giocatore non vede niente.

## 2. Come si fa

- **Pad**: `AndroidPads` (androidMain di `:shared-ui`) tiene per ogni pad i tasti giù e gli assi, e fa da `PadReader` con le stesse differenze "premuto/lasciato" di `GlfwPads`. `MainActivity` gli passa i `KeyEvent` (`KEYCODE_BUTTON_*`, croce) e i `MotionEvent` (assi `X/Y`, `Z/RZ`, grilletti `LTRIGGER/RTRIGGER` o `BRAKE/GAS`, croce `HAT_X/HAT_Y`) dei dispositivi che sono gamepad, e li tiene per sé (non arrivano a Compose come tasti). `platformPads()` su Android restituisce `AndroidPads`. Tutta la logica del pad (`Pad.kt`, `PadInput.kt`) resta com'è.
- **Secondo piano**: `MainActivity` passa a `PaganApp` un parametro `paused` (vero tra `onPause` e `onResume`). `WorldScreen`, quando diventa vero, chiama `view.pause()`: `quickSave()` se si sta guidando l'Avatar e il mondo è libero, e `audio.pause(true)`; quando torna falso, `audio.pause(false)`. Il tempo del gioco non corre mentre l'app non si vede (la prima immagine dopo il ritorno non conta il tempo passato fuori). `AudioOut.pause(on)` è nuovo (di serie non fa niente): su Android ferma e riprende gli `AudioTrack` e il `MediaPlayer`; sul PC non serve.
- **CRT**: il testo dello shader (oggi in `Crt.jvm.kt`, SkSL) va in `commonMain` come costante, uguale per i due; su Android `drawCrt` usa `RuntimeShader` (AGSL, API 33) con l'immagine come `BitmapShader`; sotto la 33 restituisce false come oggi.
- **Velocità**: in `WorldScreen`, solo con `touch` (cioè su Android), si contano le immagini e il tempo di `view.render`, e ogni 10 secondi una riga `println` (che su Android finisce in logcat).

## 3. Test

- I test di sempre passano e la prova completa dà 18 [OK].
- `AndroidPadsTest` non si può fare in JVM (gli eventi sono classi Android); si prova la parte che traduce i numeri: `PadState` in commonMain (tasti giù e assi → eventi `Raw` e stick), con `PadStateTest`.
- Sul telefono: pad Bluetooth (se il maintainer ne ha uno), tasto Home e ritorno durante la musica, salvataggio rapido dopo il ritorno (F8 o menu), filtro CRT, una riga `pagan` in logcat.

## 4. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 45-1 | `PadState` (commonMain) + `PadStateTest`; `AndroidPads`, eventi da `MainActivity`, `platformPads()` |
| 45-2 | Secondo piano: `paused`, `view.pause()`, `AudioOut.pause` su Android; misura della velocità |
| 45-3 | CRT con AGSL; APK interno sul telefono; "Fine della sessione 45" |

## Fatto finora (blocchi 45-1 e 45-2, più le richieste del maintainer)

- 86f1293: `PadState` + `PadStateTest`, `AndroidPads` (eventi dei gamepad da `MainActivity`, dispositivi staccati con `InputManager`); `paused` da `onPause`/`onResume`, `WorldView.pause` (salvataggio rapido se si sta giocando, `AudioOut.pause`), `FrameStats` nel log; bottone **Indietro** in alto a sinistra con menu, Opzioni o mappa aperti (dal telefono non si usciva dal menu); colonna dei bottoni con bordo e in alto a sinistra (in alto a destra c'è la minimappa); `setStereoVolume` solo quando cambia.
- Chiesto dal maintainer: **i tasti del pad visibili sullo schermo, separati e spostabili uno per uno** (A, B, X, Y, LB, RB, LT, RT). Passano da `PadInput.touch(btn, down, now)` come i tasti veri, quindi fanno quello che dice la rimappatura (scritta sotto la lettera). La colonna tiene Zaino, Figura, Mappa, Missioni e Menu e si sposta tutta insieme. Posti in `tocco_a` ... `tocco_rt`. Un tasto si sposta tenendolo fermo un secondo fuori dalla guardia.
- Resta 45-3: CRT con AGSL.
