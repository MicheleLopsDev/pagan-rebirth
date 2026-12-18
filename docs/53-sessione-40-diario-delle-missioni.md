# Sessione 40: il diario delle missioni

*Scritto il 18 dicembre 2026.* Miglioria **#31** di [docs/30](30-migliorie-da-paganrebuild.md). Riferimento: `journal.rs` e `quests.rs` di PaganRebuild (scareglow23, GPL-3.0-or-later, citato nel NOTICE). I testi del diario sono quelli scritti dall'autore del riferimento (riassunti di quello che l'Avatar vede o si sente dire, non testi del gioco); qui ci sono in inglese e tradotti in italiano, con i nomi della traduzione del gioco (Cuore della Terra, Lacrima dei Mari, Respiro del Vento, Lingua di Fiamma, Cimatempesta, Fortezza di Ossidiana...).

## 1. Cosa deve succedere

Con la nuova opzione **Diario delle missioni** (`diario_missioni`, scheda Gioco, accesa di serie come nel riferimento):

- Il tasto **Q** (la T resta ai tetti) apre il diario nel libro del gioco, come un libro letto: per ogni missione iniziata il titolo in maiuscolo, poi le voci raggiunte, e "- Completata -" quando è finita. Senza voci: "Ancora nessuna voce."
- 11 missioni e 74 voci: l'arrivo a Pagan, la via di casa (con i frammenti dell'obelisco), il pugnale cerimoniale, l'apprendista dei negromanti, Devon in prigione, il fantasma di Stoertebeker, l'Ordine dell'Illuminismo, l'anello di Torwin, la Titana dell'Acqua, la Lacrima dei Mari, gli stregoni.
- Ogni voce ha una **condizione** sulle variabili globali che gli script del gioco mettono comunque (per nome: `devonMet`, `acolyteKilled=2`...), su quello che l'Avatar porta (`has:442:1`) o su chi è morto (`dead:27`); `&` vuol dire tutte, `|` una delle due, `!` il contrario.
- Quando si raggiunge una voce nuova, a scena finita (niente script che tiene fermo l'Avatar, nessuna domanda aperta) in alto compare "Diario: *titolo della missione*". Dopo aver caricato una partita le voci già raggiunte non si annunciano.
- Sul pad c'è un'azione nuova, **"Diario delle missioni"**, da mettere su un tasto nella scheda Comandi.
- In italiano o in inglese secondo la lingua scelta nelle Opzioni.

## 2. Come si fa

- `engine-u8/game/Journal.kt`: `GameTick.flag(name)` (la variabile globale per nome, dai nomi di EUSECODE.FLX), `GameTick.holds(condizione)` con `&`, `|`, `!`, `nome=n`, `has:shape[:frame]` (fra le cose dell'Avatar, anche dentro le borse), `dead:npc`.
- `shared-ui/Quests.kt`: i testi, `Quest(titolo it/en, condizione di fine, voci)` e `Stage(condizione, it, en)`, come `quests.rs`.
- `shared-ui/QuestJournal.kt`: le voci raggiunte (un insieme in memoria), il controllo ogni 30 tick, il testo del libro, l'annuncio.
- **Più semplice del riferimento**: l'ordine delle voci è quello del diario (non quello in cui sono state raggiunte), quindi non serve scrivere niente nel salvataggio. Le voci restano finché la loro condizione vale, e restano anche dopo, finché la partita è aperta; caricando una partita si ricalcolano dalle variabili (che il salvataggio ha). Non c'è la parte per il menu dei trucchi dell'originale, e il diario non cambia nessuna variabile del gioco (il riferimento dava un nome a Malchir).
- `WorldView`: il tasto Q e l'azione del pad aprono il libro (un `UiEvent.Read` di tipo libro, come uno script); l'annuncio con `notice`.
- Opzione `diario_missioni` nella scheda Gioco.

## 3. Test

`QuestJournalTest` (sul gioco estratto): ogni nome usato nelle condizioni esiste fra le variabili globali del gioco; le condizioni con `&`, `|`, `!`, `=`; con `devonMet` compare la voce dell'arrivo e si annuncia, con `toranDead` "Arrivo a Pagan" è completata; il tasto apre il libro (e con l'opzione spenta no).

Prova completa 18 [OK].

## 4. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 40-1 | `Journal.kt` e `JournalTest`; `Quests.kt` con i testi in inglese e italiano |
| 40-2 | `QuestJournal`, tasto Q, pad, opzione, annuncio, `RealJournalTest`, prova completa, "Fine della sessione 40" |

## Blocchi 40-1 e 40-2 (fatti, insieme)

- `engine-u8/game/Journal.kt`: `holds` (la condizione) e `knowsFlag`. `flag` e `carries` c'erano già in `PuzzleSpots.kt` (sessione 28): `carries` ora accetta anche la figura.
- `shared-ui/Quests.kt`: 11 missioni e 74 voci, in italiano e inglese. `shared-ui/QuestJournal.kt`: voci raggiunte, controllo ogni 30 aggiornamenti, testo del libro (una missione per pagina: l'asterisco gira pagina nei libri del gioco), annuncio "Diario: titolo".
- `WorldViewMenu.openJournal` (tasto **Q**, scritto anche nella scheda Tasti; azione del pad **"Diario delle missioni"**); l'annuncio in `WorldView.update`.
- Opzione **Diario delle missioni** (`diario_missioni`, accesa) nella scheda Gioco.
- `QuestJournalTest` (3); schermata `immagini/diario-delle-missioni.png`. 514 test, prova completa 18 [OK].

## Fine della sessione 40

Per la prova del maintainer:

1. **Prova completa**: deve dare 18 [OK].
2. In una partita nuova, dopo aver parlato con Devon, in alto compare "Diario: Arrivo a Pagan"; **Q** apre il diario nel libro.
3. Più avanti nel gioco le missioni nuove si aggiungono, una per pagina, e quelle finite dicono "- Completata -".
4. Con la lingua inglese il diario è in inglese.
5. Sul pad metti "Diario delle missioni" su un tasto nella scheda Comandi.
6. Spenta l'opzione **Diario delle missioni** (scheda Gioco), Q non fa niente e non compaiono annunci.
