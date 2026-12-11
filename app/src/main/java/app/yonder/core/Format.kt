package app.yonder.core

import java.util.Locale
import kotlin.math.roundToLong

/** Label text for the meta line, ported from the prototype's `fmtDist` / `cardinal`. */
object Format {
    private const val THIN_SPACE = '\u2009'
    private val CARDINALS = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    private val SPOKEN_CARDINALS = arrayOf(
        "north", "north-east", "east", "south-east", "south", "south-west", "west", "north-west",
    )

    /**
     * `37 M`, `340 M`, `2.4 KM`, `7 952 KM` (thousands grouped with a thin space, U+2009, as in the prototype).
     * Values that would round up into the next unit move to it (999.6 m reads `1.0 KM`, not `1000 M`).
     */
    fun distance(m: Double): String {
        val d = m.coerceAtLeast(0.0)
        if (d < 1000) {
            val r = if (d < 100) d.roundToLong() else (d / 10).roundToLong() * 10
            if (r < 1000) return "$r M"
        }
        if (d < 100_000) {
            val km = String.format(Locale.ROOT, "%.1f", d / 1000)
            if (km != "100.0") return "$km KM"
        }
        return groupThousands((d / 1000).roundToLong()) + " KM"
    }

    /** Distance for a screen reader: "340 metres", "2.4 kilometres". */
    fun spokenDistance(m: Double): String {
        val shown = distance(m)
        val number = shown.substringBeforeLast(' ').replace(THIN_SPACE.toString(), "")
        return if (shown.endsWith(" M")) {
            if (number == "1") "1 metre" else "$number metres"
        } else {
            "$number kilometres"
        }
    }

    fun cardinal(bearingDeg: Double): String = CARDINALS[octant(bearingDeg)]

    fun spokenCardinal(bearingDeg: Double): String = SPOKEN_CARDINALS[octant(bearingDeg)]

    private fun octant(b: Double): Int = (Math.round(Angles.wrap360(b) / 45.0) % 8).toInt()

    private fun groupThousands(n: Long): String {
        val s = n.toString()
        val sb = StringBuilder()
        for ((i, c) in s.withIndex()) {
            if (i > 0 && (s.length - i) % 3 == 0) sb.append(THIN_SPACE)
            sb.append(c)
        }
        return sb.toString()
    }
}
