package com.emirkuljanin.daynest.data

import android.util.JsonReader
import android.util.JsonToken
import android.util.JsonWriter
import com.emirkuljanin.daynest.domain.*
import java.io.*
import java.util.zip.GZIPInputStream
import org.apache.commons.csv.CSVFormat
import org.apache.commons.csv.CSVRecord

// ADR 0003. Only accepted snapshots are retained. No files or pending rows are staged on disk.
internal object CatalogFiles {
    private const val MAX_BYTES = 16 * 1024 * 1024

    fun preview(input: InputStream, existing: Set<String>): ImportReview {
        val seen = existing.toMutableSet()
        val pending = mutableListOf<Product>()
        var invalid = 0
        var duplicates = 0
        var rows = 0
        fun accept(product: Product?) {
            if (++rows > CATALOG_LIMIT) throw CatalogFailure(CatalogProblem.TOO_LARGE)
            when {
                product == null -> invalid++
                !seen.add(product.code) -> duplicates++
                else -> pending.add(product)
            }
        }

        try {
            val source = input.buffered()
            source.mark(2)
            val compressed = source.read() == 31 && source.read() == 139
            source.reset()
            val stream = if (compressed) GZIPInputStream(source) else source
            val decoder = Charsets.UTF_8.newDecoder()
            InputStreamReader(BoundedInput(stream), decoder).buffered().use { reader ->
                reader.mark(1)
                if (reader.read() != 0xfeff) reader.reset()
                reader.mark(8192)
                val start = buildString {
                    while (length < 8190) {
                        val char = reader.read()
                        if (char == -1 || char == '\n'.code) break
                        append(char.toChar())
                        if (char == '{'.code && trimStart().startsWith("{")) break
                    }
                }.trimStart()
                reader.reset()
                if (start.startsWith("{")) {
                    readNative(JsonReader(reader), ::accept)
                } else {
                    val delimiter = if ('\t' in start) '\t' else ','
                    readOff(reader, delimiter, ::accept)
                }
            }
        } catch (failure: CatalogFailure) {
            throw failure
        } catch (_: IOException) {
            invalidFile()
        } catch (_: IllegalArgumentException) {
            invalidFile()
        } catch (_: IllegalStateException) {
            invalidFile()
        } catch (_: UncheckedIOException) {
            invalidFile()
        }
        if (seen.size > CATALOG_LIMIT) throw CatalogFailure(CatalogProblem.FULL)
        return ImportReview(pending, duplicates, invalid, pending.any { it.origin == Origin.OPEN_FOOD_FACTS })
    }

    private fun invalidFile(): Nothing = throw CatalogFailure(CatalogProblem.INVALID_FILE)

    private fun readOff(reader: Reader, delimiter: Char, accept: (Product?) -> Unit) {
        val format = CSVFormat.DEFAULT.builder().setDelimiter(delimiter).setHeader().setSkipHeaderRecord(true)
            .setIgnoreEmptyLines(true).build()
        format.parse(reader).use { csv ->
            val headers = csv.headerNames
            require(headers.toSet().size == headers.size)
            require(headers.containsAll(listOf("code", "product_name", "energy-kcal_100g")))
            for (record in csv) {
                val product = try {
                    require(record.isConsistent)
                    record.offProduct()
                } catch (_: IllegalArgumentException) {
                    null
                }
                accept(product)
            }
        }
    }

    private fun CSVRecord.offProduct(): Product {
        fun column(key: String) = if (isMapped(key)) get(key).trim() else ""
        fun number(key: String) = column(key).takeIf { it.isNotEmpty() }?.replace(',', '.')?.toDouble()
        return Product(
            column("code"), column("product_name"), column("brands"), Basis.LABEL100,
            Nutrition(
                requireNotNull(number("energy-kcal_100g")), number("proteins_100g"),
                number("carbohydrates_100g"), number("fat_100g"),
            ),
            Origin.OPEN_FOOD_FACTS,
        )
    }

