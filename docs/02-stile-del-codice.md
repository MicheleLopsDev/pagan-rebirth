# Stile del codice

Il codice di Pagan Rebirth deve servire da **esempio per chi inizia a programmare in Kotlin**. Chi lo apre deve riuscire a seguirlo senza conoscere pattern avanzati. Le regole sono le stesse di Z-Machine Rebirth, Open Mutant Rebirth e AGI Rebirth, con un punto in più per il porting da Rust.

## 1. Principi

- **Leggibile prima che furbo**: una soluzione semplice e un po' più lunga è meglio di una compatta e difficile da capire.
- **Poche astrazioni**: niente interfacce, classi base o livelli intermedi che non servono adesso. Si aggiungono solo quando c'è un secondo caso reale.
- **Prima lo standard, poi un framework collaudato, mai la ruota reinventata**: libreria standard di Kotlin e meccanismi standard quando bastano (per esempio `Properties` per le impostazioni); se non bastano, una libreria consolidata (per esempio kotlinx.serialization per il JSON). Il codice a mano solo se la libreria ha prestazioni pessime.
- **Versioni nel version catalog** (`gradle/libs.versions.toml`), ognuna con una riga sul perché.
- **Nessuna dependency injection con framework**: gli oggetti si creano e si passano a mano.
- **Funzioni brevi con nomi che dicono cosa fanno**: `readFlexArchive`, `decodeShapeFrame`, `sortItemsForPainting`.
- **Nomi per esteso**: `frameIndex` e non `fIdx`; le abbreviazioni solo se sono quelle del formato originale (`FLX`, `SKF`, `XMIDI`).
- **Costrutti Kotlin di base**: `data class`, `when`, funzioni di estensione solo se rendono il codice più chiaro. Coroutine e Flow solo dove servono davvero (interfaccia e ciclo di gioco).
- **Il motore non conosce la piattaforma**: `:engine-u8` è Kotlin puro, senza Android, senza Compose, senza file system diretto.

## 2. Il porting da Rust

Il fork in Rust è ordinato e testato: lo si porta **fedelmente nella logica** ma **in Kotlin idiomatico e semplice**, non riga per riga.

| Rust | Kotlin |
| --- | --- |
| `struct` con soli dati | `data class` o `class` con proprietà |
| `enum` con dati | `sealed interface` con `data class`, solo se serve davvero; altrimenti `enum class` |
| `Result<T, E>` | Eccezioni per gli errori veri (file rotto); `null` per "non c'è" |
| `Option<T>` | Tipo nullable `T?` |
| `u8`, `u16`, `u32` | `Int` con maschere esplicite (`and 0xFF`); `UByte`/`UShort` solo nei punti di lettura, se rendono il codice più chiaro |
| Moduli `mod` | Pacchetti Kotlin con lo stesso nome |
| Test `#[test]` | Test con `kotlin-test`, stesso nome del comportamento |
| `trait` | Interfaccia solo se ci sono almeno due implementazioni reali |

- Ogni file Kotlin portato dice in cima **da quale file Rust viene** (`// Porting di crates/u8data/src/shape.rs`).
- I numeri "magici" del formato diventano **costanti con un nome**, con l'origine accanto (`KERNEL_CLOCK_OFFSET = 64 // KERNEL.DAT, voce 20`).
- I comportamenti strani dell'originale che il fork documenta nei commenti si conservano, con il commento.

## 3. Commenti

**Pochi commenti, solo dove servono davvero.** Il primo strumento per spiegare il codice sono i nomi chiari. Un commento si scrive solo quando:

- spiega un **perché** che il codice da solo non può dire;
- segnala qualcosa che **merita attenzione**: un caso limite, una stranezza del gioco originale, un punto in cui è facile sbagliare;
- rimanda alla fonte quando il comportamento non è intuitivo (il file Rust, ScummVM, Pentagram).

| Da evitare | Da preferire |
| --- | --- |
| Legge due byte | Nessun commento: il nome `readUInt16LittleEndian` basta |
| Ciclo sugli oggetti | L'originale disegna in ordine di profondità isometrica: cambiarlo mette i personaggi dietro i muri |
| Moltiplica per 4 | Ogni fotogramma di ANIM.DAT sposta l'Avatar di 4 volte il suo avanzamento (WORLD.C) |

## 4. Test

- I test sono anch'essi un esempio: nomi leggibili che descrivono il comportamento (`un archivio flex vuoto non ha voci`).
- Un test verifica un solo comportamento.
- I test del fork si portano insieme al codice: sono la prova che il porting è giusto.
- I file del gioco non si mettono tra le risorse di test: i test che li richiedono leggono il percorso da `local.properties` e non fanno nulla se il file manca.

## 5. Revisione

Ogni parte scritta dal maintainer o dall'assistente viene revisionata con queste domande:

1. Un principiante capirebbe cosa fa leggendo nomi e commenti?
2. C'è un'astrazione che si può togliere?
3. I commenti sono pochi, utili e spiegano il perché?
4. C'è un test per ogni caso limite della traccia, e i test del fork per quella parte sono portati?
5. Il file dice da quale file Rust viene?
