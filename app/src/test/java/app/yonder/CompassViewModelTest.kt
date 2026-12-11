package app.yonder

import app.yonder.core.LatLon
import app.yonder.data.Stored
import app.yonder.data.Target
import app.yonder.data.TargetRepository
import app.yonder.data.TargetStore
import app.yonder.location.Fix
import app.yonder.places.FindResult
import app.yonder.places.Place
import app.yonder.sensors.HeadingSample
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CompassViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val here = Fix(LatLon(12.9716, 77.5946), 5f, 0.0)
    private val gelato = Place("Nimbus Gelato", 12.9738, 77.5968)

    private class FakeStore : TargetRepository {
        override val stored = MutableStateFlow(Stored())
        override suspend fun setTarget(target: Target) = stored.update { it.copy(target = target) }
        override suspend fun addRecent(query: String) = stored.update { it.copy(recents = TargetStore.withRecent(it.recents, query)) }
    }

    private val store = FakeStore()
    private var answer: suspend (String, LatLon) -> FindResult = { _, _ -> FindResult.Found(gelato) }
    private val queries = mutableListOf<String>()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.vm(): CompassViewModel {
        val vm = CompassViewModel(store, { q, h -> queries += q; answer(q, h) }, { _, _ -> null })
        vm.onPermission(true)
        runCurrent()
        return vm
    }

    @Test fun startsAtTheNorthPoleOnMagneticNorth() = runTest(dispatcher) {
        val vm = vm()
        assertEquals("MAGNETIC NORTH", vm.ui.value.label.line2)
        vm.onLocation(here)
        runCurrent()
        assertEquals("N", vm.ui.value.label.line2b)
    }

    @Test fun pickSearchesThenPointsAndRemembersTheQuery() = runTest(dispatcher) {
        val gate = CompletableDeferred<FindResult>()
        answer = { _, _ -> gate.await() }
        val vm = vm()
        vm.onLocation(here)
        vm.pick("coffee")
        runCurrent()
        assertEquals("Finding coffee", vm.ui.value.label.line1)
        assertTrue(vm.ui.value.searching)
        gate.complete(FindResult.Found(gelato))
        runCurrent()
        assertEquals("Nimbus Gelato", vm.ui.value.label.line1)
        assertFalse(vm.ui.value.searching)
        assertEquals(listOf("coffee"), vm.ui.value.recents)
        assertEquals(Target.At(gelato, "coffee"), store.stored.value.target)
    }

    @Test fun presetsAreNotRecents() = runTest(dispatcher) {
        val vm = vm()
        vm.onLocation(here)
        vm.pick("Ice cream")
        vm.pick("Sephora")
        runCurrent()
        assertEquals(emptyList<String>(), store.stored.value.recents)
    }

    @Test fun failureShowsForFourSecondsAndKeepsThePreviousTarget() = runTest(dispatcher) {
        store.stored.value = Stored(Target.At(gelato, "ice cream"))
        answer = { _, _ -> FindResult.NotFound(15) }
        val vm = vm()
        vm.onLocation(here)
        vm.pick("bookstore")
        runCurrent()
        assertEquals("No bookstore nearby", vm.ui.value.label.line1)
        assertEquals("WITHIN 15 KM", vm.ui.value.label.line2)
        advanceTimeBy(CompassViewModel.MESSAGE_MS - 1)
        assertEquals("No bookstore nearby", vm.ui.value.label.line1)
        advanceTimeBy(2)
        assertEquals("Nimbus Gelato", vm.ui.value.label.line1)
        assertEquals(Target.At(gelato, "ice cream"), store.stored.value.target)
    }

    @Test fun offlineAndBusyLabels() = runTest(dispatcher) {
        val vm = vm()
        vm.onLocation(here)
        answer = { _, _ -> FindResult.Offline }
        vm.pick("coffee")
        runCurrent()
        assertEquals("OFFLINE", vm.ui.value.label.line2)
        answer = { _, _ -> FindResult.Busy }
        vm.pick("coffee")
        runCurrent()
        assertEquals("TRY AGAIN", vm.ui.value.label.line2)
    }

    @Test fun arrivalHasHysteresis() = runTest(dispatcher) {
        store.stored.value = Stored(Target.At(Place("Spot", 12.9716, 77.5946)))
        val vm = vm()
        fun at(northM: Double) = Fix(app.yonder.core.Geo.destination(LatLon(12.9716, 77.5946), 180.0, northM), 5f, 0.0)
        vm.onLocation(at(30.0)); runCurrent(); assertFalse(vm.ui.value.arrived)
        vm.onLocation(at(19.0)); runCurrent(); assertTrue(vm.ui.value.arrived)
        vm.onLocation(at(30.0)); runCurrent(); assertTrue("stays arrived until 35 m", vm.ui.value.arrived)
        vm.onLocation(at(36.0)); runCurrent(); assertFalse(vm.ui.value.arrived)
    }

    @Test fun calibrationHasHysteresis() = runTest(dispatcher) {
        val vm = vm()
        vm.onLocation(here)
        fun acc(d: Double) { vm.onHeading(HeadingSample(10.0, d)); runCurrent() }
        acc(20.0); assertEquals("N", vm.ui.value.label.line2b)
        acc(31.0); assertEquals("CALIBRATE", vm.ui.value.label.line2)
        acc(27.0); assertEquals("CALIBRATE", vm.ui.value.label.line2)
        acc(24.0); assertEquals("N", vm.ui.value.label.line2b)
    }

    @Test fun deniedLocationAsksAgainWhenYouPickAPlace() = runTest(dispatcher) {
        val vm = CompassViewModel(store, { q, _ -> queries += q; FindResult.Found(gelato) }, { _, _ -> null })
        vm.onPermission(false)
        var asked = 0
        backgroundScope.launch { vm.permissionRequests.collect { asked++ } }
        vm.pick("coffee")
        runCurrent()
        assertEquals(1, asked)
        assertTrue(queries.isEmpty())
        vm.onPermission(true)
        vm.onLocation(here)
        runCurrent()
        assertEquals(listOf("coffee"), queries)
    }
}
