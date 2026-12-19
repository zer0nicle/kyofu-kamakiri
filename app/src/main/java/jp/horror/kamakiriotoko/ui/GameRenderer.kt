package jp.horror.kamakiriotoko.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import jp.horror.kamakiriotoko.engine.GameSnapshot
import jp.horror.kamakiriotoko.engine.HideKind
import jp.horror.kamakiriotoko.engine.MantisMind
import jp.horror.kamakiriotoko.engine.Vec2
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

data class Camera(
    val originX: Float,
    val originY: Float,
    val scale: Float,
) {
    fun toScreen(p: Vec2) = Offset(originX + p.x * scale, originY + p.y * scale)
    fun sx(x: Float) = originX + x * scale
    fun sy(y: Float) = originY + y * scale
}

fun DrawScope.drawMansion(snapshot: GameSnapshot, camera: Camera, time: Float) {
    drawRect(Color(0xFF050407))
    drawFloors(snapshot, camera)
    drawWalls(snapshot, camera)
    drawHideSpots(snapshot, camera)
    if (!snapshot.player.hidden) {
        drawPlayer(snapshot, camera)
    } else {
        drawHiddenHint(snapshot, camera)
    }
    drawMantis(snapshot, camera, time)
    drawDarkness(snapshot, camera)
    drawVignette(snapshot, time)
}

private fun DrawScope.drawFloors(snapshot: GameSnapshot, camera: Camera) {
    val map = snapshot.map
    val tile = map.tileSize
    for (r in 0 until map.rows) {
        val line = map.tiles[r]
        for (c in 0 until map.cols) {
            val ch = line[c]
            if (ch == '#') continue
            val room = map.roomNameAt(Vec2((c + 0.5f) * tile, (r + 0.5f) * tile))
            val base = roomColor(room)
            val checker = if ((c + r) % 2 == 0) 0.0f else 0.035f
            drawRect(
                color = base.copy(red = (base.red + checker).coerceAtMost(1f)),
                topLeft = Offset(camera.sx(c * tile), camera.sy(r * tile)),
                size = Size(tile * camera.scale + 0.5f, tile * camera.scale + 0.5f),
            )
        }
    }
}

private fun roomColor(name: String): Color = when (name) {
    "物置" -> Color(0xFF2A241C)
    "書斎" -> Color(0xFF2A2230)
    "寝室" -> Color(0xFF2C2428)
    "北廊下", "南廊下" -> Color(0xFF241E22)
    "食堂" -> Color(0xFF2E261C)
    "玄関ホール" -> Color(0xFF2A2420)
    "応接間" -> Color(0xFF26202A)
    "台所" -> Color(0xFF242820)
    "階段の間" -> Color(0xFF221E24)
    "中庭・バルコニー" -> Color(0xFF1A2420)
    else -> Color(0xFF221C20)
}

private fun DrawScope.drawWalls(snapshot: GameSnapshot, camera: Camera) {
    snapshot.map.walls.forEach { wall ->
        drawRect(
            color = Color(0xFF0C0A0E),
            topLeft = Offset(camera.sx(wall.left), camera.sy(wall.top)),
            size = Size(wall.width * camera.scale, wall.height * camera.scale),
        )
        drawRect(
            color = Color(0xFF3A3034),
            topLeft = Offset(camera.sx(wall.left), camera.sy(wall.top)),
            size = Size(wall.width * camera.scale, wall.height * camera.scale),
            style = Stroke(width = 1.2f),
        )
    }
}

private fun DrawScope.drawHideSpots(snapshot: GameSnapshot, camera: Camera) {
    snapshot.map.hideSpots.forEach { spot ->
        val p = camera.toScreen(spot.position)
        val s = 16f * camera.scale / 0.7f
        val color = when (spot.kind) {
            HideKind.LOCKER -> Color(0xFF6A5A48)
            HideKind.CLOSET -> Color(0xFF5A4638)
            HideKind.TABLE -> Color(0xFF6B4A32)
        }
        when (spot.kind) {
            HideKind.TABLE -> {
                drawOval(color, topLeft = Offset(p.x - s, p.y - s * 0.55f), size = Size(s * 2f, s * 1.1f))
                drawOval(Color(0xFF3A281C), topLeft = Offset(p.x - s * 0.7f, p.y - s * 0.3f), size = Size(s * 1.4f, s * 0.7f))
            }
            else -> {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(p.x - s * 0.55f, p.y - s * 0.8f),
                    size = Size(s * 1.1f, s * 1.6f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f),
                )
                drawLine(Color(0xFFD8C7A2), Offset(p.x + s * 0.25f, p.y), Offset(p.x + s * 0.38f, p.y), strokeWidth = 3f)
            }
        }
        if (snapshot.nearbyHide?.id == spot.id && !snapshot.player.hidden) {
            drawCircle(Color(0x66E8D7A8), radius = s * 1.3f, center = p, style = Stroke(2.5f))
        }
    }
}

