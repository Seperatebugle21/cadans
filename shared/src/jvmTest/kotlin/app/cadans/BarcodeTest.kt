package app.cadans

import app.cadans.catalog.Catalog
import app.cadans.catalog.Inflate
import app.cadans.model.Nutrient
import java.util.zip.Deflater
import java.util.zip.Inflater
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The products that only the scanner finds. tools/build_catalog.py packs them. */
class BarcodeTest {
    private val catalog = Catalog(catalogDriver("generic.db"), catalogDriver("off.db")) { "nl" }
    private val off = catalogDriver("off.db")

    private fun <A> rows(sql: String, read: (app.cash.sqldelight.db.SqlCursor) -> A): List<A> = off.executeQuery(null, sql, { cursor ->
        app.cash.sqldelight.db.QueryResult.Value(buildList { while (cursor.next().value) add(read(cursor)) })
    }, 0).value

    private fun packed(data: ByteArray, level: Int, words: ByteArray): ByteArray = Deflater(level, true).run {
        if (words.isNotEmpty()) setDictionary(words)
        setInput(data)
        finish()
        val out = ByteArray(data.size * 2 + 100)
        out.copyOf(deflate(out))
    }

    @Test
    fun whatIsPackedComesOutTheSame() {
        val random = Random(1)
        val words = "Biscuits au chocolat noir Melk Brood Kaas".encodeToByteArray()
        val texts = listOf(
            ByteArray(0), "a".encodeToByteArray(), ByteArray(70_000) { 65 }, random.nextBytes(80_000),
            buildString { repeat(4000) { append(listOf("Melk ", "Brood ", "Kaas ", "123\n", "é ")[random.nextInt(5)]) } }.encodeToByteArray(),
        )
        for (text in texts) for (level in listOf(0, 1, 6, 9)) for (dictionary in listOf(ByteArray(0), words)) {
            assertContentEquals(text, Inflate.unpack(packed(text, level, dictionary), dictionary), "${text.size} bytes, level $level, ${dictionary.size} words")
        }
        assertFails { Inflate.unpack(byteArrayOf(7, 7, 7, 7)) }
    }

    @Test
    fun everyBlockOpensAndHoldsWhatItShould() {
        val words = rows("SELECT data FROM extra WHERE name = 'words'") { it.getBytes(0)!! }.single()
        val count = rows("SELECT data FROM extra WHERE name = 'barcodes'") { it.getBytes(0)!! }.single().decodeToString().toInt()
        val blocks = rows("SELECT data FROM pack ORDER BY first") { it.getBytes(0)!! }
        assertTrue(count > 1_300_000, "$count products")
        val buffer = ByteArray(1 shl 20)
        var products = 0
        for (block in blocks) {
            val other = Inflater(true).run {
                setDictionary(words)
                setInput(block)
                buffer.copyOf(inflate(buffer))
            }
            assertContentEquals(other, Inflate.unpack(block, words))
            val columns = other.decodeToString().split('\u0001').map { it.split('\n') }
            assertEquals(12, columns.size)
            assertEquals(setOf(columns[0].size), columns.map { it.size }.toSet())
            products += columns[0].size
        }
        assertEquals(count, products)
    }

    @Test
    fun aScanFindsAProductThatNobodyFindsByName() {
        val bread = assertNotNull(catalog.food("10000038958"))
        assertEquals("Super Seedy & Nutty Porridge" to "Bio & Me", bread.name to bread.brand)
        assertEquals(listOf(401.0, 11.0, 48.0, 15.0, 9.7, 2.1, 15.0, 12.0), listOf(Nutrient.Energy, Nutrient.Protein, Nutrient.Carbs, Nutrient.Fat, Nutrient.Sugar, Nutrient.SaturatedFat, Nutrient.Fiber, Nutrient.Sodium).map { bread.per100g[it] })
        // The same number as a scanner in another country reports it.
        assertEquals(bread, catalog.food("0010000038958"))
        assertNull(catalog.food("10000038959"))
        assertNull(catalog.nameOnly("10000038958"), "There is nothing left to type")
        assertTrue(catalog.foodCount() > 1_400_000)
    }

    @Test
    fun ofSomeOnlyTheNameIsKnown() {
        assertNull(catalog.food("4068261033218"))
        val drink = assertNotNull(catalog.nameOnly("4068261033218"))
        assertEquals("River Orange" to "River", drink.name to drink.brand)
        assertNull(drink.per100g[Nutrient.Energy])
        assertNull(catalog.nameOnly("0000000000000"))
        assertNull(catalog.nameOnly("x"))
    }

    @Test
    fun onlyRealBarcodesCount() {
        for (good in listOf("3017620422003", "5449000000996", "96385074", "012345678905")) assertTrue(Catalog.isBarcode(good), good)
        for (bad in listOf("3017620422004", "2000000000015", "00000000", "0000000000000", "own:1234567", "1234567", "")) assertFalse(Catalog.isBarcode(bad), bad)
    }
}
