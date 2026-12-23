package app.cadans.training

import app.cadans.model.Muscle
import kotlin.math.hypot

/** A closed line around a part of the body. [muscle] is null for the body itself. */
class BodyPart(val muscle: Muscle?, internal val points: List<Double>) {
    /** The line as curves: x and y of where it starts, and then six numbers for every curve (two points that pull, and the end). */
    val curve: List<Double> = buildList {
        val n = points.size / 2
        fun x(i: Int) = points[(i + n) % n * 2]
        fun y(i: Int) = points[(i + n) % n * 2 + 1]
        add(x(0))
        add(y(0))
        for (i in 0 until n) {
            add(x(i) + (x(i + 1) - x(i - 1)) / 6)
            add(y(i) + (y(i + 1) - y(i - 1)) / 6)
            add(x(i + 1) - (x(i + 2) - x(i)) / 6)
            add(y(i + 1) - (y(i + 2) - y(i)) / 6)
            add(x(i + 1))
            add(y(i + 1))
        }
    }

    internal fun holds(x: Double, y: Double): Boolean {
        var inside = false
        var j = points.size - 2
        for (i in points.indices step 2) {
            if ((points[i + 1] > y) != (points[j + 1] > y) && x < (points[j] - points[i]) * (y - points[i + 1]) / (points[j + 1] - points[i + 1]) + points[i]) inside = !inside
            j = i
        }
        return inside
    }

    internal fun distance(x: Double, y: Double): Double = (points.indices step 2).minOf { hypot(points[it] - x, points[it + 1] - y) }
}

/** The body from the front and from the back, with its muscles, in a frame of [WIDTH] by [HEIGHT]. Both halves are the same. */
object BodyMap {
    const val WIDTH = 90.0
    const val HEIGHT = 208.0

    /** What lies below the muscles: the head and the body. */
    val outline: List<BodyPart> by lazy {
        val half = listOf(
            4.8, 20.0, 5.4, 29.5, 12.0, 33.6, 20.5, 36.2, 26.2, 40.5, 28.6, 48.0, 29.6, 58.0, 32.0, 68.0, 35.6, 78.0, 38.4, 90.0, 39.6, 99.0, 42.4, 106.0, 42.2, 113.0, 39.4, 118.5, 36.4, 115.0, 35.4, 107.0, 34.6, 99.0, 31.4, 90.0, 28.4, 80.0, 26.0, 70.0, 23.2, 60.0, 21.0, 53.5, 20.4, 63.0, 18.4, 74.0, 17.4, 83.0, 18.6, 92.0, 21.0, 102.0, 22.0, 114.0, 21.6, 128.0, 19.8, 142.0, 18.2, 152.0, 18.6, 162.0, 17.6, 174.0, 14.4, 187.0, 13.6, 195.0, 16.8, 202.0, 16.0, 206.0, 8.0, 206.0, 6.4, 200.0, 7.4, 190.0, 6.6, 176.0, 6.6, 164.0, 6.0, 152.0, 4.0, 138.0, 2.0, 122.0, 0.9, 110.0,
        )
        val head = List(12) { i -> (i * kotlin.math.PI / 6).let { listOf(8 * kotlin.math.sin(it), 12.4 - 10.6 * kotlin.math.cos(it)) } }.flatten()
        listOf(BodyPart(null, placed(head)), BodyPart(null, placed(half) + placed(mirrored(half))))
    }
    val front: List<BodyPart> by lazy { both(FRONT) }
    val back: List<BodyPart> by lazy { both(BACK) }

    /** The muscle at a place on the picture. Beside a small one the nearest counts, because a finger is wide. */
    fun at(x: Double, y: Double, back: Boolean): Muscle? {
        val parts = if (back) this.back else front
        parts.firstOrNull { it.holds(x, y) }?.let { return it.muscle }
        return parts.minBy { it.distance(x, y) }.takeIf { it.distance(x, y) < 5 }?.muscle
    }

    private fun placed(points: List<Double>) = points.mapIndexed { i, v -> if (i % 2 == 0) v + WIDTH / 2 else v }

    /** The other half, in the other direction, so that it goes on where the first half ends. */
    private fun mirrored(points: List<Double>) = points.chunked(2).reversed().flatMap { (x, y) -> listOf(-x, y) }
    private fun both(half: List<Pair<Muscle, List<Double>>>) = half.flatMap { (muscle, points) -> listOf(BodyPart(muscle, placed(points)), BodyPart(muscle, placed(mirrored(points)))) }
    private fun part(muscle: Muscle, vararg points: Double) = muscle to points.toList()

