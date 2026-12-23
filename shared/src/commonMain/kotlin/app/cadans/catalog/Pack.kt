package app.cadans.catalog

import app.cadans.model.Food
import app.cadans.model.FoodSource
import app.cadans.model.Nutrient
import app.cadans.model.Nutrients

/** A block of 256 products as tools/build_catalog.py packs them: a column for each kind of value, with a line for each product. */
internal object Pack {
    private val VALUES = listOf(
        Nutrient.Energy, Nutrient.Protein, Nutrient.Carbs, Nutrient.Fat, Nutrient.Sugar, Nutrient.SaturatedFat, Nutrient.Fiber, Nutrient.Sodium,
    )

    /** The product with this [code] in the block that starts with [first], or null. Without known values it only has a name. */
    fun find(data: ByteArray, words: ByteArray, first: Long, code: Long): Food? {
        val columns = Inflate.unpack(data, words).decodeToString().split('\u0001').map { it.split('\n') }
        var at = first
        val line = columns[0].indexOfFirst { step ->
            at += step.toLong()
            at >= code
        }
        if (line < 0 || at != code) return null
        fun text(column: Int) = columns[column][line].ifEmpty { null }
        return Food(
            code = code.toString().let { if (it.length <= 8) it.padStart(8, '0') else it.padStart(13, '0') },
            name = columns[1][line],
            brand = text(2),
            source = FoodSource.OpenFoodFacts,
            per100g = Nutrients(VALUES.mapIndexedNotNull { i, nutrient -> text(4 + i)?.toDoubleOrNull()?.let { nutrient to it } }.toMap()),
            servingGrams = text(3)?.toDoubleOrNull(),
        )
    }
}
