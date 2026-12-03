package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.PeacefulAudioEngine
import com.example.data.TownDatabase
import com.example.data.TownRepository
import com.example.model.AudioSettings
import com.example.model.BuildingCategory
import com.example.model.CarrierType
import com.example.model.DeliveryOrder
import com.example.model.GameMode
import com.example.model.ItemDef
import com.example.model.MapTool
import com.example.model.PlacedBuilding
import com.example.model.StarterTownFactory
import com.example.model.TileTerrain
import com.example.model.TownCatalog
import com.example.model.TownWorldState
import com.example.model.WeatherType
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class TownSheet {
    CATALOG,
    DELIVERIES,
    WEATHER_AUDIO,
    SETTINGS_BACKUP
}

class TownViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: TownRepository =
        TownRepository(TownDatabase.getInstance(application).townDao())

    val audioEngine = PeacefulAudioEngine()

    private val _worldState = MutableStateFlow(StarterTownFactory.createStarterWorld())
    val worldState: StateFlow<TownWorldState> = _worldState.asStateFlow()

    private val _isLoaded = MutableStateFlow(false)
    val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

    private val _activeTool = MutableStateFlow(MapTool.BUILD)
    val activeTool: StateFlow<MapTool> = _activeTool.asStateFlow()

    private val _selectedCategory = MutableStateFlow(BuildingCategory.HOMES)
    val selectedCategory: StateFlow<BuildingCategory> = _selectedCategory.asStateFlow()

    private val _selectedCatalogItem = MutableStateFlow<ItemDef?>(null)
    val selectedCatalogItem: StateFlow<ItemDef?> = _selectedCatalogItem.asStateFlow()

    private val _movingFromTile = MutableStateFlow<Pair<Int, Int>?>(null)
    val movingFromTile: StateFlow<Pair<Int, Int>?> = _movingFromTile.asStateFlow()

    private val _inspectedTile = MutableStateFlow<Pair<Int, Int>?>(null)
    val inspectedTile: StateFlow<Pair<Int, Int>?> = _inspectedTile.asStateFlow()

    private val _activeSheet = MutableStateFlow<TownSheet?>(null)
    val activeSheet: StateFlow<TownSheet?> = _activeSheet.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private var saveDebounceJob: Job? = null
    private var toastJob: Job? = null
    private var lastPaintedTile: Pair<Int, Int>? = null

    init {
        viewModelScope.launch {
            val loaded = repository.loadOrCreateWorld()
            _worldState.value = loaded
            _isLoaded.value = true
            audioEngine.updateSettings(loaded.audio)
            audioEngine.start()
        }
    }

    fun onLifecycleResume() {
        audioEngine.start()
    }

    fun onLifecyclePause() {
        audioEngine.pause()
        saveImmediately()
    }

    override fun onCleared() {
        saveImmediately()
        audioEngine.release()
        super.onCleared()
    }

    fun saveImmediately() {
        if (!_isLoaded.value) return
        val snapshot = _worldState.value
        viewModelScope.launch {
            repository.saveWorld(snapshot)
        }
    }

    private fun scheduleAutoSave() {
        saveDebounceJob?.cancel()
        saveDebounceJob = viewModelScope.launch {
            delay(350L)
            repository.saveWorld(_worldState.value)
        }
    }

    private fun showStatus(msg: String) {
        _statusMessage.value = msg
        toastJob?.cancel()
        toastJob = viewModelScope.launch {
            delay(2400L)
            _statusMessage.value = null
        }
    }

    fun openSheet(sheet: TownSheet?) {
        _activeSheet.value = sheet
    }

    fun selectCategory(category: BuildingCategory) {
        _selectedCategory.value = category
    }

    fun selectCatalogItem(item: ItemDef?) {
        _selectedCatalogItem.value = item
        if (item != null) {
            _activeTool.value = MapTool.BUILD
            _movingFromTile.value = null
            _inspectedTile.value = null
        }
    }

    fun setTool(tool: MapTool) {
        _activeTool.value = tool
        _movingFromTile.value = null
        if (tool != MapTool.BUILD) {
            _selectedCatalogItem.value = null
            _inspectedTile.value = null
        }
    }

    fun clearSelection() {
        _selectedCatalogItem.value = null
        _movingFromTile.value = null
        _inspectedTile.value = null
        _activeTool.value = MapTool.BUILD
    }

    fun onTileTapped(col: Int, row: Int) {
        val current = _worldState.value
        val idx = row * current.gridWidth + col
        if (idx !in current.cells.indices) return

        when (_activeTool.value) {
            MapTool.ERASE -> eraseAt(col, row)
            MapTool.MOVE -> handleMoveTap(col, row)
            MapTool.BUILD -> {
                val item = _selectedCatalogItem.value
                if (item != null) {
                    placeItemAt(item, col, row)
                } else {
                    val cell = current.cells[idx]
                    if (cell.building != null) {
                        _inspectedTile.value = col to row
                    } else {
                        _inspectedTile.value = null
                    }
                }
            }
        }
    }

    fun onTileLongPressed(col: Int, row: Int) {
        val current = _worldState.value
        val idx = row * current.gridWidth + col
        val cell = current.cells.getOrNull(idx) ?: return
        val building = cell.building ?: return
        val def = TownCatalog.findById(building.itemId)
        _selectedCatalogItem.value = null
        _inspectedTile.value = null
        _activeTool.value = MapTool.MOVE
        _movingFromTile.value = col to row
        showStatus("Moving ${def?.name ?: "Building"} — tap destination tile")
    }

    fun onPaintDragTile(col: Int, row: Int) {
        if (lastPaintedTile == col to row) return
        lastPaintedTile = col to row

        when (_activeTool.value) {
            MapTool.ERASE -> eraseAt(col, row)
            MapTool.BUILD -> {
                val item = _selectedCatalogItem.value ?: return
                if (item.terrainPaint != null) {
                    placeItemAt(item, col, row)
                }
            }
            MapTool.MOVE -> Unit
        }
    }

    fun dropCatalogItemAt(item: ItemDef, col: Int, row: Int) {
        _selectedCatalogItem.value = item
        _activeTool.value = MapTool.BUILD
        placeItemAt(item, col, row)
    }

    private fun handleMoveTap(col: Int, row: Int) {
        val current = _worldState.value
        val source = _movingFromTile.value
        val destIdx = row * current.gridWidth + col
        if (destIdx !in current.cells.indices) return

        if (source == null) {
            val b = current.cells[destIdx].building
            if (b != null) {
                val def = TownCatalog.findById(b.itemId)
                _movingFromTile.value = col to row
                showStatus("Picked up ${def?.name ?: "item"} — tap new tile")
            } else {
                showStatus("Tap any building to move it")
            }
            return
        }

        if (source == col to row) {
            _movingFromTile.value = null
            return
        }

        val srcIdx = source.second * current.gridWidth + source.first
        val srcCell = current.cells[srcIdx]
        val srcBuilding = srcCell.building ?: run {
            _movingFromTile.value = null
            return
        }
        val destCell = current.cells[destIdx]
        val updatedCells = current.cells.toMutableList()

        // Swap or place cleanly
        val destBuilding = destCell.building?.copy(col = source.first, row = source.second)
        val movedBuilding = srcBuilding.copy(col = col, row = row)

        val newDestTerrain = if (destCell.terrain == TileTerrain.RIVER) TileTerrain.GRASS else destCell.terrain
        updatedCells[srcIdx] = srcCell.copy(building = destBuilding)
        updatedCells[destIdx] = destCell.copy(terrain = newDestTerrain, building = movedBuilding)

        _worldState.value = current.copy(cells = updatedCells)
        _movingFromTile.value = null
        audioEngine.playPlaceChime()
        showStatus("Relocated smoothly!")
        scheduleAutoSave()
    }

    private fun eraseAt(col: Int, row: Int) {
        val current = _worldState.value
        val idx = row * current.gridWidth + col
        val cell = current.cells.getOrNull(idx) ?: return
        if (cell.building == null && cell.terrain == TileTerrain.GRASS) return

        val updatedCells = current.cells.toMutableList()
        updatedCells[idx] = if (cell.building != null) {
            cell.copy(building = null)
        } else {
            cell.copy(terrain = TileTerrain.GRASS)
        }
        _worldState.value = current.copy(cells = updatedCells)
        if (_inspectedTile.value == col to row) _inspectedTile.value = null
        audioEngine.playEraseSoft()
        scheduleAutoSave()
    }

    private fun placeItemAt(item: ItemDef, col: Int, row: Int) {
        val current = _worldState.value
        val idx = row * current.gridWidth + col
        val cell = current.cells.getOrNull(idx) ?: return

        // Economy check only in Cozy Economy mode
        if (current.mode == GameMode.ECONOMY && current.economy.coins < item.economyCostCoins) {
            showStatus("Need ${item.economyCostCoins} coins — harvest goods or switch to Sandbox!")
            return
        }

        val updatedCells = current.cells.toMutableList()
        if (item.terrainPaint != null) {
            val clearBuilding = if (item.terrainPaint == TileTerrain.RIVER || item.terrainPaint == TileTerrain.ROAD) {
                null
            } else {
                cell.building
            }
            updatedCells[idx] = cell.copy(terrain = item.terrainPaint, building = clearBuilding)
        } else {
            val safeTerrain = when {
                item.id == "civic_harbor" -> cell.terrain
                cell.terrain == TileTerrain.RIVER || cell.terrain == TileTerrain.RAILWAY -> TileTerrain.GRASS
                else -> cell.terrain
            }
            val newBuilding = PlacedBuilding(
                instanceId = UUID.randomUUID().toString(),
                itemId = item.id,
                col = col,
                row = row,
                readyCount = if (item.producesGood != null) 2 else 0,
                lastUpdatedMillis = System.currentTimeMillis()
            )
            updatedCells[idx] = cell.copy(terrain = safeTerrain, building = newBuilding)
        }

        val nextEconomy = if (current.mode == GameMode.ECONOMY) {
            current.economy.copy(coins = (current.economy.coins - item.economyCostCoins).coerceAtLeast(0L))
        } else {
            current.economy
        }

        _worldState.value = current.copy(
            cells = updatedCells,
            economy = nextEconomy
        )
        audioEngine.playPlaceChime()
        if (item.terrainPaint == null) {
            showStatus("Built ${item.name} instantly!")
        }
        scheduleAutoSave()
    }

    fun instantHarvestOrProduce(col: Int, row: Int) {
        val current = _worldState.value
        val idx = row * current.gridWidth + col
        val cell = current.cells.getOrNull(idx) ?: return
        val building = cell.building ?: return
        val def = TownCatalog.findById(building.itemId) ?: return
        val good = def.producesGood ?: return

        val amount = def.producesAmount
        val updatedInv = current.economy.inventory.toMutableMap()
        updatedInv[good] = (updatedInv[good] ?: 0) + amount

        val nextCoins = if (current.mode == GameMode.ECONOMY) {
            current.economy.coins + def.economySellCoins
        } else {
            current.economy.coins
        }

        // Instantly restock so player can produce endlessly without waiting!
        val updatedCells = current.cells.toMutableList()
        updatedCells[idx] = cell.copy(
            building = building.copy(
                readyCount = 2,
                lastUpdatedMillis = System.currentTimeMillis()
            )
        )

        _worldState.value = current.copy(
            cells = updatedCells,
            economy = current.economy.copy(
                coins = nextCoins,
                wood = current.economy.wood + 2,
                brick = current.economy.brick + 1,
                inventory = updatedInv
            ),
            totalHarvested = current.totalHarvested + amount
        )
        audioEngine.playHarvestChime()
        val coinText = if (current.mode == GameMode.ECONOMY) " (+${def.economySellCoins} coins)" else ""
        showStatus("Collected +$amount $good$coinText!")
        scheduleAutoSave()
    }

    fun beautifyBuilding(col: Int, row: Int) {
        val current = _worldState.value
        val idx = row * current.gridWidth + col
        val cell = current.cells.getOrNull(idx) ?: return
        val b = cell.building ?: return
        val nextTier = ((b.sparklesTier) % 3) + 1
        val updatedCells = current.cells.toMutableList()
        updatedCells[idx] = cell.copy(building = b.copy(sparklesTier = nextTier))
        _worldState.value = current.copy(cells = updatedCells)
        audioEngine.playCompleteFanfare()
        showStatus("Town Charm boosted! (Tier $nextTier)")
        scheduleAutoSave()
    }

    fun instantCompleteAll() {
        val current = _worldState.value
        var harvestedItems = 0
        var earnedCoins = 0L
        val updatedInv = current.economy.inventory.toMutableMap()

        val updatedCells = current.cells.map { cell ->
            val b = cell.building ?: return@map cell
            val def = TownCatalog.findById(b.itemId) ?: return@map cell
            val good = def.producesGood ?: return@map cell
            updatedInv[good] = (updatedInv[good] ?: 0) + def.producesAmount
            harvestedItems += def.producesAmount
            earnedCoins += def.economySellCoins
            cell.copy(building = b.copy(readyCount = 2, lastUpdatedMillis = System.currentTimeMillis()))
        }

        _worldState.value = current.copy(
            cells = updatedCells,
            economy = current.economy.copy(
                coins = if (current.mode == GameMode.ECONOMY) current.economy.coins + earnedCoins else current.economy.coins,
                inventory = updatedInv
            ),
            totalHarvested = current.totalHarvested + harvestedItems
        )
        audioEngine.playCompleteFanfare()
        showStatus(
            if (harvestedItems > 0) "Instant Complete! Collected $harvestedItems goods across town!"
            else "All town processes ready!"
        )
        scheduleAutoSave()
    }

    fun fulfillDeliveryInstant(orderId: String) {
        val current = _worldState.value
        val order = current.deliveries.find { it.id == orderId } ?: return
        val updatedInv = current.economy.inventory.toMutableMap()

        if (current.mode == GameMode.ECONOMY) {
            val available = updatedInv[order.requestedGood] ?: 0
            if (available >= order.quantity) {
                updatedInv[order.requestedGood] = available - order.quantity
            }
        }

        val destinations = listOf(
            "Clover Valley", "Harbor Bay", "Meadow Market", "Pinecrest Ridge", "Willow Creek", "Sunburst Cove"
        )
        val goodsPool = listOf("Warm Bread", "Fresh Milk", "Wheat", "Strawberries", "Artisan Cheese", "Wool", "Berry Jam")
        val nextDest = destinations.filter { it != order.destination }.random()
        val nextGood = goodsPool.random()

        val nextDeliveries = current.deliveries.map {
            if (it.id == orderId) {
                it.copy(
                    destination = nextDest,
                    requestedGood = nextGood,
                    quantity = (2..4).random(),
                    rewardCoins = (90..160).random(),
                    rewardCharm = (20..40).random(),
                    deliveredCount = it.deliveredCount + 1
                )
            } else {
                it
            }
        }

        val nextCoins = if (current.mode == GameMode.ECONOMY) {
            current.economy.coins + order.rewardCoins
        } else {
            current.economy.coins
        }

        _worldState.value = current.copy(
            deliveries = nextDeliveries,
            economy = current.economy.copy(
                coins = nextCoins,
                wood = current.economy.wood + 5,
                brick = current.economy.brick + 4,
                glass = current.economy.glass + 3,
                inventory = updatedInv
            ),
            totalDelivered = current.totalDelivered + 1
        )
        audioEngine.playCompleteFanfare()
        showStatus("${order.carrier.badge} Instant delivery to ${order.destination} complete!")
        scheduleAutoSave()
    }

    fun setGameMode(mode: GameMode) {
        _worldState.update { it.copy(mode = mode) }
        showStatus("Switched to ${mode.label}")
        scheduleAutoSave()
    }

    fun setWeather(weather: WeatherType) {
        _worldState.update { it.copy(weather = weather) }
        showStatus("Weather: ${weather.label}")
        scheduleAutoSave()
    }

    fun toggleRelaxMode() {
        val next = !_worldState.value.relaxMode
        _worldState.update { state ->
            val audio = if (next && !state.audio.musicEnabled && !state.audio.ambientEnabled) {
                state.audio.copy(musicEnabled = true, ambientEnabled = true)
            } else {
                state.audio
            }
            state.copy(relaxMode = next, audio = audio)
        }
        audioEngine.updateSettings(_worldState.value.audio)
        showStatus(if (next) "Relax Mode active — breathe & enjoy your town" else "Relax Mode paused")
        scheduleAutoSave()
    }

    fun setScenicHideHud(hidden: Boolean) {
        _worldState.update { it.copy(scenicHideHud = hidden) }
    }

    fun renameTown(newName: String) {
        val clean = newName.trim().take(28)
        if (clean.isEmpty()) return
        _worldState.update { it.copy(townName = clean) }
        showStatus("Town renamed to $clean")
        scheduleAutoSave()
    }

    fun updateAudioSettings(transform: (AudioSettings) -> AudioSettings) {
        _worldState.update { state ->
            val updated = transform(state.audio)
            audioEngine.updateSettings(updated)
            state.copy(audio = updated)
        }
        scheduleAutoSave()
    }

    fun resetWorld(blankCanvas: Boolean) {
        val currentAudio = _worldState.value.audio
        val fresh = if (blankCanvas) {
            StarterTownFactory.createBlankMeadow().copy(audio = currentAudio)
        } else {
            StarterTownFactory.createStarterWorld().copy(audio = currentAudio)
        }
        _worldState.value = fresh
        _selectedCatalogItem.value = null
        _movingFromTile.value = null
        _inspectedTile.value = null
        _activeTool.value = MapTool.BUILD
        _activeSheet.value = null
        audioEngine.playCompleteFanfare()
        showStatus(if (blankCanvas) "Blank meadow ready to build!" else "Starter town restored!")
        saveImmediately()
    }

    suspend fun exportBackupJson(): String = repository.exportBackupJson(_worldState.value)

    fun importBackupJson(json: String) {
        viewModelScope.launch {
            val result = repository.importBackupJson(json)
            result.onSuccess { imported ->
                _worldState.value = imported
                audioEngine.updateSettings(imported.audio)
                _selectedCatalogItem.value = null
                _movingFromTile.value = null
                _inspectedTile.value = null
                _activeSheet.value = null
                audioEngine.playCompleteFanfare()
                showStatus("Backup restored: ${imported.townName}!")
            }.onFailure {
                showStatus("Could not import backup — invalid JSON format.")
            }
        }
    }
}