    // The right half, seen from the middle: x to the side and y down.
    private val FRONT get() = listOf(
        part(Muscle.Neck, 0.9, 25.5, 3.8, 24.6, 4.2, 29.5, 1.6, 33.0),
        part(Muscle.Traps, 5.6, 30.4, 12.0, 34.0, 17.0, 35.6, 10.5, 36.6, 4.0, 35.0),
        part(Muscle.Shoulders, 19.4, 37.0, 24.8, 40.6, 27.6, 47.6, 27.4, 54.0, 25.0, 55.4, 22.8, 50.0, 18.4, 43.6, 16.4, 38.6),
        part(Muscle.Chest, 1.0, 38.2, 8.0, 37.4, 15.0, 39.2, 19.0, 45.4, 20.0, 51.6, 16.0, 57.0, 8.6, 58.4, 1.6, 56.0, 0.8, 47.0),
        part(Muscle.Biceps, 23.8, 57.2, 27.0, 56.6, 28.8, 62.0, 30.8, 69.0, 31.0, 74.6, 28.6, 74.6, 26.0, 67.0),
        part(Muscle.Forearms, 29.0, 77.4, 32.4, 75.0, 35.2, 81.0, 37.6, 91.0, 38.2, 98.0, 35.6, 98.4, 32.4, 89.6),
        part(Muscle.Abs, 0.8, 60.0, 5.0, 60.6, 7.4, 62.0, 7.4, 67.0, 4.0, 68.0, 0.8, 67.8),
        part(Muscle.Abs, 0.8, 69.6, 4.0, 69.6, 7.4, 69.6, 7.5, 73.0, 7.4, 76.4, 4.0, 76.6, 0.8, 76.6),
        part(Muscle.Abs, 0.8, 78.4, 4.0, 78.4, 7.6, 78.4, 7.2, 86.0, 5.4, 94.0, 2.4, 101.0, 0.8, 102.0),
        part(Muscle.Abs, 9.6, 60.6, 15.4, 59.2, 19.0, 56.6, 18.8, 65.0, 17.0, 74.4, 16.2, 83.0, 16.8, 91.0, 13.2, 95.6, 9.4, 92.0, 9.6, 78.0),
        part(Muscle.Abductors, 17.8, 94.0, 20.0, 101.6, 20.8, 110.0, 18.6, 109.0, 15.8, 102.0, 14.6, 97.4),
        part(Muscle.Quads, 13.6, 99.4, 17.0, 107.4, 20.4, 113.6, 20.4, 127.0, 18.6, 140.0, 16.6, 146.4, 14.6, 138.0, 13.0, 122.0, 12.0, 108.0),
        part(Muscle.Quads, 9.4, 100.6, 11.6, 103.6, 11.8, 116.0, 13.0, 130.0, 13.4, 140.0, 11.4, 145.0, 9.8, 136.0, 8.6, 122.0, 7.8, 109.0),
        part(Muscle.Quads, 7.2, 121.0, 8.4, 132.0, 9.8, 142.0, 9.0, 149.0, 6.6, 148.0, 5.4, 139.0, 5.0, 129.0),
        part(Muscle.Adductors, 1.6, 109.6, 4.4, 103.0, 7.6, 100.4, 6.4, 108.0, 6.4, 118.0, 4.0, 125.4, 2.8, 119.0),
        part(Muscle.Calves, 14.8, 155.0, 17.4, 157.6, 17.6, 166.0, 16.2, 176.0, 13.6, 185.0, 12.8, 176.0, 13.0, 164.0),
        part(Muscle.Calves, 7.8, 157.0, 10.2, 156.0, 11.2, 166.0, 11.0, 178.0, 9.4, 187.0, 8.0, 180.0, 7.4, 168.0),
    )
    private val BACK get() = listOf(
        part(Muscle.Neck, 0.7, 23.6, 3.9, 23.6, 4.3, 28.6, 0.7, 30.0),
        part(Muscle.Traps, 0.8, 33.4, 5.4, 32.0, 11.6, 34.4, 17.8, 36.6, 12.4, 40.4, 7.6, 46.0, 4.0, 56.0, 0.8, 64.0),
        part(Muscle.Shoulders, 19.6, 37.4, 24.8, 40.6, 27.6, 47.6, 27.6, 54.4, 24.6, 53.6, 20.0, 47.6, 14.2, 42.6),
        part(Muscle.UpperBack, 12.4, 43.4, 18.6, 48.8, 21.0, 53.6, 17.8, 56.8, 11.6, 56.4, 6.6, 55.6, 9.0, 48.4),
        part(Muscle.Lats, 5.6, 57.8, 12.0, 58.8, 19.4, 58.0, 19.6, 63.4, 17.6, 72.6, 13.4, 80.6, 9.6, 85.4, 7.0, 78.0, 2.6, 66.6),
        part(Muscle.LowerBack, 0.8, 68.0, 3.6, 73.4, 6.6, 82.4, 8.6, 89.6, 5.2, 94.6, 0.8, 97.0),
        part(Muscle.Triceps, 23.2, 56.0, 27.6, 56.6, 29.2, 62.0, 31.2, 69.4, 30.4, 74.6, 27.8, 73.6, 25.2, 66.0),
        part(Muscle.Forearms, 28.6, 76.4, 32.6, 74.8, 35.2, 81.0, 37.6, 91.0, 38.2, 98.0, 35.6, 98.4, 32.4, 89.6),
        part(Muscle.Abductors, 10.6, 88.0, 15.6, 82.6, 17.2, 88.0, 19.4, 96.0, 20.8, 104.0, 17.0, 99.4, 12.6, 95.2),
        part(Muscle.Glutes, 1.7, 99.6, 6.0, 96.2, 11.2, 96.6, 16.4, 101.6, 19.6, 108.6, 18.4, 115.4, 11.6, 118.6, 4.4, 117.4, 1.5, 112.0),
        part(Muscle.Hamstrings, 12.4, 120.4, 20.0, 117.6, 20.8, 126.0, 19.0, 139.0, 16.8, 150.4, 14.0, 146.0, 12.6, 134.0),
        part(Muscle.Hamstrings, 5.6, 119.8, 10.4, 120.6, 10.8, 134.0, 11.8, 146.0, 9.4, 151.6, 7.2, 146.0, 5.6, 134.0),
        part(Muscle.Adductors, 1.6, 115.4, 3.8, 119.4, 4.2, 128.0, 4.6, 137.0, 3.0, 128.0),
        part(Muscle.Calves, 12.8, 154.6, 16.8, 153.8, 18.0, 162.0, 16.6, 173.0, 14.0, 178.4, 12.6, 170.0),
        part(Muscle.Calves, 7.6, 155.0, 11.0, 154.4, 11.0, 168.0, 10.6, 177.6, 8.0, 173.0, 6.9, 164.0),
    )
}
