# Sessione 17: il pad sul PC

*Scritto il 17 dicembre 2026.* Il maintainer ha chiesto quanto costa il pad (controller) sul PC e ha scelto di farlo **adesso, prima della partita lunga**, che diventa la sessione 18. Fino a oggi la decisione era "niente pad sul PC all'inizio" ([Fattibilità](04-fattibilita-tutto-kotlin.md#53-gamepad-sul-pc), [Sessione 7](17-sessione-7-mondo-nella-finestra.md)): ora si cambia.

Regola del maintainer (17 dicembre): **si fa sempre la cosa più semplice**, a meno di vantaggi evidenti di una soluzione più complessa.

## 1. Cosa deve succedere

Alla fine della sessione, nella **finestra**, con un pad collegato (Xbox, PlayStation, Steam Deck e gli altri che il sistema riconosce come pad):

- lo **stick sinistro** guida l'Avatar come la freccia del mouse: poco inclinato passi cauti, a metà cammina, tutto inclinato corre; anche la **croce** cammina (al passo);
- lo **stick destro** muove il **puntatore** del gioco; il puntatore è uno solo, di chi l'ha mosso per ultimo (mouse o pad);
- i **tasti** fanno quello che fanno mouse e tastiera, con la disposizione del fork:

| Tasto | In gioco | Nei menu |
| --- | --- | --- |
| A | tasto sinistro del mouse (clic guarda, due volte usa, tenuto trascina; in guardia colpisce e para) | conferma (clic sotto il puntatore) |
| B | chiude pagine e finestre (Backspace) | indietro (Esc) |
| X | usa quello che c'è sotto il puntatore (un doppio clic in una pressione) | |
| Y | zaino (I) | |
| LB | paperdoll (Z) | scheda precedente delle Opzioni |
| RB | estrae o ripone l'arma (C) | scheda seguente delle Opzioni |
| LT | salto (i due tasti del mouse) | |
| RT | tasto destro del mouse (l'Avatar va verso il puntatore; in guardia calcia) | |
| Start | menu (Esc) | indietro |
| Back/Select | diario (J) | indietro |
| L3 | la vista torna sull'Avatar (Home) | |
| R3 | il puntatore torna sull'Avatar | |
| Croce | cammina | sceglie e cambia (Opzioni, barra della quantità, risposte, pagine dei libri) |

- nelle **Opzioni**, scheda Comandi, quattro voci come il fork: **Pad** (sì/no), **Velocità del puntatore**, **Zona morta degli stick**, **Cammina con** (stick sinistro o destro);
- senza pad, o su un sistema dove la lettura non parte, il gioco va **come oggi**, senza avvisi.

Resta fuori: la vibrazione, le palette posteriori dello Steam Deck (il fork non le usa), le liste di pad da ignorare di Steam (`SDL_GAMECONTROLLER_IGNORE_DEVICES`), il pad su Android (fase 4: lì arriva dagli eventi standard e riusa la stessa logica).

## 2. Come si fa

Il fork ha il pad completo in `u8view/src/pad.rs` e `pad/app.rs` (circa 780 righe, con la libreria Rust `gilrs`). Si divide in due parti:

1. **La logica** (che tasto fa cosa, zona morta, camminata dallo stick, velocità del puntatore, un pad alla volta, niente pad senza il fuoco della finestra): Kotlin puro in `commonMain`, porting riga per riga con i test del fork. Vale anche per Android.
2. **La lettura del pad**: Compose Desktop non la sa fare, serve una libreria con codice nativo.

| Libreria | Pro | Contro |
| --- | --- | --- |
| **A. LWJGL 3.4.3, modulo GLFW** (`glfwGetGamepadState`) | Aggiornata (agosto 2026), usatissima; ha dentro la tabella dei pad di SDL (Xbox, PlayStation, Switch Pro, Steam Deck…) e dà tasti e stick già con i nomi Xbox; i file nativi per Windows, Linux e Mac arrivano da Maven Central (circa 150 KB per sistema più il nucleo); poche righe | Su Mac GLFW vuole il thread principale, che in Compose è di AWT: lì il pad non parte (il gioco va lo stesso) |
| B. Jamepad (SDL2) | Funziona anche su Mac | Ferma a marzo 2024; più pesante |
| C. JInput | Java puro con nativi | Vecchia, niente tabella dei pad: tasti diversi per ogni pad |

**Scelta dell'assistente: A**, la più semplice e aggiornata. GLFW non manda eventi per i pad: si chiede lo stato una volta per tick e si confronta con quello del tick prima (premuto, lasciato). Chi gioca su Mac usa mouse e tastiera, come oggi.

Il **puntatore del pad** non può spostare la freccia di sistema (Compose non lo permette, e su Android non c'è): quando lo muove il pad, la freccia di sistema si nasconde e il puntatore del gioco si disegna nell'immagine, nello stesso punto in cui il mouse lo farebbe vedere. Basta muovere il mouse per tornare alla freccia di sistema. Tutto il resto passa dalle **funzioni che usa già il mouse** (`click`, `press`, `grab`, `combatPress`, `rightPress`, …) e da quelle della tastiera (`backpack`, `escape`, `diary`, …): niente comandi nuovi nel gioco.

Nel **diario**, per scrivere un salvataggio serve un nome e il pad non scrive: come nel fork, il pad mette un nome pronto (`Giorno N`), che A conferma.

## 3. Scelte

### 3.1 Scelte dell'assistente

- **LWJGL GLFW** (punto 2), aggiunta a `:shared-ui` (jvmMain) e quindi alla finestra; versioni nel catalogo `libs.versions.toml`.
- **La disposizione dei tasti del fork**, senza scelta in più per il maintainer: è già pensata e provata, e somiglia a quella dei giochi d'azione per pad.
- **Un pad alla volta** come il fork (Steam può far vedere due volte lo stesso pad): segue quello che ha premuto per ultimo dopo 2 secondi di silenzio dell'altro.
- **Valori del fork**: velocità 0,5, zona morta 0,2, passi cauti fino a 0,35, corsa da 0,85.
- **Niente scelte per il maintainer** in questa sessione.

## 4. Classi e risorse

| # | Classe o file | Modulo | Cosa fa | Nuovo o cambiato |
| --- | --- | --- | --- | --- |
| 1 | `Pad.kt` | `:shared-ui` commonMain | Tasti, disposizione, zona morta, camminata dallo stick, puntatore, un pad alla volta, stato del pad | Nuovo |
| 2 | `Platform.kt`, `Platform.jvm.kt`, `GlfwPads.kt` | `:shared-ui` | `PadReader` e la lettura con GLFW (tasti e stick di ogni pad, premuto e lasciato) | Cambiati e nuovo |
| 3 | `Controls.kt` | `:shared-ui` | La camminata dal pad dopo i tasti e prima del mouse | Cambiato |
| 4 | `WorldView.kt`, `WorldScreen.kt` | `:shared-ui` | Il pad a ogni tick: tasti, puntatore disegnato, menu, Opzioni, barra, risposte, libri | Cambiati |
| 5 | `GameOptions.kt`, `OptionsPanel.kt` | `:shared-ui` | Le quattro voci del pad (`pad`, `pad_velocita`, `pad_zona_morta`, `pad_scambia`) | Cambiati |
| 6 | `gradle/libs.versions.toml`, `shared-ui/build.gradle.kts` | | LWJGL 3.4.3 con i nativi di Windows, Linux e Mac | Cambiati |

Se `WorldView.kt` (oggi 1.009 righe) cresce troppo, la parte del pad va in un file a sé (`PadInput.kt`, funzioni che lavorano su `WorldView`), come `pad/app.rs` nel fork.

## 5. Formati

Nessun formato nuovo. `opzioni.txt` ha quattro chiavi in più: `pad` (sì/no), `pad_velocita` (0,1-1), `pad_zona_morta` (0,05-0,5), `pad_scambia` (sì/no).

## 6. Test

| Test | Modulo | Gioco vero |
| --- | --- | --- |
| `PadTest`: i test del fork (otto direzioni a tre andature, zona morta rotonda, puntatore più veloce più si inclina e dentro la finestra, ogni tasto legato, un puntatore fermo non fa camminare, un pad alla volta, niente pad senza fuoco) | `:shared-ui` | No |
| `PadPlayTest`: con un lettore finto, lo stick fa camminare l'Avatar dopo la scena di Devon, Y apre lo zaino, B lo chiude, Start apre il menu, la croce cambia una voce delle Opzioni, A conferma una risposta sotto il puntatore | `:shared-ui` | Sì |
| `GameOptionsTest`: le quattro chiavi nuove si leggono e si scrivono | `:shared-ui` | No |

Nel container non c'è un pad vero: la prova con il pad in mano la fa il maintainer. Il lettore GLFW si prova nel container solo per dire "nessun pad" senza errori.

## 7. Casi limite

- **Pad staccato mentre si gioca**: si lascia tutto (l'Avatar si ferma, i tasti tenuti si lasciano), come nel fork.
- **La finestra perde il fuoco**: il pad non arriva più e si lascia tutto, una volta.
- **Due pad**: si segue uno alla volta (punto 3.1).
- **Libreria nativa che non si carica** (sistema strano, Mac): nessun pad, nessun avviso, il gioco va.
- **Mouse e pad insieme**: il puntatore è di chi l'ha mosso per ultimo; i tasti di tutti e due funzionano sempre.
- **Pad durante un filmato o i titoli**: un tasto qualsiasi li salta, come la tastiera.

## 8. Blocchi

| Blocco | Cosa si fa | Cosa si vede alla fine |
| --- | --- | --- |
| 17-1 | `Pad.kt` con i test del fork | Nei test: la logica del pad uguale al fork |
| 17-2 | LWJGL e `GlfwPads`, le voci nelle Opzioni, la camminata con gli stick e la croce, i tasti che sono comandi (B, Y, LB, RB, Start, Back, L3) | Nella finestra: con il pad si cammina e si aprono zaino, paperdoll, menu e diario |
| 17-3 | Il puntatore del pad disegnato, A, X, LT, RT, R3 come il mouse; croce e A/B nei menu, nelle Opzioni, nella barra, nelle risposte e nei libri; nome pronto nel diario | **Prova del maintainer**: si gioca tutto con il pad |

Se un blocco viene grosso si divide in due pezzi (a e b).

## Blocco 17-1: fatto

- `Pad.kt` in `:shared-ui` (commonMain), porting di `pad.rs` del fork senza la libreria: tasti (`Btn`), comandi (`PadCommand`), legami in gioco e nei menu (`BINDS`, `Act`, `Nav`), zona morta rotonda, camminata dallo stick (`stickWalk`, otto direzioni, passi cauti fino a 0,35, corsa da 0,85), puntatore spinto dallo stick (`movePointer`), `steer` e `aim`, un pad alla volta (`Follow`), lo stato del pad (`Pad`: stick, croce, tasti tenuti, fuoco della finestra) e l'interfaccia `PadReader` per la lettura della piattaforma (blocco 17-2).
- **Test**: `PadTest`, i 9 test del fork (il test delle liste di Steam non c'è, perché le liste restano fuori). 413 test.

## Blocco 17-2: fatto

- **LWJGL 3.4.3** (nucleo e GLFW, con i nativi di Windows, Linux, Mac Intel e Mac Arm) nel catalogo delle versioni e in `:shared-ui` (jvmMain).
- `GlfwPads` (jvmMain): apre GLFW (non sul Mac, e se non parte niente pad) e a ogni lettura confronta lo stato di ogni pad con quello di prima: tasti premuti e lasciati (i grilletti da metà corsa), pad staccati, stick del pad seguito. `platformPads()` in `Platform.kt` è la lettura della piattaforma.
- `PadInput` (commonMain, file a sé per non ingrossare `WorldView`): letto a ogni immagine da `WorldScreen` (con il fuoco della finestra) prima del tick; lapide, filmati e titoli (un tasto li salta), barra della quantità (croce, A prende, B lascia stare), Opzioni (croce sceglie e cambia, A fa girare, LB e RB cambiano scheda, B, Start e Back chiudono), menu (B, Start e Back indietro), e in gioco i comandi B, Y, LB, RB, Start, Back, L3. Spento nelle Opzioni il pad non preme più (i tasti tenuti si lasciano lo stesso).
- `Controls.padWalk`: stick o croce fanno camminare dopo i tasti e prima del mouse.
- Opzioni, scheda Comandi: **Pad**, **Velocità del puntatore**, **Zona morta degli stick**, **Cammina con**; chiavi `pad`, `pad_velocita`, `pad_zona_morta`, `pad_scambia`. Scheda Tasti: la parte Pad.
- Filmati e titoli: un tasto qualsiasi del pad li salta, come la tastiera (più semplice della regola del fork, che per i titoli vuole B, Start o Back).
- **Test**: `PadPlayTest` con un pad finto sul gioco vero (lo stick e la croce fanno camminare; Y, LB, B, Start, Back; le Opzioni con la croce e le spalle; le chiavi nel file; senza pad niente cambia e il lettore vero non si rompe). Nel container GLFW parte con lo schermo finto e non trova pad. 418 test.

## Blocco 17-3: fatto

- **Il puntatore del pad**: lo stick destro (o il sinistro con *Cammina con: Stick destro*) lo muove, più veloce più si inclina; quando è del pad la freccia di sistema si nasconde e il gioco disegna il suo puntatore nell'immagine (la freccia verso dove andrebbe l'Avatar, rossa in guardia, il mirino; nei menu il puntino, fotogramma 24). Basta muovere il mouse per riprendersi la freccia.
- **A** fa quello che fa il sinistro del mouse: clic guarda, due clic usano, tenuto e mosso trascina (cose e finestre), in guardia para e colpisce. **X** usa in una pressione (col mirino sceglie). **RT** è il destro (l'Avatar va verso il puntatore; in guardia calcia; sull'Avatar due volte l'arma). **LT** salta. **R3** porta il puntatore sull'Avatar.
- **Risposte**: con una domanda la croce porta il puntatore da una risposta all'altra, A sceglie.
- **Menu**: A prende la voce sotto il puntatore, la croce volta le pagine del diario, B, Start e Back tornano indietro. **Diario e nome**: il pad non scrive, quindi su un nome vuoto A mette un nome pronto (`Salvataggio N`, o `Avatar` per il nome) e un secondo A conferma.
- Nuove funzioni piccole: `WorldView.avatarPoint`, `answerStep`, il disegno del puntatore del pad; `ScriptOverlay.answerStep`; `MenuBook.suggest` e `DiaryBook.suggest`; `hiddenPointerIcon()` in `Platform.kt`.
- **Test**: `PadPlayTest` ora ha 8 test (in più: la croce sulle risposte e A; stick destro, R3, X sull'Avatar apre la paperdoll, RT tenuto, il mouse si riprende il puntatore; il diario con il nome pronto salva). 421 test, prova completa 18 `[OK]`. Schermata del puntatore del pad nei file del progetto (`immagini/puntatore-del-pad.png`).

## Fine della sessione 17

La sessione 17 è finita nel codice. La prova del maintainer, con un pad collegato al PC (Xbox, PlayStation o un altro che Windows riconosce):

1. Allineare il repository (`git fetch` e `git reset --hard origin/main`) e lanciare **prova completa**: 421 test e 18 `[OK]`. Gradle scarica LWJGL la prima volta.
2. Lanciare **finestra**: con il pad si salta il filmato, A sul libro sceglie la voce sotto il puntatore (che si muove con lo stick destro).
3. Nella scena di Devon: la croce va sulle risposte, A sceglie.
4. Dopo la scena: stick sinistro per camminare (poco, a metà, tutto), croce per camminare, LT per saltare, RT tenuto per andare verso il puntatore.
5. Y zaino, LB paperdoll, B chiude, X su una cosa la usa, A tenuto su una cosa e stick destro per trascinarla, R3 puntatore sull'Avatar, L3 vista sull'Avatar.
6. RB per l'arma, A colpisce e para, RT due volte calcia.
7. Start menu, Back diario: A su uno spazio, A mette "Salvataggio N", A salva. Opzioni (F1 o dal menu): la croce, LB e RB, le quattro voci del pad nella scheda Comandi.
8. Muovere il mouse: torna la freccia di sistema; mouse e tastiera funzionano come prima.

Se il pad non fa niente: controllare la voce **Pad** nelle Opzioni; se ancora niente, dirlo all'assistente con il nome del pad.

## Aggiunta: la scheda Pad nelle Opzioni

Il maintainer ha chiesto (17 dicembre) una pagina del pad nelle Opzioni: **solo spiegazione** se cambiare i tasti è difficile. Si fa la cosa più semplice: una sesta scheda, **Pad**, che elenca cosa fa ogni tasto in gioco e nei menu (come la scheda Tasti, che non ha più la parte del pad). Le quattro voci del pad restano nella scheda Comandi. **Cambiare i tasti** non si fa: vorrebbe una tabella dei legami nel file delle opzioni, una pagina per "premi il tasto nuovo" e i controlli dei doppioni, per un vantaggio piccolo (la disposizione del fork è quella dei giochi per pad); se servirà, si aggiunge dopo. Test: le sei schede e le righe stanno nelle loro misure. 421 test.
