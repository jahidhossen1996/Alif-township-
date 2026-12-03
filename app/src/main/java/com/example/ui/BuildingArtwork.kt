package com.example.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.model.ItemDef
import com.example.model.PlacedBuilding
import com.example.model.VisualShape
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun DrawScope.drawBuildingArtwork(
    def: ItemDef,
    building: PlacedBuilding,
    origin: Offset,
    tileSize: Float,
    animTime: Float,
    isTwilight: Boolean
) {
    val primary = Color(def.primaryColor)
    val accent = Color(def.accentColor)
    val roof = Color(def.roofColor)
    val pad = tileSize * 0.1f
    val left = origin.x + pad
    val top = origin.y + pad
    val w = tileSize - pad * 2f
    val h = tileSize - pad * 2f

    // Soft ground shadow
    drawOval(
        color = Color(0x30122224),
        topLeft = Offset(left + w * 0.08f, top + h * 0.68f),
        size = Size(w * 0.9f, h * 0.3f)
    )

    val windowGlow = if (isTwilight) Color(0xFFFFD54F) else Color(0xFF9ED8F6)

    when (def.shape) {
        VisualShape.COTTAGE, VisualShape.VILLA -> {
            val wallTop = top + h * 0.36f
            val wallH = h * 0.52f
            // Walls
            drawRoundRect(
                color = primary,
                topLeft = Offset(left + w * 0.12f, wallTop),
                size = Size(w * 0.76f, wallH),
                cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
            )
            // Side shading
            drawRoundRect(
                color = Color(0x1A000000),
                topLeft = Offset(left + w * 0.56f, wallTop),
                size = Size(w * 0.32f, wallH),
                cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
            )
            // Pitched Roof
            val roofPath = Path().apply {
                moveTo(left + w * 0.04f, wallTop + h * 0.04f)
                lineTo(left + w * 0.50f, top + h * 0.06f)
                lineTo(left + w * 0.96f, wallTop + h * 0.04f)
                close()
            }
            drawPath(roofPath, roof)
            // Chimney + drifting smoke puff
            drawRect(
                color = Color(0xFF8D6E63),
                topLeft = Offset(left + w * 0.68f, top + h * 0.08f),
                size = Size(w * 0.12f, h * 0.16f)
            )
            val puffPhase = ((animTime * 0.45f + building.col * 0.23f) % 1f)
            drawCircle(
                color = Color.White.copy(alpha = (1f - puffPhase) * 0.55f),
                radius = w * (0.06f + puffPhase * 0.07f),
                center = Offset(left + w * 0.74f + sin(puffPhase * 6f) * w * 0.04f, top + h * (0.04f - puffPhase * 0.24f))
            )
            // Door & Windows
            drawRoundRect(
                color = Color(0xFF795548),
                topLeft = Offset(left + w * 0.42f, wallTop + wallH * 0.44f),
                size = Size(w * 0.16f, wallH * 0.56f),
                cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
            )
            drawRoundRect(
                color = windowGlow,
                topLeft = Offset(left + w * 0.20f, wallTop + wallH * 0.25f),
                size = Size(w * 0.14f, wallH * 0.3f),
                cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
            )
            drawRoundRect(
                color = windowGlow,
                topLeft = Offset(left + w * 0.66f, wallTop + wallH * 0.25f),
                size = Size(w * 0.14f, wallH * 0.3f),
                cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
            )
            // Flower bush accent
            drawCircle(accent, radius = w * 0.08f, center = Offset(left + w * 0.16f, top + h * 0.85f))
            drawCircle(accent, radius = w * 0.08f, center = Offset(left + w * 0.84f, top + h * 0.85f))
        }

        VisualShape.MANOR -> {
            // Multi-story eco loft with rooftop garden
            drawRoundRect(
                color = primary,
                topLeft = Offset(left + w * 0.14f, top + h * 0.22f),
                size = Size(w * 0.72f, h * 0.66f),
                cornerRadius = CornerRadius(w * 0.1f, w * 0.1f)
            )
            drawRoundRect(
                color = roof,
                topLeft = Offset(left + w * 0.10f, top + h * 0.15f),
                size = Size(w * 0.80f, h * 0.14f),
                cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
            )
            // Rooftop greenery
            drawCircle(accent, radius = w * 0.09f, center = Offset(left + w * 0.30f, top + h * 0.13f))
            drawCircle(accent, radius = w * 0.11f, center = Offset(left + w * 0.52f, top + h * 0.11f))
            drawCircle(accent, radius = w * 0.08f, center = Offset(left + w * 0.70f, top + h * 0.14f))
            // Windows grid
            for (wy in 0..1) {
                for (wx in 0..2) {
                    drawRoundRect(
                        color = windowGlow,
                        topLeft = Offset(left + w * (0.22f + wx * 0.21f), top + h * (0.34f + wy * 0.21f)),
                        size = Size(w * 0.13f, h * 0.13f),
                        cornerRadius = CornerRadius(w * 0.02f, w * 0.02f)
                    )
                }
            }
        }

        VisualShape.WINDMILL -> {
            // Tower body
            val tower = Path().apply {
                moveTo(left + w * 0.28f, top + h * 0.88f)
                lineTo(left + w * 0.36f, top + h * 0.26f)
                lineTo(left + w * 0.64f, top + h * 0.26f)
                lineTo(left + w * 0.72f, top + h * 0.88f)
                close()
            }
            drawPath(tower, primary)
            val cap = Path().apply {
                moveTo(left + w * 0.30f, top + h * 0.28f)
                lineTo(left + w * 0.50f, top + h * 0.10f)
                lineTo(left + w * 0.70f, top + h * 0.28f)
                close()
            }
            drawPath(cap, roof)
            val hub = Offset(left + w * 0.50f, top + h * 0.36f)
            rotate(degrees = (animTime * 42f + building.col * 30f) % 360f, pivot = hub) {
                for (arm in 0 until 4) {
                    rotate(degrees = arm * 90f, pivot = hub) {
                        drawRoundRect(
                            color = Color(0xFFFFF8E7),
                            topLeft = Offset(hub.x - w * 0.04f, hub.y - h * 0.34f),
                            size = Size(w * 0.08f, h * 0.30f),
                            cornerRadius = CornerRadius(w * 0.02f, w * 0.02f)
                        )
                    }
                }
            }
            drawCircle(roof, radius = w * 0.06f, center = hub)
        }

        VisualShape.CROP_FIELD -> {
            // Furrowed soil bed
            drawRoundRect(
                color = roof,
                topLeft = Offset(left + w * 0.05f, top + h * 0.12f),
                size = Size(w * 0.90f, h * 0.76f),
                cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
            )
            // Swaying crop rows
            val sway = sin(animTime * 2.4f + building.col * 0.7f + building.row * 0.5f) * w * 0.035f
            for (rIdx in 0..2) {
                val ry = top + h * (0.26f + rIdx * 0.22f)
                for (cIdx in 0..3) {
                    val cx = left + w * (0.18f + cIdx * 0.21f)
                    drawLine(
                        color = primary,
                        start = Offset(cx, ry + h * 0.10f),
                        end = Offset(cx + sway, ry - h * 0.06f),
                        strokeWidth = w * 0.08f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = accent,
                        radius = w * 0.065f,
                        center = Offset(cx + sway, ry - h * 0.07f)
                    )
                }
            }
        }

        VisualShape.ANIMAL_PEN -> {
            // Lush fenced pasture
            drawRoundRect(
                color = primary,
                topLeft = Offset(left + w * 0.05f, top + h * 0.12f),
                size = Size(w * 0.90f, h * 0.76f),
                cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
            )
            drawRoundRect(
                color = Color(0xFFEEE4CE),
                topLeft = Offset(left + w * 0.07f, top + h * 0.14f),
                size = Size(w * 0.86f, h * 0.72f),
                cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                style = Stroke(width = w * 0.05f)
            )
            // Small barn corner
            drawRoundRect(
                color = roof,
                topLeft = Offset(left + w * 0.14f, top + h * 0.16f),
                size = Size(w * 0.28f, h * 0.22f),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
            )
            // Two animated hopping/grazing animals
            for (a in 0..1) {
                val phase = animTime * 1.6f + a * 2.1f + building.col
                val ax = left + w * (0.36f + a * 0.30f) + sin(phase * 0.9f) * w * 0.07f
                val ay = top + h * (0.58f + a * 0.08f) - kotlin.math.abs(sin(phase * 2.2f)) * h * 0.05f
                drawOval(
                    color = accent,
                    topLeft = Offset(ax - w * 0.10f, ay - h * 0.07f),
                    size = Size(w * 0.20f, h * 0.14f)
                )
                drawCircle(
                    color = accent,
                    radius = w * 0.06f,
                    center = Offset(ax + w * 0.08f, ay - h * 0.05f)
                )
                drawCircle(
                    color = Color(0xFF3E2723),
                    radius = w * 0.025f,
                    center = Offset(ax - w * 0.02f, ay - h * 0.01f)
                )
            }
        }

        VisualShape.FACTORY -> {
            // Sawtooth / industrial cozy workshop
            drawRoundRect(
                color = primary,
                topLeft = Offset(left + w * 0.10f, top + h * 0.32f),
                size = Size(w * 0.80f, h * 0.56f),
                cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
            )
            // Twin sawtooth roof peaks
            for (p in 0..1) {
                val px = left + w * (0.08f + p * 0.40f)
                val peak = Path().apply {
                    moveTo(px, top + h * 0.34f)
                    lineTo(px + w * 0.22f, top + h * 0.14f)
                    lineTo(px + w * 0.44f, top + h * 0.34f)
                    close()
                }
                drawPath(peak, roof)
            }
            // Smokestack + animated steam
            drawRect(
                color = accent,
                topLeft = Offset(left + w * 0.70f, top + h * 0.08f),
                size = Size(w * 0.13f, h * 0.24f)
            )
            val puff = ((animTime * 0.6f + building.row * 0.3f) % 1f)
            drawCircle(
                color = Color.White.copy(alpha = (1f - puff) * 0.6f),
                radius = w * (0.06f + puff * 0.08f),
                center = Offset(left + w * 0.76f + puff * w * 0.08f, top + h * (0.05f - puff * 0.20f))
            )
            // Glowing workshop windows
            drawRoundRect(
                color = windowGlow,
                topLeft = Offset(left + w * 0.18f, top + h * 0.48f),
                size = Size(w * 0.22f, h * 0.20f),
                cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
            )
            drawRoundRect(
                color = Color(0xFF6D4C41),
                topLeft = Offset(left + w * 0.54f, top + h * 0.50f),
                size = Size(w * 0.22f, h * 0.38f),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
            )
        }

        VisualShape.CIVIC_HALL -> {
            drawRoundRect(
                color = primary,
                topLeft = Offset(left + w * 0.10f, top + h * 0.34f),
                size = Size(w * 0.80f, h * 0.54f),
                cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
            )
            // Clock / Dome Spire
            drawRoundRect(
                color = primary,
                topLeft = Offset(left + w * 0.36f, top + h * 0.16f),
                size = Size(w * 0.28f, h * 0.24f),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
            )
            drawArc(
                color = roof,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(left + w * 0.32f, top + h * 0.04f),
                size = Size(w * 0.36f, h * 0.26f)
            )
            drawCircle(accent, radius = w * 0.07f, center = Offset(left + w * 0.50f, top + h * 0.26f))
            // Columns
            for (colIdx in 0..3) {
                drawRect(
                    color = Color(0xFFE0D9C8),
                    topLeft = Offset(left + w * (0.18f + colIdx * 0.19f), top + h * 0.44f),
                    size = Size(w * 0.07f, h * 0.42f)
                )
            }
        }

        VisualShape.TRAIN_STATION -> {
            drawRoundRect(
                color = Color(0xFFD7CCC8),
                topLeft = Offset(left + w * 0.06f, top + h * 0.72f),
                size = Size(w * 0.88f, h * 0.16f),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
            )
            drawRoundRect(
                color = primary,
                topLeft = Offset(left + w * 0.12f, top + h * 0.32f),
                size = Size(w * 0.76f, h * 0.42f),
                cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
            )
            drawRoundRect(
                color = roof,
                topLeft = Offset(left + w * 0.06f, top + h * 0.18f),
                size = Size(w * 0.88f, h * 0.18f),
                cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
            )
            drawCircle(accent, radius = w * 0.08f, center = Offset(left + w * 0.50f, top + h * 0.48f))
        }

        VisualShape.HARBOR_PIER -> {
            // Wooden dock planks
            drawRoundRect(
                color = primary,
                topLeft = Offset(left + w * 0.12f, top + h * 0.36f),
                size = Size(w * 0.76f, h * 0.52f),
                cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
            )
            // Dock warehouse + lighthouse stripe
            drawRoundRect(
                color = accent,
                topLeft = Offset(left + w * 0.18f, top + h * 0.18f),
                size = Size(w * 0.42f, h * 0.36f),
                cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
            )
            drawRoundRect(
                color = roof,
                topLeft = Offset(left + w * 0.66f, top + h * 0.10f),
                size = Size(w * 0.16f, h * 0.44f),
                cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
            )
            val beaconPulse = 0.55f + 0.45f * sin(animTime * 3.5f)
            drawCircle(
                color = Color(0xFFFFEB3B).copy(alpha = beaconPulse),
                radius = w * 0.09f,
                center = Offset(left + w * 0.74f, top + h * 0.12f)
            )
        }

        VisualShape.PARK_TREES -> {
            // Soft park lawn
            drawRoundRect(
                color = primary.copy(alpha = 0.75f),
                topLeft = Offset(left + w * 0.05f, top + h * 0.10f),
                size = Size(w * 0.90f, h * 0.78f),
                cornerRadius = CornerRadius(w * 0.18f, w * 0.18f)
            )
            val sway = sin(animTime * 1.8f + building.col) * w * 0.025f
            val treeOffsets = listOf(
                Offset(left + w * 0.30f, top + h * 0.42f) to w * 0.20f,
                Offset(left + w * 0.68f, top + h * 0.36f) to w * 0.22f,
                Offset(left + w * 0.50f, top + h * 0.64f) to w * 0.21f
            )
            for ((pos, rad) in treeOffsets) {
                drawRect(
                    color = Color(0xFF6D4C41),
                    topLeft = Offset(pos.x - w * 0.04f, pos.y),
                    size = Size(w * 0.08f, h * 0.18f)
                )
                drawCircle(roof, radius = rad, center = Offset(pos.x + sway, pos.y - rad * 0.2f))
                drawCircle(accent, radius = rad * 0.72f, center = Offset(pos.x + sway - rad * 0.2f, pos.y - rad * 0.35f))
            }
        }

        VisualShape.FOUNTAIN -> {
            drawCircle(
                color = primary,
                radius = w * 0.40f,
                center = Offset(left + w * 0.50f, top + h * 0.54f)
            )
            drawCircle(
                color = accent,
                radius = w * 0.30f,
                center = Offset(left + w * 0.50f, top + h * 0.54f)
            )
            val splash = 0.6f + 0.4f * sin(animTime * 4.5f)
            drawCircle(
                color = roof.copy(alpha = splash),
                radius = w * (0.12f + 0.06f * splash),
                center = Offset(left + w * 0.50f, top + h * 0.50f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.8f),
                radius = w * 0.06f,
                center = Offset(left + w * 0.50f, top + h * (0.36f - 0.06f * splash))
            )
        }

        VisualShape.DECOR_MONUMENT -> {
            when (def.id) {
                "decor_ferris" -> {
                    val center = Offset(left + w * 0.50f, top + h * 0.44f)
                    val radius = w * 0.34f
                    // Support A-frame
                    drawLine(
                        color = Color(0xFF607D8B),
                        start = center,
                        end = Offset(left + w * 0.24f, top + h * 0.88f),
                        strokeWidth = w * 0.06f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color(0xFF607D8B),
                        start = center,
                        end = Offset(left + w * 0.76f, top + h * 0.88f),
                        strokeWidth = w * 0.06f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(roof, radius = radius, center = center, style = Stroke(width = w * 0.05f))
                    val rot = animTime * 0.7f
                    val cabinColors = listOf(primary, accent, roof, Color(0xFFAB47BC), Color(0xFF66BB6A), Color(0xFFFFB300))
                    for (i in 0 until 6) {
                        val angle = rot + i * (PI.toFloat() / 3f)
                        val cx = center.x + cos(angle) * radius
                        val cy = center.y + sin(angle) * radius
                        drawLine(Color.White.copy(alpha = 0.7f), center, Offset(cx, cy), strokeWidth = w * 0.025f)
                        drawCircle(cabinColors[i], radius = w * 0.07f, center = Offset(cx, cy))
                    }
                }
                "decor_balloon" -> {
                    val bob = sin(animTime * 1.8f) * h * 0.06f
                    val bCenter = Offset(left + w * 0.50f, top + h * 0.34f + bob)
                    drawLine(
                        color = Color(0xFF8D6E63),
                        start = Offset(bCenter.x, bCenter.y + h * 0.16f),
                        end = Offset(left + w * 0.50f, top + h * 0.82f),
                        strokeWidth = w * 0.03f
                    )
                    drawCircle(primary, radius = w * 0.26f, center = bCenter)
                    drawArc(
                        color = accent,
                        startAngle = -60f,
                        sweepAngle = 120f,
                        useCenter = true,
                        topLeft = Offset(bCenter.x - w * 0.26f, bCenter.y - w * 0.26f),
                        size = Size(w * 0.52f, w * 0.52f)
                    )
                    drawRoundRect(
                        color = Color(0xFF795548),
                        topLeft = Offset(left + w * 0.42f, top + h * 0.76f),
                        size = Size(w * 0.16f, h * 0.12f),
                        cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
                    )
                }
                else -> {
                    // Heritage Clock Tower
                    drawRoundRect(
                        color = primary,
                        topLeft = Offset(left + w * 0.32f, top + h * 0.26f),
                        size = Size(w * 0.36f, h * 0.62f),
                        cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
                    )
                    val spire = Path().apply {
                        moveTo(left + w * 0.28f, top + h * 0.28f)
                        lineTo(left + w * 0.50f, top + h * 0.04f)
                        lineTo(left + w * 0.72f, top + h * 0.28f)
                        close()
                    }
                    drawPath(spire, roof)
                    drawCircle(accent, radius = w * 0.10f, center = Offset(left + w * 0.50f, top + h * 0.42f))
                }
            }
        }

        VisualShape.TERRAIN_BRUSH -> Unit
    }

    // Gentle golden ready sparkle for farms/animals/factories
    if (def.producesGood != null && building.readyCount > 0) {
        val pulse = 0.65f + 0.35f * sin(animTime * 4f + building.col)
        drawCircle(
            color = Color(0xFFFFD54F).copy(alpha = pulse),
            radius = w * 0.11f,
            center = Offset(left + w * 0.86f, top + h * 0.16f)
        )
        drawCircle(
            color = Color.White,
            radius = w * 0.05f,
            center = Offset(left + w * 0.86f, top + h * 0.16f)
        )
    }
}
