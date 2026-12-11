package app.yonder.places

import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Thrown for a non-2xx answer from a public instance. */
class HttpStatusException(val code: Int) : IOException("HTTP $code")

object Http {
    /**
     * Identifies the app to the public OSM instances, as their usage policies ask.
     * Adding a contact URL is a release-time decision (PLAN.md § 3.3); none is sent for now.
     */
    fun userAgent(version: String) = "Yonder/$version (Android)"

    fun client(version: String): OkHttpClient = OkHttpClient.Builder()
        .callTimeout(10, TimeUnit.SECONDS)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            chain.proceed(chain.request().newBuilder().header("User-Agent", userAgent(version)).build())
        }
        .build()
}

suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
    enqueue(object : Callback {
        override fun onResponse(call: Call, response: Response) = cont.resume(response)
        override fun onFailure(call: Call, e: IOException) {
            if (!cont.isCancelled) cont.resumeWithException(e)
        }
    })
    cont.invokeOnCancellation { cancel() }
}

/**
 * Keeps requests to the public instances at or under one per second, across all callers.
 * There's no SLA: callers treat any failure as "try again".
 */
class RateLimitedHttp(
    val client: OkHttpClient,
    private val minIntervalMs: Long = 1_000,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val mutex = Mutex()
    private var last = 0L

    /** Runs [request] and returns the body text of a 2xx answer, or throws. */
    suspend fun fetch(request: Request): String = mutex.withLock {
        val wait = last + minIntervalMs - now()
        if (wait > 0) delay(wait)
        try {
            client.newCall(request).await().use { r ->
                if (!r.isSuccessful) throw HttpStatusException(r.code)
                r.body.string()
            }
        } finally {
            last = now()
        }
    }
}
