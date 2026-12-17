# Sessione 26: contorno dell'Avatar, allenamento, dormire fino a un'ora

*Scritto il 17 dicembre 2026.* Riprendono le migliorie di PaganRebuild ([docs/30](30-migliorie-da-paganrebuild.md)) dopo la lista dei problemi (sessioni 23-25) e il blocco 22-2. Il maintainer ha chiesto di farle tutte, dalla più semplice, e di fermarsi prima della versione Android. Questa sessione fa tre migliorie piccole: **#12 contorno dell'Avatar**, **#15 allenamento**, **#16 dormire fino a un'ora**.

La #13 (bagliore delle cose magiche indossate) nel riferimento è una parte del vestito dell'Avatar (`outfit.rs`): si fa con la #26 (armatura sull'Avatar), che ridisegna le stesse immagini.

## 1. Cosa deve succedere

| # | Miglioria | Come si vede | Opzione (di serie come il riferimento) |
| --- | --- | --- | --- |
| 12 | **Contorno dell'Avatar** | Quando qualcosa sta davanti all'Avatar (un muro, un albero, l'orlo di un tetto) e lo copre abbastanza, attraverso quella cosa si vede il suo contorno azzurro chiaro, con l'interno appena colorato. Compare dopo un attimo (0,3 secondi coperto) e arriva e se ne va piano (0,2 secondi), così passando dietro una colonna non lampeggia | **Contorno dell'Avatar** (scheda Grafica, `contorno_avatar`): *Mai*, *25%*, *50%*, *80%* (di serie), *100%*: quanto deve essere coperto perché compaia |
| 15 | **Allenamento** | Nella finestra dell'Avatar (paperdoll), dopo il numero di forza, intelligenza e destrezza, una barretta d'oro dice quanto manca al prossimo punto (piena e più chiara al massimo). Col puntatore su una di quelle righe, sotto la finestra due righe: "Forza 14: 230 punti su 650 per arrivare a 15, prima con la fortuna" e che cosa la fa crescere | **Allenamento** (scheda Gioco, `allenamento`, acceso) |
| 16 | **Dormire fino a un'ora** | Il letto e il giaciglio chiedono nell'originale "per quanti periodi" (da 0 a 5, quattro ore l'uno). Con l'opzione la domanda la fa l'Avatar: "Sono le 14. Dormire fino a..." e le risposte sono le ore dei prossimi cinque periodi ("le 16", "le 20", "mezzanotte", ...) e "Non dormire". Lo script del letto fa il resto come prima (lo schermo scuro, la salute), solo l'ora a cui ci si sveglia è quella scelta | **Dormire fino a un'ora** (scheda Gioco, `dormire_fino`, acceso) |

Per il #16 le ore al posto dei nomi dei periodi del gioco (nel riferimento "Bloodwatch", "FirstEbb"...): sono testo del gioco, che nel repository non si mette; le ore si capiscono in tutte e due le lingue. In inglese la domanda è "It is 14:00. Rest until..." e le risposte "16:00", ..., "Do not rest".

## 2. Come si fa

1. **Contorno** (`shared-ui/AvatarOutline.kt`, porting di `silhouette.rs`): dopo il mondo, le luci e le barre (non girata, come le chiavi nascoste: la vista girata disegna le figure in un altro modo), la voce dei `PaintMarks` dell'Avatar, i pixel del suo fotogramma (come le chiavi nascoste, `SpriteSheet.framePixels`, specchiato se serve) e quelli dove gli `ids` dicono un'altra cosa. Se i coperti sono almeno la parte scelta (una volta comparso basta la metà), dopo 9 tick si accende piano (6 tick); i pixel coperti del bordo vanno verso l'azzurro (200, 225, 255) per 210/256, quelli dentro per 64/256, per la forza del momento. Il conto dei tick viene dal `GameTick.tick`.
2. **Allenamento**: `GameTick.growth` (già c'è: i punti verso il prossimo, forza, destrezza, intelligenza) reso leggibile; `STAT_GROWTH` = 650 e `STAT_MAX`. In `GumpWindows`, dove si disegnano i numeri della paperdoll, la barretta 8 x 5 (`draw_gauge` del riferimento: bordo e solco scuri, oro fin dove arriva, oro chiaro quando è piena) a x 146 dalla finestra, dopo il numero (da noi i numeri sono centrati a x 136: tra i due punti e il numero non c'è posto), alla riga di forza, intelligenza e destrezza. Il suggerimento sotto la finestra con il carattere 0 su un riquadro scuro, quando il puntatore è sulla riga (x da 88 a 150 nella finestra).
3. **Sonno** (`GameSession`): una frase di un letto (shape 534, 175, 196) che comincia con "Rest for how many periods" diventa dell'Avatar, con la domanda nuova; la domanda dopo con le risposte "0".."5" mostra le cinque ore e "Non dormire". La risposta scelta va allo script come "1" (dorme) o "0" (non dorme), e `GameTick.sleepUntil` tiene l'ora: la `SetHour` che lo script manda dopo si fa con quella.

## 3. Test

- `AvatarOutlineTest` (shared-ui, mondo vero): con l'Avatar dietro una cosa grande messa davanti a lui, dopo 15 tick ci sono pixel azzurrini sul suo fotogramma; spenta (*Mai*) niente; scoperto se ne va.
- `PracticeTest`: la barretta riempita in proporzione ai punti, piena al massimo; il suggerimento dice i punti giusti.
- `SleepTest` (sessione, gioco vero): la frase e la domanda di un letto (date a mano: all'inizio del gioco i letti dicono che non è il momento di riposare) vengono dall'Avatar con le cinque ore; scegliendo la seconda, la `SetHour` dello script porta all'ora scelta; "Non dormire", le frasi di altre cose e l'opzione spenta restano come sono.
- Prova completa 18 [OK] (le prove col fork non cambiano: tutto sta nella finestra o è spento senza finestra).

## 4. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 26-1 | Contorno dell'Avatar: `AvatarOutline.kt`, opzione; `AvatarOutlineTest` |
| 26-2 | Allenamento: barrette e suggerimento nella paperdoll, opzione; `PracticeTest` |
| 26-3 | Dormire fino a un'ora: domanda, risposte, ora scelta, opzione; `SleepTest`; prova completa; "Fine della sessione 26" |

## Blocco 26-1 (fatto)

- `shared-ui/AvatarOutline.kt`: la figura dell'Avatar dai segni (fotogramma, specchiato se serve), i pixel coperti, l'attesa di 9 tick, la comparsa e la scomparsa in 6 tick; bordo verso l'azzurro per 210/256, interno per 64/256.
- `WorldView`: i segni si chiedono anche per il contorno; dopo le chiavi nascoste la voce dell'Avatar e `draw` con il tick del gioco; `outlinedPixels` per le prove.
- Opzione **Contorno dell'Avatar** (scheda Grafica, `contorno_avatar`): *Mai*, *25%*, *50%*, *80%* (di serie), *100%*.
- `AvatarOutlineTest`: con un albero copiato davanti all'Avatar (lo copre per poco più della metà, quindi con il 50%) il contorno non c'è subito, c'è dopo un attimo, spento no, tolto l'albero se ne va.

## Blocco 26-2 (fatto)

- Motore: `STAT_MAX` e `STAT_GROWTH` pubblici, `GameTick.practice(stat)`.
- `GumpWindows`: `practice` (punti di forza, intelligenza, destrezza o null), la barretta 8 x 5 a x 146 nelle prime tre righe della paperdoll dell'Avatar (piena al massimo), `practiceRow(x, y)` (solo se la paperdoll è in cima in quel punto) e `drawPracticeHint` (due righe col carattere 0 su un riquadro scuro, sotto la finestra o sopra se sotto non c'è posto).
- `GameSession.showPractice` e `drawWindows(target, pointer)`; `WorldView` passa il punto del puntatore.
- Opzione **Allenamento** (scheda Gioco, `allenamento`, acceso).
- `PracticeTest`: le tre righe si trovano, col puntatore sopra il suggerimento si vede, spenta niente. Immagine: `immagini/allenamento.png` nella cartella del progetto. 464 test.

## Blocco 26-3 (fatto)

- `shared-ui/SleepUntil.kt` (porting di `sleep.rs`): la frase "Rest for how many periods" di un letto (shape 534, 175, 196) diventa dell'Avatar con l'ora di adesso; la domanda con "0".."5" mostra le ore d'inizio dei prossimi cinque periodi e "Non dormire", e allo script manda "1" o "0"; `answered` dà l'ora scelta.
- `GameSession`: `sleepUntilOn`, `italian`; `shownAt` passa da `SleepUntil`; `ScriptOverlay.onAnswer` (clic e tasti numerici) dice la risposta scelta, che mette `GameTick.sleepUntil`. `GameTick`: la prossima `SetHour` usa `sleepUntil`; `hours` (ore di gioco adesso).
- Opzione **Dormire fino a un'ora** (scheda Gioco, `dormire_fino`, acceso). Le frasi sono in italiano con la lingua italiana, in inglese altrimenti; ore al posto dei nomi dei periodi.
- `SleepTest`. 466 test, prova completa 18 [OK].

## Fine della sessione 26

Prova per il maintainer (una sola, con la configurazione **finestra** o con la versione per il PC):

1. **Contorno dell'Avatar**: cammina dietro un albero o un muro alto: dopo un attimo si vede il contorno azzurro dell'Avatar attraverso, e se ne va piano quando esce. Opzioni, scheda Grafica, **Contorno dell'Avatar**: *Mai*, *25%*, *50%*, *80%* (di serie), *100%*, quanto deve essere coperto.
2. **Allenamento**: apri la paperdoll (Z o LB): dopo i numeri di forza, intelligenza e destrezza c'è una barretta d'oro; col puntatore su una di quelle righe, sotto la finestra quanti punti mancano e cosa la fa crescere. Opzione **Allenamento** (scheda Gioco).
3. **Dormire fino a un'ora**: più avanti nel gioco, quando si può dormire, un letto o il giaciglio fa chiedere all'Avatar "Sono le 14. Dormire fino a..." con cinque ore e "Non dormire"; ci si sveglia all'ora scelta. Opzione **Dormire fino a un'ora** (scheda Gioco).

Immagine: `immagini/allenamento.png` nella cartella del progetto.
