package app.yonder

import android.app.Application
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import app.yonder.data.TargetStore
import app.yonder.places.Http
import app.yonder.places.Overpass
import app.yonder.places.Photon
import app.yonder.places.PlaceFinder
import app.yonder.places.PlacesConfig
import app.yonder.places.RateLimitedHttp
import app.yonder.places.ShareResolver

/** Plain singletons; no DI framework. */
class YonderApplication : Application() {
    val store by lazy { TargetStore.create(this) }
    private val client by lazy { Http.client(BuildConfig.VERSION_NAME) }
    private val osm by lazy { RateLimitedHttp(client) }
    private val config = PlacesConfig()
    private val photon by lazy { Photon(osm, config.photonEndpoint) }
    val finder by lazy { PlaceFinder(Overpass(osm, config.overpassEndpoint), photon, ::isOnline) }
    val shares by lazy { ShareResolver(client, photon) }

    private fun isOnline(): Boolean {
        val cm = getSystemService(ConnectivityManager::class.java) ?: return true
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
