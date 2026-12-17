# La prima release di prova per PC

*Scritto il 17 dicembre 2026.* Il maintainer ha chiesto di preparare la **prima release di prova per PC su GitHub**. È la prima volta che il programma esce dal progetto: finora si è sempre lanciato da Android Studio con le configurazioni `.run`.

## 1. Cosa deve succedere

Chi scarica la release, con la **sua copia** di Ultima VIII (CD o GOG, versione 2.12 inglese):

1. scompatta lo zip in una cartella qualsiasi; non serve installare Java (è dentro);
2. lancia `estrai.bat` (su Linux `estrai.sh`) con la cartella del gioco: l'estrattore riconosce la copia e scrive le risorse in `games/u8/estratto`, **accanto al programma**;
3. lancia `PaganRebirth.exe` (su Linux `bin/PaganRebirth`): si gioca. Salvataggi e opzioni stanno in `games/u8/` accanto al programma.

Nella release **non c'è niente del gioco**: né file originali, né risorse estratte, né il foglio di traduzione (che contiene il testo inglese del gioco). Quindi la release di prova **è in inglese**: la voce Lingua mostra *English*. Chi ha il foglio tradotto lo mette in `games/u8/traduzione.csv` e ha l'italiano.

## 2. Come si fa

| Parte | Come | Perché |
| --- | --- | --- |
| Il programma | `createDistributable` di Compose Desktop (jpackage): una cartella con il programma, le librerie e un Java ridotto | È il modo standard di Compose; niente installatore da firmare, basta uno zip |
| Dove cerca i dati | Lanciato dal pacchetto, `games/u8/estratto` **accanto al programma** (jpackage dice dove sta con `jpackage.app-path`); lanciato da Gradle resta come oggi (`u8.extracted.dir`) | Lo zip si può mettere ovunque |
| L'estrattore | Le sue classi vanno nel pacchetto (dipendenza di `:desktop`); `estrai.bat` e `estrai.sh` lanciano il programma stesso con `--extract` (il Java ridotto di jpackage non ha `java`), che scrive anche `games/u8/estrazione.txt` perché su Windows il programma non ha console | Un solo zip, nessun programma in più |
| Windows e Linux | Un **workflow di GitHub Actions** (`.github/workflows/release-pc.yml`) che, a un tag `v*`, costruisce i due zip su Windows e su Linux, fa girare i test e li attacca a una **release di prova** (pre-release) | jpackage costruisce solo per il sistema su cui gira; il container dell'assistente è Linux, il PC del maintainer Windows; Actions li fa tutti e due senza toccare il PC |
| Mac | Fuori per ora | Senza firma Apple il Mac blocca il programma; e il pad lì non parte |
| Versione | `0.1.0`, tag `v0.1.0-prova`, segnata come pre-release | Prima prova pubblica |

Nello zip ci sono anche `LEGGIMI.txt` (i tre passi del punto 1, in italiano), `LICENSE` e `NOTICE.md`. I sorgenti li allega GitHub da sé al tag (GPL).

## 3. Scelte

Tutte dell'assistente, con la regola della cosa più semplice: zip e non installatore, Windows e Linux, GitHub Actions, versione 0.1.0. **Del maintainer**: il via alla pubblicazione (è un'azione pubblica), dopo aver visto la bozza.

## 4. Classi e file

| File | Cosa cambia |
| --- | --- |
| `desktop/.../Main.kt` | La cartella dei dati accanto al programma quando è nel pacchetto |
| `desktop/build.gradle.kts` | `u8.extracted.dir` solo per il lancio da Gradle; nome, versione e pacchetto; dipendenza da `:tools-extractor`; il compito `releaseZip` (pacchetto, script, LEGGIMI, licenze, zip in `desktop/build/release/`) |
| `desktop/release/` | `estrai.bat`, `estrai.sh`, `LEGGIMI.txt` |
| `.github/workflows/release-pc.yml` | Test, zip per Windows e Linux, release di prova |

## 5. Test

- `./gradlew :desktop:releaseZip` nel container: lo zip di Linux si apre, `estrai.sh` estrae dalla copia di prova e la finestra parte con lo schermo finto e mostra il mondo.
- Il workflow gira sul tag: i test e i due zip.
- La prova del maintainer: lo zip di Windows sul suo PC, i tre passi del punto 1.

## 6. Casi limite

- **Cartella con spazi o accenti**: gli script passano i percorsi tra virgolette.
- **Estrazione mancante o vecchia**: la finestra dice già cosa fare; il messaggio parla di `estrai.bat` invece che della configurazione di Android Studio quando è nel pacchetto.
- **Antivirus o SmartScreen** su un programma non firmato: lo si dice nel LEGGIMI (Windows chiede conferma la prima volta).

## Fatto

- `Main.kt`: dati accanto al programma quando è nel pacchetto (`jpackage.app-path`); con `--extract` fa l'estrattore, con l'uscita anche in `games/u8/estrazione.txt`; il messaggio dei dati mancanti parla di `estrai.bat`.
- `desktop/build.gradle.kts`: versione 0.1.0, pacchetto `PaganRebirth`, Java ridotto (java.desktop, java.logging, java.naming, java.xml, jdk.unsupported), `u8.extracted.dir` solo per `run`, compito `releaseZip` (gli eseguibili restano eseguibili nello zip).
- `desktop/release/`: `estrai.bat`, `estrai.sh`, `LEGGIMI.txt`, `NOTE.md` (il testo della release).
- `.github/workflows/release-pc.yml`: test e zip su Windows e Linux; al tag `v*` la pre-release; lanciato a mano solo gli zip come artefatti.
- **Prova nel container**: lo zip di Linux (65 MB) non contiene niente del gioco; `estrai.sh` estrae dalla copia di prova in 7 secondi (4.036 file, 83 MB); `bin/PaganRebirth` apre la finestra e parte il filmato iniziale, in inglese.
- **Pubblicata** il 17 dicembre 2026 con il via del maintainer: [v0.1.0-prova](https://github.com/MicheleLopsDev/pagan-rebirth/releases/tag/v0.1.0-prova), tag sul commit 575e3b3, zip costruiti dal workflow. Impronte SHA-256: Windows `062e60294343ea07148740f2ecac048070a198a61ff7dd8304234dd3c2aaf3c7`, Linux `2f2f454435e83c15f73a2428689fd8c4b3b089ed4c34eb51051fbed96c64957d`.
