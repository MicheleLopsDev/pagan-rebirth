# Manuale del gioco

*Scritto il 18 dicembre 2026.* Questo è il manuale di Pagan Rebirth sul PC: come si gioca, i tasti, il pad e **a cosa serve ogni opzione**. Non parla della storia di Ultima VIII, che è quella del gioco originale (per quella c'è il manuale del CD). Le decisioni tecniche dietro ogni opzione sono nei documenti delle sessioni, indicati in fondo a ogni sezione.

## 1. Prima di giocare

- Serve una copia del gioco originale: il programma estrae grafica, suoni e testi dalla cartella del gioco installato (vedi [games/LEGGIMI.md](../games/LEGGIMI.md) e il `LEGGIMI.txt` della release). Nessun file del gioco è nel repository.
- Il gioco parte **a schermo intero**. F11 o Alt+Invio (sul pad Back + Start) passano alla finestra, e la scelta si ricorda. In finestra, dimensione e posizione si ricordano in `games/u8/finestra.txt`.
- All'avvio, se ci sono salvataggi, si apre il diario: si sceglie una partita da continuare o una partita nuova. La partita nuova parte col filmato iniziale e il nome dell'Avatar, come l'originale.
- Le opzioni si aprono con **F1** (o dalla voce Opzioni del menu, Esc). Si salvano da sole in `games/u8/opzioni.txt`, accanto al programma, e restano alla volta dopo. Fra parentesi, nelle tabelle, c'è la chiave di quel file.

## 2. I comandi

### 2.1 Tastiera

| Tasto | Cosa fa |
| --- | --- |
| Frecce o WASD | cammina (con Maiuscolo corre) |
| Spazio | salta |
| C | estrae o ripone l'arma |
| F, G (in guardia) | colpisce, calcia |
| Ctrl tenuto (in guardia) | para |
| 1-9 | sceglie una risposta nei dialoghi |
| 1-5 | bevono le pozioni (con l'Inventario migliore) |
| Invio | fa passare la frase che si sta leggendo |
| I | apre lo zaino |
| Z | la paperdoll (la finestra dell'Avatar) |
| K, B, R | usano portachiavi, sacco a pelo, oggetto del richiamo |
| E | usa la cosa vicina (comandi moderni) |
| Y, X | scelgono la cosa prima o dopo fra quelle a portata (comandi moderni) |
| P | prende la cosa scelta (comandi moderni) |
| Q | il diario delle missioni |
| O | la mappa con guida |
| T | tetti: si vedono, si nascondono |
| L | luci accese o spente |
| Virgola, Punto | girano la vista (con la Vista ruotabile accesa) |
| F2 | filtro grafico: Pixel, xBR, CRT |
| + e - | zoom |
| PagSu, PagGiù | guardano le altre mappe (a gioco fermo); Home torna all'Avatar |
| Backspace | chiude pagine, frasi e finestre |
| Esc | il menu del gioco (e chiude quello che è aperto) |
| J | il diario per salvare e caricare |
| F7, F8 | salvataggio e caricamento al volo |
| F1 | le Opzioni |
| F11, Alt+Invio | finestra o schermo intero |
| Alt+X | esce dal gioco |

### 2.2 Mouse

| Mouse | Cosa fa |
| --- | --- |
| Clic | guarda una cosa (dice cos'è) |
| Doppio clic | la usa: porte, leve, libri, persone con cui parlare |
| Trascinare | sposta una cosa (nel mondo, nello zaino, sulla paperdoll) o, sul vuoto, la vista |
| Destro tenuto | l'Avatar cammina verso il puntatore (corre se è lontano) |
| I due tasti insieme | salta |
| Doppio destro sull'Avatar | estrae o ripone l'arma |
| In guardia: doppio sinistro | colpisce; il sinistro tenuto para; il doppio destro calcia |
| Rotella | zoom |

Con i **comandi moderni** accesi il mouse cambia: vedi 3.3.

### 2.3 Pad

Il pad funziona sul PC (Windows e Linux) con lo schema di serie qui sotto. Gli otto tasti A, B, X, Y, LB, RB, LT, RT si possono cambiare nella scheda **Comandi** (vedi 3.3).

| Pad | Cosa fa |
| --- | --- |
| Stick sinistro | cammina (poco inclinato al passo, a metà cammina, tutto corre) |
| Croce | cammina al passo; nei dialoghi porta il puntatore sulle risposte |
| Stick destro | muove il puntatore |
| A | come il sinistro del mouse: guarda, usa, trascina |
| X | usa quello sotto il puntatore; in guardia colpisce, tenuto para |
| RB | salta; in guardia calcia |
| LT | estrae o ripone l'arma |
| B | chiude pagine e finestre |
| Y | apre lo zaino |
| LB | la paperdoll |
| RT | niente (libero per un'azione a scelta) |
| Start | il menu del gioco |
| Back | il diario |
| Back + LB, RB | girano la vista |
| Back + Y | luci accese o spente |
| Back + X | filtro grafico |
| Back + Start | finestra o schermo intero |
| L3 | la vista torna all'Avatar |
| R3 | il puntatore sull'Avatar |

Nei menu: A sceglie, B, Start e Back tornano indietro, la croce cambia risposte, valori e pagine, LB e RB cambiano scheda nelle Opzioni.

### 2.4 Tocco (Android)

Sul telefono i comandi moderni si accendono da soli la prima volta.

| Gesto | Cosa fa |
| --- | --- |
| stick in basso a sinistra | l'Avatar cammina nella direzione del dito; verso il bordo corre |
| tocco su una cosa, una persona, un nemico | la usa, ci parla, lo attacca (se è lontana l'Avatar ci va) |
| tocco a terra | l'Avatar cammina lì |
| dito tenuto a terra | l'Avatar segue il dito |
| dito tenuto su una cosa | la guarda |
| trascinare | sposta cose e finestre; a terra sposta la vista |
| due dita | zoom |
| tasto Indietro | come Esc |
| colonna di bottoni | Zaino, Figura, Mappa, Missioni, Menu |
| tasti del pad A, B, X, Y, LB, RB, LT, RT | fanno quello che fanno sul pad (le azioni della scheda Comandi, scritte sotto la lettera): di serie X usa o colpisce (tenuto para), RB salta o calcia, LT estrae l'arma |
| Indietro (in alto a sinistra, con menu, Opzioni o mappa aperti) | come Esc |

Stick e colonna si spostano tenendo il dito fermo mezzo secondo al centro dello stick o su un bottone e trascinando; ogni tasto del pad si sposta da solo tenendolo fermo un secondo fuori dalla guardia. Il posto resta. Con l'app in secondo piano il gioco si salva al volo e tace. Un pad Bluetooth o USB funziona come sul PC.

## 3. Le opzioni

Il pannello delle Opzioni ha sei schede: **Grafica**, **Suono**, **Comandi**, **Gioco**, **Tasti** e **Pad**. Le ultime due riassumono soltanto i comandi. Con le frecce si sceglie una riga e se ne cambia il valore, Tab cambia scheda, Esc chiude. Si può fare tutto anche col mouse. Mentre le Opzioni sono aperte il gioco è fermo.

Molte opzioni vengono da PaganRebuild di scareglow23 (le "migliorie" di [docs/30](30-migliorie-da-paganrebuild.md)). Di serie sono come lì, salvo quando cambierebbero quello a cui si è abituati con l'originale. Ogni miglioria si può spegnere, e allora il gioco torna come l'originale.

### 3.1 Grafica

| Opzione (chiave) | Di serie | A cosa serve |
| --- | --- | --- |
| **Zoom** (`zoom`) | auto | quanto sono grandi i pixel del gioco. In automatico si sceglie in base alla finestra; + e - o la rotella lo cambiano |
| **Schermo intero** (`fullscreen`) | Sì | gioca a tutto schermo; No apre una finestra |
| **Luminosità** (`gamma`) | 1.0 | schiarisce o scurisce l'immagine (da 0,3 a 3), per monitor scuri o stanze luminose |
| **Filtro** (`filtro`) | Pixel | come si ingrandisce l'immagine: Pixel netti come l'originale, xBR che smussa i bordi, CRT che imita un vecchio monitor con le righe (F2) |
| **Luci** (`luci`) | Sì | il giorno e la notte: di notte il mondo si scurisce e lampade, fuochi e lava fanno luce intorno (L) |
| **Ombre delle lampade** (`ombre_lampade`) | Sì | la luce di una lampada non passa i muri. Se il gioco va a scatti in città di notte, spegnerla aiuta |
| **Vista ruotabile** (`vista_ruotabile`) | No | permette di girare la vista di un quarto con Virgola e Punto (sul pad Back + LB/RB), per vedere dietro i muri. È sperimentale: con la vista girata alcune migliorie non si vedono |
| **Tempesta** (`tempesta`) | Leggera | i colori del mondo durante la pioggia dopo Hydros: Originale (grigi slavati come il DOS), Leggera (un po' più scuri e pallidi con un velo azzurro), Nessuna (colori normali) |
| **Salute dei nemici** (`salute_nemici`) | Sì | una barretta sopra chi combatte contro l'Avatar dice quanta salute gli resta |
| **Contorno dell'Avatar** (`contorno_avatar`) | 80% | quando l'Avatar passa dietro un muro, un albero o un tetto, il suo contorno azzurro si vede attraverso. Il valore dice quanto deve essere coperto perché compaia (Mai lo spegne) |
| **Minimappa** (`minimappa`) | Sì | una piccola mappa dei dintorni in alto a destra: l'Avatar è il punto giallo, i nemici sono rossi, le altre persone chiare |
| **Ombre delle figure** (`ombre`) | Sì | sotto il cielo, persone e creature fanno un'ombra a terra che segue il sole |
| **Armatura sull'Avatar** (`armatura`) | Sì | la tunica dell'Avatar prende i colori dell'armatura che indossa (cuoio, maglia, piastre...) |
| **Elmo sull'Avatar** (`elmo`) | Sì | la testa dell'Avatar mostra l'elmo che indossa |
| **Bagliore delle cose magiche** (`bagliore_magico`) | Sì | i pezzi magici indossati hanno la linea blu al bordo, come le loro immagini a terra |
| **Movimento morbido** (`movimento_morbido`) | Sì | l'Avatar e la vista scivolano da un punto all'altro invece di andare a scatti |

### 3.2 Suono

| Opzione (chiave) | Di serie | A cosa serve |
| --- | --- | --- |
| **Musica** (`music`) | Sì | la musica del gioco |
| **Volume** (`volume`) | 100% | il volume generale di effetti, voci e filmati |
| **Effetti sonori** (`effects`) | Sì | i suoni del mondo: porte, colpi, magie |
| **Passi** (`footsteps`) | Sì | il rumore dei passi dell'Avatar |
| **Voci** (`voices`) | Sì | le voci parlate dei dialoghi |
| **Suoni di sottofondo** (`ambience`) | 50% | quanto forti sono i suoni che si ripetono (fuochi, acqua, vento) |
| **Fanfara della vittoria** (`fanfara`) | Sì | la musichetta quando l'Avatar vince un combattimento |
| **Suono più pulito** (`suono_pulito`) | Sì | toglie fruscio e scatti dai suoni campionati dell'originale |
| **Musica con SoundFont** (`musica_soundfont`) | Sì | la musica suona con gli strumenti di un SoundFont (un file `.sf2` messo nella cartella `games/u8/soundfonts`), molto più belli di quelli di Java. Senza un file `.sf2` non cambia niente |
| **Suono nello spazio** (`suono_spazio`) | Sì | i suoni vengono da destra o da sinistra secondo dove sono rispetto all'Avatar, e si sentono più piano da lontano |

### 3.3 Comandi

| Opzione (chiave) | Di serie | A cosa serve |
| --- | --- | --- |
| **Tasti del mouse** (`left_handed`) | Destrimani | Mancini scambia il tasto sinistro e il destro |
| **Pad** (`pad`) | Sì | usa il pad, se è collegato |
| **Velocità del puntatore** (`pad_velocita`) | 0.5 | quanto corre il puntatore mosso dallo stick |
| **Zona morta degli stick** (`pad_zona_morta`) | 0.2 | quanto inclinare uno stick prima che conti: alzarla se l'Avatar o il puntatore si muovono da soli (pad un po' consumato) |
| **Cammina con** (`pad_scambia`) | Stick sinistro | quale stick fa camminare; l'altro muove il puntatore |
| **Tasti lungo le strade** (`tasti_strade`) | No | gira frecce e WASD di un ottavo, così le strade e i muri, che nella vista vanno di sbieco, si seguono con un tasto solo |
| **Salto mirato** (`salto_mirato`) | Sì | dove arriverebbe un salto verso il puntatore compare un anello giallo tratteggiato; saltando col pad (o col mouse) l'Avatar salta lì. Spazio salta sempre in avanti |
| **Comandi moderni** (`comandi_moderni`) | No | il mouse come nei giochi di oggi: un clic usa una cosa (se è lontana l'Avatar ci va), un clic a terra fa camminare, il destro guarda. Accende anche le quattro righe qui sotto. Spenta, il mouse è quello dell'originale |
| **Clic per camminare** (`clic_cammina`) | Sì | con i comandi moderni, un clic a terra manda l'Avatar lì a piedi, girando intorno agli ostacoli |
| **Tenere per seguire** (`tenere_segue`) | Sì | con i comandi moderni, tenendo premuto il sinistro l'Avatar segue il puntatore |
| **Scorrere le cose** (`scorrere_cose`) | Sì | con i comandi moderni, Y e X (o le azioni del pad) scelgono una dopo l'altra le cose a portata, contornate di giallo; E le usa, P le prende |
| **Combattere a clic** (`combattere_a_clic`) | Sì | con i comandi moderni, un clic su un nemico estrae l'arma, va da lui e colpisce; tenere premuto continua a colpire; F attacca il nemico più vicino |
| **Tasto A ... Tasto RT** | come 2.3 | l'azione di ogni tasto del pad. Le azioni sono: Clic, Chiudi, Usa o colpisci, Zaino, Paperdoll, Salta o calcia, Arma, Usa la cosa vicina, Cosa prima, Cosa dopo, Prendi, Pozione di salute, Diario delle missioni, Mappa con guida, Niente |
| **Bottoni a tocco** (`bottoni_tocco`) | Sì | solo su Android: stick e bottoni sullo schermo; spenti per giocare con un pad o una tastiera |
| **Trasparenza tocco** (`tocco_trasparenza`) | 40% | quanto si vede attraverso stick e bottoni, da 0% a 90%; i loro posti sono `tocco_stick`, `tocco_bottoni` e `tocco_a` ... `tocco_rt` |
| **Bottoni in riga** (`bottoni_in_riga`) | No | solo su Android: Zaino, Figura, Mappa, Missioni e Menu in riga invece che in colonna |
| **Tasti del pad di serie** | Sì | dice se lo schema è quello di serie; se no, premuta lo rimette |

### 3.4 Gioco

| Opzione (chiave) | Di serie | A cosa serve |
| --- | --- | --- |
| **Arrampicata** (`climbing`) | Classica | come si sale su tronchi, cancellate, ringhiere e merli: Classica come l'originale, Migliorata come il fork Rust, più tollerante |
| **Lingua** (`lingua`) | Italiano | la lingua dei testi del gioco: Italiano (se c'è il foglio della traduzione) o English. Le frasi che mancano nella traduzione restano in inglese |
| **Nemici attenti** (`nemici_attenti`) | Sì | le creature in guardia notano l'Avatar da più lontano, come nel riferimento |
| **Tregua nei dialoghi** (`tregua`) | Sì | mentre si legge una domanda o si parla, chi vuole attaccare l'Avatar si ferma e aspetta |
| **Correzioni delle mappe** (`correzioni_mappe`) | Sì | corregge tre errori nei dati delle mappe dell'originale (buchi nel pavimento nelle grotte del vulcano e nelle Catacombe superiori) |
| **Chiavi nascoste** (`chiavi_nascoste`) | Sì | una chiave nascosta sotto qualcosa (uno scheletro) mostra un contorno d'oro; un clic sulla cosa che la copre la prende |
| **Inventario migliore** (`inventario_migliore`) | Sì | lo zaino dell'Avatar diventa a caselle e pagine, con le cose uguali in pila e il numero a vista; i tasti 1-5 bevono le pozioni. I salvataggi restano quelli dell'originale |
| **Diario delle missioni** (`diario_missioni`) | Sì | Q apre un diario con le missioni iniziate e quello che l'Avatar ha scoperto; quando si aggiunge una voce compare "Diario: titolo" |
| **Mappa con guida** (`mappa_guida`) | Sì | O apre la mappa grande della zona dove sei, a gioco fermo. Scelto un luogo dell'elenco (o un punto della mappa), la strada si vede a terra con rombi gialli fino a "Sei arrivato". I luoghi delle altre mappe sono solo elencati. "Ferma la guida" toglie i segni |
| **Domanda del richiamo** (`richiamo_avatar`) | Sull'Avatar | dove compare la domanda dell'oggetto del richiamo ("dove vuoi andare?"): sull'Avatar, dove compaiono le risposte, o sull'oggetto come nell'originale |
| **Sfondo delle frasi** (`sfondo_frasi`) | Sì | le frasi dei dialoghi hanno dietro uno sfondo scuro, come le risposte, e si leggono meglio |
| **Frasi** (`frasi`) | Lente | il ritmo delle frasi: A tasto (restano finché non premi Invio, A o un clic), Normali (come l'originale), Lente (restano di più) |
| **Sotto il puntatore** (`sotto_puntatore`) | Contorno e nome | cosa si vede sulle cose sotto il puntatore: Niente, un contorno giallo, o il contorno e il nome |
| **Testo** (`testo`) | Originale | la grandezza di frasi, nomi e risposte: Originale o Grande (doppia) |
| **Allenamento** (`allenamento`) | Sì | nella paperdoll una barretta dice quanto manca al prossimo punto di forza, intelligenza e destrezza; col puntatore sopra si legge cosa le fa crescere |
| **Dormire fino a un'ora** (`dormire_fino`) | Sì | il letto chiede fino a che ora dormire ("le 16", "mezzanotte"...) invece di quanti periodi |
| **Mostri che appaiono piano** (`mostri_sfumati`) | Sì | le creature che nascono dalle uova compaiono sfumando invece che di colpo |
| **Evitare le fiamme** (`evita_fiamme`) | Sì | camminando, l'Avatar non entra da solo nel fuoco (ci entra solo se ci si va apposta) |
| **Sentiero invisibile** (`sentiero`) | Sì | sul piano della terra c'è un sentiero invisibile sopra la lava: una cosa lanciata o posata che ci cade sopra lo mostra (quella mattonella e le vicine), e resta visibile anche nel salvataggio |
| **Punti dei rompicapi** (`punti_rompicapi`) | Sì | un posto che serve a un rompicapo e non si nota ha un nome e brilla piano d'oro quando l'Avatar porta quello che ci va |
| **Pentacolo a portata** (`pentacolo_portata`) | Sì | vicino a un pentacolo l'Avatar posa le cose su tutte le punte, invece di lanciarle |
| **Pentacolo al posto** (`pentacolo_posto`) | Sì | sul pentacolo degli stregoni candele, reagenti e fuoco posati vicino al posto giusto ci vanno da soli |

### 3.5 Tasti e Pad

Queste due schede non hanno valori da cambiare: riassumono i comandi della tastiera, del mouse, dei comandi moderni e del pad (come le tabelle del capitolo 2). I tasti del pad si cambiano nella scheda Comandi.

## 4. Il menu e i salvataggi

- **Esc** apre il libro del menu: filmato iniziale, leggere e scrivere il diario (caricare e salvare), Opzioni, titoli di coda, uscita.
- **J** apre il diario per salvare. Col pad il nome è già pronto ("Giorno N"). I salvataggi sono nel formato dell'originale, nella cartella `games/u8/salvataggi`.
- **F7** salva al volo, **F8** ricarica l'ultimo salvataggio al volo (anche dopo la morte).
- Quando l'Avatar muore compare la lapide; poi il menu resta aperto per caricare una partita o uscire.

## 5. Se qualcosa non va

- **Il gioco va a scatti**: spegnere prima Ombre delle lampade, poi Ombre delle figure e Luci; usare il filtro Pixel.
- **L'Avatar cammina da solo col pad**: alzare la Zona morta degli stick.
- **Non si legge bene**: Sfondo delle frasi, Testo Grande, Frasi A tasto.
- **Si preferisce il gioco com'era**: spegnere le migliorie una per una. Le opzioni di Grafica e Gioco che non c'erano nell'originale cambiano solo quello che si vede o si fa con i comandi, non i salvataggi.
