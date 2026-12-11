package app.yonder.ui

import android.content.Context
import android.os.VibrationEffect
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View

/** One low tick on aligning; one confirm click on arrival. */
class Haptics(context: Context, private val view: View) {
    private val vibrator = context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    private val lowTick: VibrationEffect? = vibrator
        ?.takeIf { it.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_LOW_TICK) }
        ?.let { VibrationEffect.startComposition().addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK).compose() }

    fun aligned() {
        val v = vibrator
        if (lowTick != null && v != null) v.vibrate(lowTick) else view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    fun arrived() {
        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    }
}
