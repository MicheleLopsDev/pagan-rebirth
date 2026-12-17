# Sessione 29: suono più pulito

*Scritto il 17 dicembre 2026.* Continuano le migliorie di PaganRebuild ([docs/30](30-migliorie-da-paganrebuild.md)). Questa sessione fa la **#21** (`soundfix.rs` nel riferimento), in un blocco solo.

## 1. Cosa deve succedere

Gli effetti e le voci del gioco sono a 8 bit, quasi tutti a 11 kHz. Suonati così, la conversione semplice della scheda audio a 44,1 kHz ripete il suono sopra i 5,5 kHz come un ronzio metallico, e i gradini degli 8 bit fanno un fruscio nelle code silenziose. Con l'opzione ogni suono si rifà a 44,1 kHz e 16 bit prima di suonarlo:

- si toglie lo spostamento fisso dal centro che hanno alcuni suoni, e i primi e gli ultimi 3 millisecondi entrano ed escono piano, così niente fa clic;
- dove il suono è solo fruscio (sotto circa -40 dB) si abbassa piano, il suono vero resta;
- la conversione usa un filtro sinc con finestra di Blackman (24 campioni per parte, 92% della frequenza più alta del suono) che lascia passare quello che c'è nella registrazione e niente sopra.

Opzione **Suono più pulito** (scheda Suono, `suono_pulito`, accesa come nel riferimento). Spenta, i suoni sono quelli dell'originale come ora.

## 2. Come si fa

`shared-ui/SoundFix.kt` (porting di `soundfix.rs`): `enhance(wav)` prende un WAV a 8 bit e dà un WAV a 16 bit a 44,1 kHz (un WAV già a 16 bit resta com'è). `GameAudio` lo usa per gli effetti (tenuti in memoria già rifatti, uno per effetto), per le voci e per le battute dei filmati quando l'opzione è accesa.

## 3. Test

`SoundFixTest`: un seno a 1 kHz a 11.025 Hz diventa lungo un secondo a 44,1 kHz con lo stesso volume; il fruscio di un gradino resta quasi zero; l'intestazione del WAV nuovo dice 16 bit, 44.100 Hz. Prova completa 18 [OK].

## 4. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 29-1 | `SoundFix.kt`, `GameAudio`, opzione; `SoundFixTest`; prova completa; "Fine della sessione 29" |

## Blocco 29-1 (fatto)

- `shared-ui/SoundFix.kt`: `enhance(wav)` (spostamento, estremità, fruscio, sinc con finestra di Blackman a 512 fasi, WAV a 16 bit e 44,1 kHz).
- `GameAudio`: effetti rifatti tenuti a parte (`cleanSounds`), voci e battute dei filmati rifatte, con l'opzione **Suono più pulito** (scheda Suono, `suono_pulito`, accesa).
- `SoundFixTest`. 482 test, prova completa 18 [OK].
