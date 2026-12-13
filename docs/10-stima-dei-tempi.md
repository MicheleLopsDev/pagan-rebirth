# Stima dei tempi

*Scritto il 13 dicembre 2026.* Quanto può durare Pagan Rebirth, misurato sul ritmo dei progetti Rebirth precedenti. È una stima, non un impegno: si aggiorna alla fine di ogni fase.

## 1. Il ritmo dei progetti precedenti

Date ricavate dalle date di modifica dei file in `C:\PERSONALE`.

| Progetto | Cosa | Codice del motore | Dall'inizio alla versione di prova |
| --- | --- | --- | --- |
| Z-Machine Rebirth | Interprete da zero, PC e Android | Piccolo | Circa 2 giorni (9-11 dicembre) |
| Open Mutant Rebirth | **Porting** di circa 10.800 righe di JavaScript | Circa 11.000 righe di Kotlin, portate in circa 17 ore | Circa 1 giorno per il motore, Android il giorno dopo |
| AGI Rebirth | Interprete da zero, partita completa in italiano, Android, versione di prova | Circa 6.000 righe | Circa 1 giorno (11-12 dicembre) |

Ritmo di porting osservato: **circa 600 righe all'ora** di codice portato e provato, con prove del maintainer tra un blocco e l'altro.

## 2. Perché Pagan è più grande

- **Più codice**: circa 26.000 righe di motore e strumenti da portare, più 12.500 righe di test, più l'interfaccia da riscrivere in Compose (stimata in 8.000-10.000 righe). Circa **2,5 volte** Open Mutant.
- **Più difficile**: le intrinsics dell'Usecode, l'ordinamento isometrico e il combattimento hanno molti casi strani; il fork li ha già risolti, ma vanno capiti per portarli bene.
- **Molto più testo**: gli script hanno circa **9.000 testi, circa 117.000 parole** (contati sul CD). Larry ne aveva una piccola frazione.
- **Interfaccia per il mouse**: zaino, trascinamento e finestre, da ripensare per il tocco.

## 3. Stima per fase

Giorni di lavoro con lo stesso modo di lavorare (l'assistente scrive, il maintainer prova e decide).

| Fase | Cosa | Giorni |
| --- | --- | --- |
| 0 | Scheletro Gradle, moduli, `--verify`, `--hashes` | 0,5 |
| 1 | Estrattore: lettori dei formati, PNG, WAV, MIDI, JSON, catalogo, confronto con `u8tool` | 1-2 |
| 2 | Motore: mondo, VM Usecode e intrinsics, Avatar, NPC, combattimento, magia, salvataggi, con i test del fork | 4-7 |
| 2 | Interfaccia sul PC: finestre, zaino, paperdoll, libri, dialoghi, menu, impostazioni, audio | 3-5 |
| 3 | Traduzione italiana: motore, glossario dal manuale italiano, circa 117.000 parole tradotte, pacchetti | 5-8 |
| 4 | Android: comandi touch, sintetizzatore per la musica, prestazioni sul telefono | 3-5 |
| 5 | Rifiniture, partita completa di prova, versioni di prova | 2-4 |
| | **Totale** | **circa 19-32 giorni di lavoro** |

In calendario, con le pause e le prove sul gioco vero, vuol dire **4-7 settimane**.

## 4. Cosa può allungare i tempi

- **La prova della partita intera**: in AGI Rebirth un test giocava tutta la partita da solo. Per Pagan è molto più lunga; il banco di prova del fork (`u8cmp`) aiuta, ma la prova del maintainer giocando richiede più tempo.
- **La rilettura della traduzione**: 117.000 parole si rileggono giocando, e questa è la parte che dipende di più dal tempo del maintainer.
- **Le differenze dal fork**: ogni comportamento "da verificare" della [patch 2.12](09-la-patch-2-12.md) può costare qualche ora.

## 5. Cosa può accorciarli

- Il fork è già completo e testato: non si scopre il gioco da zero, si porta un motore che funziona.
- La fase 1 e la traduzione possono andare in parallelo: i testi da tradurre escono già dall'estrattore.
