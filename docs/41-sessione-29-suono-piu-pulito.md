# Sessione 29: suono più pulito e musica con SoundFont

*Scritto il 17 dicembre 2026.* Continuano le migliorie di PaganRebuild ([docs/30](30-migliorie-da-paganrebuild.md)). Questa sessione fa la **#21** (`soundfix.rs` nel riferimento) e la **#22** (la musica con un SoundFont, `audio.rs`): due blocchi piccoli.

## 1. Cosa deve succedere

Gli effetti e le voci del gioco sono a 8 bit, quasi tutti a 11 kHz. Suonati così, la conversione semplice della scheda audio a 44,1 kHz ripete il suono sopra i 5,5 kHz come un ronzio metallico, e i gradini degli 8 bit fanno un fruscio nelle code silenziose. Con l'opzione ogni suono si rifà a 44,1 kHz e 16 bit prima di suonarlo:

- si toglie lo spostamento fisso dal centro che hanno alcuni suoni, e i primi e gli ultimi 3 millisecondi entrano ed escono piano, così niente fa clic;
- dove il suono è solo fruscio (sotto circa -40 dB) si abbassa piano, il suono vero resta;
- la conversione usa un filtro sinc con finestra di Blackman (24 campioni per parte, 92% della frequenza più alta del suono) che lascia passare quello che c'è nella registrazione e niente sopra.

Opzione **Suono più pulito** (scheda Suono, `suono_pulito`, accesa come nel riferimento). Spenta, i suoni sono quelli dell'originale come ora.

**Musica con SoundFont** (#22): la musica MIDI suona con gli strumenti di un SoundFont (un file `.sf2`) invece di quelli del sintetizzatore di Java, che sono pochi e poveri. Il SoundFont non è nel repository né nella release (ognuno ne mette uno, per esempio uno libero come GeneralUser GS o FluidR3): si mette nella cartella `games/u8/soundfonts`, accanto a quella estratta; si usa il primo `.sf2` in ordine di nome. Senza SoundFont, o con l'opzione spenta, la musica suona come ora. Opzione **Musica con SoundFont** (scheda Suono, `musica_soundfont`, accesa come nel riferimento).

## 2. Come si fa

`shared-ui/SoundFix.kt` (porting di `soundfix.rs`): `enhance(wav)` prende un WAV a 8 bit e dà un WAV a 16 bit a 44,1 kHz (un WAV già a 16 bit resta com'è). `GameAudio` lo usa per gli effetti (tenuti in memoria già rifatti, uno per effetto), per le voci e per le battute dei filmati quando l'opzione è accesa.

Per la #22: il programma del PC dice al suono dove sta la cartella (`u8.soundfonts.dir`, accanto alla cartella estratta). `AudioOut.betterMusic(on)`; `JvmAudio` carica il SoundFont una volta sola (`MidiSystem.getSoundbank`) nel sintetizzatore del JDK al posto dei suoi strumenti, o rimette quelli di serie, e fa ripartire il brano dal punto dov'era.

## 3. Test

`SoundFixTest`: un seno a 1 kHz a 11.025 Hz diventa lungo un secondo a 44,1 kHz con lo stesso volume; il fruscio di un gradino resta quasi zero; l'intestazione del WAV nuovo dice 16 bit, 44.100 Hz. `SoundFontsTest`: si trova il primo `.sf2` della cartella, niente se non c'è. Prova completa 18 [OK].

## 4. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 29-1 | `SoundFix.kt`, `GameAudio`, opzione; `SoundFixTest` |
| 29-2 | Musica con SoundFont: cartella, `JvmAudio`, opzione; `SoundFontsTest`; prova completa; "Fine della sessione 29" |

## Blocco 29-1 (fatto)

- `shared-ui/SoundFix.kt`: `enhance(wav)` (spostamento, estremità, fruscio, sinc con finestra di Blackman a 512 fasi, WAV a 16 bit e 44,1 kHz).
- `GameAudio`: effetti rifatti tenuti a parte (`cleanSounds`), voci e battute dei filmati rifatte, con l'opzione **Suono più pulito** (scheda Suono, `suono_pulito`, accesa).
- `SoundFixTest`. 482 test, prova completa 18 [OK].

## Blocco 29-2 (fatto)

- `AudioOut.betterMusic(on)`; `GameAudio.apply` lo chiede con l'opzione **Musica con SoundFont** (scheda Suono, `musica_soundfont`, accesa).
- `shared-ui/jvmMain/SoundFonts.kt`: il primo `.sf2` della cartella in ordine di nome. Il programma del PC mette la cartella `games/u8/soundfonts` (accanto a quella estratta) nella proprietà `u8.soundfonts.dir`.
- `JvmAudio`: il SoundFont si legge una volta sola (`MidiSystem.getSoundbank`) e si caricano i suoi strumenti nel sintetizzatore del JDK al posto di quelli di serie (spenta, tornano quelli di serie); il brano che suona riparte dal punto dov'era.
- `desktop/release/LEGGIMI.txt`: due righe su dove mettere il SoundFont.
- `SoundFontsTest`. Nel container non c'è un SoundFont né una scheda audio: il suono col SoundFont si prova sul PC. 483 test, prova completa 18 [OK].

## Fine della sessione 29

Per la prova del maintainer:

1. **Prova completa**: deve dare 18 [OK].
2. **Suono più pulito**: gli effetti (porte, passi, colpi) e le voci senza il ronzio metallico e il fruscio nelle code; spegnendo l'opzione *Suono più pulito* (scheda Suono) si sente la differenza.
3. **Musica con SoundFont**: scaricare un SoundFont libero (per esempio GeneralUser GS) e metterlo, come file `.sf2`, in `games/u8/soundfonts` (nella versione completa accanto al programma, in Android Studio nella cartella `games/u8` del progetto). Al prossimo avvio la musica suona con i suoi strumenti; spegnendo *Musica con SoundFont* torna quella di prima, dal punto dov'era.
