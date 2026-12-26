package app.cadans.app

import app.cadans.catalog.Catalog
import app.cadans.coach.Diet
import app.cadans.model.Food
import app.cadans.model.Nutrient
import app.cadans.product.Allergen
import app.cadans.product.OpenProducts
import app.cadans.product.Product
import app.cadans.store.RecordStore
import app.cadans.store.Shelves
import app.cadans.sync.Cloud
import app.cadans.sync.CloudException
import io.ktor.client.engine.HttpClientEngine
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** What somebody does not eat, for an allergy or for any other reason. */
@Serializable
data class FoodWishes(val avoids: Set<Allergen> = emptySet(), val diet: Diet = Diet.Everything) {
    val none: Boolean get() = avoids.isEmpty() && diet == Diet.Everything
}

/** How far a search for a product came. [Partly] is what the app knows by itself, because the internet did not answer. */
enum class Lookup { Found, Partly, Unknown, Failed }

data class ProductFound(val lookup: Lookup, val product: Product?)

/**
 * What the scanner in Food found. [food] is ready to use. When it is null, [start] is what is known already, such as the
 * name, so that only the rest has to be typed over from the label.
 */
data class Scanned(val food: Food?, val start: Food?, val offline: Boolean)

/** What became of a product that somebody typed over: for everybody at once, waiting for an admin, or known already. [Later] is without a connection. */
enum class Shared { Added, Asked, Known, Later }

/**
 * Products by their barcode. The app knows the basics of many by itself. The rest comes from Open Food Facts, and only
 * after somebody chose that. What was looked up stays on this device, so it also works without a connection later.
 */
class ProductBook internal constructor(
    private val store: RecordStore,
    private val shelves: Shelves,
    private val nutrition: NutritionBook,
    private val catalog: Catalog,
    private val shared: SharedFoods,
    private val cloud: Cloud?,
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

    /** For the scanner in Food, which only needs the numbers. */
    @Throws(CancellationException::class)
    suspend fun scan(code: String): Scanned {
        nutrition.byBarcode(code)?.takeIf(::complete)?.let { return Scanned(it, null, false) }
        // Somebody else may have added it a moment ago.
        fetchShared(MINUTE)
        shared.food(code)?.let { return Scanned(it, null, false) }
        val found = if (online) find(code) else null
        val food = found?.product?.food
        if (food != null && complete(food)) return Scanned(food, null, false)
        return Scanned(null, food ?: catalog.nameOnly(code), found?.lookup == Lookup.Failed)
    }

    private fun complete(food: Food) = food.per100g[Nutrient.Energy] != null

    // Products that people add

    /** A product of which the app only knows the name, so that nobody has to type that. */
    fun nameOnly(code: String): Food? = catalog.nameOnly(code)

    /** Whether [code] is the number under a barcode, and not something that a shop or a person made up. */
    fun isBarcode(code: String): Boolean = Catalog.isBarcode(code)

    /** Adding a product for others needs an account, so that nobody can send thousands. */
    val canShare: Boolean get() = cloud?.session != null

    /**
     * Sends a product that somebody typed over to the people who run the app. When one of them agrees, everybody finds it.
     * Only the product goes along. Without a connection it waits on this device.
     */
    @Throws(CancellationException::class)
    suspend fun share(food: Food): Shared {
        if (!canShare || !isBarcode(food.code) || !complete(food)) return Shared.Later
        waiting = waiting + food.code
        return sendWaiting()[food.code] ?: Shared.Later
    }

    private var waiting: Set<String>
        get() = store.setting(WAITING)?.split(',')?.filter { it.isNotEmpty() }?.toSet().orEmpty()
        set(value) = store.putSetting(WAITING, value.joinToString(",").ifEmpty { null })

    private suspend fun sendWaiting(): Map<String, Shared> {
        val server = cloud?.takeIf { it.session != null } ?: return emptyMap()
        val done = mutableMapOf<String, Shared>()
        for (code in waiting) {
            val food = nutrition.own(code)
            if (food != null) try {
                val answer = server.call(
                    "product_suggest",
                    buildJsonObject { put("code", code); put("name", food.name.take(100)); put("brand", food.brand?.take(60)); put("per100", SharedFoods.json(food.per100g)); put("serving", food.servingGrams) },
                )
                done[code] = when (json.parseToJsonElement(answer).jsonPrimitive.content) {
                    "added" -> Shared.Added
                    "known" -> Shared.Known
                    else -> Shared.Asked
                }
            } catch (e: CloudException) {
                // Something that the server never takes does not have to wait any longer.
                if (!e.refused) return done
            }
            waiting = waiting - code
        }
        if (Shared.Added in done.values) fetchShared(0)
        return done
    }

    /** For when the app opens: sends what still waits, and gets what others added since the last time. */
    @Throws(CancellationException::class)
    suspend fun keepUp() {
        if (waiting.isNotEmpty()) sendWaiting()
        fetchShared(DAY / 2)
    }

    /** Asks for the whole list and never for one product, so the server does not learn what somebody eats. */
    private suspend fun fetchShared(notWithin: Long) {
        val server = cloud?.takeIf { it.session != null || online } ?: return
        val now = store.now.ms()
        if (now - (store.setting(FETCHED)?.toLongOrNull() ?: 0) < notWithin) return
        try {
            do {
                val changes = json.decodeFromString(ListSerializer(SharedFood.serializer()), server.callOpen("products_since", buildJsonObject { put("after", shared.rev) }))
                shared.take(changes)
            } while (changes.size == PAGE)
            store.putSetting(FETCHED, now.toString())
        } catch (_: CloudException) {
            // The next time is soon enough.
        } catch (_: SerializationException) {
            // A newer server that this app does not understand.
        }
    }

    private fun keep(product: Product) {
        val list = (listOf(product) + recent().filter { it.code != product.code }).take(KEPT)
        store.putSetting(RECENT, json.encodeToString(ListSerializer(Product.serializer()), list))
    }

    @Throws(Exception::class)
    fun wishes(): FoodWishes = store.get(shelves.foodWishes, Shelves.ONLY) ?: FoodWishes()

    fun saveWishes(avoids: Set<Allergen>, diet: Diet) = store.save(shelves.foodWishes, FoodWishes(avoids, diet))

    private companion object {
        const val ONLINE = "products_online"
        const val RECENT = "products_recent"
        const val KEPT = 20
        const val WAITING = "products_waiting"
        const val FETCHED = "products_shared_at"

        /** As many as the server gives at once. */
        const val PAGE = 500
        const val MINUTE = 60_000L
        const val DAY = 24 * 3_600_000L
        const val MONTH = 30 * DAY
    }
}
