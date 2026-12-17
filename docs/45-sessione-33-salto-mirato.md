# Sessione 33: il salto mirato

*Scritto il 17 dicembre 2026.* Chiesto dal maintainer durante le migliorie di PaganRebuild ([docs/30](30-migliorie-da-paganrebuild.md), **#33**; `jump.rs` nel riferimento). Era una patch ufficiale dell'originale (ScummVM lo chiama "targeted jump"); il motore lo sa già fare dal fork (il salto verso un punto, `StandingLeap`), mancava solo dargli il punto. Un blocco solo.

## 1. Cosa deve succedere

- **Mouse**: i due tasti insieme fanno saltare l'Avatar verso il puntatore; se il punto sotto il puntatore è a portata (la forza dell'Avatar, 32 unità per punto) e ci si può stare sopra, atterra proprio lì; se no fa il salto di prima (in alto vicino, avanti, arrampicata, o alza le spalle).
- **Pad**: RB in esplorazione fa lo stesso, mirando col puntatore del pad se lo stick destro lo ha mosso dopo l'ultima camminata; camminando col pad il salto resta in avanti.
- **Spazio** resta il salto di prima, in avanti (chi gioca con la tastiera non guarda il puntatore).
- **Anello**: quando il punto sotto il puntatore è a portata di un salto mirato, lì a terra c'è un piccolo anello giallo col bordo scuro; non c'è in guardia, con la vista girata, sopra una finestra o la minimappa.
- Opzione **Salto mirato** (scheda Comandi, `salto_mirato`, accesa come nel riferimento). Il riferimento in più si arrampica sulle sporgenze vicine al puntatore: lasciato fuori, salvo che il maintainer lo voglia.

## 2. Come si fa

`WorldView.aimPoint` (come `aim_point` e `point_on` del fork): la cosa disegnata sotto il puntatore e il punto del mondo sulla sua cima, o a terra davanti. `Controls.jump(aimed)` e `Controls.aimAt`: un salto mirato manda al motore la direzione e la distanza del puntatore e il punto (`AvatarInput.aim`). `Avatar.leapReaches` usa la stessa regola del salto (forza e terra sotto) per l'anello, disegnato in `WorldView` prima della minimappa e delle finestre. Il pad tiene `Pad.pointed`.

## 3. Test

`AimedJumpTest`: un salto mirato porta punto e direzione del puntatore, uno normale no; sulla scena di Devon i punti sotto il puntatore stanno sulla cima delle cose, alcuni vicini sono a portata di salto e quelli lontani no. 489 test, prova completa 18 [OK].

## 4. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 33-1 | `aimPoint`, `Controls.jump(aimed)`, pad, anello, opzione; `AimedJumpTest`; prova completa; "Fine della sessione 33" |

## Blocco 33-1 (fatto)

- Tutto quello del punto 2; opzione **Salto mirato** nella scheda Comandi. 489 test, prova completa 18 [OK].

## Fine della sessione 33

Per la prova del maintainer:

1. **Prova completa**: deve dare 18 [OK].
2. **Mouse**: fermo, con il puntatore su un punto vicino dove c'è l'anello giallo, i due tasti insieme: l'Avatar atterra lì. Su un punto lontano (niente anello) fa il salto di prima.
3. **Pad**: muovi il puntatore con lo stick destro su un punto con l'anello e premi RB: atterra lì. Camminando con lo stick sinistro, RB salta in avanti.
4. Spegnendo *Salto mirato* (scheda Comandi) l'anello sparisce e i salti tornano quelli di prima.
