# NOTICE

Pagan Rebirth
Copyright (C) 2026 MicheleLopsDev e i collaboratori di Pagan Rebirth

Questo programma è software libero: puoi ridistribuirlo e modificarlo secondo i termini della **GNU General Public License** pubblicata dalla Free Software Foundation, versione 3 della licenza o, a tua scelta, qualsiasi versione successiva (GPL-3.0-or-later). È distribuito nella speranza che sia utile, ma **senza alcuna garanzia**; vedi il file [LICENSE](LICENSE).

## 1. Da dove viene il codice

Pagan Rebirth è un **porting in Kotlin** del motore *Open Ultima8* di [fswolf](https://github.com/fswolf), nella versione del fork [open-ultima8-italian](https://github.com/MicheleLopsDev/open-ultima8-italian) (Rust, GPL-3.0-or-later, versione del workspace 0.8.11 al momento del fork).

Il porting è un'opera derivata: per questo resta sotto **GPL-3.0-or-later** e conserva il riconoscimento degli autori originali.

| Componente | Autori | Licenza | Uso in Pagan Rebirth |
| --- | --- | --- | --- |
| Open Ultima8 (motore in Rust) | [fswolf](https://github.com/fswolf) e i collaboratori di Open Ultima8 | GPL-3.0-or-later | Base del porting: formati, regole, macchina virtuale Usecode, disegno |
| open-ultima8-italian (fork) | MicheleLopsDev, sopra il lavoro di fswolf | GPL-3.0-or-later | Punto di partenza del porting |
| Pentagram | Il team di Pentagram | GPL-2.0-or-later | Solo come riferimento dei formati, attraverso Open Ultima8 |
| ScummVM, motore `ultima8` | Il team di ScummVM | GPL-3.0-or-later | Solo come riferimento per i casi dubbi |
| [PaganRebuild](https://github.com/scareglow23/PaganRebuild) (porting in Rust, attraverso il fork [PaganRebuildIItalian](https://github.com/MicheleLopsDev/PaganRebuildIItalian)) | scareglow23 | GPL-3.0-or-later | Migliorie: filtri xBR e CRT, illuminazione, vista ruotabile e le altre di docs/30; i testi del diario delle missioni (`Quests.kt`, tradotti in italiano); i luoghi della mappa con guida (`GuidePlaces.kt`, tradotti in italiano) |

Ogni file Kotlin portato da un file Rust dice in cima da quale file viene. Se si copia o si porta codice da un'altra fonte, si aggiunge qui con autore e licenza, e la nota di copyright richiesta va in cima al file.

## 2. Algoritmi di terze parti

Se nel porting si riprendono gli upscaler del fork, valgono le licenze dei loro algoritmi:

| Algoritmo | Autori | Licenza |
| --- | --- | --- |
| MMPX ("MMPX Style-Preserving Pixel Art Magnification", 2021) | Copyright 2020 Morgan McGuire e Mara Gagiu | MIT |
| ScaleFX | Copyright 2016 Sp00kyFox | MIT |
| xBR (attraverso PaganRebuild) | Hyllian | GPL-3.0-or-later come PaganRebuild |
| Shader CRT (attraverso PaganRebuild) | Timothy Lottes | Pubblico dominio |

Il testo della licenza MIT va incluso nella schermata **Informazioni** dell'app e in `content-pack/src/commonMain/resources/licenses/`.

## 3. Caratteri

| Carattere | Autore | Licenza |
| --- | --- | --- |
| EB Garamond (testo dei libri, se ripreso dal fork) | Georg Duffner | SIL Open Font License 1.1 |
| Atkinson Hyperlegible (dialoghi leggibili, se ripreso dal fork) | Braille Institute | SIL Open Font License 1.1 |

I caratteri non sono modificati; il testo della licenza OFL va con i file.

## 4. Cosa NON è coperto da questa licenza

- **Ultima VIII: Pagan**, i suoi dati, script, grafica, suoni, musica, filmati e il programma `U8.EXE` appartengono ai rispettivi titolari dei diritti. Non sono inclusi nel progetto e la GPL non si applica a loro.
- Le **risorse estratte** dalla propria copia del gioco (fase 1) restano dati del gioco: non si pubblicano.
- I **voice pack** del fork (voci generate con ElevenLabs) **non** fanno parte di Pagan Rebirth.

## 5. Marchi

"Ultima" è un marchio di Electronic Arts Inc. "Ultima VIII: Pagan" è stato creato da Origin Systems. Pagan Rebirth è un progetto amatoriale indipendente, non affiliato né approvato da Electronic Arts. Il nome del gioco si usa solo per dire con cosa il motore è compatibile.
