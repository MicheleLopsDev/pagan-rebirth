# Fattibilità: si può fare tutto in Kotlin?

*Scritto il 13 dicembre 2026.* Il maintainer chiede di valutare, prima di scegliere lo strumento della fase 1, se tutto il progetto (estrazione delle risorse e motore) si può scrivere in Kotlin, o se qualche parte richiede Rust, codice nativo o librerie esterne.

## 1. Risposta breve

**Sì, si può fare tutto in Kotlin**, senza codice nativo e senza tenere Rust nel prodotto finale. Il fork in Rust è quasi tutto logica pura su byte e numeri interi, che in Kotlin si porta senza problemi.

Ci sono **tre punti** dove Kotlin non ha un equivalente pronto di quello che il fork usa, e per ognuno serve una scelta (punto 5):

1. **la musica su Android**: non c'è un sintetizzatore con SoundFont pronto;
2. **gli upscaler sulla scheda video** (xBR, ScaleFX, CRT): sono shader WGSL per wgpu;
3. **i controller sul PC**: Compose Desktop non legge i gamepad.

Nessuno dei tre blocca il gioco: si può giocare bene anche rinunciando o rimandando i punti 2 e 3.

Il Rust del fork resta comunque utile **come riferimento**: i suoi comandi `u8tool` producono l'output con cui confrontare quello di Kotlin, byte per byte.

## 2. Quanto codice c'è da portare

Misurato sui file del fork in `C:\PERSONALE\open-ultima8-italian` (righe stimate dalla dimensione dei file).

| Crate | Cosa fa | Righe circa | In Kotlin |
| --- | --- | --- | --- |
| `u8data` | Formati dei file: flex, palette, shape, typeflag, mappe, ANIM.DAT, caratteri, testo CP437, musica XMIDI, suoni Sonarc, salvataggi, Usecode, tabella armi da `U8.EXE` | 3.300 | **Sì, tutto**: lettura di byte. È la base della fase 1 |
| `u8engine` | Mondo, collisioni, Avatar, combattimento, magia, NPC, percorsi, macchina virtuale Usecode e intrinsics, salvataggi | 17.300 | **Sì, tutto**: logica pura, nessuna dipendenza esterna |
| `u8render` | Disegno su CPU: ordinamento isometrico, sprite, testo, upscaler xBRZ e MMPX | 1.500 | **Sì, tutto**: disegna in un array di pixel, come gli altri progetti Rebirth |
| `u8view` | L'app: finestra, wgpu, audio, input, gump, menu, impostazioni, pad, tocco, Discord | 15.000 | **Da riscrivere**, non da portare: in Compose. Vedi punto 4 |
| `u8tool` | Riga di comando: esportazioni, mappe, musica, disassemblatore | 1.200 | **Sì**: diventa `:tools-extractor` |
| `u8cmp` | Banco di prova: partite senza finestra, salvataggi, passeggiate a caso | 2.700 | **Sì**, utile per i test |
| Test | Test di formati, motore e disegno | 12.500 | **Sì**: si portano con il codice, sono la prova del porting |

Totale da portare: circa **26.000 righe** di motore e strumenti, più **12.500 righe di test**; l'interfaccia (circa 15.000 righe in Rust) si riscrive in Compose, in buona parte più corta perché Compose fa già molto.

## 3. Le parti, una per una

### Estrazione delle risorse (fase 1)

| Risorsa | Fattibile in Kotlin puro? | Note |
| --- | --- | --- |
| Archivi flex, palette, shape, typeflag, ANIM.DAT, WPNOVLAY.DAT, mappe | Sì | Lettura di interi little endian e decompressione RLE |
| Testo CP437, crediti, citazioni | Sì | Tabella CP437 → Unicode di 256 voci |
| Suoni e parlato Sonarc → WAV | Sì | Algoritmo a interi, circa 6 KB di Rust |
| Musica XMIDI → MIDI standard | Sì | Riscrittura degli eventi; il `.mid` si suona poi a parte |
| Filmati SKF → fotogrammi PNG + tempi in JSON + audio | Sì | Usa gli stessi lettori di shape e suoni |
| Tabella delle armi da `U8.EXE` | Sì | Ricerca di una firma di byte, come nel fork |
| Scrittura di PNG e WAV | Sì | PNG: `javax.imageio` sul PC; per lavorare anche su Android serve un piccolo scrittore PNG in Kotlin comune (zlib è nella libreria standard di Java su entrambe le piattaforme) |

### Motore (fase 2)

| Parte | Fattibile? | Note |
| --- | --- | --- |
| Macchina virtuale Usecode e intrinsics | Sì | È la parte più lunga e delicata, ma è logica pura; i test del fork guidano il porting |
| Mondo, collisioni, gravità, percorsi (A*) | Sì | Attenzione alle allocazioni nel ciclo di gioco (punto 6) |
| Salvataggi nel formato originale | Sì | Lettura e scrittura di byte |
| Disegno isometrico in un framebuffer | Sì | Già su CPU nel fork |
| Upscaler xBRZ e MMPX | Sì | Già su CPU nel fork; algoritmi MIT |

### Piattaforma (interfaccia, audio, input)

