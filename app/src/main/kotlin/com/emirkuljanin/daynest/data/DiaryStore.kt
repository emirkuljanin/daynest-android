package com.emirkuljanin.daynest.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteException
import com.emirkuljanin.daynest.domain.StorageFailure
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.core.database.sqlite.transaction
import com.emirkuljanin.daynest.domain.Appetite
import com.emirkuljanin.daynest.domain.Change
import com.emirkuljanin.daynest.domain.Diary
import com.emirkuljanin.daynest.domain.DiaryRepository
import com.emirkuljanin.daynest.domain.Entry
import com.emirkuljanin.daynest.domain.Goals
import com.emirkuljanin.daynest.domain.Meal
import com.emirkuljanin.daynest.domain.Nutrition
import com.emirkuljanin.daynest.domain.Portion
import com.emirkuljanin.daynest.domain.Slot
import java.time.LocalDate
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DiaryStore(
    context: Context,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : SQLiteOpenHelper(context.applicationContext, "daynest.db", null, 2), DiaryRepository {
    override fun onConfigure(db: SQLiteDatabase) = db.setForeignKeyConstraintsEnabled(true)

    override fun onCreate(db: SQLiteDatabase) {
        createProducts(db)
        db.execSQL("CREATE TABLE goals (id INTEGER PRIMARY KEY, energy INTEGER, protein INTEGER, carbs INTEGER, fat INTEGER, water INTEGER, support INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE days (day TEXT PRIMARY KEY, water INTEGER NOT NULL DEFAULT 0, appetite TEXT)")
        db.execSQL("CREATE TABLE meals (id INTEGER PRIMARY KEY, name TEXT NOT NULL, portions INTEGER NOT NULL CHECK(portions > 0))")
        val food = "name TEXT NOT NULL, kcal REAL NOT NULL, protein REAL, carbs REAL, fat REAL, quantity REAL NOT NULL CHECK(quantity > 0)"
        db.execSQL("CREATE TABLE entries (id INTEGER PRIMARY KEY, day TEXT NOT NULL, slot TEXT NOT NULL, $food)")
        db.execSQL("CREATE INDEX entries_by_day ON entries(day)")
        db.execSQL("CREATE TABLE ingredients (meal INTEGER NOT NULL REFERENCES meals(id) ON DELETE CASCADE, $food)")
        db.execSQL("CREATE INDEX ingredients_by_meal ON ingredients(meal)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) createProducts(db)
    }

    private fun createProducts(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE products (
                code TEXT PRIMARY KEY NOT NULL, name TEXT NOT NULL, brand TEXT NOT NULL,
                basis TEXT NOT NULL, kcal REAL NOT NULL, protein REAL, carbs REAL, fat REAL,
                origin TEXT NOT NULL
            )""",
        )
        db.execSQL("CREATE INDEX products_by_name ON products(name COLLATE NOCASE,code)")
    }

    // Read back the new snapshot before committing, so a failed refresh rolls the write back.
    override suspend fun load(date: LocalDate, change: Change?): Diary = withContext(dispatcher) {
        try {
            transact(date, change)
        } catch (failure: SQLiteException) {
            throw StorageFailure(failure)
        }
    }

    private fun transact(date: LocalDate, change: Change?): Diary = writableDatabase.transaction {
        if (change != null) applyChange(date.toString(), change)
        readDiary(date)
    }

    private fun SQLiteDatabase.applyChange(day: String, change: Change) {
        when (change) {
            is Change.Log -> change.portions.forEach { item ->
                insertOrThrow("entries", null, item.values().apply {
                    put("day", day)
                    put("slot", change.slot.name)
                })
            }
            is Change.Replace -> with(change.entry) {
                update("entries", portion.values().apply { put("slot", slot.name) }, "id=? AND day=?", arrayOf(id.toString(), day))
            }
            is Change.Remove -> delete("entries", "id=? AND day=?", arrayOf(change.id.toString(), day))
            is Change.Keep -> {
                val meal = change.meal
                val key = insertOrThrow("meals", null, ContentValues().apply {
                    put("name", meal.name)
                    put("portions", meal.yield)
                })
                meal.ingredients.forEach { item ->
                    insertOrThrow("ingredients", null, item.values().apply { put("meal", key) })
                }
            }
            is Change.Forget -> delete("meals", "id=?", arrayOf(change.id.toString()))
            is Change.SetGoals -> with(change.values) {
                execSQL(
                    "INSERT OR REPLACE INTO goals VALUES(1,?,?,?,?,?,?)",
                    arrayOf(energy, protein, carbs, fat, water, if (support) 1 else 0),
                )
            }
            is Change.Water -> {
                ensureDay(day)
                execSQL("UPDATE days SET water=max(0,water+?) WHERE day=?", arrayOf<Any>(change.delta, day))
            }
            is Change.CheckIn -> {
                ensureDay(day)
                execSQL("UPDATE days SET appetite=? WHERE day=?", arrayOf(change.appetite?.name, day))
            }
        }
    }

    private fun SQLiteDatabase.ensureDay(day: String) {
        execSQL("INSERT OR IGNORE INTO days(day) VALUES(?)", arrayOf(day))
    }

    private fun Portion.values() = ContentValues().apply {
        put("name", name)
        put("kcal", perServing.kcal)
        put("protein", perServing.protein)
        put("carbs", perServing.carbs)
        put("fat", perServing.fat)
        put("quantity", quantity)
    }

    private fun Cursor.portion(): Portion {
        fun macro(index: Int) = if (isNull(index)) null else getDouble(index)
        return Portion(getString(0), Nutrition(getDouble(1), macro(2), macro(3), macro(4)), getDouble(5))
    }

    private fun SQLiteDatabase.readDiary(date: LocalDate): Diary {
        val day = arrayOf(date.toString())
        val goals = rawQuery("SELECT energy,protein,carbs,fat,water,support FROM goals", null).use { c ->
            fun value(i: Int) = if (c.isNull(i)) null else c.getInt(i)
            if (c.moveToFirst()) Goals(value(0), value(1), value(2), value(3), value(4), c.getInt(5) == 1) else Goals()
        }
        val (water, appetite) = rawQuery("SELECT water,appetite FROM days WHERE day=?", day).use { c ->
            if (c.moveToFirst()) c.getInt(0) to c.getString(1)?.let(Appetite::valueOf) else 0 to null
        }
        val fields = "name,kcal,protein,carbs,fat,quantity"
        val entries = rawQuery("SELECT $fields,id,slot FROM entries WHERE day=? ORDER BY id", day).use { c ->
            buildList {
                while (c.moveToNext()) add(Entry(c.getLong(6), Slot.valueOf(c.getString(7)), c.portion()))
            }
        }
        val recent = rawQuery("SELECT $fields FROM entries ORDER BY id DESC LIMIT 100", null).use { c ->
            buildList { while (c.moveToNext()) add(c.portion().copy(quantity = 1.0)) }
                .distinct().take(20)
        }
        val parts = mutableMapOf<Long, MutableList<Portion>>()
        rawQuery("SELECT $fields,meal FROM ingredients ORDER BY rowid", null).use { c ->
            while (c.moveToNext()) parts.getOrPut(c.getLong(6)) { mutableListOf() }.add(c.portion())
        }
        val meals = rawQuery("SELECT id,name,portions FROM meals ORDER BY id DESC", null).use { c ->
            buildList {
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    add(Meal(id, c.getString(1), parts.getValue(id), c.getInt(2)))
                }
            }
        }
        return Diary(date, goals, entries, meals, water, appetite, recent)
    }
}
