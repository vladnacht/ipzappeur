package io.github.vladnacht.ipzappeur.player

/** Digits typed on the remote to jump to a channel number. */
class NumberEntry(private val maxDigits: Int = 5) {
    var digits: String = ""
        private set

    fun press(digit: Int): String {
        if (digits.length < maxDigits && digit in 0..9) digits += digit
        return digits
    }

    fun value(): Int? = digits.toIntOrNull()

    fun clear() {
        digits = ""
    }
}
