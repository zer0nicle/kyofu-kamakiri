package jp.horror.kamakiriotoko.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.hypot

@Composable
fun VirtualJoystick(
    modifier: Modifier = Modifier,
    onMove: (Float, Float) -> Unit,
) {
    var knob by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier = modifier
            .size(148.dp)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        val center = Offset(size.width / 2f, size.height / 2f)
                        knob = clampKnob(offset - center, size.width / 2f)
                        emit(knob, size.width / 2f, onMove)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val center = Offset(size.width / 2f, size.height / 2f)
                        knob = clampKnob(change.position - center, size.width / 2f)
                        emit(knob, size.width / 2f, onMove)
                    },
                    onDragEnd = {
                        knob = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDragCancel = {
                        knob = Offset.Zero
                        onMove(0f, 0f)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(Color(0x55221C22), radius = size.minDimension / 2f, center = c)
            drawCircle(Color(0x88C9A36A), radius = size.minDimension / 2f, center = c, style = androidx.compose.ui.graphics.drawscope.Stroke(3f))
            drawCircle(Color(0xCCC9A36A), radius = size.minDimension * 0.22f, center = c + knob)
        }
    }
}

private fun clampKnob(delta: Offset, radius: Float): Offset {
    val max = radius * 0.62f
    val len = hypot(delta.x, delta.y)
    return if (len <= max || len < 0.001f) delta else Offset(delta.x / len * max, delta.y / len * max)
}

private fun emit(knob: Offset, radius: Float, onMove: (Float, Float) -> Unit) {
    val max = radius * 0.62f
    val nx = (knob.x / max).coerceIn(-1f, 1f)
    val ny = (knob.y / max).coerceIn(-1f, 1f)
    val mag = hypot(nx, ny)
    if (mag < 0.12f) onMove(0f, 0f) else onMove(nx, ny)
}

@Composable
fun HoldButton(
    label: String,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    onHeld: (Boolean) -> Unit,
) {
    Box(
        modifier = modifier
            .size(86.dp)
            .background(if (active) Color(0xCCC9A36A) else Color(0xAA2A2228), CircleShape)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitPointerEvent()
                        val pressed = down.changes.any { it.pressed }
                        onHeld(pressed)
                        down.changes.forEach { it.consume() }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (active) Color(0xFF1A120C) else Color(0xFFE8DCC8), fontSize = 15.sp)
    }
}

@Composable
fun ActionButton(
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .size(86.dp)
            .background(if (enabled) Color(0xCC3A2A30) else Color(0x66332A30), CircleShape)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(onTap = { onClick() })
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = Color(0xFFE8DCC8), fontSize = 14.sp)
    }
}
