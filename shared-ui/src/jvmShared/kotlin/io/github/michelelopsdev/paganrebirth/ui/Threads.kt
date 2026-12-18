package io.github.michelelopsdev.paganrebirth.ui

import java.util.stream.IntStream

// I thread per i filtri e la vista girata: uguali sul PC e su Android (docs/57).
actual fun platformCores(): Int = Runtime.getRuntime().availableProcessors().coerceIn(1, 16)

actual fun platformBands(n: Int, job: (Int) -> Unit) = IntStream.range(0, n).parallel().forEach { job(it) }