private fun DrawScope.drawPlayer(snapshot: GameSnapshot, camera: Camera) {
    val p = camera.toScreen(snapshot.player.position)
    val facing = snapshot.player.facing
    val body = Color(snapshot.character.bodyColor)
    val accent = Color(snapshot.character.accentColor)
    rotate(degrees = facing * 180f / PI.toFloat(), pivot = p) {
        drawCircle(Color(0x66000000), radius = 16f, center = p + Offset(2f, 3f))
        drawCircle(body, radius = 13f, center = p)
        drawCircle(accent, radius = 7.5f, center = p + Offset(7f, 0f))
        drawCircle(Color(0xFFFFF4D2), radius = 3.2f, center = p + Offset(16f, 0f))
    }
}

private fun DrawScope.drawHiddenHint(snapshot: GameSnapshot, camera: Camera) {
    val p = camera.toScreen(snapshot.player.position)
    drawCircle(Color(0x55E8D7A8), radius = 18f, center = p, style = Stroke(2f))
}

private fun DrawScope.drawMantis(snapshot: GameSnapshot, camera: Camera, time: Float) {
    val m = snapshot.mantis
    val p = camera.toScreen(m.position)
    val sway = sin(m.animTime * 6.2f) * 10f
    val chase = m.mind == MantisMind.CHASE
    rotate(degrees = m.facing * 180f / PI.toFloat(), pivot = p) {
        drawCircle(Color(0x88000000), radius = 22f, center = p + Offset(3f, 4f))
        // abdomen
        drawOval(Color(0xFF1A120E), topLeft = Offset(p.x - 22f, p.y - 10f), size = Size(28f, 20f))
        // thorax
        drawOval(Color(0xFF241810), topLeft = Offset(p.x - 8f, p.y - 9f), size = Size(20f, 18f))
        // head
        drawOval(Color(0xFF2A1C12), topLeft = Offset(p.x + 8f, p.y - 8f), size = Size(16f, 16f))
        // scythe arms
        val arm = Path().apply {
            moveTo(p.x + 4f, p.y - 8f)
            quadraticTo(p.x + 18f, p.y - 28f - sway, p.x + 34f, p.y - 10f - sway * 0.4f)
            quadraticTo(p.x + 22f, p.y - 16f, p.x + 8f, p.y - 4f)
            close()
        }
        val arm2 = Path().apply {
            moveTo(p.x + 4f, p.y + 8f)
            quadraticTo(p.x + 18f, p.y + 28f + sway, p.x + 34f, p.y + 10f + sway * 0.4f)
            quadraticTo(p.x + 22f, p.y + 16f, p.x + 8f, p.y + 4f)
            close()
        }
        drawPath(arm, Color(0xFF3A2418))
        drawPath(arm2, Color(0xFF3A2418))
        drawPath(arm, Color(0xFF8A2A22), style = Stroke(1.6f))
        drawPath(arm2, Color(0xFF8A2A22), style = Stroke(1.6f))
        // legs
        for (i in -1..1) {
            val ly = p.y + i * 7f
            drawLine(Color(0xFF2A1C14), Offset(p.x - 4f, ly), Offset(p.x - 18f, ly + 10f + sway * 0.2f), 2.4f)
            drawLine(Color(0xFF2A1C14), Offset(p.x + 2f, ly), Offset(p.x + 10f, ly + 12f - sway * 0.2f), 2.2f)
        }
        val eye = if (chase) Color(0xFFFF4A3A) else Color(0xFFC6FF4A)
        val pulse = 3.4f + sin(time * 8f) * 0.6f
        drawCircle(eye, radius = pulse, center = Offset(p.x + 18f, p.y - 3.5f))
        drawCircle(eye, radius = pulse, center = Offset(p.x + 18f, p.y + 3.5f))
        drawCircle(Color.White.copy(alpha = 0.7f), radius = 1.2f, center = Offset(p.x + 19f, p.y - 3.5f))
        drawCircle(Color.White.copy(alpha = 0.7f), radius = 1.2f, center = Offset(p.x + 19f, p.y + 3.5f))
    }
}

