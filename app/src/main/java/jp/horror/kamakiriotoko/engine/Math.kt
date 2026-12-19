package jp.horror.kamakiriotoko.engine

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class Vec2(val x: Float, val y: Float) {
    operator fun plus(other: Vec2) = Vec2(x + other.x, y + other.y)
    operator fun minus(other: Vec2) = Vec2(x - other.x, y - other.y)
    operator fun times(scale: Float) = Vec2(x * scale, y * scale)

    fun length(): Float = hypot(x, y)

    fun normalized(): Vec2 {
        val len = length()
        return if (len < 1e-5f) Vec2(0f, 0f) else Vec2(x / len, y / len)
    }

    fun distanceTo(other: Vec2): Float = hypot(x - other.x, y - other.y)

    fun angle(): Float = atan2(y, x)

    companion object {
        val ZERO = Vec2(0f, 0f)

        fun fromAngle(radians: Float, length: Float = 1f) =
            Vec2(cos(radians) * length, sin(radians) * length)
    }
}

data class Aabb(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val center: Vec2 get() = Vec2((left + right) * 0.5f, (top + bottom) * 0.5f)

    fun contains(p: Vec2): Boolean =
        p.x >= left && p.x <= right && p.y >= top && p.y <= bottom

    fun inflate(amount: Float) = Aabb(left - amount, top - amount, right + amount, bottom + amount)

    fun intersects(other: Aabb): Boolean =
        left < other.right && right > other.left && top < other.bottom && bottom > other.top
}

fun clamp(value: Float, minValue: Float, maxValue: Float): Float =
    max(minValue, min(maxValue, value))

fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

fun approachAngle(current: Float, target: Float, maxDelta: Float): Float {
    var diff = target - current
    while (diff > Math.PI) diff -= (Math.PI * 2).toFloat()
    while (diff < -Math.PI) diff += (Math.PI * 2).toFloat()
    val step = clamp(diff, -maxDelta, maxDelta)
    return current + step
}

fun circleHitsAabb(cx: Float, cy: Float, radius: Float, box: Aabb): Boolean {
    val nearestX = clamp(cx, box.left, box.right)
    val nearestY = clamp(cy, box.top, box.bottom)
    val dx = cx - nearestX
    val dy = cy - nearestY
    return dx * dx + dy * dy < radius * radius
}

fun segmentHitsAabb(ax: Float, ay: Float, bx: Float, by: Float, box: Aabb): Boolean {
    val dx = bx - ax
    val dy = by - ay
    var tMin = 0f
    var tMax = 1f

    fun clip(p: Float, q: Float): Boolean {
        if (kotlin.math.abs(p) < 1e-8f) return q >= 0f
        val r = q / p
        if (p < 0f) {
            if (r > tMax) return false
            if (r > tMin) tMin = r
        } else {
            if (r < tMin) return false
            if (r < tMax) tMax = r
        }
        return true
    }

    if (!clip(-dx, ax - box.left)) return false
    if (!clip(dx, box.right - ax)) return false
    if (!clip(-dy, ay - box.top)) return false
    if (!clip(dy, box.bottom - ay)) return false
    return tMax >= tMin
}

fun hypot2(x: Float, y: Float): Float = sqrt(x * x + y * y)
