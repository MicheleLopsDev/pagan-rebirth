# La patch ufficiale 2.12

*Scritto il 13 dicembre 2026.* Il maintainer chiede di supportare il materiale della patch ufficiale che migliora il gioco. Questo documento dice cosa cambia la patch, dove stanno le sue modifiche (dati o programma) e cosa ne consegue per l'estrattore e per il motore.

## 1. La patch

Sul CD c'è `PATCH/U8PATCH.EXE` con `U8PATCH.RTP` (formato RTPatch, chiuso), datata 2 gennaio 1995. Aggiorna la versione inglese alla **2.12**. Le note (`U8PATCH.TXT`) elencano 14 modifiche.

## 2. Il CD contiene già i dati della patch

Il file `U8PATCH.RTP` contiene, in chiaro, i nomi dei file che modifica e le loro dimensioni prima e dopo. Confrontate con i file scompattati dal CD del maintainer:

| File | Prima della patch | Dopo la patch | Sul CD |
| --- | --- | --- | --- |
| `USECODE/EUSECODE.FLX` | 1.209.018 byte | 1.251.108 byte | **1.251.108**: già aggiornato |
| `STATIC/FIXED.DAT` | 1.403.648 byte | 1.403.824 byte | **1.403.824**: già aggiornato |
| `USECODE/UNKCOFF.DAT` | 1.024 byte | 1.024 byte | 1.024 (stessa dimensione: contenuto da confrontare) |
| `U8.EXE` | 920.398 byte | 1.117.596 byte | **935.440**: né l'uno né l'altro |

Conclusioni:

- **Gli script e la mappa del CD sono già quelli della 2.12.** Il materiale della patch che sta nei dati (dialoghi, il Birthplace of Moriens, gli oggetti spostati, i libri) c'è già, e la patch non va applicata.
- **`U8.EXE` del CD è un'altra compilazione** (18 novembre 1995), diversa sia dall'originale sia da quella della patch. Probabilmente è la versione del CD, con la patch già dentro. Per Pagan Rebirth conta poco: dal programma si legge solo la tabella delle armi, che l'estrattore trova per firma (verificato: c'è).
- La versione **GOG** è venduta come già aggiornata; le sue impronte si aggiungeranno quando qualcuno le fornirà.

## 3. Le 14 modifiche e dove stanno

Le modifiche nei **dati** arrivano da sole: il motore esegue gli script e legge la mappa così come sono. Quelle nel **programma** non sono nei file: il motore in Kotlin deve **comportarsi come la 2.12**.

| # | Modifica | Dove sta | Nel fork in Rust | Cosa serve in Pagan Rebirth |
| --- | --- | --- | --- | --- |
| 1 | Salto mirato: cursore sul punto e i due tasti del mouse | Programma | Sì ("jump towards the pointer, landing on it") | Portare il comportamento |
| 2 | Birthplace of Moriens | Dati (mappa e script) | Sì | Niente: è nei file |
| 3 | Incantesimi del fuoco più facili, risposte di Bane e Vardion | Dati (script) | Sì, li eseguono gli script | Niente |
| 4 | Dialoghi corretti (Argentrock e altri) | Dati (script) | Sì | Niente |
| 5a, 5b | F7 salvataggio rapido, F8 caricamento | Programma | Sì | Portare |
| 5c | **B** usa il sacco a pelo | Programma | **No**: nel fork B chiude pagine e dialoghi | Da aggiungere |
| 5d | **R** usa l'oggetto del richiamo | Programma | **No** | Da aggiungere |
| 5e | **K** usa il portachiavi sulla porta indicata | Programma | Sì | Portare |
| 6 | Armatura del fantasma più forte, Bonecrusher, libro ad Argentrock | Dati (mappa, script) e forse tabella delle armi | Da verificare | Controllare nel blocco 1c che ci siano; il nome "Bonecrusher" non compare come testo negli script |
| 7 | Piattaforme fluttuanti ferme | Dati (script) o programma | Da verificare | Controllare |
| 8 | Reagenti che si impilano | Programma | Sì (pile fino a 666) | Portare |
| 9 | Posare oggetti a terra con meno vincoli | Programma | Da verificare | Controllare nel codice del fork |
| 10 | Richiamo senza cariche, ovunque tranne la Fortezza di Ossidiana | Dati (script) | Sì, lo eseguono gli script | Niente |
| 11 | Reagente "Legno" distinto da "Gomito di morto" | Dati (shape e script) | Sì | Niente |
| 12 | L'Avatar non cade più in combattimento per un colpo forte | Programma | Da verificare | Controllare nel codice di combattimento del fork |
| 13 | Il Respiro del Vento preso prima della trama del fuoco non blocca più il gioco | Dati (script) | Sì | Niente |
| 14 | Indicazioni per il pentacolo etereo | Dati (script) | Sì | Niente |

"Da verificare" vuol dire che il README del fork non ne parla: si controlla nel codice del fork quando si porta quella parte, e si scrive qui il risultato.

## 4. Conseguenze

### Per l'estrattore (fase 1)

- La **versione supportata è la 2.12**: `supported-games.json` accetta solo file con le impronte della 2.12 (quelle del CD del maintainer e, più avanti, quelle di GOG).
- Se l'estrattore trova un `EUSECODE.FLX` o un `FIXED.DAT` della versione precedente (riconoscibili dalle dimensioni del punto 2), **si ferma** e dice di installare la versione aggiornata. Non si applica la patch: RTPatch è un formato chiuso, e chi ha una copia non aggiornata può aggiornarla con il programma originale in DOSBox.
- `UNKCOFF.DAT` si copia così com'è.

### Per il motore (fase 2)

- Le modifiche nel programma (righe "Programma" della tabella) sono **requisiti**: ognuna ha un test che la prova.
- **Tasti B e R**: si aggiungono come nella 2.12. Il tasto per chiudere pagine e dialoghi, che nel fork è B, resta Backspace (o un altro da decidere nella fase 2).
- Le righe "da verificare" diventano punti della lista di classi del blocco in cui si porta quella parte.

## Fonti

- `U8PATCH.TXT` e `PATCH/README.1ST` sul CD del maintainer.
- Nomi e dimensioni letti in chiaro da `PATCH/U8PATCH.RTP`, confrontati con i file scompattati ([La copia del maintainer](08-la-copia-del-maintainer.md#6-impronte-sha-256)).
- README del fork [open-ultima8-italian](https://github.com/MicheleLopsDev/open-ultima8-italian): elenco di ciò che funziona e dei tasti.
