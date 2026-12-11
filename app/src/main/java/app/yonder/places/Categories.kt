package app.yonder.places

import java.util.Locale

/**
 * Known categories → OpenStreetMap tag filters (Overpass syntax). Anything else is treated as a brand or a name.
 * Coverage depends on OSM in your city: chains are usually tagged well, small local shops may be missing.
 */
data class Category(val key: String, val label: String, val synonyms: List<String>, val filters: List<String>)

object Categories {
    private fun c(key: String, label: String, synonyms: List<String>, vararg filters: String) =
        Category(key, label, listOf(key) + synonyms, filters.toList())

    val all: List<Category> = listOf(
        c("ice cream", "Ice cream", listOf("icecream", "gelato", "ice cream shop", "ice-cream"),
            """["amenity"="ice_cream"]""", """["shop"="ice_cream"]""", """["cuisine"~"(^|;)ice_cream($|;)"]"""),
        c("metro", "Metro", listOf("subway", "underground", "tube", "metro station", "subway station", "u-bahn"),
            """["station"="subway"]""", """["railway"="station"]["subway"="yes"]""", """["public_transport"="station"]["subway"="yes"]"""),
        c("coffee", "Coffee", listOf("cafe", "café", "coffee shop", "espresso"), """["amenity"="cafe"]"""),
        c("pharmacy", "Pharmacy", listOf("chemist", "drugstore", "medical store", "medicine"),
            """["amenity"="pharmacy"]""", """["healthcare"="pharmacy"]""", """["shop"="chemist"]"""),
        c("atm", "ATM", listOf("cash", "cash machine", "cashpoint"), """["amenity"="atm"]""", """["amenity"="bank"]["atm"="yes"]"""),
        c("bank", "Bank", emptyList(), """["amenity"="bank"]"""),
        c("toilet", "Toilet", listOf("toilets", "restroom", "bathroom", "washroom", "wc", "loo"), """["amenity"="toilets"]"""),
        c("hospital", "Hospital", listOf("emergency", "er"), """["amenity"="hospital"]"""),
        c("clinic", "Clinic", listOf("doctor", "doctors", "gp"), """["amenity"="clinic"]""", """["amenity"="doctors"]"""),
        c("supermarket", "Supermarket", listOf("grocery", "groceries", "grocery store"), """["shop"="supermarket"]"""),
        c("convenience store", "Convenience store", listOf("convenience", "corner shop", "kirana"), """["shop"="convenience"]"""),
        c("fuel", "Fuel", listOf("petrol", "gas", "gas station", "petrol pump", "petrol station"), """["amenity"="fuel"]"""),
        c("ev charger", "EV charger", listOf("charger", "charging", "charging station", "ev"), """["amenity"="charging_station"]"""),
        c("parking", "Parking", listOf("car park", "parking lot"), """["amenity"="parking"]"""),
        c("restaurant", "Restaurant", listOf("food", "dinner", "lunch"), """["amenity"="restaurant"]"""),
        c("fast food", "Fast food", listOf("burger", "takeaway"), """["amenity"="fast_food"]"""),
        c("pizza", "Pizza", emptyList(), """["cuisine"~"(^|;)pizza($|;)"]"""),
        c("bubble tea", "Bubble tea", listOf("boba"), """["cuisine"~"(^|;)bubble_tea($|;)"]""", """["shop"="bubble_tea"]"""),
        c("bar", "Bar", emptyList(), """["amenity"="bar"]"""),
        c("pub", "Pub", emptyList(), """["amenity"="pub"]"""),
        c("bakery", "Bakery", listOf("bread"), """["shop"="bakery"]"""),
        c("bookstore", "Bookstore", listOf("bookshop", "books", "book shop"), """["shop"="books"]"""),
        c("library", "Library", emptyList(), """["amenity"="library"]"""),
        c("park", "Park", listOf("garden"), """["leisure"="park"]"""),
        c("gym", "Gym", listOf("fitness", "fitness centre", "fitness center"), """["leisure"="fitness_centre"]"""),
        c("post office", "Post office", listOf("post"), """["amenity"="post_office"]"""),
        c("police", "Police", listOf("police station"), """["amenity"="police"]"""),
        c("drinking water", "Drinking water", listOf("water", "water fountain"), """["amenity"="drinking_water"]"""),
        c("train station", "Train station", listOf("railway station", "station", "train"), """["railway"="station"]"""),
        c("bus stop", "Bus stop", listOf("bus"), """["highway"="bus_stop"]"""),
        c("taxi", "Taxi", listOf("taxi rank", "cab"), """["amenity"="taxi"]"""),
        c("bike rental", "Bike rental", listOf("bike share", "bicycle rental", "cycle hire"), """["amenity"="bicycle_rental"]"""),
        c("hotel", "Hotel", emptyList(), """["tourism"="hotel"]"""),
        c("cinema", "Cinema", listOf("movies", "movie theater", "movie theatre"), """["amenity"="cinema"]"""),
        c("museum", "Museum", emptyList(), """["tourism"="museum"]"""),
        c("viewpoint", "Viewpoint", listOf("view", "lookout"), """["tourism"="viewpoint"]"""),
    )

    private val leading = listOf("the nearest ", "nearest ", "closest ", "the ", "an ", "a ", "some ", "any ")

    /** Lower-cased, trimmed, single-spaced, with "a", "the nearest" and the like removed. */
    fun normalize(query: String): String {
        var q = query.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
        var changed = true
        while (changed) {
            changed = false
            for (p in leading) if (q.startsWith(p) && q.length > p.length) {
                q = q.removePrefix(p)
                changed = true
            }
        }
        return q
    }

    private val index: Map<String, Category> = buildMap { all.forEach { cat -> cat.synonyms.forEach { put(it, cat) } } }

    /** The category a query names, trying simple singular forms ("pharmacies", "atms"). */
    fun match(query: String): Category? {
        val q = normalize(query)
        if (q.isEmpty()) return null
        val forms = buildList {
            add(q)
            if (q.endsWith("ies")) add(q.dropLast(3) + "y")
            if (q.endsWith("es")) add(q.dropLast(2))
            if (q.endsWith("s")) add(q.dropLast(1))
        }
        return forms.firstNotNullOfOrNull { index[it] }
    }
}
