# Sessione 46: l'APK pubblico, come open-mutant-rebirth

*Scritto il 18 dicembre 2026.* Sessione A5 di [docs/56](56-valutazione-android.md) più la A6 (estrazione nell'app). Il maintainer chiede che l'APK pubblico funzioni **come open-mutant-rebirth**: si installa l'APK, si sceglie sul telefono la cartella dove c'è Pagan, e la lingua italiana si scarica da GitHub. Il codice si prende da lì e da zmachine-rebirth, dove c'è già.

## 1. Cosa deve succedere

**Due modi di avere il gioco su Android** (scritti nel README):

1. **L'APK della release.** Lo si scarica da GitHub, lo si installa e al primo avvio si tocca **"Scegli la cartella di Pagan"**: il selettore di Android (memoria interna o SD, senza permessi) apre la cartella del gioco installato copiata sul telefono (quella con `STATIC`, `USECODE`, `SOUND`...). L'app controlla le impronte (docs/08), estrae da sola nella sua cartella privata con una barra di avanzamento (un paio di minuti) e parte. La lingua: se c'è la rete l'app scarica il pacchetto italiano dal repository delle traduzioni e lo propone; senza, si gioca in inglese e la si scarica dopo dalle Opzioni (**Lingua → Scarica italiano**).
2. **Il progetto sul proprio PC.** Si clona il repository, si apre in Android Studio e si lancia la configurazione **"apk"** (`./gradlew :android-app:assembleRelease`): esce lo stesso APK, che si installa e funziona come il primo. Chi ha già estratto il gioco sul PC può anche copiare `estratto` e `traduzione.csv` nella cartella dell'app (`Android/data/io.github.michelelopsdev.paganrebirth/files/u8`), come oggi.

L'APK pubblico non contiene mai file del gioco né testi del gioco.

## 2. Come si fa

### 2.1 La cartella del gioco (come open-mutant-rebirth)

- `MainActivity`: `registerForActivityResult(ActivityResultContracts.OpenDocumentTree())` e `readGameFolder(contentResolver, uri)` presi da open-mutant-rebirth (`app/.../GameFolderReader.kt`), con le sottocartelle (Pagan ne ha, Metal Mutant no). I file si leggono fuori dal filo dell'interfaccia.
- La schermata "dati mancanti" di oggi diventa una pagina con il bottone **"Scegli la cartella di Pagan"** e, sotto, la riga su come copiare l'estratto dal PC.
- **L'estrattore nell'app**: il cuore di `--extract` (`ExtractCommand`/`ExtractAllCommand`) passa da `tools-extractor` (solo PC) a un posto comune a PC e Android (`content-pack`, sorgenti `jvmShared`), già separato dal disco grazie a `ExtractOutput` (scrive PNG, testi e byte). Sul PC resta `FolderOutput` con ImageIO; su Android un `AndroidOutput` scrive i PNG con `Bitmap.compress` nella cartella dell'app. I comandi del PC non cambiano e le loro impronte nemmeno (prova completa 18 [OK]).
- Avanzamento: l'estrazione dice a che parte è (grafica, mondo, audio, filmati) e la pagina mostra una barra.

### 2.2 La lingua (come zmachine-rebirth)

- **Dove**: il maintainer ha deciso (18 dicembre) che le traduzioni stanno nella cartella **`translations/`** di questo repository, non in un repository a parte: `translations/index.json` e i pacchetti `translations/pagan-it-1.zip` con `pack.json` (gioco, impronta di `EUSECODE.FLX`, lingua, versione, autori), il foglio della lingua, `LEGGIMI.txt`, `LICENSE.txt`.
- Nell'app `translation-source.json` (dentro l'APK) dice dov'è l'indice: `https://raw.githubusercontent.com/MicheleLopsDev/pagan-rebirth/main/translations/index.json`. `TranslationIndex`, `downloadFile` (solo https, tempo massimo, misura massima) e il controllo SHA-256 si copiano da zmachine-rebirth (`content-pack/.../TranslationIndex.kt`, `Download.android.kt`). Permesso `INTERNET` nel manifest.
- Il pacchetto scaricato e verificato diventa `traduzione.csv` nella cartella dell'app, che il gioco legge già (docs/26).
- `tools-extractor --pack` e `--index` preparano zip e indice sul PC, da mettere in `translations/`.
- **Cosa c'è nel pacchetto**: scelta 4.1.

### 2.3 Release

- Configurazione `.run` "apk" (c'è già), workflow `.github/workflows/release-android.yml` come `release-pc.yml`: un tag `v*` allega l'APK alla pre-release, con l'SHA-256 nelle note. Firma: la chiave di debug per la prova, come Z-Machine Rebirth; una chiave propria più avanti.
- Pubblicazione **solo con l'ok scritto del maintainer**.

## 3. Test

- I test di sempre e la prova completa 18 [OK] (l'estrattore spostato dà le stesse impronte).
- JVM: `TranslationIndexTest` e il pacchetto (impronta giusta e sbagliata, gioco diverso); dal pacchetto al foglio letto dal gioco; l'estrazione con un'uscita in memoria dà gli stessi file di `FolderOutput`.
- Sul telefono: installazione da zero dell'APK pubblico, scelta della cartella, estrazione, scaricamento dell'italiano, partita.

## 4. Scelte per il maintainer

### 4.1 Cosa c'è nel pacchetto della lingua (deciso)

**Solo l'italiano** con il numero di ogni riga (`id`, `indirizzo`, `italiano`), come in Metal Mutant e in Zork ("perfetto come succede in mutant e in zork", 18 dicembre): il testo inglese l'app lo ricava dal gioco del giocatore (i numeri vengono dallo stesso catalogo, controllato con l'impronta di `EUSECODE.FLX`) e ricompone il foglio sul telefono. Nel repository non c'è mai il testo inglese del gioco (docs/03) e non c'è mai `traduzione.csv`.

## 5. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 46-1 | Estrattore in `content-pack` (`jvmShared`), `AndroidOutput`, avanzamento; impronte invariate |
| 46-2 | Selettore della cartella (da open-mutant-rebirth), pagina "Scegli la cartella di Pagan", estrazione sul telefono |
| 46-3 | Pacchetto della lingua (da zmachine-rebirth): indice, scaricamento, SHA-256, `--pack`/`--index`, Opzioni "Scarica italiano" |
| 46-4 | README con i due modi, workflow della release Android; APK pubblico come pre-release solo col via del maintainer |
