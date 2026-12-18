# Sessione 32: le ombre delle figure (e il tasto del tutto schermo)

*Scritto il 17 dicembre 2026.* Continuano le migliorie di PaganRebuild ([docs/30](30-migliorie-da-paganrebuild.md)). Questa sessione fa la **#25** (`shadows.rs` nel riferimento), in un blocco solo; in più, su richiesta del maintainer, un tasto per passare da finestra a tutto schermo.

## 1. Cosa deve succedere

**Ombre.** All'aperto l'Avatar, le persone e le creature fanno un'ombra morbida a terra, dalla parte opposta al sole: le immagini dell'originale sono illuminate da ovest, quindi il sole va da sud-ovest la mattina a nord-ovest la sera, basso (ombre lunghe) all'inizio e alla fine del giorno, alto a mezzogiorno; di notte una luna debole a ovest, all'alba e al tramonto si passa dall'uno all'altra in un'ora. Sotto un tetto, nelle grotte e con la vista girata non ci sono ombre. Le figure a terra (morti) non fanno ombra. Opzione **Ombre delle figure** (scheda Grafica, `ombre`, accesa come nel riferimento).

**Tutto schermo.** **F11** o **Alt+Invio** passano da finestra a tutto schermo e indietro (è la stessa opzione *Tutto schermo* delle Opzioni, che resta ricordata); sul pad **Back tenuto + Start**.

## 2. Come si fa

`engine-u8/light/FigureShadows.kt` (porting di `shadows.rs`): `Sun.at(ora)` dà direzione, lunghezza e forza dell'ombra; `FigureShadows.apply` prende dai segni del disegno (`PaintMarks`) le figure viste, ne proietta i pixel opachi sul terreno sotto i piedi (l'altezza del terreno viene dal mondo) e scurisce la terra con un bordo morbido di 3 x 3; non scurisce le figure stesse. `WorldView` la chiama dopo il disegno del mondo e prima delle luci, solo se l'Avatar è all'aperto (`skyHere`) e non sotto un tetto. Il tasto del tutto schermo cambia solo l'opzione `fullscreen` (`WorldView.toggleFullscreen`), in `WorldScreen` (F11, Alt+Invio) e in `PadInput` (Back + Start).

## 3. Test

`FigureShadowsTest`: il sole a mezzogiorno fa ombre più corte che la sera, di notte la luna è più debole; sulla scena di Devon le figure fanno ombra (più di 20 pixel), spenta l'opzione nessuno. Prova completa 18 [OK].

## 4. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 32-1 | `FigureShadows.kt`, `WorldView`, opzione; tasto del tutto schermo; `FigureShadowsTest`; prova completa; "Fine della sessione 32" |

## Blocco 32-1 (fatto)

- `engine-u8/light/FigureShadows.kt`: `Sun.at`, `FigureShadows.apply` sui segni del disegno. `WorldView.shadowPixels` conta i pixel in ombra (per il test).
- Opzione **Ombre delle figure** (scheda Grafica, `ombre`, accesa).
- F11 / Alt+Invio / pad Back + Start: finestra o tutto schermo; righe nuove nell'elenco dei tasti della scheda Comandi.
- Immagine: `immagini/ombre.png` nella cartella del progetto. 487 test, prova completa 18 [OK].

## Fine della sessione 32

Per la prova del maintainer:

1. **Prova completa**: deve dare 18 [OK].
2. **Ombre**: all'aperto, di giorno, l'Avatar e le persone hanno un'ombra a terra che si allunga verso sera; entrando in una casa o in una grotta spariscono. Spegnendo *Ombre delle figure* (scheda Grafica) non ci sono più.
3. **Tutto schermo**: F11 (o Alt+Invio) passa a tutto schermo e torna in finestra; col pad, Back tenuto + Start fa lo stesso.

## Dopo: schermo intero di serie

*18 dicembre 2026.* Il maintainer ha chiesto che il gioco parta a schermo intero: l'opzione `fullscreen` ora è accesa di serie. F11 (o Alt+Invio, o Back+Start sul pad) torna alla finestra, e la scelta si ricorda in `opzioni.txt`. Chi ha già un `opzioni.txt` con `fullscreen = false` lo tiene: basta premere F11 una volta.