| Parte | PC (Compose Desktop) | Android (Jetpack Compose) |
| --- | --- | --- |
| Finestra e disegno del framebuffer | Sì, `Canvas` con `ImageBitmap` | Sì, uguale |
| Effetti e parlato | Sì, `javax.sound.sampled` | Sì, `AudioTrack` |
| Musica MIDI con SoundFont | Sì, `javax.sound.midi` (sintetizzatore Gervill del JDK, legge `.sf2`) | **No, non c'è niente di pronto**: vedi punto 5 |
| Mouse e tastiera | Sì | Tastiera facoltativa; tocco da progettare |
| Gamepad | **No, non in Compose**: serve una libreria con codice nativo | Sì, eventi standard di Android |
| Scelta della cartella del gioco | Sì, finestra di dialogo di Java | Sì, Storage Access Framework |
| Caratteri TTF dei libri e dei dialoghi | Sì | Sì |
| Upscaler xBR, ScaleFX, CRT sulla scheda video | Solo riscrivendoli in SkSL (Skia) | Solo in AGSL, da Android 13 in su |
| Stato su Discord | Si toglie | Non esiste |

## 4. Cosa non si porta e perché

- **`u8view` non si traduce riga per riga**: è scritto per winit e wgpu. In Compose la struttura è diversa; si portano le regole (come funzionano le finestre, il trascinamento, i menu), non il codice della finestra.
- **Lo stato su Discord** non serve.
- **I voice pack** non fanno parte del progetto (vedi [Licenze e marchi](03-licenze-e-marchi.md)).

## 5. Le tre scelte da fare

### 5.1 Musica su Android

| Opzione | Pro | Contro |
| --- | --- | --- |
| **A. Sintetizzatore SoundFont in Kotlin comune**, portato da MeltySynth (C#) o rustysynth (Rust), entrambi MIT | Stessa musica su PC e Android; nessun codice nativo; il fork usa già rustysynth | Circa 3.000-4.000 righe in più da portare e provare |
| B. Lettore MIDI di sistema su Android (`MediaPlayer` con il sintetizzatore Sonivox integrato) | Zero codice | Suono diverso dal PC e più povero; niente SoundFont; poco controllo su volumi e cambi di brano |
| C. Musica convertita in audio (WAV/OGG) durante l'estrazione, sul PC | Riproduzione semplicissima ovunque | L'estrazione su Android non avrebbe il sintetizzatore; file grandi; serve comunque un sintetizzatore sul PC |

**Consigliata: A**, ma solo **dopo** che il gioco gira sul PC con Gervill. È la sola che dà la stessa musica ovunque restando in Kotlin.

### 5.2 Upscaler sulla scheda video

| Opzione | Pro | Contro |
| --- | --- | --- |
| **A. Solo upscaler su CPU** (pixel nitidi, xBRZ, MMPX), come quelli del fork | Kotlin puro, uguali su PC e Android | Niente xBR, ScaleFX e CRT |
| B. Shader riscritti in SkSL (PC) e AGSL (Android 13+) | Tutti gli effetti del fork | Due linguaggi di shader in più; su Android solo dalla 13 |

**Consigliata: A.** Gli shader si possono aggiungere dopo, come rifinitura.

### 5.3 Gamepad sul PC

| Opzione | Pro | Contro |
| --- | --- | --- |
| **A. Niente gamepad sul PC all'inizio**; su Android funziona già con gli eventi standard | Kotlin puro, nessun codice nativo | Sul PC si gioca solo con mouse e tastiera |
| B. Libreria con codice nativo (per esempio SDL tramite JNI) | Steam Deck e pad sul PC | Codice nativo da distribuire per ogni sistema |

**Consigliata: A**, da rivedere a fine progetto.

## 6. Prestazioni

- **PC**: la JVM è veloce quanto basta; il fork fa già gran parte del lavoro su CPU, e Kotlin sulla JVM regge lo stesso carico.
- **Android**: il rischio vero è il **garbage collector**, non la velocità di calcolo. Regole da seguire nel ciclo di gioco: niente oggetti creati a ogni fotogramma, array di pixel riusati, liste preallocate per l'ordinamento isometrico.
- La risoluzione del gioco è bassa (320x200): il framebuffer si disegna piccolo e lo ingrandisce Compose, a pixel nitidi.
- Prova di prestazioni consigliata **presto**: un visualizzatore di mappe con lo zoom, sul telefono del maintainer, già alla fine della fase 1.

## 7. Conclusione e proposta

- **Tutto in Kotlin è fattibile.** Nessuna parte del gioco richiede Rust o codice nativo.
- Per questo propongo che **l'estrattore della fase 1 si scriva in Kotlin** (porting di `u8data` in `:engine-u8`, comandi in `:tools-extractor`), usando `u8tool` del fork solo come riferimento per confrontare i risultati. Così la fase 1 diventa anche il primo pezzo della fase 2.
- Le tre scelte del punto 5 non servono subito: si decidono all'inizio della fase 2 (upscaler, gamepad) e prima di Android (musica).

## Fonti

- Codice del fork: `crates/*/src` e `crates/*/Cargo.toml` in [open-ultima8-italian](https://github.com/MicheleLopsDev/open-ultima8-italian) (dipendenze di `u8view`: wgpu, winit, cpal, gilrs, rustysynth, symphonia, discord-rich-presence).
- [rustysynth](https://github.com/sinshu/rustysynth) e [MeltySynth](https://github.com/sinshu/meltysynth), sintetizzatori SoundFont con licenza MIT.
- Documentazione di Java: `javax.sound.midi` (Gervill) e `javax.sound.sampled`; Android: `AudioTrack`, `MediaPlayer`, `RuntimeShader` (AGSL, API 33).
