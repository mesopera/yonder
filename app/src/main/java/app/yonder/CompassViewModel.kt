package app.yonder

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.yonder.core.Format
import app.yonder.core.Geo
import app.yonder.core.Hysteresis
import app.yonder.core.LatLon
import app.yonder.core.MotionSpec
import app.yonder.data.Stored
import app.yonder.data.Target
import app.yonder.data.TargetRepository
import app.yonder.location.Fix
import app.yonder.places.Categories
import app.yonder.places.FindResult
import app.yonder.places.MapsShareParser
import app.yonder.places.Place
import app.yonder.sensors.HeadingSample
import app.yonder.ui.compass.LabelState
import app.yonder.ui.sheet.DefaultPresets
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

enum class LocationPermission { Unknown, Granted, Denied }

/** What the app is doing besides pointing: looking something up, or showing a short-lived message. */
sealed interface Activity {
    data object Idle : Activity
    data class Searching(val what: String) : Activity
    data class Message(val line1: String, val line2: String, val spoken: String) : Activity
}

/** Everything the screen needs, recomputed only when an input changes (not per frame). */
data class CompassUi(
    val label: LabelState,
    val description: String,
    /** Bearing to aim at, degrees; true north when [declination] is known, else magnetic. Null: hold north. */
    val bearing: Double?,
    /** Added to the magnetic heading. Null: no location, so magnetic north. */
    val declination: Double?,
    /** Arrow holds north and the groove breathes. */
    val searching: Boolean,
    val arrived: Boolean,
    val poleActive: Boolean,
    val recents: List<String>,
) {
    companion object {
        val Initial = CompassUi(
            label = LabelState("North Pole", "MAGNETIC NORTH"),
            description = "Magnetic north",
            bearing = 0.0,
            declination = null,
            searching = false,
            arrived = false,
            poleActive = true,
            recents = emptyList(),
        )
    }
}

/** The state table from PLAN.md § 1.7, as a pure function. */
object Presenter {
    const val YOURE_HERE = "YOU’RE HERE"

    fun present(
        stored: Stored,
        fix: Fix?,
        permission: LocationPermission,
        activity: Activity,
        calibrating: Boolean,
        arrived: Boolean,
    ): CompassUi {
        val target = stored.target
        val base = CompassUi.Initial.copy(poleActive = target is Target.NorthPole, recents = stored.recents)
        val here = fix?.at

        // Pointing, before any search or message overlays it.
        var ui = when {
            permission == LocationPermission.Denied || (target is Target.NorthPole && here == null) -> base
            target is Target.NorthPole -> {
                val d = Geo.distanceM(here!!, Geo.NORTH_POLE)
                base.copy(
                    label = LabelState("North Pole", Format.distance(d), "N"),
                    description = "North Pole, ${Format.spokenDistance(d)} north",
                    bearing = Geo.bearingDeg(here, Geo.NORTH_POLE),
                    declination = fix.declinationDeg,
                )
            }
            target is Target.At && here == null -> base.copy(
                label = LabelState(target.place.name, "LOCATING"),
                description = "${target.place.name}, finding your location",
                bearing = null,
                searching = true,
            )
            else -> {
                val place = (target as Target.At).place
                val b = Geo.bearingDeg(here!!, place.at)
                val d = Geo.distanceM(here, place.at)
                if (arrived) {
                    base.copy(
                        label = LabelState(place.name, YOURE_HERE),
                        description = "${place.name}, you're here",
                        bearing = b,
                        declination = fix.declinationDeg,
                        arrived = true,
                    )
                } else {
                    base.copy(
                        label = LabelState(place.name, Format.distance(d), Format.cardinal(b)),
                        description = "${place.name}, ${Format.spokenDistance(d)} ${Format.spokenCardinal(b)}",
                        bearing = b,
                        declination = fix.declinationDeg,
                    )
                }
            }
        }

        if (calibrating && !ui.arrived && !ui.searching && ui.declination != null) {
            ui = ui.copy(
                label = ui.label.copy(line2 = "CALIBRATE", line2b = "FIGURE 8"),
                description = "${ui.label.line1}. The compass needs calibrating: move the phone in a figure 8",
            )
        }

        return when (activity) {
            Activity.Idle -> ui
            is Activity.Searching -> ui.copy(
                label = LabelState("Finding ${activity.what}", "LOCATING", searching = true),
                description = "Finding ${activity.what}",
                bearing = null,
                searching = true,
                arrived = false,
            )
            is Activity.Message -> ui.copy(
                label = LabelState(activity.line1, activity.line2, searching = true),
                description = activity.spoken,
            )
        }
    }
}

/**
 * Combines heading, location and target into [ui]. Hysteresis for arrival and calibration lives here;
 * alignment is per frame, in the instrument's simulation.
 */
