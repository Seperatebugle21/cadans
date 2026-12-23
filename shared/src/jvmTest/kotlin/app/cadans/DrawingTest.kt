package app.cadans

import app.cadans.catalog.Catalog
import app.cadans.model.Muscle
import app.cadans.training.Drawing
import app.cadans.training.FigureShape
import app.cadans.training.Ink
import app.cadans.training.ShapeKind
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DrawingTest {
    private val catalog = Catalog(catalogDriver("generic.db"), catalogDriver("off.db")) { "nl" }
    private val exercises = catalog.exercises()

    private fun bytes(id: String): ByteArray = assertNotNull(catalog.drawingData(id), id)

    private fun shape(strokes: List<FigureShape>) = strokes.map { listOf(it.ink, it.kind, it.width, it.points.size) }

    @Test
    fun everyExerciseHasADrawingWithTheMusclesThatWork() {
        for (exercise in exercises) {
            val drawing = assertNotNull(catalog.drawing(exercise), exercise.id)
            for (picture in listOf(drawing.start(), drawing.end(), drawing.at(drawing.seconds * 0.3).shapes)) {
                assertTrue(picture.count { it.ink == Ink.Body } >= 6, exercise.id)
                assertTrue(picture.count { it.ink == Ink.Muscle } >= exercise.primary.size, "${exercise.id} shows no ${exercise.primary}")
                assertTrue(picture.all { s -> s.width > 0 && s.points.size >= 2 && s.points.all { it.isFinite() } }, exercise.id)
            }
        }
    }

    @Test
    fun nothingLeavesTheFrameOrJumps() {
        for (exercise in exercises) {
            val drawing = assertNotNull(catalog.drawing(exercise))
            if (!drawing.moves) continue
            val moments = 60
            val pictures = List(moments + 1) { drawing.at(drawing.seconds * it / moments) }
            for (picture in pictures) {
                assertTrue(picture.opacity in 0.0..1.0)
                for (stroke in picture.shapes) for (i in stroke.points.indices step 2) {
                    assertTrue(stroke.points[i] in drawing.left - 0.01..drawing.left + drawing.width + 0.01, "${exercise.id} ${stroke.ink} x")
                    assertTrue(stroke.points[i + 1] in drawing.bottom - 0.01..drawing.bottom + drawing.height + 0.01, "${exercise.id} ${stroke.ink} y")
                }
            }
            assertEquals(1, pictures.map { shape(it.shapes) }.distinct().size, exercise.id)
            // It goes round without a jump, unless it faded away in between.
            pictures.first().shapes.zip(pictures.last().shapes).forEach { (a, b) ->
                if (pictures.first().opacity == 1.0) a.points.zip(b.points).forEach { (x, y) -> assertTrue(abs(x - y) < 0.35, exercise.id) }
            }
        }
    }

    @Test
    fun anOwnOrUnknownExerciseHasNoDrawingAndNoError() {
        val known = exercises.first()
        assertNull(catalog.drawing(known.copy(id = "something-else")))
        val training = core().training
        val own = training.createExercise("Mijn oefening", null, listOf(Muscle.Abs), emptyList(), false, false)
        assertNull(training.drawing(own))
        // Also when it happens to have the number of one that has a drawing.
        assertNull(training.drawing(known.copy(custom = true)))
        assertNotNull(training.drawing(known))
    }

    @Test
    fun brokenDataShowsNothingInsteadOfFailing() {
        val good = bytes("barbell-full-squat")
        assertNotNull(Drawing.read(good, listOf(Muscle.Quads)))
        assertNull(Drawing.read(null, emptyList()))
        assertNull(Drawing.read(ByteArray(0), emptyList()))
        for (length in good.indices) assertNull(Drawing.read(good.copyOf(length), emptyList()), "cut off after $length")
        assertNull(Drawing.read(good + 0, emptyList()))
        assertNull(Drawing.read(good.copyOf().also { it[0] = 9 }, emptyList()), "a later version")
        val random = Random(7)
        repeat(4000) {
            val broken = good.copyOf().also { data -> repeat(1 + random.nextInt(4)) { data[random.nextInt(data.size)] = random.nextInt(256).toByte() } }
            Drawing.read(broken, Muscle.entries)?.let { it.at(1.0); it.start(); it.end() }
        }
    }

    @Test
    fun aMuscleIsDrawnOnThePartItBelongsTo() {
        val squat = bytes("barbell-full-squat")
        for (muscle in Muscle.entries) {
            val with = assertNotNull(Drawing.read(squat, listOf(muscle))).start()
            val without = assertNotNull(Drawing.read(squat, emptyList())).start()
            assertTrue(with.size > without.size, muscle.name)
            val mark = with.first { it.ink == Ink.Muscle }
            assertTrue(mark.kind == ShapeKind.Line || mark.kind == ShapeKind.Dot)
        }
        // The thigh of somebody who stands is below the chest.
        fun height(muscle: Muscle) = assertNotNull(Drawing.read(squat, listOf(muscle))).start().first { it.ink == Ink.Muscle }.points[1]
        assertTrue(height(Muscle.Calves) < height(Muscle.Quads))
        assertTrue(height(Muscle.Quads) < height(Muscle.Abs))
        assertTrue(height(Muscle.Abs) < height(Muscle.Chest))
        assertTrue(height(Muscle.Chest) < height(Muscle.Neck))
    }
}
