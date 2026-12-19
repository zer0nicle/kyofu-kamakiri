package jp.horror.kamakiriotoko.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CollisionTest {
    private val walls = listOf(Aabb(100f, 0f, 140f, 200f))
    private val worldW = 400f
    private val worldH = 300f
    private val radius = 14f

    @Test
    fun movementIntoWallIsBlockedAndClamped() {
        val start = Vec2(80f, 80f)
        val moved = Collision.moveWithSlide(start, Vec2(40f, 0f), radius, walls, worldW, worldH)
        assertTrue("player should not enter the wall", moved.x + radius <= 100.5f)
        assertEquals(80f, moved.y, 0.6f)
    }

    @Test
    fun slidingAlongWallKeepsTangentialMotion() {
        val start = Vec2(80f, 40f)
        val moved = Collision.moveWithSlide(start, Vec2(40f, 30f), radius, walls, worldW, worldH)
        assertTrue(moved.x + radius <= 100.5f)
        assertTrue("should still slide downward", moved.y > 50f)
    }

    @Test
    fun worldBoundsClampTheCircle() {
        val clamped = Collision.clampToWorld(Vec2(-20f, 900f), radius, worldW, worldH)
        assertEquals(radius, clamped.x, 0.001f)
        assertEquals(worldH - radius, clamped.y, 0.001f)
        val moved = Collision.moveWithSlide(Vec2(20f, 20f), Vec2(-80f, -80f), radius, emptyList(), worldW, worldH)
        assertTrue(moved.x >= radius - 0.01f)
        assertTrue(moved.y >= radius - 0.01f)
    }

    @Test
    fun lineOfSightStopsAtWalls() {
        assertFalse(Collision.hasLineOfSight(Vec2(40f, 80f), Vec2(200f, 80f), walls))
        assertTrue(Collision.hasLineOfSight(Vec2(40f, 80f), Vec2(70f, 80f), walls))
    }

    @Test
    fun mansionSpawnPointsAreWalkable() {
        val map = MansionMap.default()
        assertTrue(map.isWalkable(map.playerSpawn, 14f))
        assertTrue(map.isWalkable(map.mantisSpawn, 18f))
        assertTrue(map.hideSpots.size >= 6)
        assertTrue(map.rooms.any { it.name == "玄関ホール" })
        assertTrue(map.rooms.any { it.name == "食堂" })
        assertTrue(map.rooms.any { it.name == "書斎" })
        assertTrue(map.rooms.any { it.name == "物置" })
        assertTrue(map.rooms.any { it.name == "中庭・バルコニー" })
        assertTrue(map.hideSpots.any { it.kind == HideKind.LOCKER })
        assertTrue(map.hideSpots.any { it.kind == HideKind.CLOSET })
        assertTrue(map.hideSpots.any { it.kind == HideKind.TABLE })
    }
}
