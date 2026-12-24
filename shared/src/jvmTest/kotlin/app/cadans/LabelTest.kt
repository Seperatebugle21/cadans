package app.cadans

import app.cadans.model.Nutrient
import app.cadans.nutrition.FoodLabel
import app.cadans.nutrition.LabelPiece
import app.cadans.nutrition.LabelReading
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LabelTest {
    /** A label with a line per row and a piece per column, the way a phone reads it. [turn] is how askew the photo is. */
    private fun read(vararg rows: String, columns: List<Double> = listOf(20.0, 420.0, 620.0), turn: Double = 0.0): LabelReading {
        val pieces = rows.flatMapIndexed { row, text ->
            text.split('|').mapIndexedNotNull { column, words ->
                if (words.isBlank()) return@mapIndexedNotNull null
                val x = columns[column]
                val y = 100.0 + 40 * row
                val end = x + 11 * words.trim().length
                LabelPiece(words.trim(), x * cos(turn) - y * sin(turn), x * sin(turn) + y * cos(turn), end * cos(turn) - y * sin(turn), end * sin(turn) + y * cos(turn), 24.0)
            }
        }
        return FoodLabel.read(pieces.sortedBy { it.text.length })
    }

    private fun LabelReading.of(nutrient: Nutrient) = per100g[nutrient]

    private fun assertMuesli(read: LabelReading) {
        assertEquals(368.0, read.of(Nutrient.Energy))
        assertEquals(6.2, read.of(Nutrient.Fat))
        assertEquals(1.1, read.of(Nutrient.SaturatedFat))
        assertEquals(62.0, read.of(Nutrient.Carbs))
        assertEquals(15.0, read.of(Nutrient.Sugar))
        assertEquals(9.4, read.of(Nutrient.Fiber))
        assertEquals(11.0, read.of(Nutrient.Protein))
        assertEquals(0.05 * 400, read.of(Nutrient.Sodium))
        assertTrue(read.sure)
    }

    private val muesli = arrayOf(
        "Voedingswaarde|per 100 g|per 45 g", "Energie|1550 kJ / 368 kcal|698 kJ / 166 kcal", "Vetten|6,2 g|2,8 g", "waarvan verzadigde vetzuren|1,1 g|0,5 g",
        "Koolhydraten|62 g|28 g", "waarvan suikers|15 g|6,8 g", "Vezels|9,4 g|4,2 g", "Eiwitten|11 g|5,0 g", "Zout|0,05 g|0,02 g",
    )

    @Test
    fun theColumnFor100GramsIsTaken() = assertMuesli(read(*muesli))

    /** What ML Kit made of a photo on Android 17: "kcal" came loose from its number and took the 1 of 166. */
    @Test
    fun kcalThatIsReadWithTheNextColumnStillBelongsToItsNumber() {
        for ((hundred, portion) in listOf("1550 kJ/ 368" to "kcall 66 kcal", "1550 kJ / 368" to "kcal 166 kcal", "368 kcal/ 1550" to "kJ 166 kcal")) {
            assertMuesli(read(*muesli.map { if (it.startsWith("Energie")) "Energie|$hundred|$portion" else it }.toTypedArray()))
        }
    }

    @Test
    fun theColumnFor100GramsCanBeTheLastOne() = assertMuesli(
        read(
            *muesli.map { it.split('|').let { (name, hundred, portion) -> "$name|$portion|$hundred" } }.toTypedArray(),
            columns = listOf(20.0, 420.0, 700.0),
        ),
    )

    @Test
    fun aPhotoCanBeAskew() {
        assertMuesli(read(*muesli, turn = 0.2))
        assertMuesli(read(*muesli, turn = -0.3))
        // Taken with the phone on its side.
        assertMuesli(read(*muesli, turn = 1.55))
    }

    @Test
    fun theLetterGThatIsReadAsA9IsNotPartOfTheNumber() {
        val read = read("Nährwerte|je 100 g", "Brennwert|1002 kJ / 239 kcal", "Fett|8,79", "davon gesättigte Fettsäuren|1,29", "Kohlenhydrate|29 g", "davon Zucker|2,99", "Eiweiß|119", "Salz|1,1 g")
        assertEquals(listOf(8.7, 1.2, 29.0, 2.9, 11.0), listOf(Nutrient.Fat, Nutrient.SaturatedFat, Nutrient.Carbs, Nutrient.Sugar, Nutrient.Protein).map { read.of(it) })
        assertTrue(read.sure)
    }

    @Test
    fun a9StaysA9WhenTheNumbersHaveNoUnit() {
        val read = read("Valeurs nutritionnelles|100 g", "Energie (kJ/kcal)|2252/539", "Matières grasses (g)|30,9", "dont acides gras saturés (g)|10,6", "Glucides (g)|57,5", "dont sucres (g)|56,3", "Protéines (g)|6,3", "Sel (g)|0,107")
        assertEquals(listOf(539.0, 30.9, 10.6, 57.5, 56.3, 6.3), listOf(Nutrient.Energy, Nutrient.Fat, Nutrient.SaturatedFat, Nutrient.Carbs, Nutrient.Sugar, Nutrient.Protein).map { read.of(it) })
        assertTrue(read.sure)
    }

    @Test
    fun theUnitCanStandBeforeTheNumber() {
        val read = read("Dichiarazione nutrizionale|100 g", "Energia|kJ 250", "|kcal 60", "Grassi|g 3,1", "di cui acidi grassi saturi|g 0,3", "Carboidrati|g 5,5", "di cui zuccheri|g 5,0", "Fibre|g 2,2", "Proteine|g 1,4", "Sale|g 1,0")
        assertEquals(listOf(60.0, 3.1, 0.3, 5.5, 5.0, 2.2, 1.4, 400.0), listOf(Nutrient.Energy, Nutrient.Fat, Nutrient.SaturatedFat, Nutrient.Carbs, Nutrient.Sugar, Nutrient.Fiber, Nutrient.Protein, Nutrient.Sodium).map { read.of(it) })
    }

    @Test
    fun twoValuesCanStandInOneLine() {
        val read = read("Valeurs nutritionnelles moyennes|100 g|18 g", "Énergie|1260 kJ-305 kcal|227 kJ-55 kcal", "Matières grasses (dont acides gras saturés)|29 g (19,4 g)|5,2 g (3,5 g)", "Glucides (dont sucres)|2 g (1 g)|0,4 g (0,2 g)", "Protéines|9 g|1,6 g", "Sel|1,4 g|0,25 g", columns = listOf(20.0, 560.0, 800.0))
        assertEquals(listOf(305.0, 29.0, 19.4, 2.0, 1.0, 9.0, 1.4 * 400), listOf(Nutrient.Energy, Nutrient.Fat, Nutrient.SaturatedFat, Nutrient.Carbs, Nutrient.Sugar, Nutrient.Protein, Nutrient.Sodium).map { read.of(it) })
    }

    @Test
    fun aLabelWithOnlyKilojoulesIsCountedInKilocalories() {
        val read = read("Nutrition|per 100 g", "Energy|418.4 kJ", "Fat|0 g", "Carbohydrate|20 g", "Protein|5 g")
        assertEquals(100.0, read.of(Nutrient.Energy)!!, 0.01)
    }

    @Test
    fun theReferenceForAnAdultIsNotTheEnergy() {
        val read = read("Voeding|per 100 g", "Energie|1550 kJ / 368 kcal", "Referentie-inname van een volwassene (8 400 kJ / 2 000 kcal)")
        assertEquals(368.0, read.of(Nutrient.Energy))
        assertFalse(read.sure)
    }

    @Test
    fun withoutTheWords100GramsItIsNotSure() {
        val read = read("Voedingswaarde|per portie", "Energie|698 kJ / 166 kcal", "Vetten|2,8 g", "Koolhydraten|28 g", "Vezels|4,2 g", "Eiwitten|5,0 g")
        assertTrue(read.found)
        assertFalse(read.sure)
    }

    /** Text that goes on over several lines, one piece per line. */
    private fun running(text: String, width: Int): LabelReading {
        val lines = mutableListOf("")
        for (word in text.split(' ')) if (lines.last().length + word.length > width) lines += word else lines[lines.lastIndex] = "${lines.last()} $word".trim()
        return FoodLabel.read(lines.mapIndexed { row, line -> LabelPiece(line, 20.0, 60.0 + 32 * row, 20.0 + 11 * line.length, 62.0 + 32 * row, 24.0) })
    }

    @Test
    fun theLinesCanStandInAnyOrder() {
        val (head, energy) = muesli
        repeat(30) { seed -> assertMuesli(read(head, *(muesli.drop(2) + energy).shuffled(Random(seed)).toTypedArray())) }
    }

    @Test
    fun aLabelCanBeWrittenAsAText() {
        val parts = listOf("Energie / Énergie: 1550 kJ / 368 kcal", "Vetten / Lipides: 6,2 g - waarvan verzadigd / dont saturés: 1,1 g", "Koolhydraten / Glucides: 62 g - waarvan suikers / dont sucres: 15 g", "Vezels / Fibres: 9,4 g", "Eiwitten / Protéines: 11 g", "Zout / Sel: 0,05 g")
        for (width in 40..110) assertMuesli(running("Gemiddelde voedingswaarde per 100 g • Valeur nutritive moyenne par 100 g: " + parts.shuffled(Random(width)).joinToString(" - ") + ".", width))
    }

    @Test
    fun theWordsCanStandBehindTheNumbers() {
        val parts = listOf("1550 kJ / 368 kcal Energie", "6,2 g Vetten; 1,1 g waarvan verzadigd", "62 g Koolhydraten; 15 g waarvan suikers", "9,4 g Vezels", "11 g Eiwitten", "0,05 g Zout")
        for (width in 40..110) assertMuesli(running("Voedingswaarde per 100 g: " + parts.shuffled(Random(width)).joinToString("; ") + ".", width))
    }

    @Test
    fun theNumbersCanStandBelowTheWords() = assertMuesli(
        read(
            "Voedingswaarde per 100 g", "Energie|Vetten|waarvan verzadigd|Koolhydraten", "1550 kJ / 368 kcal|6,2 g|1,1 g|62 g", "", "waarvan suikers|Vezels|Eiwitten|Zout", "15 g|9,4 g|11 g|0,05 g",
            columns = listOf(20.0, 260.0, 380.0, 620.0),
        ),
    )

    @Test
    fun smallLettersCanLoseTheSpacesBetweenThem() =
        assertMuesli(read("Gemiddeldevoedingswaardeper100g:Energie:1550kJ/368kcal-Vetten:6,2g", "waarvanverzadigd/dontsaturés:1,1g-Koolhydraten62g-waarvansuikers15g", "Vezels9,4g-Eiwitten11g-Zout0,05g."))

    @Test
    fun theLetterGCanBeReadAsAn8() {
        val read = read("Voedingswaarde|per 100 g", "Energie|775 kJ / 186 kcal", "Vetten|13 g", "waarvan verzadigd|1,28", "Koolhydraten|158", "waarvan suikers|9,48", "Eiwitten|0,7 g", "Zout|178")
        assertEquals(listOf(186.0, 13.0, 1.2, 15.0, 9.4, 0.7, 1.7 * 400), listOf(Nutrient.Energy, Nutrient.Fat, Nutrient.SaturatedFat, Nutrient.Carbs, Nutrient.Sugar, Nutrient.Protein, Nutrient.Sodium).map { read.of(it) })
    }

    /** On a round jar the numbers at the side stand almost a line higher than their words. */
    @Test
    fun onAJarTheNumbersCanStandHigher() {
        for (up in listOf(0.0, 14.0, 26.0, -14.0, -26.0)) {
            val pieces = muesli.flatMapIndexed { row, text ->
                val (word, number) = text.split('|')
                val y = 100.0 + 40 * row
                listOf(LabelPiece(word, 20.0, y, 20.0 + 11 * word.length, y + 3, 24.0), LabelPiece(number, 420.0, y - up * row / 8, 420.0 + 11 * number.length, y - up * row / 8 - 3, 24.0))
            }
            assertMuesli(FoodLabel.read(pieces))
        }
    }

    /** Next to the table stand the ingredients, and below it what a portion gives. */
    @Test
    fun otherNumbersOnThePackAreLeftAlone() {
        val left = listOf("Krokante muesli", "350 g", "9 porties (45 g)", "71% volkoren haver", "6,5% olie, zout", "suiker 4%, 3% pitten", "aroma, zout (E306)", "Doe 40 gram in een kom", "vet 3 g")
        assertMuesli(read(*muesli.mapIndexed { row, text -> "${left[row]}|$text" }.toTypedArray(), "|Per 15 g: 55 kcal|vet 2,0 g|suikers 1,4 g", columns = listOf(20.0, 320.0, 720.0, 960.0)))
    }

    @Test
    fun aPhotoOfSomethingElseGivesNothing() {
        assertFalse(FoodLabel.read(emptyList()).found)
        assertFalse(read("Bakkerij De Molen", "Elke dag vers", "Open van 7 tot 18").found)
    }

    @Test
    fun aDrinkCountsPer100Millilitres() {
        val read = read("Valeurs nutritionnelles|pour 100 ml", "Energie|180 kJ / 42 kcal", "Matières grasses|0 g", "dont acides gras saturés|0 g", "Glucides|10,6 g", "dont sucres|10,6 g", "Protéines|0 g", "Sel|0 g")
        assertEquals(listOf(42.0, 0.0, 10.6, 10.6, 0.0), listOf(Nutrient.Energy, Nutrient.Fat, Nutrient.Carbs, Nutrient.Sugar, Nutrient.Protein).map { read.of(it) })
        assertTrue(read.sure)
    }
}
