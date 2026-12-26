package com.example.game.ui.canvas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.example.game.model.BOARD_HEIGHT
import com.example.game.model.BOARD_WIDTH
import com.example.game.model.BoardScrew
import com.example.game.model.EmptyHole
import com.example.game.model.FloatingText
import com.example.game.model.FlyingScrewAnim
import com.example.game.model.GraphicsQuality
import com.example.game.model.HoleFlash
import com.example.game.model.Particle
import com.example.game.model.PlankShape
import com.example.game.model.ScrewColor
import com.example.game.model.ScrewSkin
import com.example.game.model.WoodPlank
import com.example.game.model.WoodTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// ---- Pre-allocated reusable drawing constants & caches (zero per-frame GC churn) ----

private val SHADOW_BLACK_42 = Color(0x6B000000)
private val SHADOW_BLACK_55 = Color(0x8C000000)
private val SHADOW_BLACK_45 = Color(0x73000000)
private val SHADOW_BLACK_25 = Color(0x40000000)
private val WHITE_22 = Color(0x38FFFFFF)
private val WHITE_65 = Color(0xA6FFFFFF)
private val WHITE_92 = Color(0xEBFFFFFF)
private val BLOCKED_VEIL = Color(0x5518100A)
private val LOCK_BG = Color(0xFF2B1A0F)
private val LOCK_GOLD = Color(0xFFE8B44C)
private val LOCK_BRIGHT = Color(0xFFFFD875)
private val REVEAL_BG = Color(0xFF1A3A4A)
private val REVEAL_CYAN = Color(0xFF7BE8FF)
private val HINT_YELLOW = Color(0xFFFFDF6B)
private val REMOVER_RED = Color(0xFFFF6B6B)
private val HOLE_HIGHLIGHT = Color(0xFFFFE082)
private val BADGE_SHAPE_WHITE = Color(0xEBFFFFFF)
private val HOLE_INNER_BRUSH = Brush.radialGradient(
    listOf(Color(0xFF0E0704), Color(0xFF28170D)),
    center = Offset(0f, 4f),
    radius = 30f
)

private val RAINBOW_COLORS = listOf(
    Color(0xFFFF6B8B),
    Color(0xFFFFD86B),
    Color(0xFF5EE89E),
    Color(0xFF5AB8FF),
    Color(0xFFC27AFF),
    Color(0xFFFF6B8B)
)

// Cached static Path & Shader builders scoped to BoardRenderer
private class BoardRenderCache {
    private val plankPathCache = HashMap<Long, Path>(32)
    private val grainPathCache = HashMap<Long, List<Path>>(24)
    private val colorBrushCache = HashMap<Int, Brush>(8)
    private val skinBrushCache = HashMap<String, Brush>(8)
    private val textLayoutCache = HashMap<String, TextLayoutResult>(24)
    private val badgePathCache = HashMap<Int, Path>(4)

    fun getPlankPath(shape: PlankShape, width: Float, height: Float): Path {
        val key = (shape.ordinal.toLong() shl 40) or
            ((width.roundToInt().toLong() and 0xFFFFF) shl 20) or
            (height.roundToInt().toLong() and 0xFFFFF)
        return plankPathCache.getOrPut(key) {
            buildPlankPath(shape, width / 2f, height / 2f)
        }
    }

    fun getGrainPaths(shape: PlankShape, width: Float, height: Float, count: Int): List<Path> {
        if (shape != PlankShape.BEAM && shape != PlankShape.PETAL) return emptyList()
        val key = (count.toLong() shl 40) or
            ((width.roundToInt().toLong() and 0xFFFFF) shl 20) or
            (height.roundToInt().toLong() and 0xFFFFF)
        return grainPathCache.getOrPut(key) {
            val hw = width / 2f
            val hh = height / 2f
            List(count) { idx ->
                val i = idx + 1
                val gy = -hh + (2f * hh * i) / (count + 1)
                val wave = if (i % 2 == 0) 6f else -5f
                Path().apply {
                    moveTo(-hw * 0.78f, gy)
                    quadraticTo(0f, gy + wave, hw * 0.78f, gy - wave * 0.35f)
                }
            }
        }
    }

    // Local-origin radial shader (used inside translate(x, y)) — zero per-frame Shader allocation!
    fun getCollarBrush(color: ScrewColor): Brush = colorBrushCache.getOrPut(color.id) {
        val r = 34f
        Brush.radialGradient(
            listOf(color.highlight, color.base, color.shadow),
            center = Offset(-r * 0.2f, -r * 0.2f),
            radius = r * 1.2f
        )
    }

    fun getSkinBrush(skin: ScrewSkin): Brush = skinBrushCache.getOrPut(skin.id) {
        val capR = 34f * 0.74f
        if (skin.isRainbow) {
            Brush.sweepGradient(RAINBOW_COLORS, center = Offset.Zero)
        } else {
            Brush.radialGradient(
                listOf(skin.rimLight, skin.rimMid, skin.rimDark),
                center = Offset(-capR * 0.32f, -capR * 0.32f),
                radius = capR * 1.45f
            )
        }
    }

