package com.example.data

import com.example.model.AudioSettings
import com.example.model.CarrierType
import com.example.model.DeliveryOrder
import com.example.model.EconomyState
import com.example.model.GameMode
import com.example.model.PlacedBuilding
import com.example.model.TileCell
import com.example.model.TileTerrain
import com.example.model.TownWorldState
import com.example.model.WeatherType
import org.json.JSONArray
import org.json.JSONObject

object WorldBackupSerializer {
    private const val SCHEMA_VERSION = 1

    fun serialize(state: TownWorldState): String {
        val root = JSONObject()
        root.put("schemaVersion", SCHEMA_VERSION)
        root.put("townName", state.townName)
        root.put("gridWidth", state.gridWidth)
        root.put("gridHeight", state.gridHeight)
        root.put("mode", state.mode.name)
        root.put("weather", state.weather.name)
        root.put("relaxMode", state.relaxMode)
        root.put("totalHarvested", state.totalHarvested)
        root.put("totalDelivered", state.totalDelivered)
        root.put("lastSavedAtMillis", state.lastSavedAtMillis)

        // Economy
        val econJson = JSONObject()
        econJson.put("coins", state.economy.coins)
        econJson.put("wood", state.economy.wood)
        econJson.put("brick", state.economy.brick)
        econJson.put("glass", state.economy.glass)
        val invJson = JSONObject()
        state.economy.inventory.forEach { (k, v) -> invJson.put(k, v) }
        econJson.put("inventory", invJson)
        root.put("economy", econJson)

        // Audio
        val audioJson = JSONObject()
        audioJson.put("musicEnabled", state.audio.musicEnabled)
        audioJson.put("ambientEnabled", state.audio.ambientEnabled)
        audioJson.put("sfxEnabled", state.audio.sfxEnabled)
        audioJson.put("masterVolume", state.audio.masterVolume.toDouble())
        root.put("audio", audioJson)

        // Cells
        val cellsArr = JSONArray()
        for (cell in state.cells) {
            val cObj = JSONObject()
            cObj.put("col", cell.col)
            cObj.put("row", cell.row)
            cObj.put("terrain", cell.terrain.name)
            cell.building?.let { b ->
                val bObj = JSONObject()
                bObj.put("instanceId", b.instanceId)
                bObj.put("itemId", b.itemId)
                bObj.put("col", b.col)
                bObj.put("row", b.row)
                bObj.put("rotation", b.rotation)
                bObj.put("readyCount", b.readyCount)
                bObj.put("sparklesTier", b.sparklesTier)
                if (b.activeCraftName != null) bObj.put("activeCraftName", b.activeCraftName)
                bObj.put("lastUpdatedMillis", b.lastUpdatedMillis)
                cObj.put("building", bObj)
            }
            cellsArr.put(cObj)
        }
        root.put("cells", cellsArr)

        // Deliveries
        val delArr = JSONArray()
        for (d in state.deliveries) {
            val dObj = JSONObject()
            dObj.put("id", d.id)
            dObj.put("carrier", d.carrier.name)
            dObj.put("destination", d.destination)
            dObj.put("requestedGood", d.requestedGood)
            dObj.put("quantity", d.quantity)
            dObj.put("rewardCoins", d.rewardCoins)
            dObj.put("rewardCharm", d.rewardCharm)
            dObj.put("deliveredCount", d.deliveredCount)
            delArr.put(dObj)
        }
        root.put("deliveries", delArr)

        return root.toString(2)
    }

