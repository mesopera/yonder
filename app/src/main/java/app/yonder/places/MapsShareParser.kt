package app.yonder.places

import app.yonder.core.LatLon
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.URLDecoder

/**
 * Reads a place out of text shared from Google Maps (or anything with a map link). Pure: no network.
 * Coordinates are read in order of preference: `!3d<lat>!4d<lng>`, then `q=` / `ll=` / `query=` /
 * `destination=`, then `@lat,lng` (the viewport centre).
 */
object MapsShareParser {
    /** [name] is the first non-URL line, often "Name, street, city"; [displayName] is the part before the comma. */
    data class Shared(val url: String?, val name: String?) {
        val displayName: String? get() = name?.let(::shortName)
    }

    /** "Nimbus Gelato, 12th Main Rd, Indiranagar" → "Nimbus Gelato". */
    fun shortName(s: String): String = s.substringBefore(',').trim().ifEmpty { s.trim() }

    private val URL = Regex("""(https?://|geo:)[^\s<>"']+""")
    private val PLACE_DATA = Regex("""!3d(-?\d{1,2}(?:\.\d+)?)!4d(-?\d{1,3}(?:\.\d+)?)""")
    private val AT = Regex("""@(-?\d{1,2}\.\d+),(-?\d{1,3}\.\d+)""")
    private val PAIR = Regex("""^\s*(?:loc:)?\s*(-?\d{1,2}(?:\.\d+)?)\s*,\s*(-?\d{1,3}(?:\.\d+)?)\s*$""")
    private val GEO = Regex("""^geo:(-?\d{1,2}(?:\.\d+)?),(-?\d{1,3}(?:\.\d+)?)""")
    private val HTML_CENTER = Regex("""center=(-?\d{1,2}\.\d+)(?:%2C|,)(-?\d{1,3}\.\d+)""")
    private val HTML_INIT = Regex("""\[\[\[[\d.]+,(-?\d{1,3}\.\d+),(-?\d{1,2}\.\d+)]""")

    private val SHORT_HOSTS = setOf("maps.app.goo.gl", "goo.gl", "g.co")
    private val COORD_PARAMS = listOf("q", "ll", "query", "destination", "daddr", "center", "sll")
    private val NAME_PARAMS = listOf("q", "query", "destination", "daddr")

    /** The first URL in the text, and the first line that isn't a URL as the name. */
    fun parse(text: String): Shared {
        val url = URL.find(text)?.value?.trimEnd('.', ',', ')', ']', ';')
        val name = text.lines()
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() && !URL.containsMatchIn(it) }
            ?.removeSuffix(":")
            ?.trim()
            ?.takeIf { it.length in 1..240 }
        return Shared(url, name)
    }

    fun isShortLink(url: String): Boolean {
        val u = url.toHttpUrlOrNull() ?: return false
        return u.host in SHORT_HOSTS
    }

    /** `consent.google.com/…?continue=<the real URL>` → the real URL. */
    fun unwrapConsent(url: String): String {
        val u = url.toHttpUrlOrNull() ?: return url
        return if (u.host.startsWith("consent.")) u.queryParameter("continue") ?: url else url
    }

    fun coordinates(url: String): LatLon? {
        GEO.find(url)?.let { return valid(it.groupValues[1], it.groupValues[2]) }
        val decoded = decode(url)
        PLACE_DATA.findAll(decoded).lastOrNull()?.let { m -> valid(m.groupValues[1], m.groupValues[2])?.let { return it } }
        val parsed = url.toHttpUrlOrNull()
        if (parsed != null) {
            for (p in COORD_PARAMS) {
                val v = parsed.queryParameter(p) ?: continue
                PAIR.find(v)?.let { m -> valid(m.groupValues[1], m.groupValues[2])?.let { return it } }
            }
        }
        AT.find(decoded)?.let { m -> valid(m.groupValues[1], m.groupValues[2])?.let { return it } }
        return null
    }

    /** `/maps/place/Nimbus+Gelato/…`, or a text `q=` / `query=`. */
    fun nameFromUrl(url: String): String? {
        val u = url.toHttpUrlOrNull() ?: return null
        val segs = u.pathSegments
        val i = segs.indexOf("place")
        if (i >= 0 && i + 1 < segs.size) {
            val n = segs[i + 1].replace('+', ' ').trim()
            if (n.isNotEmpty() && PAIR.find(n) == null) return n
        }
        for (p in NAME_PARAMS) {
            val v = u.queryParameter(p)?.trim() ?: continue
            if (v.isNotEmpty() && PAIR.find(v) == null) return v
        }
        return null
    }

    /** Last resort, from a Google Maps page: the static-map centre or the initial viewport. */
    fun coordinatesFromHtml(html: String): LatLon? {
        HTML_CENTER.find(html)?.let { m -> valid(m.groupValues[1], m.groupValues[2])?.let { return it } }
        HTML_INIT.find(html)?.let { m -> valid(m.groupValues[2], m.groupValues[1])?.let { return it } }
        return null
    }

    private fun decode(s: String): String = runCatching { URLDecoder.decode(s.replace("+", "%2B"), "UTF-8") }.getOrDefault(s)

    private fun valid(lat: String, lon: String): LatLon? {
        val a = lat.toDoubleOrNull() ?: return null
        val b = lon.toDoubleOrNull() ?: return null
        if (a !in -90.0..90.0 || b !in -180.0..180.0) return null
        if (a == 0.0 && b == 0.0) return null
        return LatLon(a, b)
    }
}
