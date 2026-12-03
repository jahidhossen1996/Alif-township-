package com.example.data

import com.example.model.StarterTownFactory
import com.example.model.TownWorldState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class TownRepository(private val townDao: TownDao) {

    suspend fun loadOrCreateWorld(): TownWorldState = withContext(Dispatchers.IO) {
        val saved = townDao.getWorldOnce()
        if (saved != null) {
            val parsed = WorldBackupSerializer.deserialize(saved.worldJson)
            if (parsed.isSuccess) {
                return@withContext parsed.getOrThrow()
            }
        }
        val starter = StarterTownFactory.createStarterWorld()
        saveWorld(starter)
        starter
    }

    suspend fun saveWorld(state: TownWorldState) = withContext(Dispatchers.IO) {
        val updated = state.copy(lastSavedAtMillis = System.currentTimeMillis())
        val json = WorldBackupSerializer.serialize(updated)
        townDao.upsertWorld(
            WorldSnapshotEntity(
                id = 1,
                worldJson = json,
                updatedAtMillis = updated.lastSavedAtMillis
            )
        )
    }

    suspend fun exportBackupJson(state: TownWorldState): String = withContext(Dispatchers.Default) {
        WorldBackupSerializer.serialize(state)
    }

    suspend fun importBackupJson(json: String): Result<TownWorldState> = withContext(Dispatchers.IO) {
        val result = WorldBackupSerializer.deserialize(json)
        result.onSuccess { imported ->
            saveWorld(imported)
        }
        result
    }
}
