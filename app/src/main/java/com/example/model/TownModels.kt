package com.example.model

enum class GameMode(val label: String, val subtitle: String) {
    SANDBOX(
        label = "Unlimited Sandbox",
        subtitle = "Unlimited coins & materials, instant everything, pure creative freedom."
    ),
    ECONOMY(
        label = "Cozy Economy",
        subtitle = "Track earned coins, harvests & materials with zero deadlines or penalties."
    )
}

enum class WeatherType(val label: String, val badge: String) {
    SUNNY("Sunny Breeze", "☀"),
    RAIN("Gentle Rain", "🌧"),
    CHERRY_BLOSSOM("Sakura Petals", "🌸"),
    TWILIGHT_FIREFLIES("Twilight Fireflies", "✨"),
    SNOW("Cozy Snowfall", "❄"),
    AUTUMN_LEAVES("Autumn Drift", "🍂")
}

enum class TileTerrain {
    GRASS,
    ROAD,
    RIVER,
    BRIDGE,
    RAILWAY,
    PLAZA
}

enum class BuildingCategory(val label: String, val badge: String) {
    HOMES("Homes", "🏡"),
    CROPS("Crops", "🌾"),
    ANIMALS("Animals", "🐄"),
    FACTORIES("Factories", "🏭"),
    CIVIC("Town & Transit", "🏛"),
    PARKS("Parks & Nature", "🌳"),
    WATER_ROADS("Roads & Water", "🛤"),
    DECORATIONS("Decorations", "🎡")
}

enum class VisualShape {
    COTTAGE,
    VILLA,
    MANOR,
    WINDMILL,
    CROP_FIELD,
    ANIMAL_PEN,
    FACTORY,
    CIVIC_HALL,
    TRAIN_STATION,
    HARBOR_PIER,
    PARK_TREES,
    FOUNTAIN,
    DECOR_MONUMENT,
    TERRAIN_BRUSH
}

data class ItemDef(
    val id: String,
    val name: String,
    val category: BuildingCategory,
    val badge: String,
    val description: String,
    val shape: VisualShape,
    val primaryColor: Long,
    val accentColor: Long,
    val roofColor: Long,
    val producesGood: String? = null,
    val producesAmount: Int = 2,
    val economyCostCoins: Int = 50,
    val economySellCoins: Int = 35,
    val populationBonus: Int = 0,
    val charmBonus: Int = 10,
    val terrainPaint: TileTerrain? = null,
    val isWaterOnly: Boolean = false
)

data class PlacedBuilding(
    val instanceId: String,
    val itemId: String,
    val col: Int,
    val row: Int,
    val rotation: Int = 0,
    val readyCount: Int = 1,
    val activeCraftName: String? = null,
    val lastUpdatedMillis: Long = 0L,
    val sparklesTier: Int = 1
)

data class TileCell(
    val col: Int,
    val row: Int,
    val terrain: TileTerrain = TileTerrain.GRASS,
    val building: PlacedBuilding? = null
)

enum class CarrierType(val label: String, val badge: String) {
    TRAIN("Express Train", "🚂"),
    SHIP("Riverboat", "🚢"),
    TRUCK("Town Courier", "🚚")
}

data class DeliveryOrder(
    val id: String,
    val carrier: CarrierType,
    val destination: String,
    val requestedGood: String,
    val quantity: Int,
    val rewardCoins: Int,
    val rewardCharm: Int,
    val deliveredCount: Int = 0
)

data class EconomyState(
    val coins: Long = 5000L,
    val wood: Int = 250,
    val brick: Int = 200,
    val glass: Int = 150,
    val inventory: Map<String, Int> = mapOf(
        "Wheat" to 12,
        "Fresh Milk" to 8,
        "Warm Bread" to 6,
        "Wool" to 6
    )
)

data class AudioSettings(
    val musicEnabled: Boolean = true,
    val ambientEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    val masterVolume: Float = 0.55f
)

enum class MapTool {
    BUILD,
    MOVE,
    ERASE
}

data class TownWorldState(
    val townName: String = "Sunlit Hollow",
    val gridWidth: Int = 16,
    val gridHeight: Int = 16,
    val cells: List<TileCell> = emptyList(),
    val mode: GameMode = GameMode.SANDBOX,
    val weather: WeatherType = WeatherType.SUNNY,
    val relaxMode: Boolean = false,
    val scenicHideHud: Boolean = false,
    val economy: EconomyState = EconomyState(),
    val deliveries: List<DeliveryOrder> = emptyList(),
    val audio: AudioSettings = AudioSettings(),
    val totalHarvested: Int = 0,
    val totalDelivered: Int = 0,
    val lastSavedAtMillis: Long = System.currentTimeMillis()
) {
    val population: Int
        get() = cells.sumOf { cell ->
            val def = cell.building?.let { TownCatalog.findById(it.itemId) }
            def?.populationBonus ?: 0
        }

    val townCharm: Int
        get() = cells.sumOf { cell ->
            val buildingCharm = cell.building?.let { b ->
                val def = TownCatalog.findById(b.itemId)
                (def?.charmBonus ?: 0) + (b.sparklesTier - 1) * 5
            } ?: 0
            val terrainCharm = when (cell.terrain) {
                TileTerrain.RIVER, TileTerrain.BRIDGE -> 3
                TileTerrain.PLAZA -> 4
                else -> 0
            }
            buildingCharm + terrainCharm
        } + totalDelivered * 15
}
