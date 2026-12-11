package app.yonder.places

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoriesTest {
    @Test fun normalizeStripsArticlesAndSpacing() {
        assertEquals("ice cream", Categories.normalize("  The nearest   Ice  Cream "))
        assertEquals("coffee", Categories.normalize("a coffee"))
        assertEquals("a", Categories.normalize("a"))
    }

    @Test fun matchesSynonymsAndPlurals() {
        assertEquals("ice cream", Categories.match("Gelato")?.key)
        assertEquals("pharmacy", Categories.match("pharmacies")?.key)
        assertEquals("atm", Categories.match("ATMs")?.key)
        assertEquals("metro", Categories.match("nearest subway")?.key)
        assertEquals("bookstore", Categories.match("bookstores")?.key)
        assertEquals("coffee", Categories.match("café")?.key)
    }

    @Test fun brandsAndNamesAreNotCategories() {
        assertNull(Categories.match("Sephora"))
        assertNull(Categories.match("Nimbus Gelato"))
        assertNull(Categories.match(""))
    }

    @Test fun everyCategoryHasValidFilters() {
        assertTrue(Categories.all.size >= 30)
        for (c in Categories.all) {
            assertTrue(c.key, c.filters.isNotEmpty())
            for (f in c.filters) assertTrue(f, f.startsWith("[\"") && f.endsWith("]"))
        }
        val keys = Categories.all.flatMap { it.synonyms }
        assertEquals("duplicate synonyms", keys.size, keys.toSet().size)
    }
}
