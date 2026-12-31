package io.github.henry753951.airplayremote.launcher

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

// Home must start with a damaged file too: the default order is better than no Home screen (spec 033).
private val Context.launcherStore by preferencesDataStore(
    "launcher", corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** Order and hidden flags, stored on the TV only. Package names never contain a newline. */
class LayoutStore internal constructor(private val store: DataStore<Preferences>) {
    constructor(context: Context) : this(context.launcherStore)

    private val data: Flow<Preferences> = store.data.catch { e ->
        if (e !is IOException) throw e
        Log.w(TAG, "cannot read: ${e.javaClass.simpleName}")
        emit(emptyPreferences())
    }

    /** A full disk loses the change. It must not stop Home. */
    private suspend fun write(change: (MutablePreferences) -> Unit) {
        try {
            store.edit { change(it) }
        } catch (e: IOException) {
            Log.w(TAG, "cannot save: ${e.javaClass.simpleName}")
        }
    }

    private val orderKey = stringPreferencesKey("order")
    private val hiddenKey = stringPreferencesKey("hidden")

    val layout: Flow<HomeLayout> = data.map { p ->
        HomeLayout(
            order = p[orderKey].orEmpty().lines().filter { it.isNotBlank() },
            hidden = p[hiddenKey].orEmpty().lines().filter { it.isNotBlank() }.toSet(),
        )
    }

    private val favoritesKey = stringPreferencesKey("favorites")
    private val launchesKey = stringPreferencesKey("launches")

    val favorites: Flow<List<String>> = data.map { p ->
        p[favoritesKey].orEmpty().lines().filter { it.isNotBlank() }
    }

    val launches: Flow<List<Launch>> = data.map { LaunchLog.parse(it[launchesKey]) }

    suspend fun saveFavorites(keys: List<String>) {
        write { it[favoritesKey] = keys.joinToString("\n") }
    }

    suspend fun recordLaunch(packageName: String, now: Long) {
        write {
            it[launchesKey] = LaunchLog.format(LaunchLog.record(LaunchLog.parse(it[launchesKey]), packageName, now))
        }
    }

    suspend fun save(layout: HomeLayout) {
        write {
            it[orderKey] = layout.order.joinToString("\n")
            it[hiddenKey] = layout.hidden.joinToString("\n")
        }
    }

    private companion object {
        const val TAG = "LayoutStore"
    }
}