    private fun readNative(reader: JsonReader, accept: (Product) -> Unit) = with(reader) {
        beginObject()
        var version = false
        var products = false
        while (hasNext()) {
            when (nextName()) {
                "daynestCatalog" -> {
                    require(!version && peek() == JsonToken.NUMBER && nextInt() == 1)
                    version = true
                }
                "products" -> {
                    require(!products)
                    products = true
                    beginArray()
                    while (hasNext()) accept(readProduct())
                    endArray()
                }
                else -> skipValue()
            }
        }
        endObject()
        require(version && products && peek() == JsonToken.END_DOCUMENT)
    }

    private fun JsonReader.readProduct(): Product {
        val fields = mutableMapOf<String, String>()
        val numbers = mutableMapOf<String, Double>()
        var reviewedLabel: Boolean? = null
        beginObject()
        while (hasNext()) {
            val field = nextName()
            when (field) {
                "code", "name", "brand", "basis", "origin" -> {
                    require(peek() == JsonToken.STRING && field !in fields)
                    fields[field] = nextString()
                }
                "reviewedLabel" -> {
                    require(peek() == JsonToken.BOOLEAN && reviewedLabel == null)
                    reviewedLabel = nextBoolean()
                }
                "kcal", "protein", "carbs", "fat" -> {
                    require(peek() == JsonToken.NUMBER && field !in numbers)
                    numbers[field] = nextDouble()
                }
                else -> skipValue()
            }
        }
        endObject()
        val source = when (fields["origin"]) {
            "PERSONAL" -> Origin.PERSONAL
            "OPEN_FOOD_FACTS" -> Origin.OPEN_FOOD_FACTS
            "USDA" -> Origin.USDA
            else -> throw CatalogFailure(CatalogProblem.INVALID_FILE)
        }
        require(reviewedLabel == null || source == Origin.PERSONAL)
        return Product(
            requireNotNull(fields["code"]), requireNotNull(fields["name"]), fields["brand"].orEmpty(),
            Basis.valueOf(requireNotNull(fields["basis"])),
            Nutrition(requireNotNull(numbers["kcal"]), numbers["protein"], numbers["carbs"], numbers["fat"]),
            if (reviewedLabel == true) Origin.REVIEWED_LABEL else source,
        )
    }

    fun export(output: OutputStream, rows: List<Product>) {
        JsonWriter(output.bufferedWriter()).use { json ->
            json.beginObject().name("daynestCatalog").value(1L)
            if (rows.any { it.origin == Origin.OPEN_FOOD_FACTS }) {
                json.name("attribution").value("Open Food Facts contributors, ODbL 1.0, https://world.openfoodfacts.org")
            }
            json.name("products").beginArray()
            for (p in rows) {
                json.beginObject().name("code").value(p.code).name("name").value(p.name)
                    .name("brand").value(p.brand).name("basis").value(p.basis.name)
                    .name("kcal").value(p.nutrition.kcal)
                // Keep old v1 readers compatible. They skip the additional source detail.
                if (p.origin == Origin.REVIEWED_LABEL) {
                    json.name("origin").value(Origin.PERSONAL.name).name("reviewedLabel").value(true)
                } else json.name("origin").value(p.origin.name)
                p.nutrition.protein?.let { json.name("protein").value(it) }
                p.nutrition.carbs?.let { json.name("carbs").value(it) }
                p.nutrition.fat?.let { json.name("fat").value(it) }
                json.endObject()
            }
            json.endArray().endObject()
        }
    }

    private class BoundedInput(stream: InputStream) : FilterInputStream(stream) {
        private var bytes = 0
        private fun checkSize(n: Int) {
            if (n > 0) bytes += n
            if (bytes > MAX_BYTES) throw CatalogFailure(CatalogProblem.TOO_LARGE)
        }
        override fun read() = super.read().also { if (it >= 0) checkSize(1) }
        override fun read(buffer: ByteArray, off: Int, len: Int) =
            super.read(buffer, off, len).also(::checkSize)
    }
}
