package com.emirkuljanin.daynest.domain

// Matches the maximum size of a portable catalog. Keep leading zeroes in every path.
const val CATALOG_PAGE_SIZE = 20
const val CATALOG_LIMIT = 10_000
enum class Basis { SERVING, G100, ML100, LABEL100 }
enum class Origin { PERSONAL, OPEN_FOOD_FACTS, USDA, REVIEWED_LABEL }

fun validBarcode(value: String) = value.length in 4..14 && value.all { it in '0'..'9' }

data class Product(
    val code: String,
    val name: String,
    val brand: String,
    val basis: Basis,
    val nutrition: Nutrition,
    val origin: Origin = Origin.PERSONAL,
) {
    init {
        require(validBarcode(code) && name.isNotBlank() && name.length <= 120 && brand.length <= 80)
        require((name + brand).none { it.isISOControl() })
        with(nutrition) {
            require(listOfNotNull(kcal, protein, carbs, fat).all { it in 0.0..999999.0 })
        }
    }

    fun portion(amount: Double): Portion {
        val scale = if (basis == Basis.SERVING) amount else amount / 100
        return Portion(name, nutrition, scale)
    }
}

data class CatalogPage(val count: Int, val products: List<Product>, val more: Boolean)
data class ImportReview(val products: List<Product>, val duplicates: Int, val invalid: Int, val fromOff: Boolean)
enum class CatalogProblem { INVALID_FILE, TOO_LARGE, STORAGE, DUPLICATE, FULL }
class CatalogFailure(val problem: CatalogProblem) : Exception()

interface CatalogRepository {
    suspend fun find(query: String, offset: Int = 0): CatalogPage
    suspend fun save(product: Product, editing: Boolean)
    suspend fun remove(code: String)
    suspend fun preview(document: String): ImportReview
    suspend fun confirm(review: ImportReview): Int
    suspend fun export(document: String): Int
}
