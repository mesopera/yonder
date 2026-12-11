package app.yonder.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import app.yonder.places.Place
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What the arrow points at. */
@Serializable
sealed interface Target {
    @Serializable
    @SerialName("pole")
    data object NorthPole : Target

    /** A place, and the category or name it was found for (null when it was shared from a map). */
    @Serializable
    @SerialName("place")
    data class At(val place: Place, val query: String? = null) : Target
}

@Serializable
data class Stored(val target: Target = Target.NorthPole, val recents: List<String> = emptyList())

/** Persists the current target and up to three recent searches. */
interface TargetRepository {
    val stored: Flow<Stored>
    suspend fun setTarget(target: Target)
    suspend fun addRecent(query: String)
}

class TargetStore(private val dataStore: DataStore<Preferences>) : TargetRepository {
    override val stored: Flow<Stored> = dataStore.data.map { decode(it[KEY]) }

    override suspend fun setTarget(target: Target) {
        dataStore.edit { it[KEY] = encode(decode(it[KEY]).copy(target = target)) }
    }

    override suspend fun addRecent(query: String) {
        dataStore.edit {
            val s = decode(it[KEY])
            it[KEY] = encode(s.copy(recents = withRecent(s.recents, query)))
        }
    }

    companion object {
        const val MAX_RECENTS = 3
        private val KEY = stringPreferencesKey("state")
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

        fun create(context: Context): TargetStore = TargetStore(
            PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("yonder") },
        )

        fun encode(s: Stored): String = json.encodeToString(Stored.serializer(), s)

        fun decode(raw: String?): Stored =
            raw?.let { runCatching { json.decodeFromString(Stored.serializer(), it) }.getOrNull() } ?: Stored()

        /** Most recent first, no duplicates (case-insensitive), at most three. */
        fun withRecent(recents: List<String>, query: String): List<String> {
            val q = query.trim().lowercase()
            if (q.isEmpty()) return recents
            return (listOf(q) + recents.filterNot { it.equals(q, ignoreCase = true) }).take(MAX_RECENTS)
        }
    }
}