    fun deserialize(jsonString: String): Result<TownWorldState> = runCatching {
        val root = JSONObject(jsonString)
        val width = root.optInt("gridWidth", 16).coerceIn(8, 24)
        val height = root.optInt("gridHeight", 16).coerceIn(8, 24)
        val townName = root.optString("townName", "Sunlit Hollow").ifBlank { "Sunlit Hollow" }
        val mode = runCatching { GameMode.valueOf(root.optString("mode", GameMode.SANDBOX.name)) }
            .getOrDefault(GameMode.SANDBOX)
        val weather = runCatching { WeatherType.valueOf(root.optString("weather", WeatherType.SUNNY.name)) }
            .getOrDefault(WeatherType.SUNNY)
        val relaxMode = root.optBoolean("relaxMode", false)
        val totalHarvested = root.optInt("totalHarvested", 0)
        val totalDelivered = root.optInt("totalDelivered", 0)
        val lastSaved = root.optLong("lastSavedAtMillis", System.currentTimeMillis())

        val econJson = root.optJSONObject("economy")
        val invMap = mutableMapOf<String, Int>()
        econJson?.optJSONObject("inventory")?.let { invObj ->
            val keys = invObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                invMap[key] = invObj.optInt(key, 0)
            }
        }
        val economy = EconomyState(
            coins = econJson?.optLong("coins", 5000L) ?: 5000L,
            wood = econJson?.optInt("wood", 250) ?: 250,
            brick = econJson?.optInt("brick", 200) ?: 200,
            glass = econJson?.optInt("glass", 150) ?: 150,
            inventory = invMap
        )

        val audioJson = root.optJSONObject("audio")
        val audio = AudioSettings(
            musicEnabled = audioJson?.optBoolean("musicEnabled", true) ?: true,
            ambientEnabled = audioJson?.optBoolean("ambientEnabled", true) ?: true,
            sfxEnabled = audioJson?.optBoolean("sfxEnabled", true) ?: true,
            masterVolume = (audioJson?.optDouble("masterVolume", 0.55) ?: 0.55).toFloat().coerceIn(0f, 1f)
        )

        val cellsArr = root.getJSONArray("cells")
        val cellMap = HashMap<Pair<Int, Int>, TileCell>(width * height)
        for (i in 0 until cellsArr.length()) {
            val cObj = cellsArr.getJSONObject(i)
            val col = cObj.getInt("col")
            val row = cObj.getInt("row")
            val terrain = runCatching { TileTerrain.valueOf(cObj.optString("terrain", TileTerrain.GRASS.name)) }
                .getOrDefault(TileTerrain.GRASS)
            val bObj = cObj.optJSONObject("building")
            val building = bObj?.let {
                PlacedBuilding(
                    instanceId = it.getString("instanceId"),
                    itemId = it.getString("itemId"),
                    col = it.optInt("col", col),
                    row = it.optInt("row", row),
                    rotation = it.optInt("rotation", 0),
                    readyCount = it.optInt("readyCount", 1),
                    activeCraftName = if (it.has("activeCraftName")) it.optString("activeCraftName") else null,
                    lastUpdatedMillis = it.optLong("lastUpdatedMillis", 0L),
                    sparklesTier = it.optInt("sparklesTier", 1)
                )
            }
            if (col in 0 until width && row in 0 until height) {
                cellMap[col to row] = TileCell(col = col, row = row, terrain = terrain, building = building)
            }
        }

        val cells = buildList {
            for (r in 0 until height) {
                for (c in 0 until width) {
                    add(cellMap[c to r] ?: TileCell(col = c, row = r))
                }
            }
        }

        val deliveries = mutableListOf<DeliveryOrder>()
        val delArr = root.optJSONArray("deliveries")
        if (delArr != null) {
            for (i in 0 until delArr.length()) {
                val dObj = delArr.getJSONObject(i)
                val carrier = runCatching {
                    CarrierType.valueOf(dObj.optString("carrier", CarrierType.TRAIN.name))
                }.getOrDefault(CarrierType.TRAIN)
                deliveries.add(
                    DeliveryOrder(
                        id = dObj.getString("id"),
                        carrier = carrier,
                        destination = dObj.getString("destination"),
                        requestedGood = dObj.getString("requestedGood"),
                        quantity = dObj.optInt("quantity", 2),
                        rewardCoins = dObj.optInt("rewardCoins", 100),
                        rewardCharm = dObj.optInt("rewardCharm", 20),
                        deliveredCount = dObj.optInt("deliveredCount", 0)
                    )
                )
            }
        }

        TownWorldState(
            townName = townName,
            gridWidth = width,
            gridHeight = height,
            cells = cells,
            mode = mode,
            weather = weather,
            relaxMode = relaxMode,
            scenicHideHud = false,
            economy = economy,
            deliveries = deliveries,
            audio = audio,
            totalHarvested = totalHarvested,
            totalDelivered = totalDelivered,
            lastSavedAtMillis = lastSaved
        )
    }
}
