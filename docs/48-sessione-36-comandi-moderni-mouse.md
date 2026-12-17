# Sessione 36: i comandi moderni col mouse

*Scritto il 17 dicembre 2026.* Prima parte della **#29** di [docs/30](30-migliorie-da-paganrebuild.md) (`controls.rs` nel riferimento). Il maintainer ha scelto di farle tutte, **spente di serie**. Questa sessione fa la parte del mouse; il pad (tasto che usa la cosa vicina, scorrere le cose, menu usa/prendi, scorrere nei contenitori) e il combattimento a clic vengono nelle prossime.

## 1. Cosa deve succedere

Con l'opzione **Comandi moderni** (scheda Comandi, `comandi_moderni`, spenta):

- **Un clic su una cosa la usa** (come il doppio clic dell'originale): porte, leve, libri, persone con cui parlare, corpi da frugare. Se è troppo lontana (oltre 128 unità fra le impronte, o 64 di altezza), l'Avatar ci va prima a piedi e la usa arrivato. Una cosa che si può solo portare, lontana, lo fa solo andare lì.
- **Il tasto destro guarda** quello che c'è sotto il puntatore, invece di far camminare.
- Con **Clic per camminare** (`clic_cammina`, accesa quando i comandi moderni sono accesi): un clic a terra, o su una cosa che non si usa, fa camminare l'Avatar fin lì, per la strada trovata dal pathfinder.
- Con **Tenere per seguire** (`tenere_segue`, accesa): il sinistro tenuto a terra (più di 300 ms) fa seguire il puntatore all'Avatar, come il destro tenuto dell'originale, finché lo si lascia.
- Qualsiasi comando del giocatore (frecce, pad, salto, arma) ferma la camminata in corso. Una camminata che non va avanti per un secondo rifà la strada una volta, poi si ferma. Le scene e i dialoghi (Avatar fermo per lo script) non prendono ordini.
- Spenta l'opzione, i comandi sono quelli di adesso.

## 2. Come si fa

- `Route.points`: il pathfinder dà anche i punti dove finisce ogni passo.
- `engine-u8/game/Orders.kt`:
  - `Order` (meta, cosa usare arrivato, punti, prossimo punto, tick fermo);
  - `GameTick.orderWalk(meta, use)`, `orderUse(id)` (la usa se è a portata, se no ci va), `cancelOrder`, `usable(id)` (lo script ha l'evento "usa"), `atHand(id)`.
  - In `GameTick.step`, senza comandi del giocatore, l'ordine dà all'Avatar la direzione del prossimo punto (`AvatarInput`), come se il giocatore tenesse quella freccia; arrivato si ferma e usa la cosa.
- `shared-ui`: con l'opzione accesa, `WorldView.click` usa o fa camminare al posto di guardare, il doppio clic non serve più, il destro guarda e il sinistro tenuto a terra segue il puntatore. Il punto a terra viene da `aimPoint` (sessione 33).

## 3. Test

`RealOrdersTest` (casa di Devon, mappa 3, dopo la scena d'inizio):
- un ordine verso un punto vicino porta l'Avatar lì;
- una freccia lo ferma;
- una cosa usabile a portata si usa subito, una lontana dopo esserci arrivato.

`ModernClickTest`: con l'opzione, un clic su una cosa la usa invece di guardarla; spenta, la guarda.

Prova completa 18 [OK].

## 4. Blocchi

| Blocco | Cosa si fa |
| --- | --- |
| 36-1 | `Route.points`, `Orders.kt`, ordine in `GameTick.step`; `RealOrdersTest` |
| 36-2 | `WorldView`/`WorldScreen`: clic, destro, tenere; tre opzioni; `ModernClickTest`; prova completa; "Fine della sessione 36" |

## Blocco 36-1 (fatto)

- `Route.points`; `engine-u8/game/Orders.kt` (`Order`, `usable`, `atHand`, `mayOrder`, `orderWalk`, `orderUse`, `cancelOrder`, `orderInput`); `GameTick.order` e il suo posto in `step` (un comando del giocatore o una scena lo fermano). Senza ordini il motore è quello di prima (tracce col fork uguali).
- `RealOrdersTest`: mandato verso un punto ci arriva, una freccia lo ferma. 498 test.

## Blocco 36-2 (fatto)

- `WorldView`: con **Comandi moderni** un clic su una cosa la usa (`orderUse`: subito se a portata, se no l'Avatar ci va), su una cosa che non si usa o a terra cammina lì (`orderWalk` col punto di `aimPoint`); nelle finestre un clic usa; il destro guarda; il sinistro tenuto 300 ms a terra fa seguire il puntatore (`leftPress`, `checkHold`, lasciarlo non è un clic).
- Opzioni **Comandi moderni** (`comandi_moderni`, spenta), **Clic per camminare** (`clic_cammina`) e **Tenere per seguire** (`tenere_segue`), scheda Comandi.
- `ModernClickTest`. 499 test, prova completa 18 [OK].

## Fine della sessione 36

Per la prova del maintainer (accendere prima *Comandi moderni* nella scheda Comandi):

1. **Prova completa**: deve dare 18 [OK].
2. **Clic che usa**: un clic su una porta vicina la apre, su una persona ci parla; su una cosa lontana l'Avatar ci va e poi la usa.
3. **Clic per camminare**: un clic a terra lo fa camminare fin lì girando intorno agli ostacoli; una freccia o il pad lo fermano.
4. **Destro**: guarda la cosa sotto il puntatore (anche nelle finestre).
5. **Tenere per seguire**: il sinistro tenuto a terra lo fa andare verso il puntatore finché lo si lascia.
6. Spegnendo *Comandi moderni* tutto torna come prima.
