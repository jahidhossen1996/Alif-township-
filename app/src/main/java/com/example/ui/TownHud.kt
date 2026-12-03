package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DirectionsBoat
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.model.BuildingCategory
import com.example.model.GameMode
import com.example.model.ItemDef
import com.example.model.MapTool
import com.example.model.PlacedBuilding
import com.example.model.TownCatalog
import com.example.model.TownWorldState
import com.example.viewmodel.TownSheet
import kotlin.math.roundToInt

@Composable
fun TopTownHud(
    world: TownWorldState,
    statusMessage: String?,
    onOpenSheet: (TownSheet) -> Unit,
    onToggleRelaxMode: () -> Unit,
    onToggleScenicHideHud: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Town Title & Mode Pill
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                tonalElevation = 4.dp,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .clickable { onOpenSheet(TownSheet.SETTINGS_BACKUP) }
                    .testTag("town_header_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = world.townName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (world.mode == GameMode.SANDBOX) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.tertiaryContainer
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            if (world.mode == GameMode.SANDBOX) {
                                Icon(
                                    imageVector = Icons.Filled.AllInclusive,
                                    contentDescription = "Unlimited Sandbox",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Text(
                                text = if (world.mode == GameMode.SANDBOX) "Sandbox" else "Economy",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (world.mode == GameMode.SANDBOX) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Right: Quick Weather/Audio, Relax, Scenic Hide, Settings
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                tonalElevation = 4.dp,
                shadowElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onToggleRelaxMode,
                        modifier = Modifier.testTag("relax_mode_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Spa,
                            contentDescription = "Toggle Relax Mode",
                            tint = if (world.relaxMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { onOpenSheet(TownSheet.WEATHER_AUDIO) },
                        modifier = Modifier.testTag("weather_audio_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WbSunny,
                            contentDescription = "Weather & Peaceful Audio",
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    IconButton(
                        onClick = onToggleScenicHideHud,
                        modifier = Modifier.testTag("scenic_hide_hud_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VisibilityOff,
                            contentDescription = "Scenic View (Hide HUD)",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { onOpenSheet(TownSheet.SETTINGS_BACKUP) },
                        modifier = Modifier.testTag("settings_backup_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "World Settings & Backup",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Second Row: Unlimited Resources / Economy Counters + Weather Pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val isSandbox = world.mode == GameMode.SANDBOX
            StatChip(
                badge = "🪙",
                label = if (isSandbox) "∞ Coins" else "${world.economy.coins} Coins",
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
            )
            StatChip(
                badge = "🪵",
                label = if (isSandbox) "∞ Materials" else "${world.economy.wood}W · ${world.economy.brick}B",
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
            )
            StatChip(
                badge = "👥",
                label = "${world.population} Citizens",
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
            )
            StatChip(
                badge = "✨",
                label = "${world.townCharm} Charm",
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
            )
            StatChip(
                badge = world.weather.badge,
                label = world.weather.label,
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                onClick = { onOpenSheet(TownSheet.WEATHER_AUDIO) }
            )
        }

        // Floating Gentle Feedback Toast
        AnimatedVisibility(
            visible = statusMessage != null,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 }
        ) {
            statusMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shadowElevation = 4.dp,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatChip(
    badge: String,
    label: String,
    containerColor: Color,
    onClick: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        tonalElevation = 2.dp,
        shadowElevation = 2.dp,
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(text = badge, style = MaterialTheme.typography.labelLarge)
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun ScenicRestoreOverlay(
    onRestoreHud: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .statusBarsPadding()
            .padding(16.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
            shadowElevation = 6.dp,
            modifier = Modifier
                .clickable(onClick = onRestoreHud)
                .testTag("restore_hud_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Visibility,
                    contentDescription = "Show Controls",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Show Controls",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun BuildingInspectorCard(
    building: PlacedBuilding,
    def: ItemDef,
    isSandbox: Boolean,
    onInstantProduce: () -> Unit,
    onBeautify: () -> Unit,
    onMove: () -> Unit,
    onErase: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .testTag("building_inspector_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(text = def.badge, style = MaterialTheme.typography.headlineSmall)
                    Column {
                        Text(text = def.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = def.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = "Close Inspector")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (def.producesGood != null) {
                    Button(
                        onClick = onInstantProduce,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("instant_harvest_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (isSandbox) "Instant ${def.producesGood}" else "Collect +${def.producesAmount}",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    FilledTonalButton(
                        onClick = onBeautify,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("beautify_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Beautify ✨${building.sparklesTier}")
                    }
                }

                OutlinedButton(
                    onClick = onMove,
                    modifier = Modifier.testTag("inspector_move_button"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Filled.OpenWith, contentDescription = "Move", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Move")
                }

                OutlinedButton(
                    onClick = onErase,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("inspector_remove_button"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
fun BottomBuildDock(
    activeTool: MapTool,
    selectedCategory: BuildingCategory,
    selectedItem: ItemDef?,
    movingFromTile: Pair<Int, Int>?,
    isSandbox: Boolean,
    onSelectCategory: (BuildingCategory) -> Unit,
    onSelectItem: (ItemDef?) -> Unit,
    onSetTool: (MapTool) -> Unit,
    onOpenCatalog: () -> Unit,
    onOpenDeliveries: () -> Unit,
    onInstantCompleteAll: () -> Unit,
    onDragStart: (ItemDef, Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        tonalElevation = 8.dp,
        shadowElevation = 10.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(top = 10.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Active tool hint banner if placing, moving, or erasing
            val hintText = when {
                activeTool == MapTool.MOVE && movingFromTile != null ->
                    "Tap destination tile to move building"
                activeTool == MapTool.MOVE ->
                    "Tap any building on the map to move it"
                activeTool == MapTool.ERASE ->
                    "Tap or drag across tiles to remove buildings or roads"
                selectedItem?.terrainPaint != null ->
                    "Tap or drag on map to paint ${selectedItem.name}"
                selectedItem != null ->
                    "Tap map to place ${selectedItem.name} (or hold & drag any card)"
                else -> null
            }

            if (hintText != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = hintText,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Clear",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier
                            .clickable {
                                onSelectItem(null)
                                onSetTool(MapTool.BUILD)
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Primary Action Toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DockActionChip(
                    icon = Icons.Filled.AddBusiness,
                    label = "Catalog",
                    selected = false,
                    onClick = onOpenCatalog,
                    testTag = "open_catalog_button"
                )
                DockActionChip(
                    icon = Icons.Filled.OpenWith,
                    label = "Move",
                    selected = activeTool == MapTool.MOVE,
                    onClick = {
                        onSetTool(if (activeTool == MapTool.MOVE) MapTool.BUILD else MapTool.MOVE)
                    },
                    testTag = "tool_move_button"
                )
                DockActionChip(
                    icon = Icons.Filled.DeleteOutline,
                    label = "Erase",
                    selected = activeTool == MapTool.ERASE,
                    onClick = {
                        onSetTool(if (activeTool == MapTool.ERASE) MapTool.BUILD else MapTool.ERASE)
                    },
                    testTag = "tool_erase_button"
                )
                DockActionChip(
                    icon = Icons.Filled.AutoAwesome,
                    label = "Instant All",
                    selected = false,
                    accent = true,
                    onClick = onInstantCompleteAll,
                    testTag = "instant_all_button"
                )
                DockActionChip(
                    icon = Icons.Filled.DirectionsBoat,
                    label = "Transit",
                    selected = false,
                    onClick = onOpenDeliveries,
                    testTag = "open_transit_button"
                )
            }

            // Category Pills
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(BuildingCategory.entries) { cat ->
                    val isSelected = selectedCategory == cat
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clickable { onSelectCategory(cat) }
                            .testTag("category_chip_${cat.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(text = cat.badge, style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = cat.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Draggable & Tappable Item Strip for Selected Category
            val categoryItems = remember(selectedCategory) {
                TownCatalog.itemsForCategory(selectedCategory)
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(categoryItems, key = { it.id }) { item ->
                    val isSelected = selectedItem?.id == item.id && activeTool == MapTool.BUILD
                    var cardOriginInRoot by remember { mutableStateOf(Offset.Zero) }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        },
                        border = if (isSelected) {
                            BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                        } else {
                            null
                        },
                        modifier = Modifier
                            .width(108.dp)
                            .onGloballyPositioned { coords ->
                                cardOriginInRoot = coords.positionInRoot()
                            }
                            .pointerInput(item.id) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { localOffset ->
                                        onDragStart(item, cardOriginInRoot + localOffset)
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        onDragMove(cardOriginInRoot + change.position)
                                    },
                                    onDragEnd = { onDragEnd() },
                                    onDragCancel = { onDragEnd() }
                                )
                            }
                            .clickable {
                                onSelectItem(if (isSelected) null else item)
                            }
                            .testTag("dock_item_${item.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(text = item.badge, style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isSandbox) "∞ · Instant" else if (item.economyCostCoins == 0) "Free" else "${item.economyCostCoins} 🪙",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DockActionChip(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    accent: Boolean = false,
    onClick: () -> Unit,
    testTag: String
) {
    val bg = when {
        selected -> MaterialTheme.colorScheme.primary
        accent -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val fg = when {
        selected -> MaterialTheme.colorScheme.onPrimary
        accent -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bg,
        modifier = Modifier
            .height(40.dp)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = fg, modifier = Modifier.size(18.dp))
            Text(text = label, style = MaterialTheme.typography.labelLarge, color = fg)
        }
    }
}

@Composable
fun FloatingDragGhost(
    item: ItemDef,
    screenOffset: Offset
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
        shadowElevation = 10.dp,
        modifier = Modifier
            .offset {
                IntOffset(
                    (screenOffset.x - 90f).roundToInt(),
                    (screenOffset.y - 140f).roundToInt()
                )
            }
            .size(68.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(text = item.badge, style = MaterialTheme.typography.displaySmall)
        }
    }
}
