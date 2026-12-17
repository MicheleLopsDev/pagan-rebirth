# Sessione 37: i comandi moderni col pad e la tastiera

*Scritto il 17 dicembre 2026.* Seconda parte della **#29** di [docs/30](30-migliorie-da-paganrebuild.md) (`controls.rs`, `windowpick.rs` nel riferimento), dentro l'opzione **Comandi moderni** della [sessione 36](48-sessione-36-comandi-moderni-mouse.md), che resta spenta di serie.

## 1. Cosa deve succedere

Con i comandi moderni accesi:

- **Usa la cosa vicina** (tasto **E**; sul pad un'azione nuova, "Usa la cosa vicina", da mettere su un tasto nella scheda Comandi): usa la cosa scelta, se c'è ed è a portata. Se non ne è scelta nessuna, usa la più vicina che si usa, meglio davanti all'Avatar che dietro. Una cosa che non si usa ma si prende va nello zaino.
- Con **Scorrere le cose** (`scorrere_cose`, accesa con i comandi moderni) ci sono i tasti **Y**/**X**, e sul pad le azioni "Cosa prima" e "Cosa dopo". Scorrono le cose a portata che si usano o si prendono, in giro intorno all'Avatar come stanno sullo schermo. La prima pressione sceglie la più vicina. La cosa scelta ha il contorno giallo e il nome; allontanandosi la scelta si perde.
- **Prendi** (tasto **P** e un'azione del pad; T resta ai tetti): mette la cosa scelta nello zaino, se si può prendere. È al posto del piccolo menu "usa / prendi" del riferimento: due tasti sono più semplici di un menu.
- **Scorrere nelle finestre**: con lo zaino o un altro contenitore aperto, "Cosa prima"/"Cosa dopo" scorrono le cose delle finestre aperte (non la finestra dell'Avatar). "Usa la cosa vicina" usa quella scelta e "Prendi" la sposta fra lo zaino e l'altro contenitore aperto.
- Mentre il gioco chiede un bersaglio (una chiave, una magia), "Usa la cosa vicina" risponde con la cosa scelta.

## 2. Come si fa

- `engine-u8/game/Orders.kt`:
  - `inReach(carry)`: le cose entro 320 unità, a non più di 64 di altezza, che si usano (a portata, 80 fra le impronte) o si prendono (`canPickUp`), in linea libera (`canReach`) salvo le persone, ordinate per distanza con 48 in più per quelle dietro;
  - `useThing(id)`: la usa se si usa, se no la prende se si può, se no la usa comunque;
  - `takeThing(id)`: va nello zaino (`stow`), o dallo zaino all'altro contenitore.
- `shared-ui/ThingPicker.kt`:
  - la scelta, con il giro per angolo sullo schermo e la memoria dell'ultima scelta finché l'Avatar non si muove;
  - nelle finestre, l'elenco delle cose dei contenitori aperti.
- `WorldView`: i tasti E, Y, X e P. Il contorno giallo e il nome della cosa scelta vengono da `Hover`.
- `PadAction`: tre azioni nuove, "Usa la cosa vicina", "Cosa prima"/"Cosa dopo" e "Prendi", da mettere sui tasti del pad nella scheda Comandi. I tasti di serie del pad non cambiano.

## 3. Test

`RealReachTest` (mappa 3):
- le cose a portata sono vicine e ordinate;
- "usa" su una cosa che si prende la mette nello zaino.

`ThingPickerTest`:
- il giro va in senso orario e torna all'inizio;
- la scelta si perde quando la cosa non è più a portata;
- nelle finestre si scorrono le cose aperte.

Prova completa 18 [OK].

## 4. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 37-1 | tutto: `inReach`, `useThing`, `takeThing`; `ThingPicker` nel mondo e nelle finestre; bersagli; tasti E, Y, X, P; azioni del pad; opzione; test; prova completa; "Fine della sessione 37" |

## Blocco 37-1 (fatto)

I due blocchi previsti sono diventati uno: scorrere nelle finestre usa lo stesso `ThingPicker`.

- `Orders.kt`: `inReach`, `useThing`, `takeThing`. `ThingPicker.kt`: `pick`, `pickInWindows`, `keep`.
- `WorldView`: `pickThing`, `useThing`, `takeThing`, `keepPicked`; contorno giallo e nome della cosa scelta nel mondo, cornice gialla in una finestra.
- Tasti **E** (usa la cosa vicina), **Y**/**X** (cosa prima/dopo), **P** (prendi). Azioni del pad "Usa la cosa vicina", "Cosa prima", "Cosa dopo", "Prendi", da assegnare nella scheda Comandi.
- Opzione **Scorrere le cose** (`scorrere_cose`, accesa; vale solo con *Comandi moderni*).
- `RealReachTest`, `ThingPickerTest` (3). 503 test, prova completa 18 [OK].

## Fine della sessione 37

Per la prova del maintainer (con *Comandi moderni* acceso):

1. **Prova completa**: deve dare 18 [OK].
2. **E**: vicino a una porta o a una persona, E la usa; vicino a una cosa da prendere, la mette nello zaino.
3. **Y / X**: scorrono le cose a portata con il contorno giallo e il nome; E usa quella scelta, P la prende.
4. **Finestre**: con lo zaino e un baule aperti, Y / X scorrono le cose delle finestre (cornice gialla); P sposta quella scelta fra zaino e baule.
5. **Pad**: nella scheda Comandi assegna "Usa la cosa vicina", "Cosa prima", "Cosa dopo" e "Prendi" a dei tasti e prova come sopra.
