# Sessione 38: il combattimento a clic

*Scritto il 17 dicembre 2026.* Ultima parte della **#29** di [docs/30](30-migliorie-da-paganrebuild.md) (`controls.rs` del riferimento: `combat_click`, `fight_target`, `tick_click_fight`, `attack_nearest`). Vale solo con l'opzione **Comandi moderni** della [sessione 36](48-sessione-36-comandi-moderni-mouse.md), che resta spenta di serie.

## 1. Cosa deve succedere

Con i comandi moderni accesi e la nuova opzione **Combattere a clic** (`combattere_a_clic`, accesa di serie, vale solo con i comandi moderni):

- **Un clic su un nemico** (uno che combatte contro l'Avatar) estrae l'arma, se serve, e l'Avatar gli va incontro e dà un colpo quando è a portata. Poi, in guardia, premere sul nemico lo attacca di nuovo e tenere premuto continua a colpire; lasciato, dà al massimo un altro colpo.
- **In guardia** un clic su una persona viva qualsiasi la attacca (amica o no, come nel riferimento). Un clic altrove, con *Clic per camminare*, porta l'Avatar lì; senza, para come prima.
- L'attacco finisce quando il nemico muore o sparisce, quando l'Avatar ripone l'arma, quando il giocatore lo guida con i tasti o se il nemico scappa troppe volte (più di 4).
- **F** (e sul pad la X in guardia, che già colpisce) diventa "attacca il più vicino": l'Avatar si gira verso il nemico più vicino entro 256 unità, gli va incontro e colpisce; senza nemici vicini colpisce dritto come prima.
- Col pad il tasto A fa il clic al puntatore, quindi il combattimento a clic vale anche lì senza tasti nuovi.

Spenta l'opzione (o i comandi moderni), tutto resta come l'originale.

## 2. Come si fa

- `engine-u8/game/Orders.kt`:
  - `ClickFight(target)` con `held`, `swung`, `misses`, e `GameTick.clickFight`;
  - `attackable(id, anyone)`: una persona viva che non è l'Avatar, fra i nemici dell'Avatar (`foesOfAvatar`), o chiunque con `anyone`;
  - `orderFight(id)`, `fightRelease()`, `nearestFoe()`;
  - `fightInput()`: a ogni tick, se manca la guardia la chiede (`combat`); a portata (20 unità fra le impronte, meno di 48 in altezza) e non occupato, colpisce verso il nemico (`attack` + `face`); se no avanza verso di lui seguendo una strada del `Pathfinder`, rifatta quando finisce senza essere arrivato (e conta una fuga).
- `GameTick.step`: come l'ordine del clic, un comando del giocatore o una scena fermano l'attacco; senza comandi l'attacco guida l'Avatar.
- `WorldView`: `modernClick` attacca se sotto il puntatore c'è un nemico; `combatPress` in guardia attacca una persona o cammina; `leftRelease` lascia il tasto dell'attacco; `combatKey('F')` attacca il più vicino.
- Opzione `combattere_a_clic` nella scheda Comandi, dopo *Scorrere le cose*.

Lasciato fuori (più semplice): la barra della salute cliccabile e il nemico dietro le fiamme del riferimento; si clicca la figura.

## 3. Test

`RealClickFightTest` (mappa 3, dopo la scena d'inizio, con una persona messa in combattimento contro l'Avatar):
- `attackable` vale per il nemico e non per un paesano tranquillo (salvo `anyone`);
- dopo `orderFight` l'Avatar estrae l'arma, si avvicina e colpisce;
- un comando del giocatore ferma l'attacco.

Prova completa 18 [OK].

## 4. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 38-1 | tutto: motore, finestra, F, opzione, test, prova completa, "Fine della sessione 38" |

## Blocco 38-1 (fatto)

- `Orders.kt`: `ClickFight`, `attackable`, `nearestFoe`, `orderFight`, `fightRelease`, `fightInput` (guardia, colpo a portata, strada verso il nemico al massimo ogni 30 tick, fine dopo 4 fughe). `GameTick.clickFight`, fermato da un comando del giocatore o da una scena; un ordine di camminata lo sostituisce.
- `WorldView`: un clic su un nemico lo attacca (ci va e dà un colpo); in guardia premere su una persona la attacca e tenere premuto continua; altrove cammina con *Clic per camminare*; **F** attacca il nemico più vicino. Col pad vale il tasto A (clic al puntatore) e la X in guardia.
- Opzione **Combattere a clic** (`combattere_a_clic`, accesa; vale solo con *Comandi moderni*) nella scheda Comandi.
- `RealClickFightTest` (4). 507 test, prova completa 18 [OK].

## Fine della sessione 38

Per la prova del maintainer (con *Comandi moderni* acceso):

1. **Prova completa**: deve dare 18 [OK].
2. **Clic su un nemico**: l'Avatar estrae l'arma, gli va incontro e colpisce.
3. **In guardia**: premere su un nemico lo attacca, tenendo premuto continua a colpire; un clic a terra fa camminare lì.
4. **F**: con un nemico vicino l'Avatar si gira, gli va incontro e colpisce; senza, colpisce dritto.
5. **Pad**: A sul nemico col puntatore lo attacca; X in guardia attacca il più vicino.
6. Spenta l'opzione **Combattere a clic**, il combattimento torna come l'originale.
