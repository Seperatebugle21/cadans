package app.cadans.app

import app.cadans.catalog.Catalog
import app.cadans.coach.Diet
import app.cadans.product.Allergen
import app.cadans.product.OpenProducts
import app.cadans.product.Product
import app.cadans.store.RecordStore
import app.cadans.store.Shelves
import io.ktor.client.engine.HttpClientEngine
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** What somebody does not eat, for an allergy or for any other reason. */
@Serializable
data class FoodWishes(val avoids: Set<Allergen> = emptySet(), val diet: Diet = Diet.Everything) {
    val none: Boolean get() = avoids.isEmpty() && diet == Diet.Everything
}

/** How far a search for a product came. [Partly] is what the app knows by itself, because the internet did not answer. */
enum class Lookup { Found, Partly, Unknown, Failed }

data class ProductFound(val lookup: Lookup, val product: Product?)

/**
 * Products by their barcode. The app knows the basics of many by itself. The rest comes from Open Food Facts, and only
 * after somebody chose that. What was looked up stays on this device, so it also works without a connection later.
 */
class ProductBook internal constructor(
    private val store: RecordStore,
    private val shelves: Shelves,
    private val nutrition: NutritionBook,
    engine: HttpClientEngine,
    private val language: () -> String,
) {
    private val open by lazy { OpenProducts(engine) }
    private val json = Json { ignoreUnknownKeys = true }

    /** Nobody chose yet whether the app may look on the internet. */
    val unasked: Boolean get() = store.setting(ONLINE) == null

    var online: Boolean
        get() = store.setting(ONLINE) == "1"
        set(value) = store.putSetting(ONLINE, if (value) "1" else "0")

    /** What was looked up before, the last one first. */
    fun recent(): List<Product> = store.setting(RECENT)?.let { runCatching { json.decodeFromString(ListSerializer(Product.serializer()), it) }.getOrNull() }.orEmpty()

    /** The product that a question such as "can I eat this" is about. */
    fun last(): Product? = recent().firstOrNull()?.takeIf { store.now.ms() - it.readAtMs < DAY }

    /** Everything that is known without the internet. */
    fun known(code: String): Product? {
        val same = Catalog.variants(code)
        val seen = recent().firstOrNull { it.code in same }
        val food = nutrition.byBarcode(code)
        // The numbers that somebody typed from the label win over those of the database.
        return seen?.let { if (food != null && nutrition.isOwn(food)) it.copy(food = food) else it } ?: food?.let { Product(it) }
    }

    /** Looks for a product and puts it on top of the recent ones. */
    @Throws(CancellationException::class)
    suspend fun find(code: String): ProductFound {
        val now = store.now.ms()
        val known = known(code)
        val fresh = known?.facts != null && now - known.readAtMs < MONTH
        if (!online || fresh) return ProductFound(if (known == null) Lookup.Unknown else Lookup.Found, known?.also { keep(it.copy(readAtMs = if (it.facts == null) now else it.readAtMs)) })
        val barcode = Catalog.variants(code).firstOrNull() ?: return ProductFound(Lookup.Unknown, null)
        val answer = try {
            open.find(barcode, language(), now)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return ProductFound(if (known == null) Lookup.Failed else Lookup.Partly, known?.also(::keep))
        }
        if (answer == null) return ProductFound(if (known == null) Lookup.Unknown else Lookup.Found, known?.also { keep(it.copy(readAtMs = now)) })
        val food = known?.food
        // Somebody's own numbers stay, and so do those in the app when the database has none.
        val merged = if (food != null && (nutrition.isOwn(food) || answer.food.per100g.amounts.isEmpty())) answer.copy(food = food.copy(servingGrams = food.servingGrams ?: answer.food.servingGrams)) else answer
        keep(merged)
        return ProductFound(Lookup.Found, merged)
    }

    private fun keep(product: Product) {
        val list = (listOf(product) + recent().filter { it.code != product.code }).take(KEPT)
        store.putSetting(RECENT, json.encodeToString(ListSerializer(Product.serializer()), list))
    }

    fun wishes(): FoodWishes = store.get(shelves.foodWishes, Shelves.ONLY) ?: FoodWishes()

    fun saveWishes(avoids: Set<Allergen>, diet: Diet) = store.save(shelves.foodWishes, FoodWishes(avoids, diet))

    private companion object {
        const val ONLINE = "products_online"
        const val RECENT = "products_recent"
        const val KEPT = 20
        const val DAY = 24 * 3_600_000L
        const val MONTH = 30 * DAY
    }
}
