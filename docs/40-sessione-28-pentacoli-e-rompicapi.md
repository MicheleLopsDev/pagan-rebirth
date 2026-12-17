# Sessione 28: pentacoli e punti dei rompicapi

*Scritto il 17 dicembre 2026.* Continuano le migliorie di PaganRebuild ([docs/30](30-migliorie-da-paganrebuild.md)). Questa sessione fa la **#18** (`puzzles.rs` nel riferimento): i pentacoli più comodi e i punti dei rompicapi facili da non vedere.

## 1. Cosa deve succedere

| Parte | Come si vede | Opzione (di serie come il riferimento) |
| --- | --- | --- |
| **Pentacolo a portata** | Stando vicino a un pentacolo (entro 128, alla sua altezza), l'Avatar posa le cose su tutto il pentacolo, anche sulle punte lontane, invece di lanciarle | **Pentacolo a portata** (scheda Gioco, `pentacolo_portata`, acceso) |
| **Pentacolo al posto** | Sul pentacolo piccolo degli stregoni (shape 124, fotogramma 4): una candela posata vicino a una punta (entro 48) va proprio sulla punta (o nel posto libero più vicino che conta ancora, senza allontanarsi dai reagenti già lì); un reagente posato sulla candela di una punta va davanti a lei, verso il centro; il fuoco (shape 397) va nel centro. Una punta che ha già la candela la tiene | **Pentacolo al posto** (scheda Gioco, `pentacolo_posto`, acceso) |
| **Punti dei rompicapi** | Un posto che serve a un rompicapo e non si nota ha un nome sotto il puntatore e guardandolo (clic) l'Avatar lo dice; brilla piano d'oro mentre l'Avatar porta quello che ci va. Nel riferimento ce n'è uno: l'incavo nel muro della tomba della necropoli (mappa 50) per il Teschio dei Terremoti (shape 814), finché il terremoto non c'è stato | **Punti dei rompicapi** (scheda Gioco, `punti_rompicapi`, acceso) |

Il nome è "Incavo a forma di teschio" in italiano, "Skull-shaped hollow" in inglese (il testo è del riferimento, non del gioco). Il riferimento ha anche il tasto H per i nomi di questi punti e sposta i reagenti insieme alla candela: non si fanno (il primo serve poco con un punto solo, il secondo complica il trascinare per poco).

## 2. Come si fa

1. **Punti** (motore, `game/PuzzleSpots.kt`): la tabella dei punti (mappa, shape, posizione, nomi, dove brilla, quando brilla e quando si mostra), con le condizioni scritte in Kotlin: `GameTick.flag(nome)` legge una globale degli script per nome (`Usecode.globals`, già letti), `GameTick.carries(shape)` guarda le cose dell'Avatar, anche dentro le borse. `GameTick.puzzleSpots`, `puzzleSpot(id)`, `spotGlows(spot)`. Nella finestra: `GameSession.look` di un punto mostra la frase col nome invece dello script; il nome sotto il puntatore viene dal punto (e il punto conta come cosa da indicare); `shared-ui/SpotGlow.kt` fa brillare (raggio 9 pixel, oro (255, 215, 120), respiro di 2 secondi) solo i pixel del punto, dai segni del disegno.
2. **Pentacolo** (motore, `game/Pentacle.kt`): `pentacleReach(x, y, z)` (le cose su un pentacolo vicino all'Avatar sono a portata: `reaches` lo chiede) e `pentacleSnap(id, x, y, z)` (dove va davvero una candela, un reagente o il fuoco posati lì): le cinque punte e il centro come nel riferimento, ogni posto provato con `fits`. `putItem` lo usa prima di posare.

## 3. Test

- `RealPuzzleSpotsTest` (mappa 50): l'incavo è un punto finché il terremoto non c'è stato, brilla solo con il teschio nello zaino, spento niente.
- `RealPentacleTest` (mappa 41, il pentacolo piccolo): una candela posata a 30 da una punta finisce sulla punta, il fuoco nel centro, un reagente sulla candela davanti a lei; la punta lontana è a portata stando vicino al pentacolo; con le opzioni spente no.
- `SpotGlowTest` (finestra): con un punto in vista che brilla cambiano dei pixel; il nome sotto il puntatore e la frase guardandolo.
- Prova completa 18 [OK].

## 4. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 28-1 | Punti dei rompicapi: tabella, condizioni, nome, frase, bagliore, opzione; test |
| 28-2 | Pentacolo a portata e al posto, opzioni; `RealPentacleTest`; prova completa; "Fine della sessione 28" |

## Blocco 28-1 (fatto)

- Motore `game/PuzzleSpots.kt`: `PuzzleSpot` e la tabella (l'incavo della necropoli, mappa 50), `GameTick.flag(nome)` (una globale degli script per nome), `carries(shape)` (anche dentro le borse), `puzzleSpot(id)`, `glowingSpots()`. `GameTick.puzzleSpots`, `pentacleReach`, `pentacleSnap`.
- Finestra: `GameSession.look` di un punto fa dire il nome all'incavo invece dello script; sotto il puntatore il punto si indica e ha il suo nome; `shared-ui/SpotGlow.kt` il bagliore d'oro che respira, solo sui pixel del punto.
- Opzioni nella scheda Gioco: **Punti dei rompicapi** (`punti_rompicapi`), **Pentacolo a portata** (`pentacolo_portata`), **Pentacolo al posto** (`pentacolo_posto`), accese; le ultime due si collegano nel blocco 28-2.
- Test: `RealPuzzleSpotsTest` (punto, bagliore col teschio, niente dopo il terremoto, spento niente), `SpotGlowTest` (nella finestra il nome guardando e il bagliore col teschio, spento no).

## Blocco 28-2 (fatto)

- Motore `game/Pentacle.kt`: `pentacleReaches(x, y, z)` (una cosa su un pentacolo, anche quello grande di quattro pezzi, alla cui altezza sta l'Avatar entro 128: a portata) e `pentacleSpot(id, x, y, z)` (sul pentacolo piccolo: candela sulla punta o nel posto libero più vicino che tiene i reagenti a portata, reagente davanti alla candela verso il centro, fuoco nel centro; ogni posto provato con `fits`).
- `Items`: `reaches` chiede anche il pentacolo; `dropKind` e `putItem` usano il posto del pentacolo (`snapped`).
- `WorldView` collega **Pentacolo a portata** e **Pentacolo al posto**.
- `RealPentacleTest` (mappa 41): candela sulla punta, la seconda candela resta dove la si posa, reagente verso il centro, fuoco nel centro, spenta niente; la punta lontana a portata stando vicino, fuori dal pentacolo no. 480 test, prova completa 18 [OK].

## Fine della sessione 28

Per la prova del maintainer:

1. **Prova completa**: deve dare 18 [OK].
2. **Pentacolo**: davanti a un pentacolo piccolo da stregone, stando accanto al pentacolo si possono posare le cose anche sulle punte lontane senza lanciarle; una candela posata vicino a una punta va sulla punta, un reagente posato sulla candela va davanti a lei verso il centro, il fuoco va nel centro. Opzioni *Pentacolo a portata* e *Pentacolo al posto* (scheda Gioco).
3. **Punti dei rompicapi**: nella necropoli, l'incavo nel muro della tomba ha il nome sotto il puntatore e guardandolo l'Avatar dice "Incavo a forma di teschio"; con il Teschio dei Terremoti nello zaino brilla piano d'oro. Opzione *Punti dei rompicapi*.
