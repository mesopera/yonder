package app.yonder

import app.yonder.core.LatLon
import app.yonder.data.Stored
import app.yonder.data.Target
import app.yonder.location.Fix
import app.yonder.places.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The state table, PLAN.md § 1.7 / DESIGN.md. */
class PresenterTest {
    private val here = Fix(LatLon(12.9716, 77.5946), 5f, -1.5)
    private val gelato = Target.At(Place("Nimbus Gelato", 12.9738, 77.5968), "ice cream")
    private fun present(
        target: Target = gelato,
        fix: Fix? = here,
        permission: LocationPermission = LocationPermission.Granted,
        activity: Activity = Activity.Idle,
        calibrating: Boolean = false,
        arrived: Boolean = false,
    ) = Presenter.present(Stored(target, listOf("coffee")), fix, permission, activity, calibrating, arrived)

    @Test fun pointing() {
        val ui = present()
        assertEquals("Nimbus Gelato", ui.label.line1)
        assertEquals(app.yonder.core.Format.distance(app.yonder.core.Geo.distanceM(here.at, gelato.place.at)), ui.label.line2)
        assertEquals("NE", ui.label.line2b)
        assertTrue(ui.description, ui.description.startsWith("Nimbus Gelato, ") && ui.description.endsWith(" north-east"))
        assertEquals(-1.5, ui.declination!!, 0.0)
        assertFalse(ui.searching)
        assertFalse(ui.poleActive)
        assertEquals(listOf("coffee"), ui.recents)
    }

    @Test fun northPoleWithLocationShowsDistanceAndTrueNorth() {
        val ui = present(target = Target.NorthPole)
        assertEquals("North Pole", ui.label.line1)
        assertTrue(ui.label.line2, ui.label.line2.endsWith("KM"))
        assertEquals("N", ui.label.line2b)
        assertEquals(0.0, ui.bearing!!, 1e-9)
        assertTrue(ui.poleActive)
    }

    @Test fun noLocationIsMagneticNorth() {
        for (ui in listOf(present(target = Target.NorthPole, fix = null), present(permission = LocationPermission.Denied))) {
            assertEquals("North Pole", ui.label.line1)
            assertEquals("MAGNETIC NORTH", ui.label.line2)
            assertNull(ui.declination)
            assertEquals(0.0, ui.bearing!!, 0.0)
        }
    }

    @Test fun placeWhileWaitingForAFixIsLocating() {
        val ui = present(fix = null)
        assertEquals("Nimbus Gelato", ui.label.line1)
        assertEquals("LOCATING", ui.label.line2)
        assertTrue(ui.searching)
        assertNull(ui.bearing)
    }

    @Test fun searching() {
        val ui = present(activity = Activity.Searching("ice cream"))
        assertEquals(LabelStateExpect("Finding ice cream", "LOCATING", searching = true), ui.label.expect())
        assertTrue(ui.searching)
        assertNull(ui.bearing)
    }

    @Test fun arrived() {
        val ui = present(arrived = true)
        assertEquals(Presenter.YOURE_HERE, ui.label.line2)
        assertNull(ui.label.line2b)
        assertTrue(ui.arrived)
    }

    @Test fun calibrating() {
        val ui = present(calibrating = true)
        assertEquals("CALIBRATE", ui.label.line2)
        assertEquals("FIGURE 8", ui.label.line2b)
        // No calibration hint without a heading to fix (magnetic fallback) or while arrived.
        assertEquals("MAGNETIC NORTH", present(target = Target.NorthPole, fix = null, calibrating = true).label.line2)
        assertEquals(Presenter.YOURE_HERE, present(arrived = true, calibrating = true).label.line2)
    }

    @Test fun failureKeepsThePreviousTargetPointing() {
        val ui = present(activity = Activity.Message("No ice cream nearby", "WITHIN 15 KM", "spoken"))
        assertEquals(LabelStateExpect("No ice cream nearby", "WITHIN 15 KM", searching = true), ui.label.expect())
        assertFalse(ui.searching)
        assertTrue(ui.bearing != null)
        assertEquals("spoken", ui.description)
    }

    private data class LabelStateExpect(val line1: String, val line2: String, val searching: Boolean)
    private fun app.yonder.ui.compass.LabelState.expect() = LabelStateExpect(line1, line2, searching)
}
