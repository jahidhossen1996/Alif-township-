package com.example.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.GameMode
import com.example.model.ItemDef
import com.example.model.MapTool
import com.example.model.TownCatalog
import com.example.viewmodel.TownSheet
import com.example.viewmodel.TownViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun TownScreen(viewModel: TownViewModel) {
    val world by viewModel.worldState.collectAsStateWithLifecycle()
    val isLoaded by viewModel.isLoaded.collectAsStateWithLifecycle()
    val activeTool by viewModel.activeTool.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val selectedCatalogItem by viewModel.selectedCatalogItem.collectAsStateWithLifecycle()
    val movingFromTile by viewModel.movingFromTile.collectAsStateWithLifecycle()
    val inspectedTile by viewModel.inspectedTile.collectAsStateWithLifecycle()
    val activeSheet by viewModel.activeSheet.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var mapTransform by remember { mutableStateOf(MapTransform()) }
    var draggingItem by remember { mutableStateOf<ItemDef?>(null) }
    var dragScreenOffset by remember { mutableStateOf<Offset?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showPasteJsonDialog by remember { mutableStateOf(false) }

    // SAF Export & Import Launchers (zero broad storage permissions required)
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = viewModel.exportBackupJson()
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        }
                    }.isSuccess
                }
                Toast.makeText(
                    context,
                    if (ok) "Backup exported successfully!" else "Could not write backup file.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()
                }
                if (json != null) {
                    viewModel.importBackupJson(json)
                } else {
                    Toast.makeText(context, "Could not read backup file.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // Back button closes sheets, scenic view, or active tool selection cleanly
    BackHandler(
        enabled = activeSheet != null ||
            world.scenicHideHud ||
            inspectedTile != null ||
            selectedCatalogItem != null ||
            activeTool != MapTool.BUILD
    ) {
        when {
            activeSheet != null -> viewModel.openSheet(null)
            world.scenicHideHud -> viewModel.setScenicHideHud(false)
            else -> viewModel.clearSelection()
        }
    }

    if (!isLoaded) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val isSandbox = world.mode == GameMode.SANDBOX

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Full-Screen Interactive Living Town Map
        TownCanvasView(
            world = world,
            activeTool = activeTool,
            selectedCatalogItem = selectedCatalogItem,
            movingFromTile = movingFromTile,
            inspectedTile = inspectedTile,
            dragDropScreenOffset = dragScreenOffset,
            onTileTapped = viewModel::onTileTapped,
            onTileLongPressed = viewModel::onTileLongPressed,
            onPaintDragTile = viewModel::onPaintDragTile,
            onTransformChanged = { mapTransform = it },
            modifier = Modifier.fillMaxSize()
        )

        // 2. Top Resource & Controls HUD (hidden in Scenic View)
        AnimatedVisibility(
            visible = !world.scenicHideHud,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            TopTownHud(
                world = world,
                statusMessage = statusMessage,
                onOpenSheet = viewModel::openSheet,
                onToggleRelaxMode = viewModel::toggleRelaxMode,
                onToggleScenicHideHud = { viewModel.setScenicHideHud(true) }
            )
        }

        // 3. Scenic View Restore Pill
        AnimatedVisibility(
            visible = world.scenicHideHud,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopEnd)
        ) {
            ScenicRestoreOverlay(onRestoreHud = { viewModel.setScenicHideHud(false) })
        }

        // 4. Bottom Dock & Building Inspector (hidden in Scenic View)
        AnimatedVisibility(
            visible = !world.scenicHideHud,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                val inspectedCell = inspectedTile?.let { (c, r) ->
                    world.cells.getOrNull(r * world.gridWidth + c)
                }
                val inspectedBuilding = inspectedCell?.building
                val inspectedDef = inspectedBuilding?.let { TownCatalog.findById(it.itemId) }

                if (inspectedBuilding != null && inspectedDef != null) {
                    BuildingInspectorCard(
                        building = inspectedBuilding,
                        def = inspectedDef,
                        isSandbox = isSandbox,
                        onInstantProduce = {
                            viewModel.instantHarvestOrProduce(inspectedBuilding.col, inspectedBuilding.row)
                        },
                        onBeautify = {
                            viewModel.beautifyBuilding(inspectedBuilding.col, inspectedBuilding.row)
                        },
                        onMove = {
                            viewModel.onTileLongPressed(inspectedBuilding.col, inspectedBuilding.row)
                        },
                        onErase = {
                            viewModel.setTool(MapTool.ERASE)
                            viewModel.onTileTapped(inspectedBuilding.col, inspectedBuilding.row)
                            viewModel.setTool(MapTool.BUILD)
                        },
                        onClose = { viewModel.clearSelection() },
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }

                BottomBuildDock(
                    activeTool = activeTool,
                    selectedCategory = selectedCategory,
                    selectedItem = selectedCatalogItem,
                    movingFromTile = movingFromTile,
                    isSandbox = isSandbox,
                    onSelectCategory = viewModel::selectCategory,
                    onSelectItem = viewModel::selectCatalogItem,
                    onSetTool = viewModel::setTool,
                    onOpenCatalog = { viewModel.openSheet(TownSheet.CATALOG) },
                    onOpenDeliveries = { viewModel.openSheet(TownSheet.DELIVERIES) },
                    onInstantCompleteAll = viewModel::instantCompleteAll,
                    onDragStart = { item, offset ->
                        draggingItem = item
                        dragScreenOffset = offset
                    },
                    onDragMove = { offset ->
                        dragScreenOffset = offset
                    },
                    onDragEnd = {
                        val item = draggingItem
                        val dropPos = dragScreenOffset
                        if (item != null && dropPos != null) {
                            mapTransform.screenToTile(dropPos, world.gridWidth, world.gridHeight)
                                ?.let { (c, r) ->
                                    viewModel.dropCatalogItemAt(item, c, r)
                                }
                        }
                        draggingItem = null
                        dragScreenOffset = null
                    }
                )
            }
        }

        // 5. Floating Drag-and-Drop Ghost Preview
        val activeDragItem = draggingItem
        val activeDragPos = dragScreenOffset
        if (activeDragItem != null && activeDragPos != null) {
            FloatingDragGhost(item = activeDragItem, screenOffset = activeDragPos)
        }
    }

    // 6. Modal Bottom Sheets & Confirmation Dialogs
    when (activeSheet) {
        TownSheet.CATALOG -> FullCatalogSheet(
            selectedCategory = selectedCategory,
            isSandbox = isSandbox,
            onSelectCategory = viewModel::selectCategory,
            onPickItem = { viewModel.selectCatalogItem(it) },
            onDismiss = { viewModel.openSheet(null) }
        )

        TownSheet.DELIVERIES -> DeliveriesSheet(
            world = world,
            onInstantDeliver = viewModel::fulfillDeliveryInstant,
            onInstantCompleteAll = viewModel::instantCompleteAll,
            onDismiss = { viewModel.openSheet(null) }
        )

        TownSheet.WEATHER_AUDIO -> WeatherAndAudioSheet(
            world = world,
            onSelectWeather = viewModel::setWeather,
            onToggleRelaxMode = viewModel::toggleRelaxMode,
            onEnableScenicView = { viewModel.setScenicHideHud(true) },
            onUpdateAudio = viewModel::updateAudioSettings,
            onDismiss = { viewModel.openSheet(null) }
        )

        TownSheet.SETTINGS_BACKUP -> SettingsAndBackupSheet(
            world = world,
            onRenameTown = viewModel::renameTown,
            onSelectMode = viewModel::setGameMode,
            onExportToFile = {
                val safeName = world.townName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
                exportLauncher.launch("${safeName.ifBlank { "township" }}_backup.json")
            },
            onImportFromFile = {
                importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            onCopyBackupJson = {
                scope.launch {
                    val json = viewModel.exportBackupJson()
                    clipboard.setText(AnnotatedString(json))
                    Toast.makeText(context, "Backup JSON copied to clipboard!", Toast.LENGTH_SHORT).show()
                }
            },
            onOpenPasteImportDialog = { showPasteJsonDialog = true },
            onOpenResetDialog = { showResetDialog = true },
            onDismiss = { viewModel.openSheet(null) }
        )

        null -> Unit
    }

    if (showResetDialog) {
        ResetWorldConfirmationDialog(
            onResetStarterTown = {
                showResetDialog = false
                viewModel.resetWorld(blankCanvas = false)
            },
            onResetBlankMeadow = {
                showResetDialog = false
                viewModel.resetWorld(blankCanvas = true)
            },
            onDismiss = { showResetDialog = false }
        )
    }

    if (showPasteJsonDialog) {
        PasteBackupJsonDialog(
            onImportJson = viewModel::importBackupJson,
            onDismiss = { showPasteJsonDialog = false }
        )
    }
}
