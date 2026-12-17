# Sessione 21: le migliorie piccole (#4-#8)

*Scritto il 17 dicembre 2026.* Dopo filtri, luci e vista ruotabile, le cinque migliorie più semplici dell'[elenco](30-migliorie-da-paganrebuild.md) di PaganRebuild, tutte insieme: tasti lungo le strade, fanfara della vittoria, colori della tempesta, barra della salute dei nemici, nemici più attenti e tregua nei dialoghi. Ognuna è un'opzione che si accende e si spegne. Riferimento: `src/play.rs` (`read_input`), `src/combat.rs` (`victory_fanfare`, `draw_health_bars`, `notice_avatar`, `talk_truce`), `src/palette.rs` (`shown_transform`, `STORM_SOFT`), `src/intrinsics.rs` (0xE0) e `src/game.rs` (cambio dell'opzione durante la tempesta).

## 1. Cosa deve succedere

| # | Opzione (scheda, chiave in `opzioni.txt`) | Di serie | Cosa fa |
| --- | --- | --- | --- |
| 4 | **Tasti lungo le strade** (Comandi, `tasti_strade`) | spenta | frecce e WASD girate di un ottavo in senso orario: su va in alto a destra, destra in basso a destra, e così via. Le strade e i muri, che nella vista vanno di sbieco, si seguono con un tasto solo; due tasti insieme vanno dritti sullo schermo. Mouse e pad non cambiano (come nel riferimento) |
| 5 | **Fanfara della vittoria** (Audio, `fanfara`) | accesa | spenta, quando cade un nemico non suona la fanfara e resta la musica di battaglia |
| 6 | **Tempesta** (Grafica, `tempesta`: 0 originale, 1 leggera, 2 nessuna) | leggera | i colori della pioggia dopo Hydros: grigi slavati come l'originale; un po' più scuri e pallidi con un velo azzurro; o normali. Cambiarla durante la tempesta vale subito |
| 7 | **Salute dei nemici** (Grafica, `salute_nemici`) | accesa | una barretta rossa con bordo d'oro sopra ogni creatura che combatte contro l'Avatar, piena quanto la sua salute; non si vede se la creatura è dietro un muro o un tetto |
| 8a | **Nemici attenti** (Gioco, `nemici_attenti`) | accesa | chi è in guardia cerca un nemico fino a una volta e mezza più lontano; non mentre una scena tiene fermo l'Avatar |
| 8b | **Tregua nei dialoghi** (Gioco, `tregua`) | accesa | mentre l'Avatar parla con qualcuno, i suoi nemici si fermano dove sono e lo guardano soltanto |

Di serie come nel riferimento, con due differenze: i **tasti lungo le strade** partono spenti (Michele sta già giocando con le frecce dritte, e cambiarle da sole sorprenderebbe) e la **fanfara** parte accesa, come nel gioco originale (nel riferimento è spenta).

**Tasti nuovi: nessuno.** Sono tutte opzioni del pannello, quindi non c'è niente da mappare sul pad.

## 2. Come si fa

### 4. Tasti lungo le strade

In `Controls.walking()` la direzione dei tasti (`facingOf`) diventa `(dir + 1) % 8` se `roadKeys` è acceso. Le direzioni dell'Avatar da noi vanno in senso orario sullo schermo, come quelle del riferimento, quindi è lo stesso `+ 1` di `read_input`. `WorldView.applyOptions` copia l'opzione in `controls.roadKeys`. Con la vista girata il giro all'indietro si fa dopo, come oggi.

### 5. Fanfara

`GameAudio` riceve già `UiEvent.Victory` e chiama `fanfare()`; con l'opzione spenta l'evento si ignora. Il motore non cambia (le tracce di prova restano uguali).

### 6. Tempesta

- `Fade.transform(8)`: la pioggia leggera `STORM_SOFT` del riferimento, con gli stessi numeri (scuro 0x680, colore che resta 0x5C0, rosso per 15/16, blu per 9/8, più 0x30 sul blu).
- `Fade.storm` (0, 1, 2) e `Fade.shown(t)`: la tinta da mostrare per quella che chiede lo script (3 diventa 8 con 1, 0 con 2; le altre restano). `PaletteIntrinsics.toTransform` sfuma verso `transform(shown(t))`, ma in `fade.transform` resta la tinta chiesta (3), che è quella che conta per gli script e i salvataggi.
- `Fade.restyle(storm)`: cambiando l'opzione, se la tinta è la pioggia e non c'è una sfumatura in corso, la matrice va subito alla tinta nuova (come `game.rs` del riferimento).
- `WorldView.applyOptions` mette `vm.fade.storm` e chiama `restyle`. Con le opzioni di serie le tracce di prova non cambiano: nelle prove nessuno script chiede la pioggia; e il motore senza finestra ha `storm = 0` (l'originale).

### 7. Barra della salute

In `WorldView`, dopo il mondo e le luci e prima delle finestre, `drawHealthBars`:

- le creature: quelle in `GameTick.fights` (chi combatte da solo), vive, con bersaglio l'Avatar (`world.target(id).now == AVATAR`), che compaiono nei `PaintMarks` dell'immagine;
- **visibile**: almeno 6 pixel suoi nell'immagine, contati negli `ids` dei `PaintMarks` in un riquadro intorno al suo punto (96 di lato, 192 sopra, 48 sotto), come `MIN_SEEN` del riferimento;
- **dove**: centrata sul punto della creatura, 12 pixel sopra la sua altezza (la `z` della shape per 8);
- **quanto piena**: `salute × 24 / piena`, arrotondata in su; la salute piena è la più alta vista per quella creatura (o la minima della sua specie, da `Monsters`), tenuta in una mappa per id, come `full_hp` del riferimento;
- **disegno**: 24 × 3 pixel di rosso a tre righe (D43030, BC0C0C, 980404), solco scuro 301800 per la parte vuota, bordo d'oro (F0C050 in alto e a sinistra, 906018 in basso e a destra), contorno 1C1008: gli stessi colori di `health_bar_colour`.

Con la vista girata non si disegna (come detto in [docs/32](32-sessione-20-vista-ruotabile.md): le migliorie che disegnano sul mondo si spengono girata).

Al motore serve solo una funzione pubblica che dica chi combatte contro l'Avatar: `GameTick.foesOfAvatar(): List<Int>`.

### 8. Nemici attenti e tregua

Nel nostro motore (come nell'originale) non c'è un "vedere l'Avatar" a sé: le creature entrano in guardia per gli script, le uova dei mostri e i colpi, poi `seek` cerca il nemico più vicino entro `SEEK` (768). Il riferimento invece ha `notice_avatar` con raggio 640, che diventa 960. Da noi la stessa idea si mette in `seek`: con **nemici attenti** il raggio è 768 × 3 / 2 = 1152, tranne quando l'Avatar è fermo per una scena (`stasis`), come nel riferimento.

**Tregua**: `GameTick.talking()` è vero quando c'è una domanda aperta (`UiEvent.Ask` con il suo processo vivo) o gira lo script `use` di una persona (il doppio clic per parlarle), come `in_conversation` del riferimento. In `fightTick`, con la tregua accesa, se si parla e la preda è l'Avatar: la camminata si ferma, la creatura si gira verso di lui e aspetta 10 tick. Le altre lotte (creature contro altre creature) vanno avanti.

Le due opzioni stanno in `GameTick` (`noticeFar`, `talkTruce`), **spente nel motore senza finestra**, così le prove con il fork Rust (`--run-*`, prova completa) restano uguali; la finestra le copia dalle Opzioni.

## 3. Test

- `ControlsTest`: con `roadKeys` la freccia su dà la direzione 0 (alto a destra), su + destra dà 1; senza, come prima.
- `FadeTest`: `transform(8)` uguale ai numeri del Rust (calcolati nel container con `palette.rs`); `shown` per le tre scelte; `restyle` durante la pioggia cambia la matrice, senza pioggia no.
- `GameAudioTest` (o nel test che c'è): con la fanfara spenta `Victory` non manda niente alla musica.
- `HealthBarTest` (shared-ui, con i dati del gioco): una creatura in guardia contro l'Avatar vicino a lui ha la barra (pixel rossi sopra la sua testa); a metà salute la barra è piena a metà; dietro un muro o con l'opzione spenta niente.
- `RealCombatTest` (o un test nuovo con i dati del gioco): una creatura in guardia a 1000 unità dall'Avatar lo cerca solo con **nemici attenti**; con una domanda aperta e la tregua la creatura non si avvicina.
- La prova completa (18 righe) resta tutta [OK] con le stesse impronte.
- Schermata (nei file del progetto): un combattimento con le barre.

## 4. Casi limite

- **Salvataggi**: nessuna opzione entra nei salvataggi; la tinta salvata resta quella chiesta dallo script.
- **Creature da un salvataggio**: la salute piena non si sa; si prende quella che hanno (o la minima della specie) e si conta da lì, come nel riferimento.
- **Mutaforma travestito da albero**: non è in `fights` come combattente visibile finché è albero (morph tree): niente barra.
- **Tregua e script di combattimento**: le scene che fanno combattere durante un dialogo (rare) vanno avanti per chi non ha l'Avatar come preda.
- **Vista girata**: tasti, fanfara, tempesta, nemici attenti e tregua valgono lo stesso; solo la barra si spegne.

## 5. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 21-1 | Tasti lungo le strade, fanfara, tempesta: le tre opzioni nel pannello e in `opzioni.txt`, `Fade.transform(8)`/`shown`/`restyle`; test |
| 21-2 | Barra della salute dei nemici: `foesOfAvatar`, `drawHealthBars`, opzione; test e schermata |
| 21-3 | Nemici attenti e tregua nei dialoghi: `seek` con raggio, `talking`, tregua in `fightTick`, opzioni nella scheda Gioco; test; prova completa; "Fine della sessione 21" |

## Blocco 21-1 (fatto)

- `Fade`: la pioggia leggera `transform(8)` (`STORM_SOFT`, numeri uguali al Rust calcolati nel container con `palette.rs`), `storm`, `shown(t)` e `restyle(storm)`; `settled()` e `PaletteIntrinsics.toTransform` usano la tinta da mostrare, in `transform` resta quella chiesta dallo script. Nel motore senza finestra `storm = 0`: le prove col fork non cambiano.
- `GameOptions`: `tasti_strade` (spenta), `fanfara` (accesa), `tempesta` (0-2, di serie 1); nel pannello **Tempesta** (Grafica: Originale, Leggera, Nessuna), **Fanfara della vittoria** (Suono), **Tasti lungo le strade** (Comandi).
- `Controls.roadKeys`: la direzione dei tasti più un ottavo; mouse e pad non cambiano. `GameAudio.fanfare()` non suona con l'opzione spenta. `WorldView.applyOptions` passa tempesta e tasti.
- Test: `FadeTest` (tempesta leggera, `shown`, `restyle`), `ControlsTest` (tasti lungo le strade), `GameAudioTest` (fanfara spenta), `GameOptionsTest` (le tre chiavi si rileggono).

## Blocco 21-2 (fatto)

- Motore: `GameTick.foesOfAvatar()` (in `Fight.kt`): chi combatte da solo contro l'Avatar, vivo e non travestito da albero.
- `shared-ui/HealthBars.kt`: porting di `draw_health_bars` e `health_bar_colour`. I pixel di ogni creatura si contano in una passata sola sugli `ids` dei `PaintMarks` (almeno 6 per avere la barra); salute piena tenuta per creatura (almeno la minima della specie), azzerata a ogni partita nuova o caricata.
- `WorldView.drawWorld`: con l'opzione accesa, non girata e con dei nemici, il pittore scrive i segni anche a luci spente; le barre si disegnano dopo le luci e prima delle finestre.
- Opzione **Salute dei nemici** (Grafica, `salute_nemici`, accesa).
- Test: `HealthBarTest` (una guardia contro l'Avatar ha la barra; ferita si accorcia; con l'opzione spenta niente). Schermata `salute-dei-nemici.png` nei file del progetto.

## Blocco 21-3 (fatto)

- `GameTick.noticeFar` e `talkTruce` (spenti nel motore senza finestra); `talking()`: vivo lo script `use` di una persona fatto partire da `trigger` o una domanda aperta.
- `Fight.kt`: `seek` cerca fino a 1.152 con i nemici attenti (non con l'Avatar fermo per una scena); in `fightTick`, con la tregua, chi ha l'Avatar per preda mentre si parla lascia la camminata, si gira verso di lui e aspetta 10 tick.
- Opzioni **Nemici attenti** e **Tregua nei dialoghi** (scheda Gioco, `nemici_attenti` e `tregua`, accese); la finestra le copia in `GameTick`. La riga **Tasti lungo le strade** va in fondo alla scheda Comandi (le righe del pad restano dov'erano).
- Test: `RealTruceTest` (finita la scena d'inizio: una guardia a 900 trova l'Avatar solo con i nemici attenti; con un dialogo aperto e la tregua la guardia non si avvicina, senza tregua sì).
- 446 test verdi; prova completa 18 [OK], tracce e salvataggi uguali al fork.

## Fine della sessione 21

Le cinque migliorie piccole sono fatte. Prova per il maintainer (una sola, con la configurazione **finestra** o la versione per il PC):

1. **Opzioni** (F1): in Grafica ci sono **Tempesta** (Originale, Leggera, Nessuna) e **Salute dei nemici**; in Suono **Fanfara della vittoria**; in Comandi, in fondo, **Tasti lungo le strade**; in Gioco **Nemici attenti** e **Tregua nei dialoghi**. Chiudendo e riaprendo il gioco restano come scelte.
2. **Tasti lungo le strade**: accesi, la freccia su fa andare l'Avatar in alto a destra, lungo le strade di Tenebrae; su e destra insieme va dritto a destra. Il mouse e il pad camminano come prima.
3. **Barra della salute**: in un combattimento sopra ogni nemico c'è una barretta rossa con bordo d'oro, che si accorcia a ogni colpo; dietro un muro non si vede; spenta non c'è.
4. **Fanfara**: spenta, quando cade un nemico resta la musica di battaglia.
5. **Tempesta**: dopo Hydros, durante la pioggia, cambiando la voce i colori cambiano subito (grigi, più scuri con un velo azzurro, normali).
6. **Tregua**: parlando con qualcuno mentre un nemico arriva, il nemico si ferma e guarda; finito il dialogo riprende.
7. **Nemici attenti**: le creature in guardia vengono contro l'Avatar da un po' più lontano.
