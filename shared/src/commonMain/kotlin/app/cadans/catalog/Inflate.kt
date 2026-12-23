package app.cadans.catalog

/**
 * Unpacks raw deflate data (RFC 1951). Kotlin has nothing for this that works on both phones, and it only has to read
 * what tools/build_catalog.py wrote, so damaged data simply gives an exception.
 */
internal class Inflate private constructor(private val data: ByteArray, words: ByteArray) {
    private var out = words.copyOf(maxOf(words.size * 2, 64 * 1024))
    private var size = words.size
    private var place = 0
    private var held = 0
    private var bits = 0

    private fun take(count: Int): Int {
        while (bits < count) {
            held = held or ((data[place++].toInt() and 0xFF) shl bits)
            bits += 8
        }
        val value = held and ((1 shl count) - 1)
        held = held ushr count
        bits -= count
        return value
    }

    private fun put(value: Byte) {
        if (size == out.size) out = out.copyOf(size * 2)
        out[size++] = value
    }

    /** How many codes there are of every length, and the symbols in the order of their codes. */
    private class Tree(lengths: IntArray) {
        val counts = IntArray(16).also { for (length in lengths) it[length]++ }
        val symbols = IntArray(lengths.size)

        init {
            val starts = IntArray(16)
            for (length in 1 until 15) starts[length + 1] = starts[length] + counts[length]
            for ((symbol, length) in lengths.withIndex()) if (length > 0) symbols[starts[length]++] = symbol
            counts[0] = 0
        }
    }

    private fun symbol(tree: Tree): Int {
        var code = 0
        var first = 0
        var index = 0
        for (length in 1..15) {
            code = code or take(1)
            val count = tree.counts[length]
            if (code - count < first) return tree.symbols[index + code - first]
            index += count
            first = (first + count) shl 1
            code = code shl 1
        }
        error("Damaged data")
    }

    private fun stored() {
        held = 0
        bits = 0
        val count = (data[place].toInt() and 0xFF) or ((data[place + 1].toInt() and 0xFF) shl 8)
        place += 4
        repeat(count) { put(data[place++]) }
    }

    private fun packed(letters: Tree, distances: Tree) {
        while (true) {
            val symbol = symbol(letters)
            when {
                symbol < 256 -> put(symbol.toByte())
                symbol == 256 -> return
                else -> {
                    val length = LENGTHS[symbol - 257] + take(LENGTH_BITS[symbol - 257])
                    val way = symbol(distances)
                    val from = size - DISTANCES[way] - take(DISTANCE_BITS[way])
                    for (i in 0 until length) put(out[from + i])
                }
            }
        }
    }

    private fun ownTrees() {
        val letters = take(5) + 257
        val distances = take(5) + 1
        val short = IntArray(19)
        repeat(take(4) + 4) { short[ORDER[it]] = take(3) }
        val tree = Tree(short)
        val lengths = IntArray(letters + distances)
        var at = 0
        while (at < lengths.size) when (val symbol = symbol(tree)) {
            16 -> lengths[at - 1].let { before -> repeat(3 + take(2)) { lengths[at++] = before } }
            17 -> at += 3 + take(3)
            18 -> at += 11 + take(7)
            else -> lengths[at++] = symbol
        }
        packed(Tree(lengths.copyOfRange(0, letters)), Tree(lengths.copyOfRange(letters, lengths.size)))
    }

    private fun run(skip: Int): ByteArray {
        do {
            val last = take(1) == 1
            when (take(2)) {
                0 -> stored()
                1 -> packed(FIXED, FIXED_DISTANCES)
                2 -> ownTrees()
                else -> error("Damaged data")
            }
        } while (!last)
        return out.copyOfRange(skip, size)
    }

    companion object {
        /** [words] is the text that was given to the packer as well, or empty. */
        fun unpack(data: ByteArray, words: ByteArray = ByteArray(0)): ByteArray = Inflate(data, words).run(words.size)

        private val LENGTHS = intArrayOf(3, 4, 5, 6, 7, 8, 9, 10, 11, 13, 15, 17, 19, 23, 27, 31, 35, 43, 51, 59, 67, 83, 99, 115, 131, 163, 195, 227, 258)
        private val LENGTH_BITS = intArrayOf(0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 2, 3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 5, 5, 0)
        private val DISTANCES = intArrayOf(1, 2, 3, 4, 5, 7, 9, 13, 17, 25, 33, 49, 65, 97, 129, 193, 257, 385, 513, 769, 1025, 1537, 2049, 3073, 4097, 6145, 8193, 12289, 16385, 24577)
        private val DISTANCE_BITS = intArrayOf(0, 0, 0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6, 7, 7, 8, 8, 9, 9, 10, 10, 11, 11, 12, 12, 13, 13)
        private val ORDER = intArrayOf(16, 17, 18, 0, 8, 7, 9, 6, 10, 5, 11, 4, 12, 3, 13, 2, 14, 1, 15)
        private val FIXED = Tree(IntArray(288) { if (it < 144) 8 else if (it < 256) 9 else if (it < 280) 7 else 8 })
        private val FIXED_DISTANCES = Tree(IntArray(30) { 5 })
    }
}
