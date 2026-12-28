package com.emirkuljanin.daynest

import android.content.Context
import com.emirkuljanin.daynest.data.*
import com.emirkuljanin.daynest.domain.*
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.util.zip.GZIPOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

// ADR 0003. All fixtures are invented.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CatalogTest {
    private val app = RuntimeEnvironment.getApplication()
    private val day = LocalDate.of(2026, 5, 7)
    private val item = Product("00000042", "Oats, toasted", "Demo", Basis.G100, Nutrition(340.0, 11.0))
    private var file = byteArrayOf()
    private val output = ByteArrayOutputStream()
    private val diary = DiaryStore(app, Dispatchers.Unconfined)
    private val store = CatalogStore(diary, { file.inputStream() }, { output }, Dispatchers.Unconfined)
    private val header = "code\tproduct_name\tbrands\tenergy-kcal_100g\tproteins_100g\tfat_100g\n"

    @After fun release() = diary.close()

    @Test fun versionOneDiaryUpgradesWithoutLosingHistory() = runBlocking {
        app.openOrCreateDatabase("daynest.db", Context.MODE_PRIVATE, null).use { db ->
            diary.onCreate(db)
            db.execSQL("DROP TABLE products")
            db.execSQL("INSERT INTO days VALUES ('2026-05-07',250,NULL)")
            db.version = 1
        }
        assertEquals(250, diary.load(day).water)
        store.save(item, false)
        val snapshot = diary.load(day, Change.Log(Slot.LUNCH, listOf(item.portion(25.0))))
        assertEquals(85.0, snapshot.totals.kcal, 0.0)
        store.save(item.copy(nutrition = Nutrition(510.0)), true)
        diary.close()
        assertEquals(510.0, store.find("00000042").products.single().nutrition.kcal, 0.0)
        store.remove(item.code)
        assertEquals(85.0, diary.load(day).totals.kcal, 0.0)
    }

    @Test fun nativeRoundTripKeepsUnknownValuesAndExcludesDiaryData() = runBlocking {
        diary.load(day, Change.Log(Slot.DINNER, listOf(Portion("Diary only", Nutrition(22.0)))))
        store.save(item, false)
        assertEquals(1, store.export("test"))
        file = output.toByteArray()
        assertFalse(file.decodeToString().contains("Diary only"))
        store.remove(item.code)
        val review = store.preview("test")
        assertEquals(0, store.find("").count)
        assertEquals(item, review.products.single())
        assertEquals(1, store.confirm(review))
        assertEquals(0, store.confirm(review))
        assertEquals(item, store.find("demo").products.single())
    }

    @Test fun compressedOffSkipsDuplicatesUnknownEnergyAndMalformedRows() = runBlocking {
        store.save(item, false)
        val tsv = "\uFEFF" + header +
            "00000042\tOther\tLabel\t900\t10\t0\n" +
            "00223344\t\"Milk, plain\"\tExample\t42,5\t3\t\n" +
            "00223344\tSecond\tOther\t87\t8\t\n" +
            "00112233\tMissing energy\tOther\t\t5\t3\n" +
            "55555555\tInvalid\tDemo\t-12\t\t0\n"
        val gz = ByteArrayOutputStream()
        GZIPOutputStream(gz).use { it.write(tsv.toByteArray()) }
        file = gz.toByteArray()
        val review = store.preview("test")
        assertEquals(2, review.duplicates)
        assertEquals(2, review.invalid)
        assertTrue(review.fromOff)
        val milk = review.products.single()
        assertEquals(Basis.LABEL100, milk.basis)
        assertEquals(Nutrition(42.5, 3.0), milk.nutrition)
        assertEquals(1, store.find("").count)
        assertEquals(1, store.confirm(review))
        assertEquals(item, store.find(item.code).products.single())
        assertEquals(milk, store.find("milk").products.single())
    }

    @Test fun unsupportedAndTruncatedFilesDoNotMutateCatalog() = runBlocking {
        store.save(item, false)
        for (bad in listOf("no,columns\n1,2", "{\"daynestCatalog\":2,\"products\":[]}", "{\"products\":[", header + "1122\t\"no end")) {
            file = bad.toByteArray()
            val problem = try { store.preview("test"); null } catch (e: CatalogFailure) { e.problem }
            assertEquals(CatalogProblem.INVALID_FILE, problem)
        }
        assertEquals(item, store.find("").products.single())
    }

    @Test fun commitFailureRollsBackTheEntireBatch() = runBlocking {
        diary.writableDatabase.execSQL(
            """CREATE TRIGGER fail_second BEFORE INSERT ON products WHEN NEW.code='00000043'
               BEGIN SELECT RAISE(ABORT,'test'); END""",
        )
        val review = ImportReview(listOf(item, item.copy(code = "00000043")), 0, 0, false)
        val result = try { store.confirm(review); null } catch (e: CatalogFailure) { e.problem }
        assertEquals(CatalogProblem.STORAGE, result)
        assertEquals(0, store.find("").count)
    }

    @Test fun tooManyRowsAndExcessiveExpandedFilesAreRejected() {
        val tooMany = header + "00000042\tDemo\tBrand\t300\t12\t1\n".repeat(CATALOG_LIMIT + 1)
        val error = assertThrows(CatalogFailure::class.java) { CatalogFiles.preview(tooMany.byteInputStream(), emptySet()) }
        assertEquals(CatalogProblem.TOO_LARGE, error.problem)
        val compressed = ByteArrayOutputStream()
        GZIPOutputStream(compressed).use { output ->
            output.write(header.toByteArray())
            val line = ("0\t" + "x".repeat(4096) + "\n").toByteArray()
            repeat(4100) { output.write(line) }
        }
        val oversized = assertThrows(CatalogFailure::class.java) {
            CatalogFiles.preview(compressed.toByteArray().inputStream(), emptySet())
        }
        assertEquals(CatalogProblem.TOO_LARGE, oversized.problem)
    }
}
