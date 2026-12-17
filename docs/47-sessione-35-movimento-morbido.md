# Sessione 35: il movimento morbido

*Scritto il 17 dicembre 2026.* Continuano le migliorie di PaganRebuild ([docs/30](30-migliorie-da-paganrebuild.md)). Questa sessione fa la **#28** (`game.rs`, `pacing.rs` nel riferimento) nella versione semplice consigliata al maintainer; la versione completa del riferimento (passo regolare della camminata, pixel della vista che non tremano, corse fluide della vista negli script) resta da fare dopo, se la vuole.

## 1. Cosa deve succedere

Nell'originale le figure saltano da una posizione all'altra a ogni fotogramma della loro animazione, e la vista salta con l'Avatar. Con l'opzione **Movimento morbido** (scheda Grafica, `movimento_morbido`, accesa come nel riferimento):

- Avatar, persone e creature **scivolano** dalla posizione di prima a quella nuova nel tempo di un passo (quanto è passato dal passo precedente, fra 1/30 e 15/100 di secondo). Un salto di posizione grande (teletrasporto, oltre 200 unità) non scivola.
- La **vista segue l'Avatar mentre scivola**, quindi il mondo scorre senza scatti e l'Avatar resta in mezzo.
- Il gioco non cambia: le posizioni vere restano quelle del motore (urti, clic, script). Cambia solo dove si disegnano le figure. Con la vista girata il movimento morbido non c'è.

## 2. Come si fa

- `shared-ui/Glides.kt`: per ogni figura (le voci del mondo che sono persone) tiene la posizione mostrata, quella vera, l'inizio e la durata dello scivolamento. `note` guarda le posizioni dopo i tick, `offset` dice di quanti pixel spostare il disegno, `shownScreen` dice dove si vede.
- `WorldPainter` riceve `nudge`, lo spostamento in pixel di una voce (nessuno per le altre). Anche i segni del disegno, e quindi ombre e contorni, lo seguono.
- `WorldView.update`: con l'opzione accesa e la vista non girata, nota le figure; se la vista è sull'Avatar la centra dove l'Avatar si vede, e ridisegna finché qualcosa scivola. Cambiando mappa o caricando, gli scivolamenti si dimenticano.

## 3. Test

`GlidesTest`:
- un passo scivola a metà strada a metà del tempo e arriva alla fine;
- un salto lontano non scivola;
- un passo nuovo a metà scivolamento riparte da dove la figura si vede.

`SmoothMovesTest`: sulla scena di Devon, spostando una persona di un passo, subito dopo è disegnata dove era prima; spenta l'opzione, subito dove è.

Prova completa 18 [OK].

## 4. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 35-1 | `Glides.kt`, `WorldPainter.nudge`, `WorldView`, opzione; test; prova completa; "Fine della sessione 35" |

## Blocco 35-1 (fatto)

- `shared-ui/Glides.kt` (`note`, `move`, `offset`, `shownScreen`, `active`, `clear`); `WorldPainter.nudge`; `WorldView` nota le figure dopo i tick, centra la vista dove si vede l'Avatar, ridisegna finché qualcosa scivola, dimentica tutto cambiando mappa.
- Opzione **Movimento morbido** (scheda Grafica, `movimento_morbido`, accesa). Scelta del maintainer: versione semplice.
- `GlidesTest` (3). 497 test, prova completa 18 [OK].

## Fine della sessione 35

Per la prova del maintainer:

1. **Prova completa**: deve dare 18 [OK].
2. **Movimento morbido**: camminando e correndo l'Avatar scivola senza scatti e il mondo scorre liscio; anche le persone e le creature si muovono senza saltare da un fotogramma all'altro. Un teletrasporto resta immediato.
3. Spegnendo *Movimento morbido* (scheda Grafica) torna il movimento a scatti dell'originale.
