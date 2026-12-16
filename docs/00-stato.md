# Stato del progetto

*Aggiornato al 16 dicembre 2026.*

## In breve

**Tutto si fa in Kotlin**, anche l'estrattore della fase 1. Le sessioni 1-3 della fase 1 sono fatte: l'estrattore riconosce la copia 2.12, estrae grafica (PNG e JSON) e mondo (mappe, glob, animazioni in JSON) e disegna una mappa intera con l'ordine di disegno del fork. La prova del maintainer si fa una volta a fine sessione con la configurazione **prova completa**. Sessione 4 fatta: lo script si legge tutto e il foglio di traduzione (6.046 testi, circa 95.000 parole) si esporta e si ricontrolla. Sessione 5 fatta: effetti e parlato in WAV, musica in MIDI. Sessione 6 fatta: filmati, tabella delle armi e `--extract`, che estrae tutto e scrive il catalogo. **La fase 1 è finita** e provata sul PC del maintainer. Fase 2: con la sessione 7 il mondo si vede in una finestra del PC, con zoom, mappe e tetti.

## Fatto

| Data | Cosa | Documento |
| --- | --- | --- |
| 2026-12-13 | README, LICENSE (GPLv3), NOTICE, licenze e marchi, stile del codice | [README](../README.md), [NOTICE](../NOTICE.md), [Licenze e marchi](03-licenze-e-marchi.md) |
| 2026-12-13 | Valutazione: si può fare tutto in Kotlin? Sì; tre parti senza equivalente pronto (musica su Android, shader, gamepad sul PC) | [Fattibilità](04-fattibilita-tutto-kotlin.md) |
| 2026-12-13 | Sessione 1, blocco 1a-1: scheletro Gradle con `:engine-u8`, `:content-pack`, `:tools-extractor`, configurazioni **test** ed **estrattore** per Android Studio; la build passa. Manca la prova del maintainer | [Sessione 1](11-sessione-1-scheletro-e-flex.md#blocco-1a-1-fatto-da-provare-in-android-studio) |
| 2026-12-13 | Sessione 1, blocco 1a-2: `LittleEndian`, `GameFiles`, `FlexArchive` con 19 test, compresi i numeri di voci dei Flex veri del CD | [Sessione 1](11-sessione-1-scheletro-e-flex.md#blocco-1a-2-fatto-da-provare-in-android-studio) |
| 2026-12-13 | Sessione 1, blocco 1a-3: `Sha256`, `SupportedGame`, `GameVerifier` e `supported-games.json` con la copia 2.12 inglese; 11 test verdi | [Sessione 1](11-sessione-1-scheletro-e-flex.md#blocco-1a-3-fatto-da-provare-in-android-studio) |
| 2026-12-13 | Sessione 1, blocco 1a-4: `GameFolderReader` e l'estrattore con `--verify`, `--hashes`, `--flex`; configurazione **verifica**; la copia del CD inglese è riconosciuta. Fine della sessione 1 | [Sessione 1](11-sessione-1-scheletro-e-flex.md#blocco-1a-4-fatto-da-provare-in-android-studio) |
| 2026-12-13 | Documento della sessione 2 (blocco 1b: palette, shape, `TYPEFLAG.DAT`): numeri dei file veri (21.450 fotogrammi, 95 MB in RGBA), PNG RGBA confermato sul codice del fork, tre scelte per il maintainer | [Sessione 2](12-sessione-2-palette-e-shape.md) |
| 2026-12-13 | Scelte della sessione 2 lasciate all'assistente: atlante per shape con JSON accanto, PNG scritti dalla piattaforma. Blocco 1b-1: `Palette`, `XForm`, `TypeFlags`; i colori traslucidi del file coincidono con quelli del fork | [Sessione 2](12-sessione-2-palette-e-shape.md#blocco-1b-1-fatto-da-provare-in-android-studio) |
| 2026-12-13 | Sessione 2, blocco 1b-2: `ShapeFrame`, `ShapeReader`; i 21.450 fotogrammi delle shape, le finestre, i caratteri e i puntatori si decodificano senza errori | [Sessione 2](12-sessione-2-palette-e-shape.md#blocco-1b-2-fatto-da-provare-in-android-studio) |
| 2026-12-13 | Sessione 2, blocco 1b-3: `AtlasPacker`, JSON della grafica, `ExtractOutput`, `GraphicsExtractor` in Kotlin comune; 22 test verdi | [Sessione 2](12-sessione-2-palette-e-shape.md#blocco-1b-3-fatto-da-provare-in-android-studio) |
| 2026-12-13 | Sessione 2, blocco 1b-4: `FolderOutput`, `--extract-only`, configurazione **estrai grafica**; sul CD 1.895 file e 24.850 fotogrammi in circa 2 secondi, nessuna shape rotta. Fine della sessione 2 | [Sessione 2](12-sessione-2-palette-e-shape.md#blocco-1b-4-fatto-da-provare-in-android-studio) |
| 2026-12-13 | Documento della sessione 3 (blocco 1c: mappe, glob, `ANIM.DAT`, `WPNOVLAY.DAT`, `--map`): 42 mappe, 87.603 record, 671.943 oggetti con i glob; tre scelte per il maintainer | [Sessione 3](13-sessione-3-mappe.md) |
| 2026-12-13 | Scelte della sessione 3: le tre consigliate. Blocco 1c-1: `MapItem`, `Globs`, `MapReader`, `SaveGame`; le 42 mappe vere tornano con i numeri attesi (671.943 oggetti con i glob) | [Sessione 3](13-sessione-3-mappe.md#blocco-1c-1-fatto-da-provare-in-android-studio) |
| 2026-12-13 | Sessione 3, blocco 1c-2: `AnimDat`, `WeaponOverlays`, `WorldExtractor`, `--extract-only world`, configurazione **estrai mondo**; sul CD 45 file JSON in 0,4 secondi | [Sessione 3](13-sessione-3-mappe.md#blocco-1c-2-fatto-da-provare-in-android-studio) |
| 2026-12-13 | Sessione 3, blocco 1c-3: `DrawOrder`, `RoofCover`, `MapScene` (ordine di disegno del fork); i 5 casi controllati dal fork sul gioco DOS passano | [Sessione 3](13-sessione-3-mappe.md#blocco-1c-3-fatto-da-provare-in-android-studio) |
| 2026-12-13 | Sessione 3, blocco 1c-4: `MapRenderer`, `--map`, `--full-check`, configurazioni **disegna mappa** e **prova completa**; la mappa 3 diventa un PNG di 8.702 x 4.791 pixel in circa 2 secondi. Fine della sessione 3 | [Sessione 3](13-sessione-3-mappe.md#blocco-1c-4-fatto-da-provare-con-prova-completa) |
| 2026-12-13 | Prova completa della sessione 3 riuscita sul PC del maintainer. Documento della sessione 4 (blocco 1d: usecode e testi): 11.312 testi, 6.048 diversi, circa 95.000 parole da tradurre; due scelte sul foglio di traduzione | [Sessione 4](14-sessione-4-usecode-e-testi.md) |
| 2026-12-13 | Sessione 4, blocco 1d-1: `GameText`, `Credits`, `Usecode`, `Opcodes`, `UsecodeStrings`; sul CD 516 classi lette senza errori, 11.312 testi | [Sessione 4](14-sessione-4-usecode-e-testi.md#blocco-1d-1-fatto) |
| 2026-12-13 | Sessione 4, blocco 1d-2: `Disassembler`, `TextCatalog`, `TextExtractor`, `--extract-only usecode`, `--strings`, configurazione **conta testi**; da tradurre 6.046 testi diversi, 95.042 parole | [Sessione 4](14-sessione-4-usecode-e-testi.md#blocco-1d-2-fatto) |
| 2026-12-13 | Sessione 4, blocchi 1d-3 e 1d-4: foglio di traduzione CSV (`--export-csv`, `--import-csv`), prova completa con testi e foglio, configurazioni **esporta foglio** e **controlla foglio**. Fine della sessione 4 | [Sessione 4](14-sessione-4-usecode-e-testi.md#blocco-1d-3-fatto) |
| 2026-12-13 | Documento della sessione 5 (suoni, parlato, musica): 132 effetti, 172 battute di parlato, 33 brani (circa 66 minuti); filmati e tabella delle armi spostati alla sessione 6 | [Sessione 5](15-sessione-5-suoni-parlato-musica.md) |
| 2026-12-13 | Sessione 5, blocco 1e-1: `Sample`, `Sonarc`, `SoundArchive`, `WavFile`; 132 effetti e 172 battute decodificati identici al fork. Trovato e corretto un errore del fork che perdeva 7 battute lunghe | [Sessione 5](15-sessione-5-suoni-parlato-musica.md#blocco-1e-1-fatto) |
| 2026-12-13 | Sessione 5, blocco 1e-2: `XMidi`, `MidiFile`; i 33 brani si leggono identici al fork e si scrivono in MIDI standard con gli strumenti General MIDI | [Sessione 5](15-sessione-5-suoni-parlato-musica.md#blocco-1e-2-fatto) |
| 2026-12-13 | Sessione 5, blocco 1e-3: `AudioExtractor`, `--extract-only audio`, configurazione **estrai audio**, prova completa con l'audio (sette righe). Fine della sessione 5 | [Sessione 5](15-sessione-5-suoni-parlato-musica.md#blocco-1e-3-fatto-da-provare-con-prova-completa) |
| 2026-12-15 | Documento della sessione 6 (filmati, armi, catalogo, `--extract`): 294 + 410 immagini dei filmati, 15 armi in `U8.EXE`; `--compare` tolto, prova sul telefono spostata alla fase 4 | [Sessione 6](16-sessione-6-filmati-armi-catalogo.md) |
| 2026-12-15 | Sessione 6, blocco 1f-1: `Skf`, `FilmScreen`, `WeaponTable`; i due filmati e le 15 armi si leggono | [Sessione 6](16-sessione-6-filmati-armi-catalogo.md#blocco-1f-1-fatto) |
| 2026-12-16 | Scelta 3.3.1 della sessione 12: PagSu e PagGiù servono solo a guardare. Blocco 2f-1: `Elsewhere` (le mappe visitate), `WorldHost` con le persone delle altre mappe, `killForMapChange`, `Travel` (entrare, arrivi, `fetch`, teletrasporto), `GameTick` sulla mappa attuale; inizio, Avatar, mondo e salvataggi ancora uguali al fork; 329 test | [Sessione 12](22-sessione-12-mondo-intero.md#blocco-2f-1-fatto) |
| 2026-12-16 | Il maintainer chiede di arrivare al gioco finito. Documento della sessione 12 (il mondo intero: cambi di mappa, orari, girovagare); inventario e altre voci del menu passano alla sessione 13 | [Sessione 12](22-sessione-12-mondo-intero.md) |
| 2026-12-16 | Sessione 11, blocco 2e-5b: il diario nel menu (J, Leggi e Scrivi) salva in `games/u8/salvataggi` e ricarica la partita. Sessione 11 finita nel codice | [Sessione 11](21-sessione-11-avatar-e-menu.md#fine-della-sessione-11) |
| 2026-12-16 | Sessione 11, blocco 2e-5a: i salvataggi si scrivono nel formato dell'originale (`SaveWriter`) e si rileggono (`ExtractedGame.withSave`); `--save-check` e **prova salvataggi**, uguali al fork byte per byte; prova completa con 15 righe | [Sessione 11](21-sessione-11-avatar-e-menu.md#blocco-2e-5a-fatto) |
| 2026-12-16 | Sessione 11, blocco 2e-4: il menu del gioco (`MenuBook`) con la grafica originale: Esc apre il libro, Esci e Alt-X chiedono "are you sure you want to quit?"; con il menu aperto il gioco è fermo | [Sessione 11](21-sessione-11-avatar-e-menu.md#blocco-2e-4-fatto) |
| 2026-12-16 | Sessione 11, blocco 2e-3b: le camminate degli script (`Walk`, da `npc.rs`) nel tick, come il pathfinder dell'originale; 234 camminate nelle mappe 3 e 40 uguali al fork | [Sessione 11](21-sessione-11-avatar-e-menu.md#blocco-2e-3b-fatto) |
| 2026-12-16 | Sessione 11, blocco 2e-3a (il 2e-3 diviso in due su richiesta del maintainer): la ricerca della strada (`Pathfinder`, da `path.rs`), 432 strade nelle mappe 3 e 40 uguali al fork | [Sessione 11](21-sessione-11-avatar-e-menu.md#blocco-2e-3a-fatto) |
| 2026-12-16 | Sessione 11, blocco 2e-2: salti, arrampicate e cadute (`Gravity`): l'Avatar salta (Spazio o i due tasti del mouse), si arrampica, si aggrappa alle sporgenze, cade dai bordi e si fa male da 80 in su; sbattere fa male, la fatica fa crescere forza e destrezza; `--run-avatar` con salti e cadute uguale al fork; 8 test da `climbing.rs` | [Sessione 11](21-sessione-11-avatar-e-menu.md#blocco-2e-2-fatto) |
| 2026-12-16 | Sessione 11, blocco 2e-1: l'Avatar guidato (`Avatar`, `AvatarActs`): cammina, corre, passi cauti, si gira guardando oltre la spalla, si ferma contro i muri; nella **finestra** con il tasto destro o con frecce e WASD (`Controls`), la vista lo segue; `--run-avatar` e **prova avatar** uguali al fork; prova completa con 14 righe | [Sessione 11](21-sessione-11-avatar-e-menu.md#blocco-2e-1-fatto) |
| 2026-12-16 | Documento della sessione 11: l'Avatar che si muove (camminare, correre, saltare, cadere, camminate degli script) e il menu del gioco con il diario per salvare e caricare. Il maintainer ha provato la finestra della sessione 10: musica, dialoghi, scorrimento e animazioni funzionano | [Sessione 11](21-sessione-11-avatar-e-menu.md) |
| 2026-12-16 | Sessione 10, blocco 2d-4: l'audio nella **finestra** con Java Sound (`GameAudio`, `JvmAudio`): effetti, passi, musica e voci registrate. **Sessione 10 finita nel codice**, in attesa della prova del maintainer | [Sessione 10](20-sessione-10-mondo-che-si-muove.md#fine-della-sessione-10) |
| 2026-12-16 | Sessione 10, blocco 2d-3: colori del gioco (`Fade`), schermo capovolto (`Inverter`) e le 7 funzioni della palette: funzioni native 192 su 192; `--run-world` di nuovo uguale al fork con la palette vera | [Sessione 10](20-sessione-10-mondo-che-si-muove.md#blocco-2d-3-fatto) |
| 2026-12-16 | Sessione 10, blocco 2d-2: il tick del gioco (`GameTick`), la telecamera degli script (`GameCamera`) e l'inizio della partita nuova con Devon, anche nella **finestra**; `--run-opening` e **prova inizio**: i primi 30 secondi sono uguali al fork; prova completa con 13 righe | [Sessione 10](20-sessione-10-mondo-che-si-muove.md#blocco-2d-2-fatto) |
| 2026-12-15 | Sessione 10, blocco 2d-1: le azioni dei personaggi (`Acting`), le 14 funzioni dei personaggi nel `WorldHost`, gli effetti a tempo (`Sprites`), la scena che si aggiorna a pezzi; `--run-world` con le azioni vere è ancora uguale al fork. Suono sul PC: Java Sound | [Sessione 10](20-sessione-10-mondo-che-si-muove.md#blocco-2d-1-fatto) |
| 2026-12-15 | Documento della sessione 10: il mondo che si muove (azioni dei personaggi, scenario, uova, effetti, telecamera, colori, audio). Prova completa della sessione 9 fatta sul PC via Remote Control: 266 test e 12 righe [OK] | [Sessione 10](20-sessione-10-mondo-che-si-muove.md) |
| 2026-12-15 | Sessione 9, blocco 2c-4: nella **finestra** un clic guarda e un doppio clic usa; frasi, domande e letture con i caratteri del gioco; sessione 9 finita nel codice | [Sessione 9](19-sessione-9-funzioni-native-e-mondo-vivo.md#blocco-2c-4-fatto) |
| 2026-12-15 | Sessione 9, blocco 2c-3: le altre funzioni native (185 su 192, manca la palette), `--run-world` e **prova mondo**: guarda e usa su 192 cose della mappa 3 fanno le stesse cose del fork, riga per riga | [Sessione 9](19-sessione-9-funzioni-native-e-mondo-vivo.md#blocco-2c-3-fatto) |
| 2026-12-15 | Sessione 9, blocco 2c-2: `Host` intera, `WorldHost`, `UiEvent` e `Request`, la tabella delle 196 funzioni native e le 70 funzioni degli oggetti, con 10 test del fork sul mondo vero | [Sessione 9](19-sessione-9-funzioni-native-e-mondo-vivo.md#blocco-2c-2-fatto) |
| 2026-12-15 | Sessione 9, blocco 2c-1: il mondo vivo (`World`: cose, contenitori, ricerche, collisioni, scenario, uova, area veloce); la mappa 3 della partita nuova si carica uguale al fork | [Sessione 9](19-sessione-9-funzioni-native-e-mondo-vivo.md#blocco-2c-1-fatto) |
| 2026-12-15 | Documento della sessione 9: funzioni native e mondo vivo (porte, cartelli, dialoghi con il mouse nella finestra), confrontati con il fork | [Sessione 9](19-sessione-9-funzioni-native-e-mondo-vivo.md) |
| 2026-12-15 | Sessione 8, blocco 2b-3: `--run-events` e **prova script**; i 923 eventi degli script fanno le stesse chiamate del fork (due impronte uguali); prova completa con 11 righe `[OK]`. Sessione 8 finita nel codice | [Sessione 8](18-sessione-8-macchina-usecode.md#blocco-2b-3-fatto) |
| 2026-12-15 | Sessione 8, blocco 2b-2: la macchina degli script (`UsecodeVm`, `Interpreter`, `Intrinsics`) con i test del fork portati | [Sessione 8](18-sessione-8-macchina-usecode.md#blocco-2b-2-fatto) |
| 2026-12-15 | Sessione 8, blocco 2b-1: pila, heap, flag globali, interfaccia `Host` e ricerche di `loop` della macchina degli script | [Sessione 8](18-sessione-8-macchina-usecode.md#blocco-2b-1-fatto) |
| 2026-12-15 | Documento della sessione 8: la macchina virtuale dell'Usecode, confrontata con il fork | [Sessione 8](18-sessione-8-macchina-usecode.md) |
| 2026-12-15 | **Sessione 7 provata sul PC del maintainer**: 190 test superati, prova completa riuscita, la finestra mostra il mondo | [Sessione 7](17-sessione-7-mondo-nella-finestra.md#fine-della-sessione-7) |
| 2026-12-15 | Sessione 7, blocco 2a-3: moduli `:shared-ui` e `:desktop`, configurazione **finestra** con il mondo, zoom, mappe e tetti | [Sessione 7](17-sessione-7-mondo-nella-finestra.md#blocco-2a-3-fatto) |
| 2026-12-15 | Sessione 7, blocco 2a-2: telecamera, indice, atlanti e `WorldPainter`; la mappa 3 disegnata dal motore nuovo è identica al PNG della fase 1, una vista grande si disegna in 12-25 ms | [Sessione 7](17-sessione-7-mondo-nella-finestra.md#blocco-2a-2-fatto) |
| 2026-12-15 | Sessione 7, blocco 2a-1: il mondo si legge dalla cartella estratta (`ExtractedGame`), con personaggi, Avatar e zona in memoria della partita nuova | [Sessione 7](17-sessione-7-mondo-nella-finestra.md#blocco-2a-1-fatto) |
| 2026-12-15 | Documento della sessione 7, la prima della fase 2: il mondo in una finestra del PC, con zoom e spostamento | [Sessione 7](17-sessione-7-mondo-nella-finestra.md) |
| 2026-12-15 | **Fase 1 provata sul PC del maintainer**: 167 test superati, 10 righe `[OK]` su 10 in prova completa | [Sessione 6](16-sessione-6-filmati-armi-catalogo.md#fine-della-sessione-6-e-della-fase-1) |
| 2026-12-15 | Sessione 6, blocco 1f-3: `--extract` estrae tutto e scrive `catalog.json` (4.033 file, 81 MB); prova completa con 10 righe; configurazione **estrai tutto**. Fase 1 finita nel codice | [Sessione 6](16-sessione-6-filmati-armi-catalogo.md#blocco-1f-3-fatto) |
| 2026-12-15 | Sessione 6, blocco 1f-2: `FilmExtractor`, `--extract-only films` e `weapons`; 704 immagini, 10 battute, 15 armi | [Sessione 6](16-sessione-6-filmati-armi-catalogo.md#blocco-1f-2-fatto) |
| 2026-12-13 | Lista di classi e risorse della sessione 1 (scheletro, riconoscimento della 2.12, archivi Flex), in quattro blocchi | [Sessione 1](11-sessione-1-scheletro-e-flex.md) |
| 2026-12-13 | Stima dei tempi: circa 19-32 giorni di lavoro, 4-7 settimane in calendario | [Stima dei tempi](10-stima-dei-tempi.md) |
| 2026-12-13 | La patch 2.12: i dati del CD sono già aggiornati; le modifiche nel programma diventano requisiti del motore | [La patch 2.12](09-la-patch-2-12.md) |
| 2026-12-13 | Deciso: si parte dal gioco già scompattato o installato; per il CD si usa 7-Zip, niente lettore ARJ | [La copia del maintainer](08-la-copia-del-maintainer.md#8-dal-cd-ai-file-del-gioco) |
| 2026-12-13 | Controllato il CD del maintainer: archivi ARJ in tre lingue, file e strutture come nell'analisi, impronte SHA-256, manuale in italiano | [La copia del maintainer](08-la-copia-del-maintainer.md) |
| 2026-12-13 | Analisi dei formati originali, con il formato di uscita leggibile in Kotlin; scelto l'estrattore in Kotlin | [Analisi dei formati](07-analisi-dei-formati.md), [Decisioni](01-decisioni.md) |
| 2026-12-13 | Analisi della fase 1 (estrazione delle risorse) e impostazione della fase 2 (porting) | [Fase 1](05-fase-1-estrazione-risorse.md), [Fase 2](06-fase-2-porting-rust-kotlin.md) |

## In corso

- Sessione 10 finita nel codice; la finestra è stata provata dal maintainer, manca la conferma delle 13 righe `[OK]` della prova completa.
- Sessione 11 finita nel codice: manca la prova del maintainer (passi in [Fine della sessione 11](21-sessione-11-avatar-e-menu.md#fine-della-sessione-11)).
- Revisione dei documenti da parte del maintainer.

## Prossimi passi

1. Prova del maintainer della sessione 11.
2. [Sessione 12](22-sessione-12-mondo-intero.md): blocchi 2f-2..2f-5 (2f-1 fatto).
3. Dopo: sessione 13 (inventario, altre voci del menu), sessione 14 (combattimento), fase 3 (italiano nel gioco), fase 4 (Android).

## Decisioni aperte

Vedi [Decisioni](01-decisioni.md#scelte-aperte).
