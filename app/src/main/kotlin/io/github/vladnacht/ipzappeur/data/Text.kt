package io.github.vladnacht.ipzappeur.data

import java.text.Normalizer

private val combiningMarks = Regex("\\p{Mn}+")

/** "Café TV" → "cafe tv", so search ignores accents and case. */
fun String.foldAccents(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD).replace(combiningMarks, "").lowercase()
