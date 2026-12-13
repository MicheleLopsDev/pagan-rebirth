# Fase 2: porting del motore da Rust a Kotlin

*Scritto il 13 dicembre 2026.* Come si porta il motore del fork [open-ultima8-italian](https://github.com/MicheleLopsDev/open-ultima8-italian) in Kotlin. Documento di impostazione: le liste di classi arrivano blocco per blocco, prima di ogni sessione.

## 1. Il punto di partenza

Il fork è diviso in strati; ogni crate dipende solo da quelli sopra:

```
u8data      formati              byte → strutture. Niente regole, niente disegno
u8engine    stato e regole       mondo, Avatar, VM Usecode, sessione di gioco. Niente pixel
u8render    pixel                sprite, upscaler, ordinamento isometrico, testo → immagine RGBA
u8view      app                  finestra, GPU, audio, input
u8tool      riga di comando
u8cmp       banco di prova       partite senza finestra, salvataggi, passeggiate a caso
```

Questa divisione è già quella che serve: si porta così com'è.

## 2. Dai crate ai moduli

Il pacchetto base proposto è `io.github.michelelopsdev.paganrebirth`, come negli altri progetti.

| Crate Rust | Modulo Kotlin | Pacchetto | Come |
| --- | --- | --- | --- |
| `u8data` | `:engine-u8` | `...data` | Portato nella fase 1 |
| `u8engine` | `:engine-u8` | `...engine` (`world`, `avatar`, `usecode`, `game`) | Portato file per file, con i suoi test |
| `u8render` | `:engine-u8` | `...render` | Portato; disegna in un `IntArray` |
| `u8view` | `:shared-ui`, `:desktop`, `:app` | | **Riscritto** in Compose: si portano le regole, non il codice della finestra |
| `u8tool` | `:tools-extractor` | | Portato nei comandi utili |
| `u8cmp` | test di `:engine-u8` | | Portato come strumento di prova |
| — | `:content-pack` | | Nuovo: copie supportate, catalogo, traduzioni |

`:engine-u8` è Kotlin Multiplatform con solo codice comune: niente Android, niente Compose, niente file system diretto.

## 3. Ordine del porting

Lo stesso ordine consigliato nella [valutazione di Ultima 8 in Open Mutant Rebirth](https://github.com/MicheleLopsDev/open-mutant-rebirth/blob/main/docs/06-valutazione-ultima8.md): prima si vede qualcosa, poi si fa girare.

| Passo | Cosa | Si vede |
| --- | --- | --- |
| 2.1 | Mondo statico e ordinamento isometrico (`world`, `u8render/painter`) | Tenebrae nella finestra del PC, con lo zoom |
| 2.2 | VM Usecode senza grafica (`usecode/vm`, `heap`, `stack`, `procs`) | Uno script di una porta gira in un test |
| 2.3 | Intrinsics, eventi, uova (`usecode/intrinsics`, `eggs`) | Porte, leve, cartelli, dialoghi |
| 2.4 | Avatar, animazioni, collisioni, gravità (`avatar`, `world/collision`, `gravity`) | L'Avatar cammina, salta, si arrampica |
| 2.5 | NPC, orari, percorsi (`npc`, `path`, `game/clock`) | La città vive |
| 2.6 | Interfaccia: gump, inventario, paperdoll, libri, menu | **Si gioca sul PC, in inglese** |
| 2.7 | Combattimento, mostri, magia (`combat`, `fight`, `monsters`, `spawn`) | Si combatte |
| 2.8 | Audio: effetti, parlato, musica (Gervill sul PC) | Si sente |
| 2.9 | Salvataggi nel formato originale, filmati, crediti | Partita completa sul PC |

Dopo la fase 2: traduzione italiana dentro il motore (fase 3) e Android (fase 4).

## 4. Rischi principali

| Rischio | Perché | Come si contiene |
| --- | --- | --- |
| Intrinsics dell'Usecode | Centinaia di funzioni native, ognuna con i suoi casi strani | Si portano con i test del fork (`tests/intrinsics.rs` e gli altri); `u8cmp` confronta le partite |
| Interi senza segno | Rust usa `u8`/`u16`/`u32`, Kotlin no | Maschere esplicite e funzioni di lettura uniche; test sui casi limite |
| Prestazioni su Android | Garbage collector nel ciclo di gioco | Nessuna allocazione per fotogramma; prova sul telefono già alla fine della fase 1 |
| Interfaccia per il mouse | Il gioco si gioca trascinando e cliccando | Il fork ha già comandi per il tocco (`touch.rs`): si riprendono le sue regole nella fase 4 |
| Dimensione | Circa 26.000 righe più 12.500 di test | Blocchi brevi, ognuno con un punto di controllo e la prova del maintainer |

## 5. Come si verifica

- **Test del fork portati in Kotlin**: ogni file Rust portato porta con sé i suoi test. Sono circa 12.500 righe e coprono formati, combattimento, oggetti, magia, movimento, salvataggi.
- **Partite senza finestra**: il banco di prova (`u8cmp`) gioca da solo e confronta lo stato con quello del fork.
- **Salvataggi incrociati**: un salvataggio fatto da Pagan Rebirth si carica nel fork e viceversa.
- **Prova del maintainer** sul PC alla fine di ogni passo.

## 6. Versioni

Si parte dal version catalog degli altri progetti Rebirth (Kotlin 2.4.21, Compose Multiplatform 1.11.1, AGP 9.2.1, Gradle 9.4.1, compileSdk e targetSdk 36, minSdk 23, kotlinx-serialization 1.12.0, kotlinx-coroutines 1.11.0) e, all'inizio della fase 1, si controlla se ci sono versioni stabili più recenti compatibili tra loro. La scelta finale si scrive in [Decisioni](01-decisioni.md).

## 7. Scelte rimandate

Dalla [valutazione di fattibilità](04-fattibilita-tutto-kotlin.md#5-le-tre-scelte-da-fare): upscaler su CPU o anche shader, gamepad sul PC, musica su Android. Si decidono all'inizio della fase 2 e prima di Android.
