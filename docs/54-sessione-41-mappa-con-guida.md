# Sessione 41: la mappa con la guida

*Scritto il 18 dicembre 2026.* Miglioria **#32** di [docs/30](30-migliorie-da-paganrebuild.md), l'ultima della lista. Riferimento: `worldmap.rs`, `guide.rs` e `places.rs` di PaganRebuild (scareglow23, GPL-3.0-or-later, citato nel NOTICE). Michele ha scelto con una scheda la versione **"Guida sulla mappa dove sei"**: la mappa grande della mappa dove sta l'Avatar, con l'elenco dei luoghi; scelto un luogo di questa mappa, la strada si vede a terra. Per i luoghi delle altre mappe solo il nome, senza strada.

## 1. Cosa deve succedere

Con la nuova opzione **Mappa con guida** (`mappa_guida`, scheda Gioco, accesa di serie come nel riferimento):

- Il tasto **O** apre la **mappa grande**: copre la finestra e il gioco si ferma (come con le Opzioni). È vista dall'alto come la minimappa (stessi colori, girata come la vista) e parte centrata sull'Avatar (punto giallo).
- A sinistra c'è l'**elenco**: "Ferma la guida" (se si sta guidando), poi i luoghi **di questa mappa** (si possono scegliere), poi, in grigio, i luoghi **di altre mappe** col nome della mappa davanti (solo per sapere dove sono, non si scelgono).
- Si sceglie un luogo con un clic nell'elenco, oppure un **punto qualsiasi** con un clic sulla mappa ("Punto sulla mappa"). La mappa si sposta trascinandola o con le frecce, si ingrandisce con la rotella o con + e -. Esc, O, il tasto destro o Backspace la chiudono.
- Scelto un posto, sulla mappa grande si vede la strada (punti gialli) e il posto (croce rossa); tornati al gioco, la strada si vede **a terra**: segni gialli che pulsano piano davanti all'Avatar, sopra tutto (anche dietro un muro si vedono, così non si perdono).
- La strada si accorcia mentre si cammina; se l'Avatar la lascia per un po' si cerca di nuovo. Arrivati compare "Sei arrivato: *nome*" e la guida finisce.
- Sul pad c'è un'azione nuova, **"Mappa con guida"**, da mettere su un tasto nella scheda Comandi. Con la mappa aperta A sceglie (col puntatore), la croce sposta la mappa, B e Start la chiudono.
- I nomi dei luoghi sono in italiano o in inglese secondo la lingua delle Opzioni (tradotti da me con i nomi della traduzione del gioco: Catacombe superiori, Lago Carthax, Isola di Argentrock, Fortezza di Ossidiana...).

## 2. Come si fa

- `engine-u8/world/Pathfinder.kt`: `find` riceve anche `budget` (quanti punti guarda, di serie 300 come prima) e `nearest` (se non arriva, la strada fino al punto più vicino alla meta). Per tutti gli altri usi non cambia niente.
- `engine-u8/game/Guide.kt`: `Guide(mappa, x, y, nome)` con la strada; `guideSearch` (la ricerca) e `guideStep` (a ogni tick: toglie i punti passati, cerca di nuovo se l'Avatar è fuori strada da 45 tick o è alla fine di un pezzo, dice se è arrivato entro 96 unità).
- **Più semplice del riferimento**: la ricerca non va in un thread a parte su una copia della mappa, ma si fa nel gioco **a pezzi**: la prima, a gioco fermo, guarda fino a 8000 punti; le altre, camminando, fino a 2000 (circa un decimo di secondo). Le porte chiuse contano come muri (si arriva davanti, si apre, la strada continua). Niente teletrasporti né strade attraverso altre mappe, niente persone da seguire nell'elenco, niente scale o leve degli script. La guida non si salva nella partita.
- `shared-ui/Minimap.kt`: la parte che disegna la terra si usa anche per la mappa grande (rettangolo, centro e scala dati da fuori; i pezzi della mappa si fanno al massimo 24 per immagine, così la mappa si riempie in fretta senza fermare tutto).
- `shared-ui/GuidePlaces.kt`: i luoghi (mappa, x, y, nome it/en) e i nomi delle mappe, presi da `places.rs`.
- `shared-ui/WorldMap.kt`: la mappa grande (disposizione, elenco, clic, trascinamento, rotella, tasti).
- `shared-ui/WorldViewGuide.kt`: funzioni di estensione di `WorldView` (aprire e chiudere la mappa, la guida a ogni aggiornamento, i segni a terra), così `WorldView.kt` cresce solo di poche righe.
- Tasto O in `WorldScreen`, azione `mappa` del pad, opzione `mappa_guida`.

## 3. Test

- `RealGuideTest` (mappa 3): la strada dal molo al pontile delle esecuzioni c'è e si avvicina al posto; "camminando" sulla strada (l'Avatar spostato di punto in punto) si arriva; su un'altra mappa la guida non fa niente.
- `WorldMapTest` (shared-ui, gioco estratto): O apre la mappa e il gioco è fermo; un clic su un luogo di questa mappa fa partire la guida; i luoghi di altre mappe non si scelgono; "Ferma la guida" la toglie; con l'opzione spenta O non fa niente. Una schermata in `immagini/mappa-con-guida.png`.

