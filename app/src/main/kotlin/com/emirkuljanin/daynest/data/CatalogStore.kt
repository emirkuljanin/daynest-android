package com.emirkuljanin.daynest.data

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import androidx.core.database.sqlite.transaction
import com.emirkuljanin.daynest.domain.*
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class CatalogStore(
    private val diary: DiaryStore,
    private val read: (String) -> InputStream?,
    private val write: (String) -> OutputStream?,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : CatalogRepository {
    private suspend fun <T> access(operation: SQLiteDatabase.() -> T): T = withContext(dispatcher) {
        try {
            diary.writableDatabase.operation()
        } catch (_: SQLiteException) {
            throw CatalogFailure(CatalogProblem.STORAGE)
        } catch (_: IOException) {
            throw CatalogFailure(CatalogProblem.STORAGE)
        } catch (_: SecurityException) {
            throw CatalogFailure(CatalogProblem.STORAGE)
        } catch (_: IllegalArgumentException) {
            throw CatalogFailure(CatalogProblem.STORAGE)
        }
    }

    private fun SQLiteDatabase.count() = compileStatement("SELECT count(*) FROM products").use {
        it.simpleQueryForLong().toInt()
    }

    private fun Cursor.product(): Product {
        fun macro(i: Int) = if (isNull(i)) null else getDouble(i)
        return Product(
            getString(0), getString(1), getString(2), Basis.valueOf(getString(3)),
            Nutrition(getDouble(4), macro(5), macro(6), macro(7)), Origin.valueOf(getString(8)),
        )
    }

    private fun Product.values() = ContentValues().apply {
        put("code", code)
        put("name", name)
        put("brand", brand)
        put("basis", basis.name)
        put("kcal", nutrition.kcal)
        put("protein", nutrition.protein)
        put("carbs", nutrition.carbs)
        put("fat", nutrition.fat)
        put("origin", origin.name)
    }

    override suspend fun find(query: String, offset: Int) = access {
        val term = query.trim()
        val result = rawQuery(
            """SELECT * FROM products
               WHERE instr(code, ?) > 0 OR instr(lower(name),lower(?)) > 0 OR instr(lower(brand),lower(?)) > 0
               ORDER BY (code = ?) DESC, name COLLATE NOCASE, code LIMIT ? OFFSET ?""",
            arrayOf(term, term, term, term, (CATALOG_PAGE_SIZE + 1).toString(), offset.toString()),
        ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.product()) } }
        CatalogPage(count(), result.take(CATALOG_PAGE_SIZE), result.size > CATALOG_PAGE_SIZE)
    }

    override suspend fun save(product: Product, editing: Boolean) = access {
        transaction {
            if (editing) {
                if (update("products", product.values(), "code=?", arrayOf(product.code)) != 1) {
                    throw CatalogFailure(CatalogProblem.STORAGE)
                }
            } else {
                if (count() >= CATALOG_LIMIT) throw CatalogFailure(CatalogProblem.FULL)
                if (!addMissing(product)) throw CatalogFailure(CatalogProblem.DUPLICATE)
            }
        }
    }

    override suspend fun remove(code: String) = access {
        delete("products", "code=?", arrayOf(code))
        Unit
    }

    private fun SQLiteDatabase.addMissing(product: Product) =
        insertWithOnConflict("products", null, product.values(), SQLiteDatabase.CONFLICT_IGNORE) != -1L

    override suspend fun preview(document: String) = access {
        val codes = rawQuery("SELECT code FROM products", null).use { rows ->
            buildSet { while (rows.moveToNext()) add(rows.getString(0)) }
        }
        val input = read(document) ?: throw CatalogFailure(CatalogProblem.STORAGE)
        input.use { CatalogFiles.preview(it, codes) }
    }

    override suspend fun confirm(review: ImportReview) = access {
        transaction {
            val inserted = review.products.count { addMissing(it) }
            if (count() > CATALOG_LIMIT) throw CatalogFailure(CatalogProblem.FULL)
            inserted
        }
    }

    override suspend fun export(document: String) = access {
        val rows = rawQuery("SELECT * FROM products ORDER BY code", null).use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.product()) }
        }
        val output = write(document) ?: throw CatalogFailure(CatalogProblem.STORAGE)
        output.use { CatalogFiles.export(it, rows) }
        rows.size
    }
}
