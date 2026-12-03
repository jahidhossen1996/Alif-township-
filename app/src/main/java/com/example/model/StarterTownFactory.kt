package com.example.model

import java.util.UUID

object StarterTownFactory {

    fun createStarterWorld(townName: String = "Sunlit Hollow"): TownWorldState {
        val width = 16
        val height = 16
        val grid = Array(height) { row ->
            Array(width) { col ->
                TileCell(col = col, row = row, terrain = TileTerrain.GRASS)
            }
        }

        // Scenic Railway across row 1
        for (c in 0 until width) {
            grid[1][c] = grid[1][c].copy(terrain = TileTerrain.RAILWAY)
        }

        // Winding River & Lake across rows 11-13
        val riverCoords = listOf(
            0 to 12, 1 to 12, 2 to 12, 3 to 12, 4 to 11, 5 to 11,
            6 to 11, 7 to 12, 8 to 12, 9 to 12, 10 to 12, 11 to 11,
            12 to 11, 13 to 11, 14 to 12, 15 to 12,
            // Sparkling Lake bulge
            7 to 13, 8 to 13, 9 to 13, 10 to 13
        )
        for ((c, r) in riverCoords) {
            grid[r][c] = grid[r][c].copy(terrain = TileTerrain.RIVER)
        }

        // Road network
        val roadCols = listOf(3, 10)
        for (r in 3..14) {
            for (c in roadCols) {
                grid[r][c] = grid[r][c].copy(terrain = TileTerrain.ROAD)
            }
        }
        for (c in 2..13) {
            grid[5][c] = grid[5][c].copy(terrain = TileTerrain.ROAD)
            grid[9][c] = grid[9][c].copy(terrain = TileTerrain.ROAD)
        }

        // Bridges over river along road cols
        grid[12][3] = grid[12][3].copy(terrain = TileTerrain.BRIDGE)
        grid[12][10] = grid[12][10].copy(terrain = TileTerrain.BRIDGE)

        // Central Cobble Plaza
        for (r in 6..7) {
            for (c in 6..7) {
                grid[r][c] = grid[r][c].copy(terrain = TileTerrain.PLAZA)
            }
        }

        fun place(col: Int, row: Int, itemId: String) {
            grid[row][col] = grid[row][col].copy(
                building = PlacedBuilding(
                    instanceId = UUID.randomUUID().toString(),
                    itemId = itemId,
                    col = col,
                    row = row,
                    readyCount = 2
                )
            )
        }

        // Train station & Harbor
        place(6, 2, "civic_train_station")
        place(6, 10, "civic_harbor")

        // Town Center
        place(6, 6, "civic_townhall")
        place(7, 6, "park_fountain")
        place(7, 7, "civic_cafe")
        place(6, 7, "park_sakura")

        // Cozy Neighborhood
        place(2, 4, "cottage")
        place(4, 4, "townhouse")
        place(5, 4, "lakeside_villa")
        place(2, 6, "cottage")
        place(11, 6, "sky_loft")
        place(12, 6, "windmill_manor")

        // Farms, Animals & Factories
        place(1, 7, "crop_wheat")
        place(2, 7, "crop_strawberry")
        place(1, 8, "crop_sunflower")
        place(2, 8, "animal_cows")
        place(4, 8, "animal_sheep")
        place(5, 8, "factory_bakery")
        place(8, 8, "factory_creamery")
        place(11, 8, "animal_ducks")

        // Parks & Landmarks
        place(12, 4, "decor_ferris")
        place(13, 4, "park_central")
        place(11, 4, "park_sakura")
        place(13, 7, "decor_balloon")
        place(4, 10, "park_zen")
        place(12, 10, "park_woods")
        place(4, 14, "cottage")
        place(5, 14, "animal_chickens")

        val flatCells = grid.flatten()

        return TownWorldState(
            townName = townName,
            gridWidth = width,
            gridHeight = height,
            cells = flatCells,
            mode = GameMode.SANDBOX,
            weather = WeatherType.SUNNY,
            relaxMode = false,
            scenicHideHud = false,
            economy = EconomyState(),
            deliveries = defaultDeliveries(),
            audio = AudioSettings(),
            totalHarvested = 0,
            totalDelivered = 0
        )
    }

    fun createBlankMeadow(townName: String = "Emerald Meadow"): TownWorldState {
        val width = 16
        val height = 16
        val cells = buildList {
            for (r in 0 until height) {
                for (c in 0 until width) {
                    val terrain = when {
                        r == 1 -> TileTerrain.RAILWAY
                        r == 12 && c in 0..15 -> TileTerrain.RIVER
                        else -> TileTerrain.GRASS
                    }
                    add(TileCell(col = c, row = r, terrain = terrain))
                }
            }
        }
        return TownWorldState(
            townName = townName,
            gridWidth = width,
            gridHeight = height,
            cells = cells,
            mode = GameMode.SANDBOX,
            weather = WeatherType.SUNNY,
            relaxMode = false,
            scenicHideHud = false,
            economy = EconomyState(),
            deliveries = defaultDeliveries(),
            audio = AudioSettings()
        )
    }

    fun defaultDeliveries(): List<DeliveryOrder> = listOf(
        DeliveryOrder(
            id = "order_train",
            carrier = CarrierType.TRAIN,
            destination = "Clover Valley",
            requestedGood = "Warm Bread",
            quantity = 2,
            rewardCoins = 120,
            rewardCharm = 25
        ),
        DeliveryOrder(
            id = "order_ship",
            carrier = CarrierType.SHIP,
            destination = "Harbor Bay",
            requestedGood = "Fresh Milk",
            quantity = 2,
            rewardCoins = 140,
            rewardCharm = 30
        ),
        DeliveryOrder(
            id = "order_truck",
            carrier = CarrierType.TRUCK,
            destination = "Meadow Market",
            requestedGood = "Wheat",
            quantity = 3,
            rewardCoins = 95,
            rewardCharm = 20
        )
    )
}
