package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import com.example.model.ItemDef
import com.example.model.MapTool
import com.example.model.TileCell
import com.example.model.TileTerrain
import com.example.model.TownCatalog
import com.example.model.TownWorldState
import com.example.model.WeatherType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

data class MapTransform(
    val scale: Float = 1.15f,
    val panX: Float = 0f,
    val panY: Float = 0f,
    val baseTileSize: Float = 64f,
    val gridOriginX: Float = 0f,
    val gridOriginY: Float = 0f
) {
    fun screenToTile(screenPos: Offset, gridW: Int, gridH: Int): Pair<Int, Int>? {
        val tilePx = baseTileSize * scale
        if (tilePx <= 0f) return null
        val col = ((screenPos.x - (gridOriginX + panX)) / tilePx).toInt()
        val row = ((screenPos.y - (gridOriginY + panY)) / tilePx).toInt()
        return if (col in 0 until gridW && row in 0 until gridH) col to row else null
    }
}

@Composable
fun TownCanvasView(
    world: TownWorldState,
    activeTool: MapTool,
    selectedCatalogItem: ItemDef?,
    movingFromTile: Pair<Int, Int>?,
    inspectedTile: Pair<Int, Int>?,
    dragDropScreenOffset: Offset?,
    onTileTapped: (Int, Int) -> Unit,
    onTileLongPressed: (Int, Int) -> Unit,
    onPaintDragTile: (Int, Int) -> Unit,
    onTransformChanged: (MapTransform) -> Unit,
    modifier: Modifier = Modifier
) {
    var animTime by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val startNanos = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                animTime = ((now - startNanos) / 1_000_000_000.0).toFloat()
            }
        }
    }

    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember { mutableFloatStateOf(1.15f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    val baseTileSize = remember(viewportSize, world.gridWidth, world.gridHeight) {
        if (viewportSize.width == 0 || viewportSize.height == 0) 64f
        else {
            val minDim = min(viewportSize.width, viewportSize.height).toFloat()
            (minDim * 0.92f) / maxOf(world.gridWidth, world.gridHeight)
        }
    }

    val totalW = baseTileSize * world.gridWidth * scale
    val totalH = baseTileSize * world.gridHeight * scale
    val gridOriginX = (viewportSize.width - totalW) / 2f
    val gridOriginY = (viewportSize.height - totalH) / 2f

    val currentTransform = remember(scale, panOffset, baseTileSize, gridOriginX, gridOriginY) {
        MapTransform(
            scale = scale,
            panX = panOffset.x,
            panY = panOffset.y,
            baseTileSize = baseTileSize,
            gridOriginX = gridOriginX,
            gridOriginY = gridOriginY
        )
    }

    LaunchedEffect(currentTransform) {
        onTransformChanged(currentTransform)
    }

    val latestTransform by rememberUpdatedState(currentTransform)
    val latestWorld by rememberUpdatedState(world)
    val latestTool by rememberUpdatedState(activeTool)
    val latestSelected by rememberUpdatedState(selectedCatalogItem)

    // Pre-index cells and compute dynamic paths for cars, train, ships
    val cellLookup = remember(world.cells, world.gridWidth, world.gridHeight) {
        Array(world.gridHeight) { r ->
            Array(world.gridWidth) { c ->
                world.cells.getOrNull(r * world.gridWidth + c) ?: TileCell(c, r)
            }
        }
    }

    val roadTiles = remember(world.cells) {
        world.cells.filter { it.terrain == TileTerrain.ROAD || it.terrain == TileTerrain.BRIDGE }
            .map { it.col to it.row }
    }
    val riverTiles = remember(world.cells) {
        world.cells.filter { it.terrain == TileTerrain.RIVER }
            .map { it.col to it.row }
    }
    val railTiles = remember(world.cells) {
        world.cells.filter { it.terrain == TileTerrain.RAILWAY }
            .sortedWith(compareBy({ it.row }, { it.col }))
            .map { it.col to it.row }
    }

    val transformableState = rememberTransformableState { zoomChange, panChange, _ ->
        val nextScale = (scale * zoomChange).coerceIn(0.65f, 2.6f)
        scale = nextScale
        val maxPanX = (viewportSize.width * 0.7f).coerceAtLeast(240f)
        val maxPanY = (viewportSize.height * 0.7f).coerceAtLeast(240f)
        panOffset = Offset(
            x = (panOffset.x + panChange.x).coerceIn(-maxPanX, maxPanX),
            y = (panOffset.y + panChange.y).coerceIn(-maxPanY, maxPanY)
        )
    }

    val isBrushPaintActive = activeTool == MapTool.ERASE ||
        (activeTool == MapTool.BUILD && selectedCatalogItem?.terrainPaint != null)

    val dragDropTargetTile = remember(dragDropScreenOffset, currentTransform, world.gridWidth, world.gridHeight) {
        dragDropScreenOffset?.let { currentTransform.screenToTile(it, world.gridWidth, world.gridHeight) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { viewportSize = it }
            .transformable(state = transformableState)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { pos ->
                        latestTransform.screenToTile(pos, latestWorld.gridWidth, latestWorld.gridHeight)
                            ?.let { (c, r) -> onTileTapped(c, r) }
                    },
                    onLongPress = { pos ->
                        latestTransform.screenToTile(pos, latestWorld.gridWidth, latestWorld.gridHeight)
                            ?.let { (c, r) -> onTileLongPressed(c, r) }
                    }
                )
            }
            .pointerInput(isBrushPaintActive) {
                detectDragGestures(
                    onDrag = { change, dragAmount ->
                        change.consume()
                        if (isBrushPaintActive) {
                            latestTransform.screenToTile(
                                change.position,
                                latestWorld.gridWidth,
                                latestWorld.gridHeight
                            )?.let { (c, r) -> onPaintDragTile(c, r) }
                        } else {
                            val maxPanX = (viewportSize.width * 0.7f).coerceAtLeast(240f)
                            val maxPanY = (viewportSize.height * 0.7f).coerceAtLeast(240f)
                            panOffset = Offset(
                                x = (panOffset.x + dragAmount.x).coerceIn(-maxPanX, maxPanX),
                                y = (panOffset.y + dragAmount.y).coerceIn(-maxPanY, maxPanY)
                            )
                        }
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val relaxSwayX = if (world.relaxMode) sin(animTime * 0.35f) * 14f else 0f
            val relaxSwayY = if (world.relaxMode) cos(animTime * 0.25f) * 9f else 0f

            val effectiveOriginX = gridOriginX + panOffset.x + relaxSwayX
            val effectiveOriginY = gridOriginY + panOffset.y + relaxSwayY
            val tileSize = baseTileSize * scale
            val isTwilight = world.weather == WeatherType.TWILIGHT_FIREFLIES

            // Sky / Outer Valley Backdrop
            drawRect(
                brush = Brush.verticalGradient(
                    colors = if (isTwilight) {
                        listOf(Color(0xFF192935), Color(0xFF213A3E), Color(0xFF1B302C))
                    } else {
                        listOf(Color(0xFFBEE7F5), Color(0xFFDFF4E8), Color(0xFFBCE3BE))
                    }
                ),
                size = size
            )

            // Subtle board base plate
            val boardW = tileSize * world.gridWidth
            val boardH = tileSize * world.gridHeight
            drawRoundRect(
                color = Color(0x331B3328),
                topLeft = Offset(effectiveOriginX - tileSize * 0.12f, effectiveOriginY + tileSize * 0.14f),
                size = Size(boardW + tileSize * 0.24f, boardH + tileSize * 0.16f),
                cornerRadius = CornerRadius(tileSize * 0.4f, tileSize * 0.4f)
            )
            drawRoundRect(
                color = if (isTwilight) Color(0xFF335947) else Color(0xFF6BBF73),
                topLeft = Offset(effectiveOriginX - tileSize * 0.08f, effectiveOriginY - tileSize * 0.08f),
                size = Size(boardW + tileSize * 0.16f, boardH + tileSize * 0.16f),
                cornerRadius = CornerRadius(tileSize * 0.35f, tileSize * 0.35f)
            )

            // 1. Draw Terrain Tiles
            for (r in 0 until world.gridHeight) {
                for (c in 0 until world.gridWidth) {
                    val cell = cellLookup[r][c]
                    val origin = Offset(effectiveOriginX + c * tileSize, effectiveOriginY + r * tileSize)
                    drawTerrainTile(
                        cell = cell,
                        cellLookup = cellLookup,
                        gridW = world.gridWidth,
                        gridH = world.gridHeight,
                        origin = origin,
                        tileSize = tileSize,
                        animTime = animTime,
                        isTwilight = isTwilight
                    )
                }
            }

            // 2. Draw Moving Ships on River Tiles
            if (riverTiles.isNotEmpty()) {
                drawMovingShips(
                    riverTiles = riverTiles,
                    originX = effectiveOriginX,
                    originY = effectiveOriginY,
                    tileSize = tileSize,
                    animTime = animTime
                )
            }

            // 3. Draw Express Train on Railway Tiles
            if (railTiles.size >= 2) {
                drawExpressTrain(
                    railTiles = railTiles,
                    originX = effectiveOriginX,
                    originY = effectiveOriginY,
                    tileSize = tileSize,
                    animTime = animTime
                )
            }

            // 4. Draw Moving Cars on Road/Bridge Tiles
            if (roadTiles.size >= 2) {
                drawMovingCars(
                    roadTiles = roadTiles,
                    originX = effectiveOriginX,
                    originY = effectiveOriginY,
                    tileSize = tileSize,
                    animTime = animTime
                )
            }

            // 5. Draw Buildings (painter's order row by row)
            for (r in 0 until world.gridHeight) {
                for (c in 0 until world.gridWidth) {
                    val building = cellLookup[r][c].building ?: continue
                    val def = TownCatalog.findById(building.itemId) ?: continue
                    val origin = Offset(effectiveOriginX + c * tileSize, effectiveOriginY + r * tileSize)
                    drawBuildingArtwork(
                        def = def,
                        building = building,
                        origin = origin,
                        tileSize = tileSize,
                        animTime = animTime,
                        isTwilight = isTwilight
                    )
                }
            }

            // 6. Highlight Inspected, Moving, or Drag-Drop Target Tile
            val highlightTiles = listOfNotNull(
                inspectedTile?.let { it to Color(0xFFFFD54F) },
                movingFromTile?.let { it to Color(0xFF4DD0E1) },
                dragDropTargetTile?.let { it to Color(0xFF69F0AE) }
            )
            for ((coord, color) in highlightTiles) {
                val (hc, hr) = coord
                if (hc in 0 until world.gridWidth && hr in 0 until world.gridHeight) {
                    val hx = effectiveOriginX + hc * tileSize
                    val hy = effectiveOriginY + hr * tileSize
                    drawRoundRect(
                        color = color.copy(alpha = 0.28f),
                        topLeft = Offset(hx + 2f, hy + 2f),
                        size = Size(tileSize - 4f, tileSize - 4f),
                        cornerRadius = CornerRadius(tileSize * 0.14f, tileSize * 0.14f)
                    )
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(hx + 2f, hy + 2f),
                        size = Size(tileSize - 4f, tileSize - 4f),
                        cornerRadius = CornerRadius(tileSize * 0.14f, tileSize * 0.14f),
                        style = Stroke(width = 3.5f)
                    )
                }
            }

            // 7. Roaming Meadow Animals & Flocks of Soaring Birds
            drawSoaringBirds(animTime = animTime, canvasSize = size)

            // 8. Atmospheric Weather Particles & Relax Overlay
            drawWeatherEffects(
                weather = world.weather,
                animTime = animTime,
                canvasSize = size,
                relaxMode = world.relaxMode
            )
        }
    }
}

private fun DrawScope.drawTerrainTile(
    cell: TileCell,
    cellLookup: Array<Array<TileCell>>,
    gridW: Int,
    gridH: Int,
    origin: Offset,
    tileSize: Float,
    animTime: Float,
    isTwilight: Boolean
) {
    val checker = (cell.col + cell.row) % 2 == 0
    val grassLight = if (isTwilight) Color(0xFF3E6B53) else if (checker) Color(0xFF83CE7F) else Color(0xFF79C475)
    drawRect(color = grassLight, topLeft = origin, size = Size(tileSize + 0.6f, tileSize + 0.6f))

    // Subtle meadow wildflowers on grass
    if (cell.terrain == TileTerrain.GRASS && cell.building == null && (cell.col * 7 + cell.row * 13) % 5 == 0) {
        drawCircle(
            color = Color(0xFFFFF59D).copy(alpha = 0.75f),
            radius = tileSize * 0.045f,
            center = Offset(origin.x + tileSize * 0.32f, origin.y + tileSize * 0.68f)
        )
        drawCircle(
            color = Color(0xFFF8BBD0).copy(alpha = 0.75f),
            radius = tileSize * 0.04f,
            center = Offset(origin.x + tileSize * 0.70f, origin.y + tileSize * 0.34f)
        )
    }

    fun isWater(c: Int, r: Int): Boolean =
        c in 0 until gridW && r in 0 until gridH &&
            (cellLookup[r][c].terrain == TileTerrain.RIVER || cellLookup[r][c].terrain == TileTerrain.BRIDGE)

    fun isRoad(c: Int, r: Int): Boolean =
        c in 0 until gridW && r in 0 until gridH &&
            (cellLookup[r][c].terrain == TileTerrain.ROAD || cellLookup[r][c].terrain == TileTerrain.BRIDGE)

    when (cell.terrain) {
        TileTerrain.GRASS -> Unit

        TileTerrain.PLAZA -> {
            drawRoundRect(
                color = if (isTwilight) Color(0xFF6B655D) else Color(0xFFE7DDD0),
                topLeft = Offset(origin.x + 1f, origin.y + 1f),
                size = Size(tileSize - 2f, tileSize - 2f),
                cornerRadius = CornerRadius(tileSize * 0.08f, tileSize * 0.08f)
            )
            drawRoundRect(
                color = Color(0x28795548),
                topLeft = Offset(origin.x + tileSize * 0.1f, origin.y + tileSize * 0.1f),
                size = Size(tileSize * 0.8f, tileSize * 0.8f),
                cornerRadius = CornerRadius(tileSize * 0.05f, tileSize * 0.05f),
                style = Stroke(width = 1.5f)
            )
        }

        TileTerrain.ROAD -> {
            val roadColor = if (isTwilight) Color(0xFF45535C) else Color(0xFF6B7D87)
            val cx = origin.x + tileSize / 2f
            val cy = origin.y + tileSize / 2f
            val roadW = tileSize * 0.62f
            drawRoundRect(
                color = roadColor,
                topLeft = Offset(cx - roadW / 2f, cy - roadW / 2f),
                size = Size(roadW, roadW),
                cornerRadius = CornerRadius(roadW * 0.25f, roadW * 0.25f)
            )
            if (isRoad(cell.col - 1, cell.row)) {
                drawRect(roadColor, Offset(origin.x, cy - roadW / 2f), Size(tileSize / 2f, roadW))
                drawLine(Color(0xB3ECEFF1), Offset(origin.x + 2f, cy), Offset(cx, cy), strokeWidth = tileSize * 0.04f)
            }
            if (isRoad(cell.col + 1, cell.row)) {
                drawRect(roadColor, Offset(cx, cy - roadW / 2f), Size(tileSize / 2f + 1f, roadW))
                drawLine(Color(0xB3ECEFF1), Offset(cx, cy), Offset(origin.x + tileSize - 2f, cy), strokeWidth = tileSize * 0.04f)
            }
            if (isRoad(cell.col, cell.row - 1)) {
                drawRect(roadColor, Offset(cx - roadW / 2f, origin.y), Size(roadW, tileSize / 2f))
                drawLine(Color(0xB3ECEFF1), Offset(cx, origin.y + 2f), Offset(cx, cy), strokeWidth = tileSize * 0.04f)
            }
            if (isRoad(cell.col, cell.row + 1)) {
                drawRect(roadColor, Offset(cx - roadW / 2f, cy), Size(roadW, tileSize / 2f + 1f))
                drawLine(Color(0xB3ECEFF1), Offset(cx, cy), Offset(cx, origin.y + tileSize - 2f), strokeWidth = tileSize * 0.04f)
            }
        }

        TileTerrain.RIVER, TileTerrain.BRIDGE -> {
            // Shimmering water base
            val waterBase = if (isTwilight) Color(0xFF1D6282) else Color(0xFF39A9DB)
            val shoreSand = Color(0x66F0E2B6)
            if (!isWater(cell.col, cell.row - 1)) {
                drawRect(shoreSand, origin, Size(tileSize, tileSize * 0.12f))
            }
            drawRect(waterBase, origin, Size(tileSize + 0.6f, tileSize + 0.6f))
            // Animated water ripple wave
            val waveShift = sin(animTime * 2.1f + cell.col * 0.8f + cell.row * 0.5f) * tileSize * 0.08f
            drawLine(
                color = Color.White.copy(alpha = 0.35f),
                start = Offset(origin.x + tileSize * 0.22f + waveShift, origin.y + tileSize * 0.38f),
                end = Offset(origin.x + tileSize * 0.58f + waveShift, origin.y + tileSize * 0.38f),
                strokeWidth = tileSize * 0.05f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White.copy(alpha = 0.25f),
                start = Offset(origin.x + tileSize * 0.38f - waveShift, origin.y + tileSize * 0.68f),
                end = Offset(origin.x + tileSize * 0.76f - waveShift, origin.y + tileSize * 0.68f),
                strokeWidth = tileSize * 0.04f,
                cap = StrokeCap.Round
            )

            if (cell.terrain == TileTerrain.BRIDGE) {
                // Wooden/stone arched bridge deck
                drawRoundRect(
                    color = Color(0xFFBC8A5F),
                    topLeft = Offset(origin.x + tileSize * 0.14f, origin.y),
                    size = Size(tileSize * 0.72f, tileSize),
                    cornerRadius = CornerRadius(tileSize * 0.08f, tileSize * 0.08f)
                )
                drawLine(
                    color = Color(0xFF8D5B36),
                    start = Offset(origin.x + tileSize * 0.16f, origin.y),
                    end = Offset(origin.x + tileSize * 0.16f, origin.y + tileSize),
                    strokeWidth = tileSize * 0.07f
                )
                drawLine(
                    color = Color(0xFF8D5B36),
                    start = Offset(origin.x + tileSize * 0.84f, origin.y),
                    end = Offset(origin.x + tileSize * 0.84f, origin.y + tileSize),
                    strokeWidth = tileSize * 0.07f
                )
            }
        }

        TileTerrain.RAILWAY -> {
            // Gravel bed
            drawRect(
                color = Color(0xFFB5A99B),
                topLeft = Offset(origin.x, origin.y + tileSize * 0.22f),
                size = Size(tileSize + 0.6f, tileSize * 0.56f)
            )
            // Timber ties
            for (t in 0..3) {
                val tx = origin.x + tileSize * (0.12f + t * 0.24f)
                drawRect(
                    color = Color(0xFF6D4C41),
                    topLeft = Offset(tx, origin.y + tileSize * 0.26f),
                    size = Size(tileSize * 0.10f, tileSize * 0.48f)
                )
            }
            // Twin steel rails
            drawLine(
                color = Color(0xFFCFD8DC),
                start = Offset(origin.x, origin.y + tileSize * 0.36f),
                end = Offset(origin.x + tileSize, origin.y + tileSize * 0.36f),
                strokeWidth = tileSize * 0.06f
            )
            drawLine(
                color = Color(0xFFCFD8DC),
                start = Offset(origin.x, origin.y + tileSize * 0.64f),
                end = Offset(origin.x + tileSize, origin.y + tileSize * 0.64f),
                strokeWidth = tileSize * 0.06f
            )
        }
    }
}

private fun DrawScope.drawExpressTrain(
    railTiles: List<Pair<Int, Int>>,
    originX: Float,
    originY: Float,
    tileSize: Float,
    animTime: Float
) {
    val span = railTiles.size.toFloat()
    val headProgress = ((animTime * 1.45f) % (span + 4f)) - 2f
    val carColors = listOf(Color(0xFFD95F43), Color(0xFF2A8C82), Color(0xFFE5A93B))

    for (carIdx in 0..2) {
        val posIndex = headProgress - carIdx * 1.05f
        val idx = posIndex.toInt()
        val frac = posIndex - idx
        if (idx in 0 until railTiles.size) {
            val (c, r) = railTiles[idx]
            val cx = originX + (c + frac) * tileSize + tileSize * 0.5f
            val cy = originY + r * tileSize + tileSize * 0.5f
            drawRoundRect(
                color = carColors[carIdx],
                topLeft = Offset(cx - tileSize * 0.42f, cy - tileSize * 0.24f),
                size = Size(tileSize * 0.84f, tileSize * 0.48f),
                cornerRadius = CornerRadius(tileSize * 0.12f, tileSize * 0.12f)
            )
            // Roof stripe & glowing windows
            drawRoundRect(
                color = Color(0xFFFFF8E1),
                topLeft = Offset(cx - tileSize * 0.32f, cy - tileSize * 0.12f),
                size = Size(tileSize * 0.64f, tileSize * 0.16f),
                cornerRadius = CornerRadius(tileSize * 0.04f, tileSize * 0.04f)
            )
            // Locomotive steam puff
            if (carIdx == 0) {
                val p = (animTime * 1.6f) % 1f
                drawCircle(
                    color = Color.White.copy(alpha = (1f - p) * 0.65f),
                    radius = tileSize * (0.10f + p * 0.12f),
                    center = Offset(cx - p * tileSize * 0.35f, cy - tileSize * (0.28f + p * 0.35f))
                )
            }
        }
    }
}

private fun DrawScope.drawMovingShips(
    riverTiles: List<Pair<Int, Int>>,
    originX: Float,
    originY: Float,
    tileSize: Float,
    animTime: Float
) {
    val shipCount = minOf(3, maxOf(1, riverTiles.size / 6))
    val boatColors = listOf(Color(0xFFFFF8E1), Color(0xFFE06D53), Color(0xFF2A8C82))
    for (s in 0 until shipCount) {
        val speed = 0.55f + s * 0.18f
        val progress = ((animTime * speed + s * 5.7f) % riverTiles.size.toFloat())
        val idx = progress.toInt().coerceIn(0, riverTiles.lastIndex)
        val nextIdx = (idx + 1) % riverTiles.size
        val frac = progress - idx
        val (c1, r1) = riverTiles[idx]
        val (c2, r2) = riverTiles[nextIdx]
        val smoothStep = if (kotlin.math.abs(c2 - c1) <= 1 && kotlin.math.abs(r2 - r1) <= 1) frac else 0f
        val bx = originX + (c1 + (c2 - c1) * smoothStep + 0.5f) * tileSize
        val by = originY + (r1 + (r2 - r1) * smoothStep + 0.5f) * tileSize + sin(animTime * 3f + s) * tileSize * 0.04f

        // Wake ripple
        drawOval(
            color = Color.White.copy(alpha = 0.45f),
            topLeft = Offset(bx - tileSize * 0.34f, by + tileSize * 0.05f),
            size = Size(tileSize * 0.68f, tileSize * 0.22f)
        )
        // Boat hull
        val hull = Path().apply {
            moveTo(bx - tileSize * 0.26f, by)
            lineTo(bx + tileSize * 0.26f, by)
            lineTo(bx + tileSize * 0.16f, by + tileSize * 0.16f)
            lineTo(bx - tileSize * 0.16f, by + tileSize * 0.16f)
            close()
        }
        drawPath(hull, boatColors[s % boatColors.size])
        // Sail
        val sail = Path().apply {
            moveTo(bx - tileSize * 0.02f, by - tileSize * 0.24f)
            lineTo(bx + tileSize * 0.18f, by - tileSize * 0.02f)
            lineTo(bx - tileSize * 0.02f, by - tileSize * 0.02f)
            close()
        }
        drawPath(sail, Color.White)
    }
}

private fun DrawScope.drawMovingCars(
    roadTiles: List<Pair<Int, Int>>,
    originX: Float,
    originY: Float,
    tileSize: Float,
    animTime: Float
) {
    val carCount = minOf(6, maxOf(2, roadTiles.size / 5))
    val colors = listOf(
        Color(0xFFE06D53),
        Color(0xFFE5A93B),
        Color(0xFF3B8EC2),
        Color(0xFFAB47BC),
        Color(0xFF26A69A),
        Color(0xFFFF7043)
    )
    for (i in 0 until carCount) {
        val progress = (animTime * (1.2f + (i % 3) * 0.35f) + i * 3.9f) % roadTiles.size.toFloat()
        val idx = progress.toInt().coerceIn(0, roadTiles.lastIndex)
        val nextIdx = (idx + 1) % roadTiles.size
        val frac = progress - idx
        val (c1, r1) = roadTiles[idx]
        val (c2, r2) = roadTiles[nextIdx]
        val adj = kotlin.math.abs(c2 - c1) + kotlin.math.abs(r2 - r1) == 1
        val cx = originX + (c1 + (if (adj) (c2 - c1) * frac else 0f) + 0.5f) * tileSize
        val cy = originY + (r1 + (if (adj) (r2 - r1) * frac else 0f) + 0.5f) * tileSize

        drawRoundRect(
            color = colors[i % colors.size],
            topLeft = Offset(cx - tileSize * 0.17f, cy - tileSize * 0.12f),
            size = Size(tileSize * 0.34f, tileSize * 0.22f),
            cornerRadius = CornerRadius(tileSize * 0.08f, tileSize * 0.08f)
        )
        drawRoundRect(
            color = Color(0xFFE3F2FD),
            topLeft = Offset(cx - tileSize * 0.09f, cy - tileSize * 0.08f),
            size = Size(tileSize * 0.18f, tileSize * 0.10f),
            cornerRadius = CornerRadius(tileSize * 0.03f, tileSize * 0.03f)
        )
    }
}

private fun DrawScope.drawSoaringBirds(animTime: Float, canvasSize: Size) {
    for (b in 0 until 5) {
        val speed = 34f + b * 6f
        val x = ((animTime * speed + b * 190f) % (canvasSize.width + 240f)) - 120f
        val y = canvasSize.height * (0.14f + b * 0.12f) + sin(animTime * 1.4f + b) * 18f
        val flap = sin(animTime * 7f + b * 1.3f) * 6f

        // Soft shadow below
        drawOval(
            color = Color(0x14000000),
            topLeft = Offset(x - 6f, y + 48f),
            size = Size(14f, 6f)
        )
        val wingPath = Path().apply {
            moveTo(x - 12f, y - flap)
            quadraticTo(x - 5f, y - 6f, x, y)
            quadraticTo(x + 5f, y - 6f, x + 12f, y - flap)
        }
        drawPath(
            path = wingPath,
            color = Color(0xFFFDFDFD).copy(alpha = 0.85f),
            style = Stroke(width = 2.6f, cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawWeatherEffects(
    weather: WeatherType,
    animTime: Float,
    canvasSize: Size,
    relaxMode: Boolean
) {
    when (weather) {
        WeatherType.SUNNY -> {
            // Warm sunbeam corner glow & soft drifting clouds
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x45FFE082), Color.Transparent),
                    center = Offset(canvasSize.width * 0.1f, canvasSize.height * 0.08f),
                    radius = canvasSize.width * 0.65f
                ),
                center = Offset(canvasSize.width * 0.1f, canvasSize.height * 0.08f),
                radius = canvasSize.width * 0.65f
            )
            for (c in 0..2) {
                val cx = ((animTime * (16f + c * 5f) + c * 320f) % (canvasSize.width + 320f)) - 160f
                val cy = canvasSize.height * (0.14f + c * 0.24f)
                drawOval(
                    color = Color.White.copy(alpha = 0.22f),
                    topLeft = Offset(cx, cy),
                    size = Size(170f, 56f)
                )
            }
        }

        WeatherType.RAIN -> {
            drawRect(Color(0x241B4965), size = canvasSize)
            for (i in 0 until 45) {
                val seed = i * 73.1f
                val rx = ((seed * 13f + animTime * 120f) % (canvasSize.width + 80f)) - 40f
                val ry = ((seed * 29f + animTime * 540f) % (canvasSize.height + 60f)) - 30f
                drawLine(
                    color = Color(0x70D4F1F9),
                    start = Offset(rx, ry),
                    end = Offset(rx - 10f, ry + 24f),
                    strokeWidth = 2.2f,
                    cap = StrokeCap.Round
                )
            }
        }

        WeatherType.CHERRY_BLOSSOM -> {
            drawRect(Color(0x14FCE4EC), size = canvasSize)
            for (i in 0 until 28) {
                val seed = i * 51.7f
                val px = ((seed * 19f + animTime * (38f + (i % 4) * 9f) + sin(animTime * 2f + i) * 28f) % (canvasSize.width + 60f)) - 30f
                val py = ((seed * 23f + animTime * (65f + (i % 3) * 14f)) % (canvasSize.height + 60f)) - 30f
                drawOval(
                    color = if (i % 2 == 0) Color(0xCCF48FB1) else Color(0xCCFCE4EC),
                    topLeft = Offset(px, py),
                    size = Size(11f, 7f)
                )
            }
        }

        WeatherType.TWILIGHT_FIREFLIES -> {
            drawRect(Color(0x360D1B2A), size = canvasSize)
            for (i in 0 until 24) {
                val fx = (canvasSize.width * ((sin(i * 1.9f + animTime * 0.25f) + 1f) * 0.5f))
                val fy = (canvasSize.height * ((cos(i * 2.3f + animTime * 0.21f) + 1f) * 0.5f))
                val pulse = 0.25f + 0.75f * ((sin(animTime * 3.2f + i * 1.4f) + 1f) * 0.5f)
                drawCircle(
                    color = Color(0xFFE6EE9C).copy(alpha = pulse * 0.45f),
                    radius = 16f,
                    center = Offset(fx, fy)
                )
                drawCircle(
                    color = Color(0xFFFFF59D).copy(alpha = pulse),
                    radius = 4.5f,
                    center = Offset(fx, fy)
                )
            }
        }

        WeatherType.SNOW -> {
            drawRect(Color(0x1AE3F2FD), size = canvasSize)
            for (i in 0 until 38) {
                val seed = i * 41.3f
                val sx = ((seed * 17f + sin(animTime * 1.5f + i) * 24f) % (canvasSize.width + 40f)).let {
                    if (it < 0) it + canvasSize.width else it
                }
                val sy = ((seed * 29f + animTime * (55f + (i % 4) * 12f)) % (canvasSize.height + 40f)) - 20f
                drawCircle(
                    color = Color.White.copy(alpha = 0.85f),
                    radius = 3.2f + (i % 3) * 1.4f,
                    center = Offset(sx, sy)
                )
            }
        }

        WeatherType.AUTUMN_LEAVES -> {
            drawRect(Color(0x16FFB74D), size = canvasSize)
            val leafColors = listOf(Color(0xFFE65100), Color(0xFFFF8F00), Color(0xFFD84315), Color(0xFFFFCA28))
            for (i in 0 until 24) {
                val seed = i * 67.3f
                val lx = ((seed * 15f + animTime * 42f + cos(animTime * 1.8f + i) * 32f) % (canvasSize.width + 60f)) - 30f
                val ly = ((seed * 19f + animTime * 72f) % (canvasSize.height + 60f)) - 30f
                drawOval(
                    color = leafColors[i % leafColors.size].copy(alpha = 0.85f),
                    topLeft = Offset(lx, ly),
                    size = Size(12f, 8f)
                )
            }
        }
    }

    if (relaxMode) {
        // Soft dreamy edge vignette
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color(0x24FFF8E1)),
                center = Offset(canvasSize.width / 2f, canvasSize.height / 2f),
                radius = maxOf(canvasSize.width, canvasSize.height) * 0.72f
            ),
            size = canvasSize
        )
    }
}
