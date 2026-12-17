# Sessione 30: suono nello spazio

*Scritto il 17 dicembre 2026.* Continuano le migliorie di PaganRebuild ([docs/30](30-migliorie-da-paganrebuild.md)). Questa sessione fa la **#23** (la parte "spatial sound" di `audio.rs` e `place_sounds` di `game.rs`), in un blocco solo.

## 1. Cosa deve succedere

Gli effetti delle cose (una porta, una fontana, un mostro che colpisce) vengono dal lato dello schermo dove sta la cosa, mai del tutto da un lato solo (al massimo tre quarti), e sono più bassi più la cosa è lontana dall'Avatar (niente oltre 1600 unità, mezza schermata abbondante). I suoni dell'Avatar e quelli senza una cosa (voci, filmati, musica) restano in mezzo e pieni. Mentre suonano seguono la cosa e la vista.

Opzione **Suono nello spazio** (scheda Suono, `suono_spazio`, accesa come nel riferimento). Spenta, tutto suona in mezzo come ora.

## 2. Come si fa

- `AudioOut.pan(voice, pan)` (da -1 sinistra a 1 destra); `JvmAudio` usa il controllo `PAN` della linea, se c'è (con Java Sound un suono mono lo ha di solito; se no il suono resta in mezzo).
- `GameAudio.place(spot)`: per ogni effetto che suona di una cosa chiede dove sta (lato e volume) e li mette; un effetto nuovo parte già con l'ultimo lato e volume della sua cosa. `apply` tiene il volume di distanza.
- `WorldView.update` dà il posto di ogni cosa: il lato da dove la cosa sta sullo schermo rispetto al centro della vista (`Projection`, per 0,75), il volume `1 - distanza/1600` dall'Avatar (distanza a scacchiera).

## 3. Test

`GameAudioTest` (una prova nuova): con un `AudioOut` finto, l'effetto di una cosa a destra va a destra e più basso se lontana, quello dell'Avatar in mezzo; spenta in mezzo e pieno. Prova completa 18 [OK].

## 4. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 30-1 | `AudioOut.pan`, `GameAudio.place`, `WorldView`, opzione; prova in `GameAudioTest`; prova completa; "Fine della sessione 30" |

## Blocco 30-1 (fatto)

- `AudioOut.pan(voice, pan)`; `JvmAudio` col controllo `PAN` della linea, se c'è.
- `GameAudio.place(where)`: lato e volume di distanza per gli effetti delle cose che suonano (l'Avatar in mezzo e pieno); un effetto nuovo parte con l'ultimo lato e volume della sua cosa; spenta, tutto torna in mezzo e pieno.
- `WorldView.placeSounds` dopo ogni passo del gioco: il lato da dove la cosa sta nella vista (per 0,75), il volume `1 - distanza/1600` dall'Avatar.
- Opzione **Suono nello spazio** (scheda Suono, `suono_spazio`, accesa). Prova nuova in `GameAudioTest`. 484 test, prova completa 18 [OK].

## Fine della sessione 30

Per la prova del maintainer:

1. **Prova completa**: deve dare 18 [OK].
2. **Suono nello spazio**: con le cuffie, una fontana o un fuoco a destra dello schermo si sente a destra, e più piano allontanandosi; i passi e i colpi dell'Avatar restano in mezzo. Spegnendo *Suono nello spazio* (scheda Suono) tutto torna in mezzo. Se su quel PC Java Sound non permette il lato, i suoni restano in mezzo ma il volume con la distanza c'è lo stesso.
