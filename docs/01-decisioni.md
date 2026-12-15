# Decisioni

Ogni scelta con data e motivo, le più recenti in cima. Una scelta superata resta, segnata come superata.

## Scelte prese

| Data | Scelta | Motivo |
| --- | --- | --- |
| 2026-12-15 | **Filmati come un PNG per immagine già composta** (`films/<nome>/NNNN.png`, dissolvenze solo nel JSON); **catalogo piatto** (`catalog.json`: copia, versione dell'estrattore, percorso, byte e SHA-256 di ogni file); **`--compare` tolto**; prova di prestazioni sul telefono spostata alla fase 4 ([Sessione 6](16-sessione-6-filmati-armi-catalogo.md)) | Scelte dell'assistente, lasciate a lui dal maintainer: semplici e veloci da leggere; ogni decodifica è già stata confrontata con il fork, impronta per impronta |
| 2026-12-13 | **Mappe in JSON con i glob non espansi** (`maps/NNN.json` e `globs.json`; il motore espande al caricamento), **porting adesso dell'ordine di disegno del fork** (`DrawOrder`, `RoofCover` in `:engine-u8`), **`--map` disegna fissi, glob e oggetti mobili della partita nuova** (vedi [Sessione 3](13-sessione-3-mappe.md#3-scelte-da-fare)) | Scelta del maintainer: le tre consigliate |
| 2026-12-13 | **Shape in un atlante PNG per shape, con un JSON dei rettangoli accanto** (`shapes/NNNN.png` e `.json`); **i PNG li scrive la piattaforma** (`ImageIO` sul PC, `Bitmap` su Android), mentre decodifica e atlanti sono Kotlin comune (vedi [Sessione 2](12-sessione-2-palette-e-shape.md#3-scelte-da-fare)) | Il maintainer: lo scopo è un programma più facile e veloce, non risparmiare spazio; scelte lasciate all'assistente, che ha preso le consigliate |
| 2026-12-13 | **Versioni come negli altri progetti Rebirth**: Kotlin 2.4.21, kotlinx-serialization 1.12.0, Gradle 9.4.1, JDK 21; Compose Multiplatform 1.11.1, AGP 9.2.1 e kotlinx-coroutines 1.11.0 quando serviranno (vedi [Sessione 1](11-sessione-1-scheletro-e-flex.md#3-versioni)) | Scelta del maintainer: versioni già collaudate in AGI Rebirth e Open Mutant Rebirth |
| 2026-12-13 | Nella sessione 1 si creano solo `:engine-u8`, `:content-pack` e `:tools-extractor`; interfaccia e Android arrivano quando c'è qualcosa da mostrare (proposta dell'assistente, si può cambiare) | Niente dipendenze da Compose e dal plugin Android finché non servono |
| 2026-12-13 | **Si supporta la versione 2.12**, con il materiale della patch ufficiale: i dati del CD sono già aggiornati; le modifiche che stanno nel programma (salto mirato, tasti F7, F8, B, R, K, reagenti che si impilano, niente cadute in combattimento...) sono requisiti del motore. Le copie non aggiornate si rifiutano; la patch RTPatch non si applica (vedi [La patch 2.12](09-la-patch-2-12.md)) | Richiesta del maintainer: supportare il materiale della patch che migliora il gioco |
| 2026-12-13 | **Si parte dal gioco già scompattato o installato** (cartella con `U8.EXE`, `STATIC`, `USECODE`, `SOUND`, `SAVEGAME`), come nella versione GOG; chi ha il CD scompatta prima gli archivi ARJ con 7-Zip. Niente lettore ARJ (vedi [La copia del maintainer](08-la-copia-del-maintainer.md#8-dal-cd-ai-file-del-gioco)) | Scelta del maintainer: la soluzione più semplice, uguale per CD e GOG |
| 2026-12-13 | **Pixel delle shape in PNG RGBA**, con la traslucenza già calcolata (indici 8-14 delle shape `TRANSL`); confermato il 13 dicembre 2026 che il disegno del fork non usa l'indice altrove ([Sessione 2](12-sessione-2-palette-e-shape.md#34-già-confermato-png-rgba)). Su Android si tiene d'occhio la memoria: shape caricate quando servono, cache con limite, nessuna allocazione per fotogramma (vedi [Analisi dei formati](07-analisi-dei-formati.md#71-come-si-salvano-i-pixel-delle-shape)) | Scelta del maintainer: la soluzione che semplifica di più l'integrazione in Kotlin e su Android; il gioco è 2D e pesa poche centinaia di MB, ma con un occhio di riguardo alle prestazioni |
| 2026-12-13 | **L'estrattore della fase 1 si scrive in Kotlin** (porting di `u8data` in `:engine-u8`, comandi in `:tools-extractor`); `u8tool` del fork serve solo come riferimento per confrontare i risultati. Formati e uscite in [Analisi dei formati](07-analisi-dei-formati.md) | Scelta del maintainer, dopo la [valutazione di fattibilità](04-fattibilita-tutto-kotlin.md): il lavoro della fase 1 diventa il primo pezzo del porting |
| 2026-12-13 | Prima di scegliere lo strumento di estrazione si valuta se si può fare **tutto in Kotlin** (vedi [Fattibilità](04-fattibilita-tutto-kotlin.md)) | Scelta del maintainer |
| 2026-12-13 | Le risorse estratte restano sul dispositivo di chi gioca e non vanno mai nel repository; salvataggi e `GAMEDAT` restano nel formato originale | Sono dati del gioco commerciale; compatibilità con l'originale e con il fork |
| 2026-12-13 | Licenza **GPL-3.0-or-later**, con [NOTICE](../NOTICE.md) che riconosce Open Ultima8 | Il progetto è un porting di codice GPL-3.0-or-later: deve restare GPL |
| 2026-12-13 | Due fasi iniziali: **1. estrazione delle risorse** in formati semplici da leggere in Kotlin, **2. porting** del codice Rust in Kotlin; poi traduzione italiana e Android | Richiesta del maintainer |
| 2026-12-13 | **Prima il PC, poi Android** | Richiesta del maintainer, come negli altri progetti Rebirth |
| 2026-12-13 | Si parte dal fork [open-ultima8-italian](https://github.com/MicheleLopsDev/open-ultima8-italian) (Rust, versione 0.8.11) | Richiesta del maintainer: il fork gioca già quasi tutto il gioco ed è ben testato |
| 2026-12-13 | Stessa struttura di cartelle, moduli, documenti e regole degli altri progetti Rebirth (`engine-u8`, `content-pack`, `shared-ui`, `app`, `tools-extractor`, `desktop`, `games`); pacchetto base proposto `io.github.michelelopsdev.paganrebirth` | Stesso modo di lavorare: si ritrova tutto dove ci si aspetta |
| 2026-12-13 | Nessun file del gioco nel repository, nei test o nei pacchetti | Il gioco è commerciale (vedi [Licenze e marchi](03-licenze-e-marchi.md)) |

## Scelte aperte

| Domanda | Opzioni | Consigliata |
| --- | --- | --- |
| Dove avviene l'estrazione per chi gioca | Nell'app; solo sul PC | **Nell'app** ([Fase 1](05-fase-1-estrazione-risorse.md#64-dove-avviene-lestrazione-per-chi-gioca)) |
| Musica su Android | Sintetizzatore in Kotlin; lettore MIDI di sistema; musica convertita in audio | **Sintetizzatore in Kotlin**, dopo il PC ([Fattibilità](04-fattibilita-tutto-kotlin.md#51-musica-su-android)) |
| Upscaler | Solo su CPU; anche shader SkSL/AGSL | **Solo su CPU** ([Fattibilità](04-fattibilita-tutto-kotlin.md#52-upscaler-sulla-scheda-video)) |
| Gamepad sul PC | Niente all'inizio; libreria nativa | **Niente all'inizio** ([Fattibilità](04-fattibilita-tutto-kotlin.md#53-gamepad-sul-pc)) |
| Foglio di traduzione | CSV, una riga per testo diverso (con eccezioni per indirizzo); CSV, una riga per indirizzo; JSON | **CSV, una riga per testo diverso**, già scritto così nel blocco 1d-3 in attesa della conferma ([Sessione 4](14-sessione-4-usecode-e-testi.md#3-scelte-da-fare)) |
| Quale copia del gioco è supportata | Copia del maintainer (CD in tre lingue, inglese scompattato); GOG Gold Edition | **La copia del maintainer**, dalle [impronte dei singoli file](08-la-copia-del-maintainer.md#6-impronte-sha-256), poi GOG |