private fun DrawScope.drawDarkness(snapshot: GameSnapshot, camera: Camera) {
    val player = camera.toScreen(snapshot.player.position)
    val facing = snapshot.player.facing
    val hidden = snapshot.player.hidden
    val glowR = if (hidden) 46f else 78f
    val coneLen = if (hidden) 70f else 210f
    val coneSpread = 0.52f

    val cone = Path().apply {
        moveTo(player.x, player.y)
        val left = facing - coneSpread
        val right = facing + coneSpread
        lineTo(player.x + cos(left) * coneLen, player.y + sin(left) * coneLen)
        val steps = 10
        for (i in 0..steps) {
            val a = left + (right - left) * (i / steps.toFloat())
            lineTo(player.x + cos(a) * coneLen, player.y + sin(a) * coneLen)
        }
        close()
    }

    drawIntoCanvas { canvas ->
        val framework = canvas.nativeCanvas
        val checkpoint = framework.saveLayer(0f, 0f, size.width, size.height, null)
        drawRect(Color(0xF208050A))
        drawPath(
            path = cone,
            brush = Brush.radialGradient(
                colors = listOf(Color(0xF2FFFFFF), Color(0x88FFFFFF), Color(0x00FFFFFF)),
                center = player,
                radius = coneLen,
            ),
            blendMode = BlendMode.DstOut,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xF0FFFFFF), Color(0x66FFFFFF), Color(0x00FFFFFF)),
                center = player,
                radius = glowR,
            ),
            radius = glowR,
            center = player,
            blendMode = BlendMode.DstOut,
        )
        framework.restoreToCount(checkpoint)
    }
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x33FFE9C0), Color(0x11C9A36A), Color(0x00000000)),
            center = player,
            radius = glowR,
        ),
        radius = glowR,
        center = player,
    )

    // Keep the mantis eyes readable even in darkness when close.
    val mantis = camera.toScreen(snapshot.mantis.position)
    val dist = snapshot.player.position.distanceTo(snapshot.mantis.position)
    if (dist < 340f) {
        val eyeAlpha = (1f - dist / 340f) * 0.9f
        drawCircle(Color(0xFFC6FF4A).copy(alpha = eyeAlpha), radius = 4.5f, center = mantis + Offset(-3f, -3f))
        drawCircle(Color(0xFFC6FF4A).copy(alpha = eyeAlpha), radius = 4.5f, center = mantis + Offset(4f, 3f))
    }
}

private fun DrawScope.drawVignette(snapshot: GameSnapshot, time: Float) {
    val close = snapshot.heartbeat
    val pulse = if (close > 0.25f) (0.55f + 0.45f * sin(time * (6f + close * 6f))) else 0f
    val edge = Color(0xFF000000).copy(alpha = 0.45f + close * 0.25f)
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color.Transparent, edge),
            center = Offset(size.width / 2f, size.height / 2f),
            radius = min(size.width, size.height) * 0.72f,
        ),
    )
    if (close > 0.22f) {
        drawRect(Color(0xFF8E1E2A).copy(alpha = 0.10f + close * 0.22f * pulse))
        drawRect(
            color = Color(0xFF8E1E2A).copy(alpha = 0.18f + close * 0.28f * pulse),
            style = Stroke(width = 28f + close * 18f),
        )
    }
}

fun cameraFor(snapshot: GameSnapshot, viewW: Float, viewH: Float): Camera {
    val map = snapshot.map
    val scale = min(viewW / 720f, viewH / 520f).coerceIn(0.42f, 1.15f)
    val viewWorldW = viewW / scale
    val viewWorldH = viewH / scale
    val px = snapshot.player.position.x
    val py = snapshot.player.position.y
    val camX = (px - viewWorldW / 2f).coerceIn(0f, (map.worldWidth - viewWorldW).coerceAtLeast(0f))
    val camY = (py - viewWorldH / 2f).coerceIn(0f, (map.worldHeight - viewWorldH).coerceAtLeast(0f))
    return Camera(originX = -camX * scale, originY = -camY * scale, scale = scale)
}
