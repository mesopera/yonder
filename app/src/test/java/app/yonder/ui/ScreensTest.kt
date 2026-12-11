package app.yonder.ui

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.yonder.core.CompassVisual
import app.yonder.ui.compass.LabelState
import app.yonder.ui.sheet.SheetState
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the approved screens at 2× (780 × 1688, like `design/screens`) from the exact states the prototype
 * was in when those screens were rendered (`prototype_states.json`, replayed from `design/tools/jobs.py`).
 *
 * Record goldens:  ./gradlew :app:recordRoborazziDebug
 * Verify:          ./gradlew :app:verifyRoborazziDebug
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w390dp-h844dp-xhdpi")
class ScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private val states: JsonObject by lazy {
        val text = javaClass.classLoader!!.getResource("prototype_states.json")!!.readText()
        Json.parseToJsonElement(text).jsonObject
    }

    @Test fun pointing() = shot("01-pointing")
    @Test fun aligned() = shot("02-aligned")
    @Test fun searchingPeak() = shot("03-searching-breath-peak")
    @Test fun arrived() = shot("04-arrived")
    @Test fun northPole() = shot("05-north-pole")
    @Test fun sheet() = shot("06-sheet")
    @Test fun sheetTyping() = shot("07-sheet-typing")
    @Test fun transform30() = shot("08-transform-2-p30")

    private fun shot(name: String) {
        val s = states[name]!!.jsonObject
        fun d(k: String) = s[k]!!.jsonPrimitive.double.toFloat()
        val visual = CompassVisual(
            needleDeg = d("needle"),
            fill = d("fill"),
            morph = d("morph"),
            search = d("search"),
            pulse = d("ring"),
            heading = d("heading"),
            time = d("t"),
        )
        val line2b = s["line2b"]!!.jsonPrimitive.content.ifEmpty { null }
        val label = LabelState(
            line1 = s["line1"]!!.jsonPrimitive.content,
            line2 = s["line2"]!!.jsonPrimitive.content,
            line2b = line2b,
            searching = s["searching"]!!.jsonPrimitive.boolean,
        )
        val progress = d("sheet")
        val sheet = SheetState(
            poleActive = s["pole"]!!.jsonPrimitive.boolean,
            recents = s["recents"]!!.jsonArray.map { it.jsonPrimitive.content },
        )
        compose.setContent {
            YonderUi(
                label = label,
                description = label.line1,
                visual = { visual },
                sheetProgress = { progress },
                sheetOpen = progress >= 1f,
                sheet = sheet,
                query = TextFieldState(s["query"]!!.jsonPrimitive.content),
            )
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }
}