Prova completa 18 [OK].

## 4. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 41-1 | `Pathfinder` con budget e `nearest`, `Guide.kt`, `RealGuideTest` |
| 41-2 | `GuidePlaces`, `WorldMap`, terra della minimappa riusata, tasto O, pad, opzione, segni a terra, `WorldMapTest`, prova completa, "Fine della sessione 41" |

## Blocchi 41-1 e 41-2 (fatti, insieme)

- `engine-u8/world/Pathfinder.kt`: `find(..., budget, nearest)`; di serie come prima.
- `engine-u8/game/Guide.kt`: `Guide`, `guideSearch` (8000 punti la prima volta, 2000 camminando), `guideStep`. Sulla mappa 3 la strada dal molo al pontile delle esecuzioni (circa 2800 unità) si trova intera in meno di un decimo di secondo; le ricerche più lunghe arrivano a circa due decimi.
- `shared-ui/Minimap.kt`: `Look` (come si guarda la mappa), `paintTerrain`, `frame`, `avatarDot` usati anche dalla mappa grande; la minimappa disegna come prima.
- `shared-ui/GuidePlaces.kt` (31 luoghi, 32 nomi di mappe, italiano e inglese), `shared-ui/WorldMap.kt` (mappa grande), `shared-ui/WorldViewGuide.kt` (aprire e chiudere, scelta, guida a ogni aggiornamento, segni a terra: rombi gialli sui prossimi 16 punti della strada, il posto in rosso quando la strada è intera).
- Tasto **O** (scritto anche nella scheda Tasti); con la mappa aperta frecce/WASD la spostano, + e - o la rotella ingrandiscono, O, Esc, Backspace e il tasto destro la chiudono. Azione del pad **"Mappa con guida"**: con la mappa aperta la croce la sposta, A sceglie col puntatore, B e Start la chiudono.
- Opzione **Mappa con guida** (`mappa_guida`, accesa) nella scheda Gioco. Caricando una partita la guida si toglie.
- `RealGuideTest` (3), `WorldMapTest` (2); 519 test, prova completa 18 [OK]; schermate `immagini/mappa-con-guida.png` e `immagini/mappa-con-guida-a-terra.png`.

## Fine della sessione 41

Per la prova del maintainer:

1. **Prova completa**: deve dare 18 [OK].
2. In partita premi **O**: si apre la mappa grande della zona dove sei, col gioco fermo. Trascinala, ingrandiscila con la rotella, chiudila con Esc.
3. Riaprila e scegli nell'elenco un luogo di questa mappa (nel porto: "Pontile delle esecuzioni"): sulla mappa si vede la strada gialla e la croce rossa. Chiudi: davanti all'Avatar ci sono i rombi gialli a terra; seguili fino a "Sei arrivato".
4. Un clic su un punto qualsiasi della mappa fa lo stesso ("Punto sulla mappa"); "Ferma la guida" toglie i segni. I luoghi di altre mappe si leggono soltanto.
5. Dove la strada passa per una porta chiusa i segni si fermano davanti: aprila e la strada continua.
6. Sul pad metti "Mappa con guida" su un tasto nella scheda Comandi e prova la mappa con la croce, A e B.
7. Spenta l'opzione **Mappa con guida** (scheda Gioco), O non fa niente.
