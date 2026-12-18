# Licenze e marchi

*Scritto il 13 dicembre 2026. Questo documento non è una consulenza legale.*

> Il progetto non distribuisce file del gioco e non si assume alcuna responsabilità sui file che gli utenti si procurano. Il controllo con SHA-256 è solo tecnico.

## 1. Il progetto

Pagan Rebirth è distribuito sotto **GPL-3.0-or-later**. Non è una scelta libera come negli altri progetti Rebirth: è un obbligo, perché il progetto è un **porting del motore Open Ultima8**, che è GPL-3.0-or-later. Un'opera derivata da codice GPL deve restare GPL.

Conseguenze:

- chi modifica e ridistribuisce il progetto rilascia anche il proprio codice sotto la stessa licenza;
- ogni versione pubblicata (APK, zip per PC) ha il suo tag su GitHub con il sorgente corrispondente;
- in [NOTICE](../NOTICE.md) si riconoscono gli autori di Open Ultima8 e di ogni altra fonte;
- ogni file Kotlin portato da Rust dice in cima da quale file viene.

## 2. Cosa NON è libero

- Il **gioco** (dati, script Usecode, shape, mappe, musica, suoni, parlato, filmati) è commerciale e resta dei titolari dei diritti, anche se si trova in vendita a pochi euro.
- Il **programma originale** `U8.EXE` non si esegue e non si distribuisce. Se ne legge solo la tabella delle armi, dalla copia di chi gioca, come fa il fork.
- I **marchi** ("Ultima", "Ultima VIII", "Pagan" nel senso del titolo, "Origin") non sono liberi.
- I **voice pack** del fork sono voci generate con ElevenLabs su testi del gioco: non entrano nel progetto.

## 3. Conseguenze per il progetto

| Regola | Perché |
| --- | --- |
| Nessun file del gioco nel repository, nei test o nell'app | Sono commerciali |
| **Le risorse estratte nella fase 1 restano sul dispositivo** di chi gioca; la cartella di uscita è esclusa da git | Un PNG o un WAV estratto è ancora grafica o audio del gioco |
| Nessun download automatico né link diretto ai file; ammessi i link ai negozi (GOG) | La responsabilità del file resta a chi lo scarica |
| Il testo inglese estratto dal gioco resta in locale | È testo del gioco commerciale |
| Le traduzioni sono pacchetti amatoriali nella cartella `translations/` (solo il testo tradotto con i numeri delle righe, mai l'inglese: docs/61), con rimozione su richiesta | Come in AGI Rebirth: se chi ha i diritti lo chiede, la si toglie in un punto solo |
| I salvataggi restano nel formato originale | Compatibilità con il gioco e con il fork; nessun dato del gioco esce dal dispositivo |
| Nessun marchio nel nome o nel logo del progetto | "Pagan Rebirth" non usa "Ultima"; il nome del gioco compare solo per dire con cosa è compatibile |
| Si può scrivere "compatibile con Ultima VIII: Pagan" in modo descrittivo | Uso nominativo, senza suggerire affiliazione |
| Ogni asset grafico o audio del progetto ha crediti e licenza | Tracciabilità delle fonti libere |

**Nota sul nome**: "Pagan" è anche una parola comune, ma qui richiama il titolo del gioco. È la stessa scelta di altri progetti amatoriali e non usa il marchio "Ultima"; se chi ha i diritti chiedesse di cambiarlo, si cambia.

## 4. Licenze degli asset

Le stesse regole degli altri progetti Rebirth: prima archivi open source, l'IA solo se non si trova nulla, e lo si dichiara.

| Licenza dell'asset | Si può usare? | Condizioni |
| --- | --- | --- |
| Pubblico dominio, CC0 | Sì, scelta preferita | Nessuna; i crediti si mettono comunque |
| CC BY | Sì | Crediti obbligatori (autore, fonte, licenza) |
| CC BY-SA | Sì, con attenzione | Crediti, e le modifiche all'asset restano CC BY-SA |
| OFL (caratteri) | Sì | Il carattere resta OFL |
| MIT, BSD, Apache 2.0 (codice) | Sì | Nota di copyright e testo della licenza nell'app; compatibili con la GPLv3 |
| CC BY-NC, CC BY-ND | No | Limiti su uso o modifiche: creano problemi con store e GPL |
| Licenza non indicata | No | Senza licenza scritta non si può usare |

Non si generano immagini che imitano grafiche, personaggi o copertine del gioco originale. Le immagini del fork (banner, copertine per itch.io) non si riusano senza conoscerne la licenza e l'origine.

### SoundFont per la musica

La musica del gioco è XMIDI e si suona con un SoundFont General MIDI. Il progetto non lo include finché non se ne sceglie uno con licenza libera e compatibile; candidati da verificare nella fase 1: *GeneralUser GS* e *FluidR3_GM*. Fino ad allora, come nel fork, chi gioca indica il proprio file `.sf2`.

## 5. Riferimenti tecnici

| Fonte | Licenza | Uso nel progetto |
| --- | --- | --- |
| [open-ultima8-italian](https://github.com/MicheleLopsDev/open-ultima8-italian) | GPL-3.0-or-later | Codice da portare; riferimento per i test e per l'output della fase 1 |
| [ScummVM, motore ultima8](https://github.com/scummvm/scummvm/tree/master/engines/ultima/ultima8) | GPL-3.0-or-later | Riferimento per i casi dubbi |
| Pentagram | GPL-2.0-or-later | Solo riferimento storico dei formati |

Nessun codice viene copiato o portato senza la nota di copyright richiesta dalla sua licenza.
