package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.TownDatabase
import com.example.data.TownRepository
import com.example.data.WorldBackupSerializer
import com.example.model.BuildingCategory
import com.example.model.GameMode
import com.example.model.StarterTownFactory
import com.example.model.TileTerrain
import com.example.model.TownCatalog
import com.example.model.WeatherType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches Modern Township`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Modern Township", appName)
    }

    @Test
    fun `starter world defaults to unlimited sandbox with rivers rails and buildings`() {
        val world = StarterTownFactory.createStarterWorld()
        assertEquals(GameMode.SANDBOX, world.mode)
        assertEquals(256, world.cells.size)
        assertTrue(world.cells.any { it.terrain == TileTerrain.RIVER })
        assertTrue(world.cells.any { it.terrain == TileTerrain.RAILWAY })
        assertTrue(world.cells.any { it.terrain == TileTerrain.ROAD })
        assertTrue(world.cells.any { it.building != null })
        assertTrue(world.population > 0)
    }

    @Test
    fun `all building categories have unlocked items from start`() {
        for (category in BuildingCategory.entries) {
            val items = TownCatalog.itemsForCategory(category)
            assertTrue("Expected items in $category", items.isNotEmpty())
        }
    }

    @Test
    fun `backup serialization round trip preserves world state`() {
        val original = StarterTownFactory.createStarterWorld("Cozy Harbor").copy(
            mode = GameMode.ECONOMY,
            weather = WeatherType.CHERRY_BLOSSOM,
            relaxMode = true,
            totalHarvested = 14,
            totalDelivered = 3
        )
        val json = WorldBackupSerializer.serialize(original)
        val restored = WorldBackupSerializer.deserialize(json).getOrThrow()

        assertEquals("Cozy Harbor", restored.townName)
        assertEquals(GameMode.ECONOMY, restored.mode)
        assertEquals(WeatherType.CHERRY_BLOSSOM, restored.weather)
        assertTrue(restored.relaxMode)
        assertEquals(14, restored.totalHarvested)
        assertEquals(3, restored.totalDelivered)
        assertEquals(original.cells.size, restored.cells.size)
    }

    @Test
    fun `offline room repository saves and restores world`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TownDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = TownRepository(db.townDao())
            val loaded = repo.loadOrCreateWorld()
            assertEquals("Sunlit Hollow", loaded.townName)

            val modified = loaded.copy(townName = "Willow Haven", weather = WeatherType.TWILIGHT_FIREFLIES)
            repo.saveWorld(modified)

            val reloaded = repo.loadOrCreateWorld()
            assertEquals("Willow Haven", reloaded.townName)
            assertEquals(WeatherType.TWILIGHT_FIREFLIES, reloaded.weather)
            assertNotNull(reloaded.cells.firstOrNull { it.building != null })
        } finally {
            db.close()
        }
    }
}
