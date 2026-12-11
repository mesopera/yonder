package app.yonder.data

import app.yonder.places.Place
import org.junit.Assert.assertEquals
import org.junit.Test

class TargetStoreTest {
    @Test fun recentsAreMostRecentFirstDistinctAndCapped() {
        var r = emptyList<String>()
        for (q in listOf("coffee", "pharmacy", "Coffee", "bookstore", "atm")) r = TargetStore.withRecent(r, q)
        assertEquals(listOf("atm", "bookstore", "coffee"), r)
        assertEquals(r, TargetStore.withRecent(r, "   "))
    }

    @Test fun roundTripsBothTargetKinds() {
        val a = Stored(Target.At(Place("Nimbus Gelato", 12.9716, 77.5946), "ice cream"), listOf("coffee"))
        assertEquals(a, TargetStore.decode(TargetStore.encode(a)))
        val b = Stored(Target.NorthPole, emptyList())
        assertEquals(b, TargetStore.decode(TargetStore.encode(b)))
    }

    @Test fun missingOrCorruptStateDefaultsToTheNorthPole() {
        assertEquals(Stored(), TargetStore.decode(null))
        assertEquals(Stored(), TargetStore.decode("{not json"))
        assertEquals(Target.NorthPole, Stored().target)
    }
}
