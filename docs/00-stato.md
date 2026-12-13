# Stato del progetto

*Aggiornato al 13 dicembre 2026.*

## In breve

Il progetto è all'inizio: c'è solo la documentazione. La valutazione di fattibilità dice che **tutto si può fare in Kotlin**, senza codice nativo. Il prossimo passo è scegliere lo strumento della fase 1 e poi preparare lo scheletro del progetto Gradle.

## Fatto

| Data | Cosa | Documento |
| --- | --- | --- |
| 2026-12-13 | README, LICENSE (GPLv3), NOTICE, licenze e marchi, stile del codice | [README](../README.md), [NOTICE](../NOTICE.md), [Licenze e marchi](03-licenze-e-marchi.md) |
| 2026-12-13 | Valutazione: si può fare tutto in Kotlin? Sì; tre parti senza equivalente pronto (musica su Android, shader, gamepad sul PC) | [Fattibilità](04-fattibilita-tutto-kotlin.md) |
| 2026-12-13 | Analisi della fase 1 (estrazione delle risorse) e impostazione della fase 2 (porting) | [Fase 1](05-fase-1-estrazione-risorse.md), [Fase 2](06-fase-2-porting-rust-kotlin.md) |

## In corso

- Revisione dei documenti da parte del maintainer.

## Prossimi passi

1. Il maintainer legge la valutazione di fattibilità e sceglie lo strumento della fase 1 (consigliato: Kotlin).
2. Scelte della fase 1: shape (consigliato: un atlante per shape), mappe (consigliato: JSON), dove avviene l'estrazione (consigliato: nell'app).
3. Impronte SHA-256 della copia del maintainer e nomi dei file da confermare (`u8tool U8 info`).
4. Blocco 1a: scheletro Gradle, moduli vuoti, `--verify`, `--hashes`.

## Decisioni aperte

Vedi [Decisioni](01-decisioni.md#scelte-aperte).
