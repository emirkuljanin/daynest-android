package com.emirkuljanin.daynest.domain

// ADR 0004. Keep exact lookup first. Only try defined GTIN padding or UPC-E expansion.
internal class RetailCode private constructor(val raw: String, val keys: List<String>) {
    companion object {
        fun parse(raw: String, compressed: Boolean = false): RetailCode? {
            if (raw.any { it !in '0'..'9' }) return null
            val digits = if (compressed) expand(raw) ?: return null else raw
            if (digits.length !in setOf(8, 12, 13, 14)) return null
            if (!validCheckDigit(digits)) return null
            val keys = linkedSetOf(raw, digits)
            val gtin = digits.padStart(14, '0')
            if (gtin.startsWith('0')) {
                keys.add(gtin.takeLast(13))
                if (gtin.startsWith("00")) keys.add(gtin.takeLast(12))
            }
            if (gtin.startsWith("000000")) {
                val suffix = gtin.takeLast(8)
                // A bare catalog key carries no symbology. Avoid a conflicting compressed UPC.
                val upc = expand(suffix)?.takeIf(::validCheckDigit)
                if (upc == null || upc.padStart(14, '0') == gtin) keys.add(suffix)
            }
            keys.add(gtin)
            if (gtin.startsWith("00")) {
                // A catalog key is just digits. Never guess a UPC-E alias that could also be EAN-8.
                val short = compress(gtin.takeLast(12))
                if (short != null && !validCheckDigit(short)) keys.add(short)
            }
            return RetailCode(raw, keys.toList())
        }

        private fun validCheckDigit(value: String) = value.reversed()
            .mapIndexed { i, c -> c.digitToInt() * if (i % 2 == 0) 1 else 3 }.sum() % 10 == 0

        private fun compress(upc: String): String? {
            if (upc.first() !in "01") return null
            val maker = upc.substring(1, 6)
            val product = upc.substring(6, 11)
            val body = when {
                maker.takeLast(3) in setOf("000", "100", "200") && product.startsWith("00") ->
                    maker.take(2) + product.takeLast(3) + maker[2]
                maker.endsWith("00") && maker[2] >= '3' && product.startsWith("000") ->
                    maker.take(3) + product.takeLast(2) + '3'
                maker.endsWith('0') && maker[3] != '0' && product.startsWith("0000") ->
                    maker.take(4) + product.last() + '4'
                !maker.endsWith('0') && product.startsWith("0000") && product.last() >= '5' ->
                    maker + product.last()
                else -> return null
            }
            return upc.first() + body + upc.last()
        }

        private fun expand(raw: String): String? {
            if (raw.length != 8 || raw.first() !in "01") return null
            val body = raw.substring(1, 7)
            val digits = when (val last = body.last()) {
                '0', '1', '2' -> body.take(2) + last + "0000" + body.substring(2, 5)
                '3' -> body.take(3) + "00000" + body.substring(3, 5)
                '4' -> body.take(4) + "00000" + body[4]
                else -> body.take(5) + "0000" + last
            }
            return raw.first() + digits + raw.last()
        }
    }
}

internal data class LabelWord(val text: String, val left: Int, val middle: Int, val height: Int)

internal data class LabelDraft(
    val kcal: Double? = null,
    val protein: Double? = null,
    val carbs: Double? = null,
    val fat: Double? = null,
    val basis: Basis? = null,
) {
    val empty get() = listOfNotNull(kcal, protein, carbs, fat).isEmpty()
}

// Only use a single readable value with the expected unit on the same visual line.
// A second value in another column invalidates the row. The user can crop and retry.
internal object NutritionPanel {
    private val decimal = """(?<![\d.,+\-])(\d+(?:[.,]\d+)?)"""
    private val energy = Regex("""^(?:(?:energy|calories)\s*:?\s*)?(?:\d+(?:[.,]\d+)?\s*kj\s*/?\s*)?$decimal\s*kcal$""")
    private val gram = Regex("""^$decimal\s*g(?:\s+\d+(?:[.,]\d+)?\s*%)?$""")
    private val simpleCalories = Regex("""^calories\s*:?\s*$decimal$""")
    private val headings = mapOf(
        Basis.G100 to Regex("""\b(?:per\s*)?100\s*g\b"""),
        Basis.ML100 to Regex("""\b(?:per\s*)?100\s*ml\b"""),
        Basis.SERVING to Regex("""\bper serving\b"""),
    )
    private val macroNames = listOf(
        Regex("""^(?:total\s+)?protein[s]?\b"""),
        Regex("""^(?:total\s+)?carb(?:ohydrate)?s?\b"""),
        Regex("""^(?:total\s+)?fat[s]?\b"""),
    )

    fun read(words: List<LabelWord>): LabelDraft {
        val rows = mutableListOf<MutableList<LabelWord>>()
        for (word in words.sortedBy { it.middle }) {
            val row = rows.lastOrNull()
            if (row == null || word.middle - row.first().middle > maxOf(word.height, row.first().height) / 2) {
                rows.add(mutableListOf(word))
            } else row.add(word)
        }
        return parse(rows.map { row -> row.sortedBy { it.left }.joinToString(" ") { it.text } })
    }

    fun parse(lines: List<String>): LabelDraft {
        val normalized = lines.map { it.trim().lowercase() }
        val units = headings.filter { (_, regex) ->
            normalized.any { line -> !line.startsWith("serving size") && regex.containsMatchIn(line) &&
                (line.startsWith("per") || line.startsWith("100") || line.startsWith("nutrition")) }
        }.keys
        if (units.size > 1) return LabelDraft()
        fun MatchResult.valueNumber(): Double? {
            val value = groupValues[1].replace(',', '.')
            if (value.substringAfter('.', "").length == 3) return null
            return value.toDoubleOrNull()?.takeIf { it in 0.0..999999.0 }
        }
        val kcal = normalized.singleOrNull { "kcal" in it || it.startsWith("calories") && !it.startsWith("calories from") }
            ?.let { energy.matchEntire(it) ?: simpleCalories.matchEntire(it) }?.valueNumber()
        fun macro(name: Regex): Double? {
            val row = normalized.singleOrNull { name.containsMatchIn(it) } ?: return null
            val tail = row.replaceFirst(name, "").trimStart(' ', ':')
            return gram.matchEntire(tail)?.valueNumber()
        }
        return LabelDraft(kcal, macro(macroNames[0]), macro(macroNames[1]), macro(macroNames[2]), units.singleOrNull())
    }
}
