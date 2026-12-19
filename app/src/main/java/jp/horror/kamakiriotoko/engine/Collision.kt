package jp.horror.kamakiriotoko.engine

/**
 * Circle-vs-AABB movement with axis separation so the player slides along walls.
 */
object Collision {
    fun blocked(
        x: Float,
        y: Float,
        radius: Float,
        walls: List<Aabb>,
        worldWidth: Float,
        worldHeight: Float,
    ): Boolean {
        if (x - radius < 0f || y - radius < 0f || x + radius > worldWidth || y + radius > worldHeight) {
            return true
        }
        for (wall in walls) {
            if (circleHitsAabb(x, y, radius, wall)) return true
        }
        return false
    }

    fun moveWithSlide(
        position: Vec2,
        delta: Vec2,
        radius: Float,
        walls: List<Aabb>,
        worldWidth: Float,
        worldHeight: Float,
    ): Vec2 {
        var x = position.x
        var y = position.y

        val tryX = clamp(x + delta.x, radius, worldWidth - radius)
        if (!blocked(tryX, y, radius, walls, worldWidth, worldHeight)) {
            x = tryX
        } else {
            x = slideAxis(x, y, tryX, radius, walls, worldWidth, worldHeight, horizontal = true)
        }

        val tryY = clamp(y + delta.y, radius, worldHeight - radius)
        if (!blocked(x, tryY, radius, walls, worldWidth, worldHeight)) {
            y = tryY
        } else {
            y = slideAxis(x, y, tryY, radius, walls, worldWidth, worldHeight, horizontal = false)
        }

        x = clamp(x, radius, worldWidth - radius)
        y = clamp(y, radius, worldHeight - radius)
        if (blocked(x, y, radius, walls, worldWidth, worldHeight)) {
            return unstick(Vec2(x, y), radius, walls, worldWidth, worldHeight)
        }
        return Vec2(x, y)
    }

    fun clampToWorld(position: Vec2, radius: Float, worldWidth: Float, worldHeight: Float): Vec2 {
        return Vec2(
            clamp(position.x, radius, worldWidth - radius),
            clamp(position.y, radius, worldHeight - radius),
        )
    }

    fun hasLineOfSight(from: Vec2, to: Vec2, walls: List<Aabb>): Boolean {
        val dist = from.distanceTo(to)
        if (dist < 1f) return true
        for (wall in walls) {
            if (segmentHitsAabb(from.x, from.y, to.x, to.y, wall)) return false
        }
        return true
    }

    private fun slideAxis(
        currentX: Float,
        currentY: Float,
        target: Float,
        radius: Float,
        walls: List<Aabb>,
        worldWidth: Float,
        worldHeight: Float,
        horizontal: Boolean,
    ): Float {
        val start = if (horizontal) currentX else currentY
        var lo = 0f
        var hi = 1f
        repeat(8) {
            val mid = (lo + hi) * 0.5f
            val sample = start + (target - start) * mid
            val blocked = if (horizontal) {
                blocked(sample, currentY, radius, walls, worldWidth, worldHeight)
            } else {
                blocked(currentX, sample, radius, walls, worldWidth, worldHeight)
            }
            if (blocked) hi = mid else lo = mid
        }
        return start + (target - start) * lo
    }

    private fun unstick(
        position: Vec2,
        radius: Float,
        walls: List<Aabb>,
        worldWidth: Float,
        worldHeight: Float,
    ): Vec2 {
        val offsets = listOf(
            Vec2(2f, 0f), Vec2(-2f, 0f), Vec2(0f, 2f), Vec2(0f, -2f),
            Vec2(4f, 0f), Vec2(-4f, 0f), Vec2(0f, 4f), Vec2(0f, -4f),
            Vec2(6f, 6f), Vec2(-6f, 6f), Vec2(6f, -6f), Vec2(-6f, -6f),
        )
        for (offset in offsets) {
            val candidate = clampToWorld(position + offset, radius, worldWidth, worldHeight)
            if (!blocked(candidate.x, candidate.y, radius, walls, worldWidth, worldHeight)) {
                return candidate
            }
        }
        return clampToWorld(position, radius, worldWidth, worldHeight)
    }
}
