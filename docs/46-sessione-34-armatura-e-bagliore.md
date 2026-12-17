# Sessione 34: l'armatura sull'Avatar e il bagliore delle cose magiche

*Scritto il 17 dicembre 2026.* Continuano le migliorie di PaganRebuild ([docs/30](30-migliorie-da-paganrebuild.md)). Questa sessione fa la **#26** e la **#13** insieme, perché nel riferimento stanno nello stesso file (`outfit.rs`, 485 righe).

## 1. Cosa deve succedere

L'originale disegna l'Avatar sempre uguale: tunica rossa ed elmo chiuso di ferro, qualunque cosa indossi. Con le opzioni accese:

- **Armatura sull'Avatar** (`armatura`): la tunica prende i colori dell'armatura indossata. Cuoio marrone, maglia grigia ad anellini, piastre d'acciaio lucido, la maglia d'argento magica ad anellini chiari, l'armatura di bronzo. Con i vestiti (camicie, tuniche, le 13 della shape 823) prende i colori del vestito, letti dalla sua immagine. Senza armatura la tunica resta rossa.
- **Elmo sull'Avatar** (`elmo`): l'elmo prende l'aspetto di quello indossato. Il cappuccio di maglia ha anellini grigio chiaro, il berretto d'acciaio è chiaro e azzurrino, l'elmo scuro è di ferro annerito, quello con la cresta ha la cresta arancione, l'elmo alato magico è d'acciaio chiaro. Senza elmo, o con il grande elmo, resta come disegnato.
- **Bagliore delle cose magiche** (`bagliore_magico`, la #13): i pezzi magici indossati hanno la linea blu al bordo, come le loro immagini a terra. Sono l'elmo alato, la maglia d'argento o l'armatura di bronzo, i bracciali e i gambali dello stesso tipo, e la linea compare solo vicino al pezzo.

Tutte e tre stanno nella scheda Grafica e sono accese come nel riferimento. Spente, l'Avatar è quello dell'originale. Gambe e testa hanno la stessa scala di grigi, perciò i gambali non cambiano colore: solo la tunica e la testa si distinguono.

## 2. Come si fa

- `engine-u8/render/Outfit.kt` (porting di `outfit.rs`) lavora sugli indici della palette, come il riferimento:
  - `Look`/`lookOf`, `Helm`/`helmOf`, `Glow`/`addGlow`, `clothColours`, `dress`;
  - la ricerca della testa (`headPixels`, la macchia grigia più alta sopra la tunica, con il secondo sguardo per chi si china o alza le braccia);
  - la linea blu (indice 138).
- I nostri atlanti sono ARGB. `AvatarDress` (shared-ui) riporta i pixel opachi della shape 1 agli indici della palette, con la tabella inversa dei 256 colori: tunica, grigi, marroni, acciaio e bronzo hanno colori diversi da tutti gli altri. Poi chiama `dress` e rifà un atlante nuovo, con i fotogrammi uno sotto l'altro, larghi un pixel in più per lato se c'è il bagliore.
- I fotogrammi di caduta e di quando si rialza (azioni DIE e STAND_UP della shape 1) non cercano la testa al secondo sguardo, come nel riferimento.
- `WorldView.sheet(1)` dà l'atlante vestito quando c'è. Si rifà solo quando cambia quello che l'Avatar indossa (armatura, elmo, pezzi magici) o cambiano le opzioni.

## 3. Test

`OutfitTest`:
- con un fotogramma finto, la tunica cambia colore e il resto no;
- la maglia ha gli anellini;
- il bagliore allarga il fotogramma e mette il blu solo fuori dalla figura.

`AvatarDressTest`, con la shape 1 vera:
- l'armatura di piastre cambia i pixel della tunica e solo quelli;
- in piedi la testa si trova in quasi tutti i fotogrammi;
- senza niente indosso l'atlante è quello originale.

Prova completa 18 [OK].

## 4. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 34-1 | `Outfit.kt` (tunica, vestiti, elmo, testa, bagliore), `OutfitTest` |
| 34-2 | `AvatarDress`, `WorldView`, tre opzioni; `AvatarDressTest`; immagine; prova completa; "Fine della sessione 34" |

## Blocco 34-1 (fatto)

- `engine-u8/render/Outfit.kt`: `IndexFrame`, `Look`/`lookOf`, `Helm`/`helmOf`, `Glow`/`addGlow`, `clothColours`, `dress`, `headPixels` (primo e secondo sguardo), linea blu. `OutfitTest` (4) su un Avatar finto.

## Blocco 34-2 (fatto)

- `shared-ui/AvatarDress.kt`: dai colori ARGB agli indici (le scale 16-47 vincono sugli uguali), `Outfit.dress`, atlante nuovo con i fotogrammi uno sotto l'altro; fotogrammi di DIE e STAND_UP come "caduti". Si rifà solo quando cambia quello che l'Avatar indossa.
- `WorldView.sheet(1)` dà l'atlante vestito; `TurnRenderer.forget` fa dimenticare alla vista girata le immagini vecchie dell'Avatar.
- Opzioni **Armatura sull'Avatar** (`armatura`), **Elmo sull'Avatar** (`elmo`), **Bagliore delle cose magiche** (`bagliore_magico`), scheda Grafica, accese.
- `AvatarDressTest` con la shape 1 vera. Immagine: `immagini/armatura-e-bagliore.png` nella cartella del progetto (dall'alto: originale, cuoio, maglia e cappuccio, piastre ed elmo con la cresta, maglia d'argento con elmo alato, bracciali e gambali magici, bronzo). 494 test, prova completa 18 [OK].

## Fine della sessione 34

Per la prova del maintainer:

1. **Prova completa**: deve dare 18 [OK].
2. **Armatura**: indossando un'armatura (dalla finestra dell'Avatar) la tunica cambia colore: cuoio marrone, maglia grigia ad anellini, piastre d'acciaio; togliendola torna rossa.
3. **Elmo**: con il cappuccio di maglia, il berretto, l'elmo scuro o quello con la cresta la testa cambia; con il grande elmo resta uguale.
4. **Bagliore**: con un pezzo magico (elmo alato, maglia d'argento, bronzo, bracciali o gambali magici) l'Avatar ha una linea blu al bordo vicino al pezzo.
5. Spegnendo le tre voci (scheda Grafica) l'Avatar torna quello dell'originale.
