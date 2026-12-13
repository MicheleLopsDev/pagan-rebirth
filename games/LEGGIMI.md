# Cartella dei giochi

Qui vanno i file di Ultima VIII: Pagan che ti procuri (vedi "Dove trovare il gioco originale" nel README).
Tutto il contenuto di questa cartella, tranne questo file, è escluso da git: i file del gioco e le risorse estratte non vanno mai nel repository.

| Cartella | Cosa metterci |
| --- | --- |
| `u8/originale/` | Quello che hai, così com'è (per esempio l'installazione GOG o l'immagine del CD) |
| `u8/gioco/` | La cartella del gioco installato: `STATIC`, `USECODE`, `SOUND`, `GAMEDAT`, `SAVEGAME` e `U8.EXE` |
| `u8/estratto/` | Le risorse estratte dalla fase 1 (PNG, WAV, MIDI, JSON) con il loro `catalog.json` |
| `u8/catalog/` | I file di lavoro delle traduzioni: testi estratti, fogli di traduzione, bozze e revisioni |

La cartella `gioco/` è quella da passare agli strumenti e da indicare all'app. `U8.EXE` serve solo per leggere la tabella delle armi e non viene mai eseguito.