    fun getBadgePath(shapeId: Int, r: Float): Path = badgePathCache.getOrPut(shapeId) {
        Path().apply {
            when (shapeId) {
                1 -> {
                    moveTo(0f, -r); lineTo(r, 0f); lineTo(0f, r); lineTo(-r, 0f); close()
                }
                3 -> {
                    moveTo(0f, -r * 0.9f); lineTo(r * 0.95f, r * 0.75f); lineTo(-r * 0.95f, r * 0.75f); close()
                }
            }
        }
    }

    fun getCachedText(
        key: String,
        measure: () -> TextLayoutResult
    ): TextLayoutResult = textLayoutCache.getOrPut(key) {
        if (textLayoutCache.size > 48) textLayoutCache.clear()
        measure()
    }
}

/**
 * Renders the static wooden board frame, recessed slats, bevel sheen, and brass corner rivets
 * once into an offscreen ImageBitmap so each frame blits it in a single GPU draw call!
 */
private fun bakeBoardFrameBitmap(theme: WoodTheme, quality: GraphicsQuality): ImageBitmap {
    val w = (BOARD_WIDTH * quality.boardCacheScale).roundToInt().coerceAtLeast(320)
    val h = (BOARD_HEIGHT * quality.boardCacheScale).roundToInt().coerceAtLeast(400)
    val bitmap = ImageBitmap(w, h)
    val canvas = ComposeCanvas(bitmap)
    val drawScope = CanvasDrawScope()

    drawScope.draw(
        density = Density(1f),
        layoutDirection = LayoutDirection.Ltr,
        canvas = canvas,
        size = Size(w.toFloat(), h.toFloat())
    ) {
        val sx = w / BOARD_WIDTH
        val sy = h / BOARD_HEIGHT
        withTransform({ scale(sx, sy, Offset.Zero) }) {
            val margin = 22f
            val cr = CornerRadius(48f, 48f)

            // Outer ambient shadow (simplified in PERFORMANCE mode)
            if (quality != GraphicsQuality.PERFORMANCE) {
                drawRoundRect(
                    color = SHADOW_BLACK_42,
                    topLeft = Offset(margin - 6f, margin + 12f),
                    size = Size(BOARD_WIDTH - margin * 2f + 12f, BOARD_HEIGHT - margin * 2f),
                    cornerRadius = cr
                )
            }

            // Solid outer frame
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(theme.boardBevel.copy(alpha = 0.85f), theme.boardFrame)
                ),
                topLeft = Offset(margin, margin),
                size = Size(BOARD_WIDTH - margin * 2f, BOARD_HEIGHT - margin * 2f),
                cornerRadius = cr
            )

            // Recessed pegboard surface
            val inner = 48f
            val innerW = BOARD_WIDTH - inner * 2f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(
                        lerp(theme.boardSurface, Color.Black, 0.22f),
                        theme.boardSurface,
                        lerp(theme.boardSurface, Color.Black, 0.30f)
                    )
                ),
                topLeft = Offset(inner, inner),
                size = Size(innerW, BOARD_HEIGHT - inner * 2f),
                cornerRadius = CornerRadius(34f, 34f)
            )

            // Subtle vertical wood grain slats
            val slatCount = 6
            val slatW = innerW / slatCount
            for (i in 1 until slatCount) {
                val x = inner + i * slatW
                drawLine(
                    color = Color.Black.copy(alpha = 0.16f),
                    start = Offset(x, inner + 16f),
                    end = Offset(x, BOARD_HEIGHT - inner - 16f),
                    strokeWidth = 2.5f
                )
                if (quality != GraphicsQuality.PERFORMANCE) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.045f),
                        start = Offset(x + 2.5f, inner + 16f),
                        end = Offset(x + 2.5f, BOARD_HEIGHT - inner - 16f),
                        strokeWidth = 1.5f
                    )
                }
            }

            // Subtle inner bevel highlight
            drawRoundRect(
                color = Color.White.copy(alpha = 0.07f),
                topLeft = Offset(inner, inner),
                size = Size(innerW, BOARD_HEIGHT - inner * 2f),
                cornerRadius = CornerRadius(34f, 34f),
                style = Stroke(width = 3f)
            )

            // Brass corner rivets
            val rivetPositions = arrayOf(
                Offset(58f, 58f),
                Offset(BOARD_WIDTH - 58f, 58f),
                Offset(58f, BOARD_HEIGHT - 58f),
                Offset(BOARD_WIDTH - 58f, BOARD_HEIGHT - 58f)
            )
            rivetPositions.forEach { pos ->
                drawCircle(Color.Black.copy(alpha = 0.35f), radius = 11f, center = pos + Offset(1f, 2f))
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFFFFE599), theme.accent, Color(0xFF6B4713)),
                        center = pos - Offset(3f, 3f),
                        radius = 12f
                    ),
                    radius = 9f,
                    center = pos
                )
            }
        }
    }
    return bitmap
}

