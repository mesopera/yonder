package app.yonder.core

/**
 * A latch for "value is small enough": turns on below [enter], and stays on until the value reaches [exit].
 * The gap stops the gold light and the arrival bead flickering at the edge.
 */
class Hysteresis(private val enter: Double, private val exit: Double) {
    init {
        require(exit >= enter) { "exit ($exit) must be >= enter ($enter)" }
    }

    var on: Boolean = false
        private set

    /** Returns the new state. */
    fun update(value: Double): Boolean {
        on = if (on) value < exit else value < enter
        return on
    }

    fun reset(state: Boolean = false) {
        on = state
    }
}
