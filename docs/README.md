# Documentazione di Pagan Rebirth

Per sapere a che punto siamo: **[Stato del progetto](00-stato.md)**.

Ogni aspetto del progetto ha il suo documento. Leggere nell'ordine:

1. [Decisioni](01-decisioni.md): scelte prese e scelte aperte.
2. [Stile del codice](02-stile-del-codice.md): codice da esempio per chi inizia con Kotlin, pochi commenti, e come si porta il Rust.
3. [Licenze e marchi](03-licenze-e-marchi.md): cosa è libero, cosa no, e le regole che ne derivano.
4. [Fattibilità: si può fare tutto in Kotlin?](04-fattibilita-tutto-kotlin.md): quanto codice c'è, cosa si porta, cosa si riscrive, le tre parti senza equivalente pronto.
5. [Fase 1: estrazione delle risorse](05-fase-1-estrazione-risorse.md): ogni file originale, il formato di arrivo, il catalogo, i comandi, la verifica.
6. [Fase 2: porting da Rust a Kotlin](06-fase-2-porting-rust-kotlin.md): dai crate ai moduli, ordine, rischi, verifica.
7. [Analisi dei formati originali](07-analisi-dei-formati.md): com'è fatto ogni file del gioco e in quale formato lo scrive l'estrattore in Kotlin.
8. [La copia del maintainer](08-la-copia-del-maintainer.md): il CD, gli archivi ARJ, i file, le impronte SHA-256 e il manuale italiano.
9. [La patch ufficiale 2.12](09-la-patch-2-12.md): cosa cambia, cosa c'è già nei dati, cosa deve fare il motore.
10. [Stima dei tempi](10-stima-dei-tempi.md): giorni per fase, misurati sui progetti Rebirth precedenti.
11. [Sessione 1: scheletro, riconoscimento della 2.12 e archivi Flex](11-sessione-1-scheletro-e-flex.md): moduli, versioni, classi, test e blocchi della prima sessione di sviluppo.
12. [Sessione 2: palette, shape e proprietà delle shape](12-sessione-2-palette-e-shape.md): numeri dei file veri, scelte su atlanti e PNG, classi, uscite, test e blocchi del blocco 1b.
13. [Sessione 3: mappe, glob, animazioni e armi in mano](13-sessione-3-mappe.md): numeri dei file veri, scelte su mappe JSON e ordine di disegno, classi, uscite, test e blocchi del blocco 1c.
14. [Sessione 4: usecode e testi da tradurre](14-sessione-4-usecode-e-testi.md): quanti testi ci sono (6.048 diversi, circa 95.000 parole), scelte sul foglio di traduzione, classi, uscite, test e blocchi del blocco 1d.
15. [Sessione 5: suoni, parlato e musica](15-sessione-5-suoni-parlato-musica.md): numeri dei file audio veri, il parlato e la traduzione, scelte, classi, uscite, test e blocchi della parte audio del blocco 1e.
16. [Sessione 6: filmati, armi, catalogo ed estrazione completa](16-sessione-6-filmati-armi-catalogo.md): l'ultima sessione della fase 1, con `--extract` che estrae tutto e scrive il catalogo.
17. [Sessione 7: il mondo in una finestra del PC](17-sessione-7-mondo-nella-finestra.md): la prima sessione della fase 2, con la mappa nella finestra, lo zoom e lo spostamento.
18. [Sessione 8: la macchina virtuale dell'Usecode](18-sessione-8-macchina-usecode.md): gli script del gioco girano in Kotlin, confrontati con il fork, ancora senza funzioni native.
19. [Sessione 9: funzioni native e mondo vivo](19-sessione-9-funzioni-native-e-mondo-vivo.md): le cose si guardano e si usano con il mouse, porte, cartelli e dialoghi, confrontati con il fork.
20. [Sessione 10: il mondo che si muove](20-sessione-10-mondo-che-si-muove.md): azioni dei personaggi, scenario animato, uova, effetti, telecamera, colori e audio; l'inizio della partita nuova come nel gioco.
21. [Sessione 11: l'Avatar che si muove e il menu](21-sessione-11-avatar-e-menu.md): l'Avatar guidato con mouse e tasti, salti, cadute, camminate degli script; il menu del libro, il diario per salvare e caricare, uscire.
22. [Sessione 12: il mondo intero](22-sessione-12-mondo-intero.md): cambi di mappa con le mappe visitate tenute com'erano, persone sulle altre mappe, orari a ogni ora del gioco, girovagare; inventario e altre voci del menu passano alla sessione 13.
23. [Sessione 13: inventario e menu](23-sessione-13-inventario-e-menu.md): finestre delle borse e paperdoll, prendere, posare, lanciare, indossare, dividere e unire i mucchi; nel menu filmato iniziale, opzioni e titoli di coda; due scelte per il maintainer.
24. [Sessione 14: combattimento](24-sessione-14-combattimento.md): colpi, danni, morte dei nemici, nemici che combattono e mostri che nascono, `--run-combat` confrontato col fork; una scelta per il maintainer.
25. [Sessione 15: magie del motore, morte dell'Avatar e fine del gioco](25-sessione-15-magie-morte-e-fine.md): esplosioni, palle di fuoco, Grant Peace, il mirino, la lapide, il filmato finale, salvataggio rapido e tasti che mancano, il file accanto al salvataggio; niente da scegliere.
26. [Sessione 16: l'italiano nel gioco](26-sessione-16-italiano-nel-gioco.md): fase 3, il foglio tradotto dentro il motore con la scelta della lingua e l'inglese dove manca la traduzione; stringhe a due lati; due scelte (accenti di lapidi e targhe, scritte del menu).
27. [Sessione 17: il pad sul PC](27-sessione-17-il-pad.md): il controller con la disposizione del fork, letto con LWJGL (GLFW); stick per camminare e per il puntatore, tasti come mouse e tastiera, quattro voci nelle Opzioni.
28. [La prima release di prova per PC](28-prima-release-di-prova-pc.md): zip per Windows e Linux con Java dentro, estrattore nel programma (`estrai.bat`, `estrai.sh`), dati accanto al programma, workflow di GitHub Actions che a un tag fa la pre-release; niente del gioco nella release.
29. [Sessione 18: i filtri grafici](29-sessione-18-filtri-grafici.md): filtro Pixel, xBR (porting di `xbr.rs` di PaganRebuild, sul processore) e CRT (shader SkSL), voce nelle Opzioni e tasto F2; le migliorie grafiche vengono da PaganRebuild.
30. [Le migliorie di PaganRebuild](30-migliorie-da-paganrebuild.md): l'elenco delle 32 migliorie in ordine di difficoltà (filtri, illuminazione, vista ruotabile, poi le altre), quelle lasciate fuori (l'editor) e le regole.
31. [Sessione 19: l'illuminazione](31-sessione-19-illuminazione.md): luce del giorno e della notte, sottoterra, lampade, fuochi e lava, altezze, stanze delle case, ombre delle pareti (porting di `lighting.rs` di PaganRebuild); opzioni Luci (tasto L) e Ombre delle lampade.
32. [Sessione 20: la vista ruotabile](32-sessione-20-vista-ruotabile.md): il mondo visto dai quattro lati, girando di un quarto con Virgola e Punto; muri e pavimenti in cubetti, alberi in piedi, persone girate (porting di `turnview.rs` di PaganRebuild); opzione Vista ruotabile, spenta di serie.
33. [Sessione 21: le migliorie piccole](33-sessione-21-migliorie-piccole.md): tasti lungo le strade, fanfara della vittoria, colori della tempesta, barra della salute dei nemici, nemici attenti e tregua nei dialoghi (migliorie #4-#8 di PaganRebuild), tutte come opzioni.
34. [Sessione 22: correzioni delle mappe e chiavi nascoste](34-sessione-22-correzioni-e-chiavi.md): tre errori delle mappe dell'originale corretti al caricamento, chiavi quasi nascoste che si vedono e si prendono, la domanda del richiamo sopra l'Avatar (migliorie #9-#10 di PaganRebuild).
35. [Sessione 23: i problemi trovati giocando](35-sessione-23-problemi-di-gioco.md): finestra ricordata, avvio con il diario, frasi leggibili e al proprio ritmo, niente "Non puoi spostarlo" sul pavimento, nuovo schema del pad.
36. [Sessione 24: contorno e nome sotto il puntatore, grandezza del testo](36-sessione-24-sotto-il-puntatore.md): il bordo giallo e il nome di quello che c'è sotto il puntatore, il testo in due misure.
37. [Sessione 25: i tasti del pad si cambiano](37-sessione-25-tasti-del-pad.md): otto tasti del pad con l'azione scelta nelle Opzioni, e lo schema di serie.
38. [Sessione 26: contorno dell'Avatar, allenamento, dormire fino a un'ora](38-sessione-26-avatar-allenamento-sonno.md): migliorie #12, #15 e #16 di PaganRebuild.
39. [Sessione 27: mostri che appaiono piano, fuggire dalle fiamme, il sentiero invisibile](39-sessione-27-mostri-fiamme-sentiero.md): migliorie #17 e #19 di PaganRebuild.
40. [Sessione 28: pentacoli e punti dei rompicapi](40-sessione-28-pentacoli-e-rompicapi.md): miglioria #18 di PaganRebuild.
41. [Sessione 29: suono più pulito e musica con SoundFont](41-sessione-29-suono-piu-pulito.md): migliorie #21 e #22 di PaganRebuild.
42. [Sessione 30: suono nello spazio](42-sessione-30-suono-nello-spazio.md): miglioria #23 di PaganRebuild.
43. [Sessione 31: la minimappa](43-sessione-31-minimappa.md): miglioria #24 di PaganRebuild.
44. [Sessione 32: le ombre delle figure](44-sessione-32-ombre.md): miglioria #25 di PaganRebuild e tasto del tutto schermo.
45. [Sessione 33: il salto mirato](45-sessione-33-salto-mirato.md): miglioria #33, chiesta dal maintainer.
46. [Sessione 34: armatura sull'Avatar e bagliore](46-sessione-34-armatura-e-bagliore.md): migliorie #26 e #13 di PaganRebuild.
47. [Sessione 35: il movimento morbido](47-sessione-35-movimento-morbido.md): miglioria #28 di PaganRebuild.
48. [Sessione 36: i comandi moderni col mouse](48-sessione-36-comandi-moderni-mouse.md): miglioria #29 di PaganRebuild, prima parte.
49. [Sessione 37: i comandi moderni col pad](49-sessione-37-comandi-moderni-pad.md): miglioria #29 di PaganRebuild, seconda parte.
50. [Sessione 38: il combattimento a clic](50-sessione-38-combattimento-a-clic.md): miglioria #29 di PaganRebuild, ultima parte.
51. [Sessione 39: l'inventario migliore](51-sessione-39-inventario-migliore.md): migliorie #30 e #11 di PaganRebuild.
52. [Dividere WorldView.kt](52-dividere-worldview.md): tre file in più, stesso comportamento.
53. [Sessione 40: il diario delle missioni](53-sessione-40-diario-delle-missioni.md): miglioria #31 di PaganRebuild.
54. [Sessione 41: la mappa con guida](54-sessione-41-mappa-con-guida.md): miglioria #32 di PaganRebuild, l'ultima.
55. [Manuale del gioco](55-manuale-del-gioco.md): i comandi e a cosa servono le opzioni.
56. [Valutazione: cosa serve per Android](56-valutazione-android.md): parti da fare, scelte e stima.
57. [Sessione 42: il gioco su Android, l'APK](57-sessione-42-android-apk.md): prima sessione Android.
58. [Sessione 43: i comandi a tocco su Android](58-sessione-43-comandi-a-tocco.md): tocchi, pizzico, bottoni sullo schermo.
59. [Sessione 44: la musica su Android](59-sessione-44-musica-su-android.md): MediaPlayer coi MIDI.
60. [Sessione 45: pad, app in secondo piano, CRT e velocità su Android](60-sessione-45-pad-e-ciclo-di-vita-su-android.md)
61. [Sessione 46: l'APK pubblico](61-sessione-46-apk-pubblico.md): cartella del gioco scelta sul telefono, lingua scaricata, come open-mutant-rebirth.

## Flusso di lavoro

Lo stesso degli altri progetti Rebirth (vedi le [regole generali di AGI Rebirth](https://github.com/MicheleLopsDev/agi-rebirth/blob/main/docs/04-regole-generali-e-traduzioni.md)):

- Prima i documenti di analisi, poi il codice.
- Un documento separato per ogni aspetto del progetto, numerato (`NN-nome.md`).
- [Stato del progetto](00-stato.md) aggiornato a ogni passo: fatto, in corso, prossimi passi, decisioni aperte.
- [Decisioni](01-decisioni.md): ogni scelta con data e motivo, le più recenti in cima. Una scelta superata resta, segnata come superata.
- Quando ci sono più modi di fare una cosa importante, l'assistente propone poche opzioni con quella consigliata; la scelta la fa il maintainer.
- Prima di ogni sessione di sviluppo l'assistente presenta la lista di classi e risorse da implementare. Il maintainer sceglie quelle che vuole scrivere: per quelle riceve una traccia (cosa fa, ingressi e uscite, casi limite, casi di test) e poi una revisione. Il resto lo implementa l'assistente.
- Le sessioni si dividono in blocchi brevi: un obiettivo e un punto di controllo per blocco; alla fine l'assistente si ferma, manda un resoconto breve e aspetta il via.
- I commit vengono preparati dall'assistente; push, release e pubblicazioni solo con l'ok scritto del maintainer.
- Un passo è "fatto" solo dopo la prova sul dispositivo vero (PC o telefono del maintainer).