private data class LayerSnapshot(
    val planksByLayer: Array<List<WoodPlank>>,
    val screwsByLayer: Array<List<BoardScrew>>,
    val parkedScrews: List<BoardScrew>,
    val lockedScrewIds: Set<Int>,
    val screwsById: Map<Int, BoardScrew>,
    val socketCoords: List<Offset>
)

@Composable
fun TimberBoardCanvas(
    theme: WoodTheme,
    skin: ScrewSkin,
    quality: GraphicsQuality,
    planks: List<WoodPlank>,
    screws: List<BoardScrew>,
    emptyHoles: List<EmptyHole>,
    flyingScrews: List<FlyingScrewAnim>,
    particles: List<Particle>,
    floatingTexts: List<FloatingText>,
    holeFlashes: List<HoleFlash> = emptyList(),
    hintScrewId: Int?,
    revealOrder: List<Int>,
    selectedTrayScrewId: Int?,
    removerActive: Boolean,
    shakeOffsetX: Float,
    shakeOffsetY: Float,
    cameraZoom: Float = 1f,
    cameraFocusX: Float = BOARD_WIDTH / 2f,
    cameraFocusY: Float = BOARD_HEIGHT / 2f,
    debugMode: Boolean,
    timeSeconds: Float,
    onBoardTap: (boardX: Float, boardY: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val renderCache = remember { BoardRenderCache() }

    // Bake static wooden board background once per theme + quality tier!
    val boardBitmap = remember(theme, quality) {
        bakeBoardFrameBitmap(theme, quality)
    }

    // Pre-compute layer grouping, ownerLayer, lock state, and socket coords ONLY when planks/screws change
    val layerSnap = remember(planks, screws) {
        val screwMap = HashMap<Int, BoardScrew>(screws.size)
        val activeIds = HashSet<Int>(screws.size)
        val sockets = ArrayList<Offset>(screws.size)
        val parked = ArrayList<BoardScrew>(4)
        for (i in screws.indices) {
            val s = screws[i]
            screwMap[s.id] = s
            if (!s.isRemoved && !s.isInTray) {
                if (s.isParkedInHoleId == null) {
                    activeIds.add(s.id)
                } else {
                    parked.add(s)
                }
            }
            if (s.isParkedInHoleId == null) sockets.add(Offset(s.x, s.y))
        }

        val pBuckets = Array<MutableList<WoodPlank>>(4) { ArrayList(4) }
        val ownerMap = HashMap<Int, Int>(screws.size)
        for (i in planks.indices) {
            val p = planks[i]
            if (!p.isCleared) {
                val l = p.layer.coerceIn(0, 3)
                pBuckets[l].add(p)
                for (h in p.holes) {
                    val sid = h.screwId ?: continue
                    val prev = ownerMap[sid] ?: -1
                    if (l > prev) ownerMap[sid] = l
                }
            }
        }

        val sBuckets = Array<MutableList<BoardScrew>>(4) { ArrayList(6) }
        val lockedSet = HashSet<Int>(4)
        for (i in screws.indices) {
            val s = screws[i]
            if (!s.isRemoved && !s.isInTray && s.isParkedInHoleId == null) {
                val l = (ownerMap[s.id] ?: 0).coerceIn(0, 3)
                sBuckets[l].add(s)
                if (s.lockedByScrewId != null && s.lockedByScrewId in activeIds) {
                    lockedSet.add(s.id)
                }
            }
        }

        LayerSnapshot(
            planksByLayer = Array(4) { pBuckets[it] },
            screwsByLayer = Array(4) { sBuckets[it] },
            parkedScrews = parked,
            lockedScrewIds = lockedSet,
            screwsById = screwMap,
            socketCoords = sockets
        )
    }

    val dstSize = remember { IntSize(BOARD_WIDTH.roundToInt(), BOARD_HEIGHT.roundToInt()) }
    val highlightHoles = selectedTrayScrewId != null
    val revealMap = remember(revealOrder) {
        if (revealOrder.isEmpty()) emptyMap()
        else revealOrder.mapIndexed { idx, id -> id to (idx + 1) }.toMap()
    }
    val flyingIds = if (flyingScrews.isEmpty()) emptySet() else flyingScrews.map { it.screwId }.toSet()

    val latestCamZoom by rememberUpdatedState(cameraZoom)
    val latestCamFocusX by rememberUpdatedState(cameraFocusX)
    val latestCamFocusY by rememberUpdatedState(cameraFocusY)
    val latestOnTap by rememberUpdatedState(onBoardTap)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val baseScale = min(size.width / BOARD_WIDTH, size.height / BOARD_HEIGHT)
                    val baseOx = (size.width - BOARD_WIDTH * baseScale) / 2f
                    val baseOy = (size.height - BOARD_HEIGHT * baseScale) / 2f
                    // Exact inverse of the live camera zoom + focus pan transform
                    val z = latestCamZoom.coerceIn(1f, 1.08f)
                    val fx = latestCamFocusX
                    val fy = latestCamFocusY
                    val unscaledX = (offset.x - baseOx) / baseScale
                    val unscaledY = (offset.y - baseOy) / baseScale
                    val bx = (unscaledX - BOARD_WIDTH / 2f) / z + fx
                    val by = (unscaledY - BOARD_HEIGHT / 2f) / z + fy
                    if (bx in 0f..BOARD_WIDTH && by in 0f..BOARD_HEIGHT) {
                        latestOnTap(bx, by)
                    }
                }
            }
    ) {
        val baseScale = min(size.width / BOARD_WIDTH, size.height / BOARD_HEIGHT)
        val boardPxW = BOARD_WIDTH * baseScale
        val boardPxH = BOARD_HEIGHT * baseScale
        val ox = (size.width - boardPxW) / 2f + shakeOffsetX * baseScale
        val oy = (size.height - boardPxH) / 2f + shakeOffsetY * baseScale
        val z = cameraZoom.coerceIn(1f, 1.08f)
        val bevelColor = theme.boardBevel.copy(alpha = 0.35f)
        val emptyBevel = theme.boardBevel.copy(alpha = 0.65f)
        val strokeThin = Stroke(width = 2.5f)
        val strokeHole = Stroke(width = 3.5f)

        withTransform({
            translate(left = ox, top = oy)
            scale(scaleX = baseScale, scaleY = baseScale, pivot = Offset.Zero)
            // Subtle symmetric camera focus transform (matches pointerInput inverse mapping exactly!)
            translate(left = BOARD_WIDTH / 2f, top = BOARD_HEIGHT / 2f)
            scale(scaleX = z, scaleY = z, pivot = Offset.Zero)
            translate(left = -cameraFocusX, top = -cameraFocusY)
        }) {
            // 1. Single GPU blit for the entire static wooden board frame + slats + rivets!
            drawImage(
                image = boardBitmap,
                dstOffset = IntOffset.Zero,
                dstSize = dstSize
            )

            // 2. Empty mounting holes
            for (i in emptyHoles.indices) {
                drawEmptyHoleFast(emptyHoles[i], theme, emptyBevel, strokeHole, highlightHoles, quality, timeSeconds)
            }

            // 3. Recessed backboard pin-holes
            val sockets = layerSnap.socketCoords
            for (i in sockets.indices) {
                val pos = sockets[i]
                drawCircle(SHADOW_BLACK_45, radius = 25f, center = pos)
                drawCircle(bevelColor, radius = 27f, center = pos, style = strokeThin)
            }

            // 4. Layered wooden planks + screws (O(N), zero sorting or filtering per frame!)
            var liftedScrew: BoardScrew? = null
            var liftedLocked = false
            for (layer in 0..3) {
                val layerPlanks = layerSnap.planksByLayer[layer]
                for (i in layerPlanks.indices) {
                    drawWoodPlankCached(layerPlanks[i], theme, quality, renderCache, layerSnap.screwsById, debugMode)
                }
                val layerScrews = layerSnap.screwsByLayer[layer]
                for (i in layerScrews.indices) {
                    val s = layerScrews[i]
                    if (s.id in flyingIds) continue
                    if (s.id == selectedTrayScrewId || s.liftProgress > 0.02f) {
                        liftedScrew = s
                        liftedLocked = s.id in layerSnap.lockedScrewIds
                        // Show recessed socket under the lifting/picked-up screw
                        drawCircle(SHADOW_BLACK_55, radius = 25f, center = Offset(s.x, s.y))
                        drawCircle(emptyBevel, radius = 27f, center = Offset(s.x, s.y), style = strokeThin)
                        continue
                    }
                    val sx = if (s.shakeTimer > 0f) s.x + sin(s.shakeTimer * 48f) * 9f else s.x
                    drawRealisticScrewCached(
                        x = sx,
                        y = s.y,
                        scaleRatio = 1f,
                        color = s.color,
                        skin = skin,
                        spinAngle = s.spinAngle,
                        isBlocked = s.isBlocked,
                        isLocked = s.id in layerSnap.lockedScrewIds,
                        isHint = hintScrewId == s.id,
                        isSelected = false,
                        revealBadge = revealMap[s.id],
                        removerHighlight = removerActive && !s.isBlocked,
                        quality = quality,
                        timeSeconds = timeSeconds,
                        cache = renderCache,
                        textMeasurer = textMeasurer
                    )
                }
            }

            // 5. Screws parked in empty board holes
            val parked = layerSnap.parkedScrews
            for (i in parked.indices) {
                val s = parked[i]
                if (s.id in flyingIds) continue
                if (s.id == selectedTrayScrewId || s.liftProgress > 0.02f) {
                    liftedScrew = s
                    liftedLocked = false
                    continue
                }
                drawRealisticScrewCached(
                    x = s.x,
                    y = s.y,
                    scaleRatio = 0.88f,
                    color = s.color,
                    skin = skin,
                    spinAngle = s.spinAngle,
                    isBlocked = false,
                    isLocked = false,
                    isHint = hintScrewId == s.id,
                    isSelected = false,
                    revealBadge = null,
                    removerHighlight = removerActive,
                    quality = quality,
                    timeSeconds = timeSeconds,
                    cache = renderCache,
                    textMeasurer = textMeasurer
                )
            }

            // 5b. Draw the currently lifting / held screw smoothly interpolated via liftProgress
            liftedScrew?.let { s ->
                val lift = easeOutCubic(s.liftProgress.coerceIn(0f, 1f))
                val bob = if (quality.fullGlowPulses && lift > 0.9f) sin(timeSeconds * 5.2f) * 2.4f else 0f
                drawRealisticScrewCached(
                    x = s.x,
                    y = s.y - 11f * lift + bob,
                    scaleRatio = 1f + 0.19f * lift,
                    color = s.color,
                    skin = skin,
                    spinAngle = s.spinAngle,
                    isBlocked = false,
                    isLocked = liftedLocked,
                    isHint = false,
                    isSelected = s.id == selectedTrayScrewId || lift > 0.15f,
                    revealBadge = revealMap[s.id],
                    removerHighlight = false,
                    quality = quality,
                    timeSeconds = timeSeconds,
                    cache = renderCache,
                    textMeasurer = textMeasurer
                )
            }

            // 6. Controlled screw glides into holes (low grounded arc, natural tightening rotation)
            for (i in flyingScrews.indices) {
                val anim = flyingScrews[i]
                val t = easeInOutCubic(anim.progress)
                val sinT = sin(t * PI).toFloat()
                val arcHeight = if (anim.toBin) 54f else 22f
                val fx = anim.startX + (anim.endX - anim.startX) * t
                val fy = anim.startY + (anim.endY - anim.startY) * t - sinT * arcHeight
                val ratio = (1f + sinT * (if (anim.toBin) 0.18f else 0.13f)) * (if (anim.toBin) (1f - t * 0.45f) else 1f)
                val spin = anim.startSpin + (anim.endSpin - anim.startSpin) * t
                drawRealisticScrewCached(
                    x = fx,
                    y = fy,
                    scaleRatio = ratio,
                    color = anim.color,
                    skin = skin,
                    spinAngle = spin,
                    isBlocked = false,
                    isLocked = false,
                    isHint = false,
                    isSelected = false,
                    revealBadge = null,
                    removerHighlight = false,
                    quality = quality,
                    timeSeconds = timeSeconds,
                    cache = renderCache,
                    textMeasurer = textMeasurer
                )
            }

            // 6b. Subtle seating & combo glow rings
            for (i in holeFlashes.indices) {
                val fl = holeFlashes[i]
                val frac = (1f - fl.life / fl.maxLife).coerceIn(0f, 1f)
                val eased = easeOutCubic(frac)
                val alpha = (1f - eased) * 0.72f
                val r = 24f + (fl.maxRadius - 24f) * eased
                drawCircle(
                    color = fl.color.copy(alpha = alpha),
                    radius = r,
                    center = Offset(fl.x, fl.y),
                    style = Stroke(width = (5.5f * (1f - eased * 0.6f)).coerceAtLeast(1.5f))
                )
            }

            // 7. Subtle wood dust & metallic 4-point spark glints
            for (i in particles.indices) {
                val pt = particles[i]
                val alpha = (pt.life / pt.maxLife).coerceIn(0f, 1f)
                rotate(degrees = pt.rotation, pivot = Offset(pt.x, pt.y)) {
                    if (pt.isSpark) {
                        val arm = pt.size * 0.92f
                        val c = pt.color.copy(alpha = alpha)
                        drawLine(c, Offset(pt.x - arm, pt.y), Offset(pt.x + arm, pt.y), strokeWidth = 2.2f, cap = StrokeCap.Round)
                        drawLine(c, Offset(pt.x, pt.y - arm), Offset(pt.x, pt.y + arm), strokeWidth = 2.2f, cap = StrokeCap.Round)
                        drawCircle(color = WHITE_92.copy(alpha = alpha * 0.9f), radius = pt.size * 0.25f, center = Offset(pt.x, pt.y))
                    } else {
                        drawRoundRect(
                            color = pt.color.copy(alpha = alpha * 0.84f),
                            topLeft = Offset(pt.x - pt.size * 0.6f, pt.y - pt.size * 0.32f),
                            size = Size(pt.size * 1.2f, pt.size * 0.64f),
                            cornerRadius = CornerRadius(3.5f, 3.5f)
                        )
                    }
                }
            }

            // 8. Floating score / combo text (cached layout!)
            for (i in floatingTexts.indices) {
                val ft = floatingTexts[i]
                val alpha = (ft.life / ft.maxLife).coerceIn(0f, 1f)
                val layout = renderCache.getCachedText("ft_${ft.text}") {
                    textMeasurer.measure(
                        text = ft.text,
                        style = TextStyle(color = ft.color, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
                    )
                }
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(ft.x - layout.size.width / 2f, ft.y - layout.size.height / 2f),
                    alpha = alpha
                )
            }

            // 9. Optional Debug Inspector overlay (cached text layouts!)
            if (debugMode) {
                for (layer in 0..3) {
                    val ps = layerSnap.planksByLayer[layer]
                    for (i in ps.indices) {
                        val p = ps[i]
                        val lbl = "P${p.id} L${p.layer} ${p.colorGroup.label.take(2)}"
                        val m = renderCache.getCachedText("dbg_$lbl") {
                            textMeasurer.measure(lbl, TextStyle(color = Color.Yellow, fontSize = 18.sp, fontWeight = FontWeight.Bold))
                        }
                        drawText(m, topLeft = Offset(p.x - m.size.width / 2f, p.y - 12f))
                    }
                    val ss = layerSnap.screwsByLayer[layer]
                    for (i in ss.indices) {
                        val s = ss[i]
                        val lbl = "S${s.id}${if (s.isBlocked) "!" else ""}"
                        val m = renderCache.getCachedText("dbgs_$lbl") {
                            textMeasurer.measure(lbl, TextStyle(color = if (s.isBlocked) Color.Red else Color.Cyan, fontSize = 16.sp, fontWeight = FontWeight.Bold))
                        }
                        drawText(m, topLeft = Offset(s.x - m.size.width / 2f, s.y - 54f))
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawEmptyHoleFast(
    hole: EmptyHole,
    theme: WoodTheme,
    bevelColor: Color,
    strokeHole: Stroke,
    highlight: Boolean,
    quality: GraphicsQuality,
    timeSeconds: Float
) {
    val activeHighlight = highlight && !hole.isCovered && hole.occupiedByScrewId == null
    val pulse = if (activeHighlight && quality.fullGlowPulses) {
        0.55f + 0.45f * sin(timeSeconds * 7.5f)
    } else if (activeHighlight) 0.9f else 0f

    withTransform({ translate(hole.x, hole.y) }) {
        if (pulse > 0f && quality.fullGlowPulses) {
            drawCircle(
                color = HOLE_HIGHLIGHT.copy(alpha = 0.30f * pulse),
                radius = 48f + pulse * 8f,
                center = Offset.Zero
            )
        }
        drawCircle(color = SHADOW_BLACK_55, radius = 29f, center = Offset.Zero)
        drawCircle(brush = HOLE_INNER_BRUSH, radius = 24f, center = Offset.Zero)
        if (activeHighlight) {
            drawCircle(
                color = HOLE_HIGHLIGHT.copy(alpha = 0.28f + 0.22f * pulse),
                radius = 12f,
                center = Offset.Zero
            )
        }
        drawCircle(
            color = if (activeHighlight) HOLE_HIGHLIGHT else bevelColor,
            radius = 29f,
            center = Offset.Zero,
            style = if (activeHighlight) Stroke(width = 5.5f) else strokeHole
        )
    }
}

private fun DrawScope.drawWoodPlankCached(
    plank: WoodPlank,
    theme: WoodTheme,
    quality: GraphicsQuality,
    cache: BoardRenderCache,
    screwsById: Map<Int, BoardScrew>,
    debugMode: Boolean
) {
    val hh = plank.height / 2f
    val shift = plank.woodToneShift

    val cLight = if (shift >= 0f) lerp(theme.plankLight, Color.White, shift * 0.65f)
    else lerp(theme.plankLight, Color.Black, -shift * 0.5f)
    val cMid = if (shift >= 0f) lerp(theme.plankMid, theme.plankLight, shift)
    else lerp(theme.plankMid, theme.plankDark, -shift)
    val cDark = if (shift >= 0f) lerp(theme.plankDark, theme.plankMid, shift * 0.5f)
    else lerp(theme.plankDark, Color.Black, -shift * 0.5f)

    val tintedLight = lerp(cLight, plank.colorGroup.base, 0.22f).copy(alpha = plank.alpha)
    val tintedMid = lerp(cMid, plank.colorGroup.base, 0.16f).copy(alpha = plank.alpha)
    val tintedDark = lerp(cDark, plank.colorGroup.shadow, 0.22f).copy(alpha = plank.alpha)

    val shapePath = cache.getPlankPath(plank.shape, plank.width, plank.height)

    withTransform({
        translate(left = plank.x, top = plank.y)
        rotate(degrees = plank.angle, pivot = Offset.Zero)
    }) {
        // Soft layered cast shadow (skipped extra pass on PERFORMANCE tier? Keep 1 crisp shadow!)
        val shadowOffset = if (quality == GraphicsQuality.PERFORMANCE) 7f + plank.layer * 3f else 9f + plank.layer * 6f
        translate(left = shadowOffset * 0.45f, top = shadowOffset) {
            drawPath(
                path = shapePath,
                color = Color.Black.copy(alpha = (0.28f + plank.layer * 0.05f) * plank.alpha)
            )
        }

        // Bottom beveled thickness lip (3D slab feel)
        if (quality != GraphicsQuality.PERFORMANCE) {
            translate(left = 0f, top = 7f) {
                drawPath(path = shapePath, color = tintedDark)
            }
        }

        // Main wood plank body
        drawPath(
            path = shapePath,
            brush = Brush.verticalGradient(
                colors = listOf(tintedLight, tintedMid, tintedDark),
                startY = -hh,
                endY = hh
            )
        )

        // Cached organic wood grain striations scaled by GraphicsQuality
        val grainPaths = cache.getGrainPaths(plank.shape, plank.width, plank.height, quality.grainLinesBeam)
        if (grainPaths.isNotEmpty()) {
            val grainColor = theme.grainLine.copy(alpha = theme.grainLine.alpha * plank.alpha)
            val grainStroke = Stroke(width = 2.6f, cap = StrokeCap.Round)
            for (i in grainPaths.indices) {
                drawPath(grainPaths[i], color = grainColor, style = grainStroke)
            }
        }

        // Color-matched inlay badge
        drawCircle(SHADOW_BLACK_25.copy(alpha = 0.25f * plank.alpha), radius = 18f, center = Offset(0f, 1.5f))
        drawCircle(plank.colorGroup.base.copy(alpha = 0.88f * plank.alpha), radius = 15f, center = Offset.Zero)
        drawCircle(
            plank.colorGroup.highlight.copy(alpha = 0.7f * plank.alpha),
            radius = 15f,
            center = Offset.Zero,
            style = Stroke(width = 2.2f)
        )
        drawColorShapeIconCached(plank.colorGroup, cache, 6.8f, BADGE_SHAPE_WHITE.copy(alpha = 0.92f * plank.alpha))

        // Crisp beveled edge outline
        drawPath(
            path = shapePath,
            color = if (plank.bounceFlash > 0f) Color.White.copy(alpha = plank.bounceFlash * plank.alpha)
            else WHITE_22.copy(alpha = 0.22f * plank.alpha),
            style = Stroke(width = if (plank.bounceFlash > 0f) 4.5f else 3f)
        )

        // Bored wood holes
        val holes = plank.holes
        for (i in holes.indices) {
            val hole = holes[i]
            val hPos = Offset(hole.lx, hole.ly)
            drawCircle(SHADOW_BLACK_55.copy(alpha = 0.55f * plank.alpha), radius = 24f, center = hPos)
            drawCircle(WHITE_22.copy(alpha = 0.22f * plank.alpha), radius = 26f, center = hPos, style = Stroke(width = 2.5f))
            if (debugMode) {
                val s = hole.screwId?.let { screwsById[it] }
                if (s != null) {
                    drawCircle(if (s.isRemoved) Color.Green else Color.Yellow, radius = 6f, center = hPos)
                }
            }
        }
    }
}

private fun buildPlankPath(shape: PlankShape, hw: Float, hh: Float): Path {
    val path = Path()
    when (shape) {
        PlankShape.BEAM -> {
            val r = minOf(hh * 0.9f, 34f)
            path.addRoundRect(RoundRect(-hw, -hh, hw, hh, CornerRadius(r, r)))
        }
        PlankShape.PETAL -> {
            path.addRoundRect(RoundRect(-hw, -hh, hw, hh, CornerRadius(hh * 0.95f, hh * 0.95f)))
        }
        PlankShape.DIAMOND -> {
            path.moveTo(0f, -hh)
            path.lineTo(hw, 0f)
            path.lineTo(0f, hh)
            path.lineTo(-hw, 0f)
            path.close()
        }
        PlankShape.TRIANGLE -> {
            path.moveTo(0f, -hh)
            path.lineTo(hw, hh * 0.92f)
            path.quadraticTo(0f, hh * 1.05f, -hw, hh * 0.92f)
            path.close()
        }
        PlankShape.RING -> {
            val outer = Path().apply { addOval(Rect(-hw, -hh, hw, hh)) }
            val inner = Path().apply { addOval(Rect(-hw * 0.56f, -hh * 0.56f, hw * 0.56f, hh * 0.56f)) }
            path.op(outer, inner, PathOperation.Difference)
        }
        PlankShape.HEART -> {
            path.moveTo(0f, hh * 0.85f)
            path.cubicTo(-hw * 1.15f, hh * 0.15f, -hw * 1.05f, -hh * 0.95f, 0f, -hh * 0.35f)
            path.cubicTo(hw * 1.05f, -hh * 0.95f, hw * 1.15f, hh * 0.15f, 0f, hh * 0.85f)
            path.close()
        }
        PlankShape.STAR -> {
            val points = 5
            for (i in 0 until points * 2) {
                val r = if (i % 2 == 0) hw else hw * 0.52f
                val a = -PI / 2.0 + i * PI / points
                val px = (cos(a) * r).toFloat()
                val py = (sin(a) * r).toFloat()
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
        }
    }
    return path
}

private fun DrawScope.drawRealisticScrewCached(
    x: Float,
    y: Float,
    scaleRatio: Float,
    color: ScrewColor,
    skin: ScrewSkin,
    spinAngle: Float,
    isBlocked: Boolean,
    isLocked: Boolean,
    isHint: Boolean,
    isSelected: Boolean,
    revealBadge: Int?,
    removerHighlight: Boolean,
    quality: GraphicsQuality,
    timeSeconds: Float,
    cache: BoardRenderCache,
    textMeasurer: androidx.compose.ui.text.TextMeasurer
) {
    val baseRadius = 34f
    val capRadius = baseRadius * 0.74f

    withTransform({
        translate(x, y)
        if (scaleRatio != 1f) scale(scaleRatio, scaleRatio, Offset.Zero)
    }) {
        // Selected / Hint / Chisel / Reveal halo
        if (isSelected || isHint || removerHighlight || revealBadge != null) {
            val haloColor = when {
                removerHighlight -> REMOVER_RED
                isSelected -> HOLE_HIGHLIGHT
                isHint -> HINT_YELLOW
                else -> REVEAL_CYAN
            }
            if (quality.fullGlowPulses) {
                val pulse = 0.65f + 0.35f * sin(timeSeconds * 8f)
                drawCircle(
                    haloColor.copy(alpha = if (isSelected) 0.44f * pulse else 0.36f * pulse),
                    radius = baseRadius + 16f + pulse * 7f,
                    center = Offset.Zero
                )
            }
            drawCircle(haloColor.copy(alpha = 0.94f), radius = baseRadius + 9f, center = Offset.Zero, style = Stroke(width = if (isSelected) 5f else 4.5f))
        }

        // Drop shadow onto plank (deeper offset when lifted!)
        drawCircle(
            color = if (isBlocked) SHADOW_BLACK_25 else if (isSelected) SHADOW_BLACK_55 else SHADOW_BLACK_45,
            radius = baseRadius * (if (isSelected) 1.08f else 1.04f),
            center = if (isSelected) Offset(5f, 16f) else Offset(2.5f, 5.5f)
        )

        // Cached outer color-group collar brush
        drawCircle(brush = cache.getCollarBrush(color), radius = baseRadius, center = Offset.Zero)

        // Cached metallic inner screw cap brush
        drawCircle(brush = cache.getSkinBrush(skin), radius = capRadius, center = Offset.Zero)

        // Crisp Phillips cross-slot rotated cleanly
        rotate(degrees = spinAngle, pivot = Offset.Zero) {
            val arm = capRadius * 0.56f
            val strokeW = baseRadius * 0.19f
            val slotCol = if (isBlocked) skin.slotColor.copy(alpha = 0.5f) else skin.slotColor.copy(alpha = 0.94f)
            drawLine(slotCol, Offset(-arm, 0f), Offset(arm, 0f), strokeW, StrokeCap.Round)
            drawLine(slotCol, Offset(0f, -arm), Offset(0f, arm), strokeW, StrokeCap.Round)
        }

        // Specular crescent highlight (High & Balanced tiers)
        if (quality != GraphicsQuality.PERFORMANCE) {
            drawArc(
                color = if (isBlocked) WHITE_22 else WHITE_65,
                startAngle = 200f,
                sweepAngle = 72f,
                useCenter = false,
                topLeft = Offset(-capRadius * 0.85f, -capRadius * 0.85f),
                size = Size(capRadius * 1.7f, capRadius * 1.7f),
                style = Stroke(width = 3.2f, cap = StrokeCap.Round)
            )
        }

        if (isBlocked) {
            drawCircle(BLOCKED_VEIL, radius = baseRadius, center = Offset.Zero)
        }

        if (isLocked) {
            val bx = baseRadius * 0.65f
            val by = -baseRadius * 0.65f
            val badge = Offset(bx, by)
            drawCircle(LOCK_BG, radius = 14f, center = badge)
            drawCircle(LOCK_GOLD, radius = 14f, center = badge, style = Stroke(width = 2.5f))
            drawRoundRect(LOCK_BRIGHT, topLeft = Offset(bx - 6f, by - 2f), size = Size(12f, 9f), cornerRadius = CornerRadius(2f, 2f))
            drawArc(
                LOCK_BRIGHT,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(bx - 4f, by - 8f),
                size = Size(8f, 9f),
                style = Stroke(width = 2.2f)
            )
        }

        if (revealBadge != null) {
            val bx = -baseRadius * 0.68f
            val by = -baseRadius * 0.68f
            drawCircle(REVEAL_BG, radius = 16f, center = Offset(bx, by))
            drawCircle(REVEAL_CYAN, radius = 16f, center = Offset(bx, by), style = Stroke(width = 2.5f))
            val m = cache.getCachedText("rev_$revealBadge") {
                textMeasurer.measure(
                    revealBadge.toString(),
                    TextStyle(color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                )
            }
            drawText(m, topLeft = Offset(bx - m.size.width / 2f, by - m.size.height / 2f))
        }
    }
}

private fun DrawScope.drawColorShapeIconCached(color: ScrewColor, cache: BoardRenderCache, r: Float, tint: Color) {
    when (color.badgeShape) {
        0 -> drawCircle(tint, radius = r * 0.72f, center = Offset.Zero)
        1, 3 -> drawPath(cache.getBadgePath(color.badgeShape, r), tint)
        2 -> drawRoundRect(tint, topLeft = Offset(-r, -r * 0.42f), size = Size(r * 2f, r * 0.84f), cornerRadius = CornerRadius(3f, 3f))
        else -> drawCircle(tint, radius = r * 0.85f, center = Offset.Zero, style = Stroke(width = 3f))
    }
}

private fun easeInOutCubic(t: Float): Float =
    if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f) * (-2f * t + 2f) * (-2f * t + 2f) / 2f

private fun easeOutCubic(t: Float): Float {
    val inv = 1f - t
    return 1f - inv * inv * inv
}