class CompassViewModel(
    private val store: TargetRepository,
    private val findNearest: suspend (String, LatLon) -> FindResult,
    private val resolveShare: suspend (String, LatLon?) -> Place?,
) : ViewModel() {
    private val _heading = MutableStateFlow<HeadingSample?>(null)

    /** Latest heading sample. Read by the frame loop directly, never collected by Compose. */
    val heading: StateFlow<HeadingSample?> = _heading.asStateFlow()

    private val location = MutableStateFlow<Fix?>(null)
    private val permission = MutableStateFlow(LocationPermission.Unknown)
    private val activity = MutableStateFlow<Activity>(Activity.Idle)
    private val calibrating = MutableStateFlow(false)
    private val arrived = MutableStateFlow(false)

    private val calibration = Hysteresis(-MotionSpec.CALIBRATE_IN_DEG, -MotionSpec.CALIBRATE_OUT_DEG)
    private val arrival = Hysteresis(MotionSpec.ARRIVE_IN_M, MotionSpec.ARRIVE_OUT_M)
    private var arrivalFor: Target? = null

    private var job: Job? = null
    private var pendingQuery: String? = null

    private val _permissionRequests = Channel<Unit>(Channel.CONFLATED)

    /** The UI shows the system location dialog when this emits. No custom UI. */
    val permissionRequests = _permissionRequests.receiveAsFlow()

    private val stored = store.stored.stateIn(viewModelScope, SharingStarted.Eagerly, Stored())

    val ui: StateFlow<CompassUi> = combine(
        combine(stored, location, permission, ::Triple),
        combine(activity, calibrating, arrived, ::Triple),
    ) { (s, fix, perm), (act, cal, arr) ->
        Presenter.present(s, fix, perm, act, cal, arr)
    }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, CompassUi.Initial)

    init {
        // Arrival: ≤ 20 m in, ≥ 35 m out. Reset whenever the target changes.
        viewModelScope.launch {
            combine(stored.map { it.target }.distinctUntilChanged(), location) { t, f -> t to f }.collect { (t, f) ->
                if (t != arrivalFor) {
                    arrival.reset(false)
                    arrivalFor = t
                }
                arrived.value = if (t is Target.At && f != null) arrival.update(Geo.distanceM(f.at, t.place.at)) else false
            }
        }
    }

    fun onHeading(sample: HeadingSample) {
        _heading.value = sample
        // Calibrating when the estimated accuracy is worse than 30° (out again below 25°).
        sample.accuracyDeg?.let { calibrating.value = calibration.update(-it) }
    }

    fun onLocation(fix: Fix) {
        location.value = fix
    }

    fun onPermission(granted: Boolean) {
        permission.value = if (granted) LocationPermission.Granted else LocationPermission.Denied
        val q = pendingQuery
        pendingQuery = null
        if (granted && q != null) pick(q)
    }

    fun pickPole() {
        job?.cancel()
        activity.value = Activity.Idle
        viewModelScope.launch { store.setTarget(Target.NorthPole) }
    }

    /** Finds the nearest [query] once, from where you are now, and points at it. */
    fun pick(query: String) {
        val q = query.trim()
        if (q.isEmpty()) return
        if (permission.value == LocationPermission.Denied) {
            pendingQuery = q
            _permissionRequests.trySend(Unit)
            return
        }
        val isPreset = DefaultPresets.any { Categories.normalize(it.query) == Categories.normalize(q) }
        if (!isPreset) viewModelScope.launch { store.addRecent(q) }
        run(q) {
            val here = awaitFix(SEARCH_LOCATION_TIMEOUT_MS)
            if (here == null) {
                message("No location", "TRY AGAIN", "No location. Try again")
                return@run
            }
            when (val r = findNearest(q, here)) {
                is FindResult.Found -> {
                    store.setTarget(Target.At(r.place, q))
                    activity.value = Activity.Idle
                }
                is FindResult.NotFound -> message("No $q nearby", "WITHIN ${r.radiusKm} KM", "No $q within ${r.radiusKm} kilometres")
                FindResult.Offline -> message("No $q nearby", "OFFLINE", "Couldn't search for $q: offline")
                FindResult.Busy -> message("No $q nearby", "TRY AGAIN", "Couldn't search for $q. Try again")
            }
        }
    }

    /** A place shared from Google Maps (or any text with a map link). */
    fun onShared(text: String) {
        val what = MapsShareParser.parse(text).displayName ?: "the place"
        run(what) {
            val here = location.value?.at ?: awaitFix(SHARE_LOCATION_WAIT_MS)
            val place = resolveShare(text, here)
            if (place != null) {
                store.setTarget(Target.At(place, null))
                activity.value = Activity.Idle
            } else {
                message("Couldn't read that place", "", "Couldn't read that place")
            }
        }
    }

    /** Debug builds: a fake target [distanceM] ahead (along [trueHeadingDeg]), to try the arrival bead. */
    fun debugFakeTarget(trueHeadingDeg: Double, distanceM: Double = 15.0) {
        val here = location.value?.at ?: return
        val to = Geo.destination(here, trueHeadingDeg, distanceM)
        viewModelScope.launch { store.setTarget(Target.At(Place("Fake target", to.lat, to.lon), null)) }
    }

    private fun run(what: String, block: suspend () -> Unit) {
        job?.cancel()
        job = viewModelScope.launch {
            activity.value = Activity.Searching(what)
            block()
        }
    }

    private suspend fun message(line1: String, line2: String, spoken: String) {
        activity.value = Activity.Message(line1, line2, spoken)
        delay(MESSAGE_MS)
        activity.value = Activity.Idle
    }

    private suspend fun awaitFix(timeoutMs: Long): LatLon? {
        if (permission.value == LocationPermission.Denied) return null
        return withTimeoutOrNull(timeoutMs) { location.filterNotNull().first().at }
    }

    companion object {
        const val MESSAGE_MS = 4_000L
        const val SEARCH_LOCATION_TIMEOUT_MS = 20_000L
        const val SHARE_LOCATION_WAIT_MS = 3_000L

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as YonderApplication
                CompassViewModel(
                    store = app.store,
                    findNearest = { q, here -> app.finder.nearest(q, here) },
                    resolveShare = { text, here -> app.shares.resolve(text, here) },
                )
            }
        }
    }
}
