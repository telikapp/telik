package io.github.henry753951.airplayremote.launcher

import  androidx.datastore.core.DataStore
import  androidx.datastore.preferences.core.PreferenceDataStoreFactory
import  androidx.datastore.preferences.core.Preferences
import  java.io.File
import  java.io.IOException
import  kotlinx.coroutines.flow.Flow
import  kotlinx.coroutines.flow.first
import  kotlinx.coroutines.flow.flow
import  kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class LayoutStoreTest {
    private class Broken : DataStore<Preferences> {
        override val data: Flow<Preferences> = flow { throw IOException("no space") }
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
            throw IOException("no space")
    }

    @Test fun aFullDiskDoesNotStopHome() = runBlocking {
        val store = LayoutStore(Broken())
        store.saveFavorites(listOf("app:a"))
        store.save(HomeLayout(order = listOf("a")))
        store.recordLaunch("a", 1)
        assertEquals(emptyList<String>(), store.favorites.first())
        assertEquals(HomeLayout(), store.layout.first())
    }

    @Test fun savesAndReads() = runBlocking {
        val file = File.createTempFile("launcher", ".preferences_pb").apply { delete(); deleteOnExit() }
        val store = LayoutStore(PreferenceDataStoreFactory.create { file })
        store.saveFavorites(listOf("app:a", "app:b"))
        store.save(HomeLayout(order = listOf("b", "a"), hidden = setOf("a")))
        store.recordLaunch("a", 5)
        assertEquals(listOf("app:a", "app:b"), store.favorites.first())
        assertEquals(HomeLayout(order = listOf("b", "a"), hidden = setOf("a")), store.layout.first())
        assertEquals(listOf("a"), store.launches.first().map { it.packageName })
    }
}
