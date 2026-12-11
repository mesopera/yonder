package app.yonder

import android.Manifest
import android.animation.ValueAnimator
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import app.yonder.core.CompassSim
import app.yonder.core.CompassVisual
import app.yonder.core.MotionSpec
import app.yonder.location.LocationSource
import app.yonder.sensors.HeadingSource
import app.yonder.ui.Haptics
import app.yonder.ui.YonderUi
import app.yonder.ui.sheet.SheetState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private val SheetSpring = spring<Float>(
    dampingRatio = MotionSpec.SHEET.dampingRatio.toFloat(),
    stiffness = MotionSpec.SHEET.stiffness.toFloat(),
)

/** The app, wired: sensors and location while STARTED, the per-frame instrument, the sheet and its back gesture. */
@Composable
fun YonderApp(vm: CompassViewModel, heading: HeadingSource, location: LocationSource) {
    val context = LocalContext.current
    val view = LocalView.current
    val ui by vm.ui.collectAsStateWithLifecycle()
    val latestUi by rememberUpdatedState(ui)

    // Location permission: the system dialog only. Denied → magnetic north, with an honest label.
    var hasLocation by remember { mutableStateOf(location.hasPermission()) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        hasLocation = result.values.any { it }
        vm.onPermission(hasLocation)
    }
    val askLocation = {
        permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }
    var askedOnce by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (hasLocation) {
            vm.onPermission(true)
        } else if (!askedOnce) {
            askedOnce = true
            askLocation()
        } else {
            vm.onPermission(false)
        }
        vm.permissionRequests.collect { askLocation() }
    }

    // Sensors and location run only while the activity is at least STARTED.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, hasLocation) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            // Granted (or revoked) in Settings while we were away.
            val granted = location.hasPermission()
            if (granted != hasLocation) {
                hasLocation = granted
                vm.onPermission(granted)
                return@repeatOnLifecycle
            }
            launch { heading.samples().collect(vm::onHeading) }
            if (hasLocation) launch { location.updates().collect(vm::onLocation) }
        }
    }

    // The screen stays on while the app is visible.
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    // The instrument, one step per frame. Only the draw phase reads `frame`: no recomposition at 60–120 Hz.
    val sim = remember { CompassSim() }
    val frame = remember { mutableStateOf(CompassVisual()) }
    val haptics = remember(view) { Haptics(context, view) }
    var aligned by remember { mutableStateOf(false) }
    LaunchedEffect(sim) {
        var last = -1L
        while (true) {
            // An endless loop by design: the infinite-animation variant lets tests and policies pause it.
            withInfiniteAnimationFrameNanos { now ->
                val dt = if (last < 0) 1 / 60.0 else ((now - last) / 1e9).coerceIn(0.001, 0.05)
                last = now
                val u = latestUi
                val reduceMotion = !ValueAnimator.areAnimatorsEnabled()
                val raw = vm.heading.value?.let { it.magneticDeg + (u.declination ?: 0.0) }
                val events = sim.step(dt, raw, u.bearing, u.searching, u.arrived, reduceMotion)
                frame.value = sim.visual(reduceMotion)
                if (events.alignedEntered) {
                    aligned = true
                    haptics.aligned()
                }
                if (events.alignedExited) aligned = false
                if (events.arrivedEntered) haptics.arrived()
            }
        }
    }

    // The sheet: the chevron grows into it on a spring; predictive back scrubs it in reverse.
    var open by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (open) 1f else 0f) }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val query = rememberTextFieldState()
    fun setOpen(value: Boolean, focusManager: FocusManager = focus) {
        open = value
        if (!value) focusManager.clearFocus()
        scope.launch {
            if (ValueAnimator.areAnimatorsEnabled()) progress.animateTo(if (value) 1f else 0f, SheetSpring)
            else progress.snapTo(if (value) 1f else 0f)
        }
    }
    PredictiveBackHandler(enabled = open) { events ->
        try {
            events.collect { e -> progress.snapTo(1f - e.progress) }
            setOpen(false)
        } catch (e: CancellationException) {
            scope.launch { progress.animateTo(1f, SheetSpring) }
            throw e
        }
    }

    val description = if (aligned && !ui.searching && !ui.arrived) "${ui.description}. Aligned" else ui.description
    YonderUi(
        label = ui.label,
        description = description,
        visual = { frame.value },
        sheetProgress = { progress.value },
        sheetOpen = open,
        sheet = SheetState(poleActive = ui.poleActive, recents = ui.recents),
        query = query,
        onOpen = { setOpen(true) },
        onClose = { setOpen(false) },
        onPickPole = {
            vm.pickPole()
            setOpen(false)
        },
        onPick = { q ->
            vm.pick(q)
            setOpen(false)
        },
        onSubmit = {
            val q = query.text.toString()
            if (q.isNotBlank()) {
                vm.pick(q)
                query.clearText()
                setOpen(false)
            }
        },
        onDebugLongPress = if (BuildConfig.DEBUG) ({ vm.debugFakeTarget(sim.filteredHeading) }) else null,
        modifier = Modifier,
    )
}
