package app.yonder.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Checks the Kotlin port against numbers produced by the prototype's own JavaScript
 * (`design/prototype/Main.dc.html`, run under Node into `prototype_geometry.json`).
 * "What you approved is what ships."
 */
class PrototypeParityTest {
    private val fixture: JsonObject by lazy {
        val text = javaClass.classLoader!!.getResource("prototype_geometry.json")!!.readText()
        Json.parseToJsonElement(text).jsonObject
    }

    private fun assertOutline(label: String, expected: JsonArray, actual: Outline) {
        assertEquals("$label: point count", expected.size, actual.size)
        expected.forEachIndexed { i, p ->
            val a = p.jsonArray
            assertEquals("$label[$i].x", a[0].jsonPrimitive.double, actual.x[i].toDouble(), 1e-3)
            assertEquals("$label[$i].y", a[1].jsonPrimitive.double, actual.y[i].toDouble(), 1e-3)
            assertEquals("$label[$i].f", a[2].jsonPrimitive.double, actual.frac[i].toDouble(), 1e-5)
        }
    }

    @Test
    fun outlinesMatch() {
        for ((d, pts) in fixture["shapes"]!!.jsonObject) {
            assertOutline("shape($d)", pts.jsonArray, ArrowGeometry.shape(d.toDouble()))
        }
    }

    @Test
    fun beadMorphMatches() {
        for ((m, pts) in fixture["morphed"]!!.jsonObject) {
            assertOutline("morphed(14, $m)", pts.jsonArray, ArrowGeometry.morphed(14.0, m.toDouble()))
        }
    }

    @Test
    fun glintsMatch() {
        for ((key, list) in fixture["glints"]!!.jsonObject) {
            val (deg, m) = key.split('@').map { it.toDouble() }
            val expected = list.jsonArray.map { it.jsonObject }
            val actual = ArrowGeometry.glints(m, deg)
            assertEquals("glints $key count", expected.size, actual.size)
            expected.zip(actual).forEachIndexed { i, (e, a) ->
                assertEquals("glint $key[$i].x", e["x"]!!.jsonPrimitive.double, a.x.toDouble(), 1e-3)
                assertEquals("glint $key[$i].y", e["y"]!!.jsonPrimitive.double, a.y.toDouble(), 1e-3)
                assertEquals("glint $key[$i].r", e["r"]!!.jsonPrimitive.double, a.radius.toDouble(), 1e-3)
                assertEquals("glint $key[$i].a", e["a"]!!.jsonPrimitive.double, a.alpha.toDouble(), 1e-4)
                assertEquals("glint $key[$i].back", e["back"]!!.jsonPrimitive.boolean, a.back)
            }
        }
    }

    @Test
    fun labelsMatch() {
        for ((d, s) in fixture["dist"]!!.jsonObject) assertEquals(s.jsonPrimitive.content, Format.distance(d.toDouble()))
        for ((b, s) in fixture["card"]!!.jsonObject) assertEquals(s.jsonPrimitive.content, Format.cardinal(b.toDouble()))
    }
}
