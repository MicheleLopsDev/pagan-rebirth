# Sessione 44: la musica su Android

*Scritto il 18 dicembre 2026.* Sessione A2 di [docs/56](56-valutazione-android.md). Scelta 5.2 del maintainer: **A, `MediaPlayer` coi MIDI** (il sintetizzatore che il telefono ha già).

## 1. Cosa deve succedere

- Sul telefono si sente la musica del gioco, come sul PC: un brano in ripetizione, che cambia quando lo cambia il gioco; la musica della vittoria suona una volta e poi torna quella di prima.
- La voce **Musica** delle Opzioni la accende e la spegne, e il volume generale la regola.
- "Musica con SoundFont" su Android non fa niente (come detto in docs/56): resta per il PC.
- Il suono dipende dal telefono (ogni marca ha il suo sintetizzatore MIDI).

## 2. Come si fa

- Solo `AndroidAudio.kt` (androidMain di `:shared-ui`): `music(midi, then)` e `musicVolume(volume)`, oggi vuote.
- Il MIDI arriva già pronto in memoria (lo stesso che suona il PC, convertito da XMIDI dall'estrattore). `MediaPlayer` lo legge da un **`MediaDataSource`** sopra l'array di byte, senza file temporanei.
- Un `MediaPlayer` per volta, sul filo dell'audio che c'è già: un brano nuovo ferma e libera quello di prima; `isLooping = true` per la ripetizione; con `then` il primo brano suona una volta e `setOnCompletionListener` fa partire `then` in ripetizione; null ferma tutto.
- Volume con `setVolume(v, v)`, tenuto da parte per i brani che partono dopo.
- `prepareAsync` con `setOnPreparedListener`, così il filo dell'audio non si blocca; se il telefono non sa suonare il brano, silenzio senza errori (come gli effetti).
- La lettura dei byte (`readAt`) è una funzione a sé, provata con un test JVM.
- Fermare la musica quando l'app va in secondo piano è della sessione 45 (ciclo di vita).

## 3. Test

- I test di sempre passano e la prova completa dà 18 [OK].
- `:android-app:testDebugUnitTest`: la lettura a pezzi dell'array (inizio, metà, oltre la fine → -1).
- Sul telefono (APK interno): musica all'inizio, al cambio di zona, in combattimento e alla vittoria; Opzioni Musica e Volume.

## 4. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 44-1 | `AndroidAudio`: musica con `MediaPlayer` e `MediaDataSource`, volume, brano "poi"; test della lettura; APK interno sul telefono; "Fine della sessione 44" |

## Blocco 44-1 (fatto)

`AndroidAudio`: un `MediaPlayer` per volta sul filo dell'audio, `BytesSource` (`MediaDataSource` sull'array, con `readSlice` in `GameAudio.kt`), `prepareAsync`, ripetizione o brano "poi" con `setOnCompletionListener`, volume tenuto per i brani nuovi, errori in silenzio. `ReadSliceTest` (1).

## Fine della sessione 44

Sul telefono, con l'APK nuovo: la musica parte con la partita, cambia con le zone e in combattimento, la vittoria suona una volta e poi torna la musica di prima; Opzioni Musica (spenta e riaccesa) e Volume.
