package app.yonder.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.yonder.R
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The launcher icon (circle and squircle masks), the themed monochrome icon and the splash, side by side. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class IconTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val size = 432 // 108 dp at 4×

    @Test fun icons() {
        val out = Bitmap.createBitmap(size * 4 + 60, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.rgb(48, 48, 52))
        layer(canvas, 0f, circle(), R.drawable.ic_launcher_background, R.drawable.ic_launcher_foreground)
        layer(canvas, size + 20f, squircle(), R.drawable.ic_launcher_background, R.drawable.ic_launcher_foreground)
        // Themed: the system tints the monochrome layer over a tonal background.
        layer(canvas, 2 * size + 40f, circle(), null, R.drawable.ic_launcher_monochrome, tint = Color.rgb(64, 48, 40), back = Color.rgb(236, 224, 214))
        // Splash: the arrowhead on oxblood, inside the 2/3 circle Android shows.
        canvas.save()
        canvas.translate(3 * size + 60f, 0f)
        canvas.clipRect(0, 0, size, size)
        canvas.drawColor(Color.rgb(0x25, 0x07, 0x0A), PorterDuff.Mode.SRC)
        draw(canvas, R.drawable.splash_arrow)
        canvas.restore()
        out.captureRoboImage("src/test/screenshots/icon.png")
    }

    private fun layer(canvas: Canvas, x: Float, mask: Path, bg: Int?, fg: Int, tint: Int? = null, back: Int? = null) {
        canvas.save()
        canvas.translate(x, 0f)
        canvas.clipPath(mask)
        if (back != null) canvas.drawColor(back)
        if (bg != null) draw(canvas, bg)
        draw(canvas, fg, tint)
        canvas.restore()
    }

    private fun draw(canvas: Canvas, id: Int, tint: Int? = null) {
        val d = context.getDrawable(id)!!.mutate()
        d.setBounds(0, 0, size, size)
        if (tint != null) d.colorFilter = PorterDuffColorFilter(tint, PorterDuff.Mode.SRC_IN)
        d.draw(canvas)
    }

    // Launchers show the middle 72 of 108 dp.
    private fun circle() = Path().apply { addCircle(size / 2f, size / 2f, size * 36f / 108f, Path.Direction.CW) }

    private fun squircle() = Path().apply {
        val inset = size * 18f / 108f
        addRoundRect(inset, inset, size - inset, size - inset, size * 0.12f, size * 0.12f, Path.Direction.CW)
    }

}
