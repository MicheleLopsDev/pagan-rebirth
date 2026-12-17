# Sessione 31: la minimappa

*Scritto il 17 dicembre 2026.* Continuano le migliorie di PaganRebuild ([docs/30](30-migliorie-da-paganrebuild.md)). Questa sessione fa la **#24** (`minimap.rs` nel riferimento), in un blocco solo.

## 1. Cosa deve succedere

In alto a destra, una piccola mappa dei dintorni (112 x 80 pixel del gioco, con la cornice d'oro del menu), vista dall'alto ma girata come la vista: in su sulla mappa è in su sullo schermo. Un pixel è 48 unità del mondo in larghezza (dodici volte meno della vista). Ogni punto ha il colore medio della cosa più alta lì (terreno, edifici, cose solide; non quello che sta in giro, non le persone), più chiaro se è più in alto dell'Avatar e più scuro se più in basso, e più scuro all'ombra di un muro. Sotto un tetto i tetti non ci sono, come nella vista. L'Avatar è il punto giallo in mezzo, i nemici che lo combattono sono rossi, le altre persone chiare. Con la vista girata (opzione) la mappa gira con lei. Un clic sulla minimappa non va al mondo sotto.

Opzione **Minimappa** (scheda Grafica, `minimappa`, accesa come nel riferimento).

## 2. Come si fa

`shared-ui/Minimap.kt` (porting di `minimap.rs`): la mappa si fa a pezzi di 16 x 16 punti (512 unità), dalle voci del mondo (`World.area`, scatole e tratti); il colore di un fotogramma è la media dei suoi pixel senza il nero, tenuta una volta per shape e fotogramma. I pezzi mancanti si fanno subito, quelli vecchi (90 immagini) si rifanno tre per immagine (porte aperte, cose spostate); quelli lontani si dimenticano. `WorldView` la disegna dopo il mondo e prima delle finestre, con il tetto dello spaccato (`cutaway`) e l'angolo della vista girata.

## 3. Test

`MinimapTest` (scena di Devon): la minimappa è accanto al bordo destro, l'Avatar giallo in mezzo, almeno un terzo dei punti ha terra; spenta non c'è. Prova completa 18 [OK].

## 4. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 31-1 | `Minimap.kt`, `WorldView`, opzione; `MinimapTest`; prova completa; "Fine della sessione 31" |

## Blocco 31-1 (fatto)

- `shared-ui/Minimap.kt`: pezzi di 16 x 16 punti dalle voci del mondo, colori medi dei fotogrammi, rifatti piano; cornice, terra con altezza e ombra, persone, Avatar; girata come la vista; `area` e `contains` per i clic.
- `WorldView`: la disegna dopo il mondo e prima delle finestre; un clic o una presa sulla minimappa non va al mondo. Opzione **Minimappa** (scheda Grafica, `minimappa`, accesa).
- `MinimapTest`; `DraggingTest` gira senza minimappa (i punti del mondo che cerca possono stare sotto di lei). Immagine: `immagini/minimappa.png` nella cartella del progetto. 485 test, prova completa 18 [OK].

## Fine della sessione 31

Per la prova del maintainer:

1. **Prova completa**: deve dare 18 [OK].
2. **Minimappa**: in alto a destra c'è la mappa dei dintorni con l'Avatar giallo in mezzo; camminando scorre, entrando in una casa i tetti spariscono, i nemici che combattono l'Avatar sono rossi; con la vista girata gira anche lei. Spegnendo *Minimappa* (scheda Grafica) sparisce.
