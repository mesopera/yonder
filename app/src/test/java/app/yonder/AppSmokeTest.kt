package app.yonder

import android.content.Intent
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The real activity, theme, splash, view model and share intent, with no network and no location
 * (Robolectric denies the permission). The per-frame instrument loop is paused by the test's
 * infinite-animation policy, so the arrow rests pointing up.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w390dp-h844dp-xhdpi")
class AppSmokeTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @Test fun launchesToMagneticNorth() {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(10_000) {
                compose.onAllNodes(hasContentDescription("Magnetic north")).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onRoot().captureRoboImage("src/test/screenshots/smoke-launch.png")
        }
    }

    @Test fun sharedMapsLinkBecomesTheTarget() {
        val intent = Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)
            .setAction(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(
                Intent.EXTRA_TEXT,
                "Nimbus Gelato, 100 Feet Rd, Indiranagar\nhttps://www.google.com/maps/place/x/data=!3d12.9716!4d77.5946",
            )
        ActivityScenario.launch<MainActivity>(intent).use {
            // No location yet, so it names the place and looks for you.
            compose.waitUntil(10_000) {
                compose.onAllNodes(hasContentDescription("Nimbus Gelato, finding your location")).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onRoot().captureRoboImage("src/test/screenshots/smoke-shared.png")
        }
    }
}
