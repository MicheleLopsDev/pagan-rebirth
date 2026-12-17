# Sessione 25: i tasti del pad si cambiano

*Scritto il 17 dicembre 2026.* L'ultimo punto della lista del maintainer: "magari rimappatura tasti" (punto 8 di PROBLEMI). Dopo questa sessione riprendono le migliorie di PaganRebuild, a partire dal blocco 22-2 lasciato a metà.

## 1. Cosa deve succedere

Nelle Opzioni, scheda **Comandi**, sotto le voci del pad, una riga per ognuno degli otto tasti che si possono cambiare: **A, B, X, Y, LB, RB, LT, RT**. Con sinistra e destra (o il clic) la riga fa girare quello che il tasto fa in gioco:

| Azione | Cosa fa | Di serie su |
| --- | --- | --- |
| Clic | il sinistro del mouse (guarda, usa, trascina; in guardia para e colpisce) | A |
| Chiudi | chiude pagine e finestre | B |
| Usa o colpisci | usa quello sotto il puntatore; in guardia colpisce e, tenuto, para | X |
| Zaino | apre lo zaino | Y |
| Paperdoll | apre la paperdoll | LB |
| Salta o calcia | salta; in guardia calcia | RB |
| Arma | estrae o ripone l'arma | LT |
| Niente | niente | RT |

Un'ultima riga, **Tasti del pad di serie**, rimette lo schema di serie. Le scelte si scrivono in `opzioni.txt` (`pad_a = clic`, `pad_rb = salta`, ...).

Quello che non cambia, perché serve a non restare bloccati: nei menu, nelle Opzioni, nel diario e nella barra della quantità A conferma e B torna indietro sempre; Start apre il menu, Back il diario e le combinazioni con Back restano; stick, croce, L3 e R3 come prima. Un'azione può stare su due tasti, e un tasto può non fare niente.

## 2. Come si fa

1. **`Pad.kt`**: `enum class PadAction(val key: String, val act: Act)` con le otto azioni; `REMAPPABLE` = gli otto tasti; `DEFAULT_ACTIONS` lo schema di oggi. `Pad.actions: Map<Btn, PadAction>` (di serie `DEFAULT_ACTIONS`) e `Pad.act(b)`: per i tasti che si cambiano l'azione scelta, per gli altri quella di `BINDS`. `BINDS` resta per la navigazione dei menu (`nav`).
2. **`PadInput`**: dove oggi usa `bind(b).act` usa `pad.act(b)`; `bind(b).nav` resta.
3. **`GameOptions.padActions`** (mappa, di serie `DEFAULT_ACTIONS`): una riga `pad_<tasto> = <azione>` per tasto; valori sconosciuti lasciano quello di serie. `PadInput.apply` la passa al pad.
4. **Opzioni**: le voci `PAD_A` ... `PAD_RT` e `PAD_RESET` in fondo alla scheda Comandi; il valore è il nome dell'azione. La scheda **Pad** (l'elenco dei tasti) dice "di serie: si cambiano nella scheda Comandi".

## 3. Test

- `PadTest`: `act` dà lo schema di serie; con una mappa diversa il tasto fa l'azione nuova, e `nav` non cambia.
- `GameOptionsTest`: le righe `pad_*` si scrivono e si rileggono; una riga sbagliata resta di serie.
- `PadPlayTest`: con Y messo su Salta o calcia, Y fa saltare e non apre lo zaino; A nel menu conferma anche se in gioco fa altro; **Tasti del pad di serie** rimette tutto.
- Prova completa 18 [OK].

## 4. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 25-1 | `PadAction`, `Pad.actions`/`act`, `PadInput`, opzioni `pad_*`; `PadTest`, `GameOptionsTest` |
| 25-2 | Le righe nelle Opzioni, la riga di serie, la scheda Pad; `PadPlayTest`; prova completa; "Fine della sessione 25" |

## Blocco 25-1 (fatto)

- `Pad.kt`: `PadAction` (chiave, nome, azione), `REMAPPABLE`, `DEFAULT_ACTIONS` (preso da `BINDS`), `Pad.actions` e `Pad.act(b)`.
- `PadInput`: l'azione in gioco viene da `pad.act(b)`, la navigazione dei menu da `bind(b).nav`; `apply` passa `padActions`.
- `GameOptions.padActions`: righe `pad_a` ... `pad_rt`; un valore sconosciuto resta quello di serie.
- Test: `PadTest` (azione scelta, menu e Start invariati), `GameOptionsTest` (righe scritte e rilette).

## Blocco 25-2 (fatto)

- Opzioni, scheda Comandi: le righe **Tasto A** ... **Tasto RT** (il valore è il nome dell'azione; sinistra e destra la fanno girare) e **Tasti del pad di serie** (dice "Sì" quando lo schema è quello di serie, "Rimetti" altrimenti; premuta lo rimette). `OptionsPanel.PAD_BUTTONS` lega le righe ai tasti.
- La scheda Pad dice che lo schema elencato è quello di serie e che i tasti si cambiano nella scheda Comandi.
- `PadPlayTest`: Y messo su Salta o calcia salta e non apre lo zaino; con A su Chiudi, Start apre il menu e B torna indietro; di serie rimette tutto, anche nel pad. 460 test, prova completa 18 [OK].

## Fine della sessione 25

Prova per il maintainer (una sola, con la configurazione **finestra** o con la versione per il PC):

1. Opzioni (F1 o Start, poi Opzioni), scheda **Comandi**, in fondo: le righe **Tasto A** ... **Tasto RT** mostrano lo schema di oggi. Cambia per esempio **Tasto Y** in *Salta o calcia*: in gioco Y salta (in guardia calcia).
2. Nei menu A conferma e B torna indietro comunque, qualunque cosa facciano in gioco.
3. Chiudendo e riaprendo il gioco lo schema resta. **Tasti del pad di serie** lo rimette com'era.
