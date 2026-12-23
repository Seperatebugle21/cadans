package app.cadans.app

import app.cadans.catalog.Catalog
import app.cadans.model.Food
import app.cadans.model.FoodSource
import app.cadans.model.Nutrient
import app.cadans.model.Nutrients
import app.cadans.store.RecordStore
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** A product that somebody typed over from the label and that an admin approved for everybody. */
@Serializable
internal data class SharedFood(
    val code: String,
    val name: String,
    val brand: String? = null,
    val per100: Map<String, Double> = emptyMap(),
    val serving: Double? = null,
    val gone: Boolean = false,
    val rev: Long,
)

/** The list of those products on this device. It comes from the server and holds nothing about a person, so it is not synced. */
internal class SharedFoods(private val store: RecordStore, private val built: () -> String?) {
    private val json = Json { ignoreUnknownKeys = true }

    /** What came with the app. */
    private val base: List<SharedFood> by lazy { read(built()) }
    private var kept: Map<String, SharedFood>? = null

    private fun read(text: String?) = text?.let { runCatching { json.decodeFromString(ListSerializer(SharedFood.serializer()), it) }.getOrNull() }.orEmpty()

    /** The newest of what came with the app and what the server gave since. */
    private fun all(): Map<String, SharedFood> = kept ?: (base + read(store.setting(LIST))).sortedBy { it.rev }.associateBy { it.code }.also { kept = it }

    /** The number of the last change that is in the list. */
    val rev: Long get() = all().values.maxOfOrNull { it.rev } ?: 0

    fun food(code: String): Food? = Catalog.variants(code).firstNotNullOfOrNull { all()[it] }?.takeIf { !it.gone }?.let(::food)

    fun search(words: List<String>): List<Food> =
        all().values.filter { !it.gone && words.all { w -> it.name.contains(w, ignoreCase = true) || it.brand?.contains(w, ignoreCase = true) == true } }.take(MOST_FOUND).map(::food)

    fun take(changes: List<SharedFood>) {
        if (changes.isEmpty()) return
        val next = all() + changes.associateBy { it.code }
        val known = base.maxOfOrNull { it.rev } ?: 0
        store.putSetting(LIST, json.encodeToString(ListSerializer(SharedFood.serializer()), next.values.filter { it.rev > known }))
        kept = next
    }

    private fun food(shared: SharedFood) = Food(shared.code, shared.name, shared.brand, FoodSource.Custom, nutrients(shared.per100), shared.serving)

    companion object {
        private const val LIST = "products_shared"
        private const val MOST_FOUND = 10
        private val byName = Nutrient.entries.associateBy { it.name }

        /** A nutrient that a newer app added is skipped. */
        fun nutrients(per100: Map<String, Double>): Nutrients = Nutrients(per100.mapNotNull { (name, amount) -> byName[name]?.let { it to amount } }.toMap())

        fun json(nutrients: Nutrients): JsonObject = JsonObject(nutrients.amounts.entries.associate { (nutrient, amount) -> nutrient.name to JsonPrimitive(amount) })
    }
}
