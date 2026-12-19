package jp.horror.kamakiriotoko.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MantisAiTest {
    @Test
    fun patrolTurnsToChaseWhenPlayerIsVisible() {
        val session = GameSession(CharacterId.HARUTO, GameMode.MAIN)
        val corridor = Vec2(16.5f * 64f, 8.5f * 64f)
        session.debugSetMantis(corridor, MantisMind.PATROL)
        session.debugSetPlayer(corridor + Vec2(80f, 0f))
        session.tick(0.05f, GameInput())
        assertEquals(MantisMind.CHASE, session.mantis.mind)
    }

    @Test
    fun losingSightMovesFromChaseToInvestigateThenPatrol() {
        val session = GameSession(CharacterId.HARUTO, GameMode.MAIN)
        val corridor = Vec2(16.5f * 64f, 8.5f * 64f)
        session.debugSetMantis(corridor, MantisMind.PATROL)
        session.debugSetPlayer(corridor + Vec2(70f, 0f))
        session.tick(0.05f, GameInput())
        assertEquals(MantisMind.CHASE, session.mantis.mind)

        // Dining room is separated by walls, so sight should break.
        val dining = Vec2(5.5f * 64f, 13.5f * 64f)
        session.debugSetPlayer(dining)
        session.debugSetMantis(corridor, MantisMind.CHASE)
        repeat(40) { session.tick(0.05f, GameInput()) }
        assertTrue(
            "after losing sight the mantis should investigate or resume patrol",
            session.mantis.mind == MantisMind.INVESTIGATE || session.mantis.mind == MantisMind.PATROL,
        )
        var returnedToPatrol = false
        repeat(240) {
            session.tick(0.05f, GameInput())
            if (session.mantis.mind == MantisMind.PATROL) returnedToPatrol = true
        }
        assertTrue("mantis should resume patrol after searching", returnedToPatrol)
    }

    @Test
    fun sprintNoiseTriggersInvestigate() {
        val session = GameSession(CharacterId.YUKIYA, GameMode.MAIN)
        val hall = Vec2(16.5f * 64f, 13.5f * 64f)
        session.debugSetMantis(Vec2(16.5f * 64f, 8.5f * 64f), MantisMind.PATROL)
        session.debugSetPlayer(hall)
        // No line of sight through the entrance wall, but sprinting is loud.
        repeat(6) {
            session.tick(0.05f, GameInput(moveX = 1f, moveY = 0f, sprintHeld = true))
        }
        assertTrue(
            session.mantis.mind == MantisMind.INVESTIGATE || session.mantis.mind == MantisMind.CHASE,
        )
    }

    @Test
    fun catchDetectsVisiblePlayerInRange() {
        val session = GameSession(CharacterId.HARUTO, GameMode.TRIAL)
        val pos = session.player.position
        session.debugSetMantis(pos + Vec2(10f, 0f), MantisMind.CHASE)
        repeat(8) { session.tick(0.05f, GameInput()) }
        assertEquals(SessionOutcome.CAUGHT, session.outcome)
    }

    @Test
    fun hiddenUnseenPlayerIsNotCaughtImmediately() {
        val session = GameSession(CharacterId.KUMON, GameMode.TRIAL)
        val locker = session.map.hideSpots.first { it.kind == HideKind.LOCKER }
        session.debugSetPlayer(locker.position)
        session.debugSetMantis(Vec2(16.5f * 64f, 8.5f * 64f), MantisMind.PATROL)
        assertTrue(session.tryHideOrExit())
        repeat(20) { session.tick(0.05f, GameInput()) }
        assertEquals(SessionOutcome.RUNNING, session.outcome)
        assertTrue(session.player.hidden)
    }

    @Test
    fun seenHidingRaisesDanger() {
        val session = GameSession(CharacterId.HARUTO, GameMode.TRIAL)
        val locker = session.map.hideSpots.first { it.kind == HideKind.LOCKER }
        session.debugSetPlayer(locker.position)
        session.debugSetMantis(locker.position + Vec2(36f, 0f), MantisMind.CHASE)
        assertTrue(session.tryHideOrExit())
        assertEquals(locker.id, session.mantis.witnessedHideId)
        repeat(80) { session.tick(0.05f, GameInput()) }
        assertTrue(
            "witnessed hide should become a catch or at least keep investigating the locker",
            session.outcome == SessionOutcome.CAUGHT || session.mantis.witnessedHideId == locker.id,
        )
    }

    @Test
    fun finalMinuteMakesMantisFaster() {
        val map = MansionMap.default()
        val ai = MantisAi(map)
        assertTrue(ai.speed(MantisMind.CHASE, 20f) > ai.speed(MantisMind.CHASE, 200f))
        assertTrue(ai.detectRange(20f) > ai.detectRange(200f))
    }
}
