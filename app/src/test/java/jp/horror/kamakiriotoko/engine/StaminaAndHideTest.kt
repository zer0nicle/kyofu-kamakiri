package jp.horror.kamakiriotoko.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StaminaAndHideTest {
    @Test
    fun sprintDrainsAndWalkingRestoresStamina() {
        val traits = Characters.HARUTO
        var stamina = Stamina.initial(traits)
        stamina = Stamina.update(stamina, traits, dt = 1f, sprinting = true, moving = true, hidden = false)
        assertTrue(stamina.current < traits.staminaMax - 20f)
        val afterSprint = stamina.current
        stamina = Stamina.update(stamina, traits, dt = 1f, sprinting = false, moving = true, hidden = false)
        assertTrue(stamina.current > afterSprint)
        stamina = Stamina.update(stamina, traits, dt = 8f, sprinting = false, moving = false, hidden = false)
        assertEquals(traits.staminaMax, stamina.current, 0.01f)
    }

    @Test
    fun kumonHasMoreStaminaThanHaruto() {
        assertTrue(Characters.KUMON.staminaMax > Characters.HARUTO.staminaMax)
        assertTrue(Characters.YUKIYA.walkSpeed > Characters.HARUTO.walkSpeed)
        assertTrue(Characters.KUMON.hideStealth > Characters.HARUTO.hideStealth)
    }

    @Test
    fun sessionSprintConsumesStamina() {
        val session = GameSession(CharacterId.HARUTO, GameMode.TRIAL)
        val start = session.player.stamina.current
        repeat(30) {
            session.tick(0.05f, GameInput(moveX = 0f, moveY = -1f, sprintHeld = true))
        }
        assertTrue(session.player.stamina.current < start)
        val drained = session.player.stamina.current
        repeat(40) {
            session.tick(0.05f, GameInput())
        }
        assertTrue(session.player.stamina.current > drained)
    }

    @Test
    fun hidingNearSpotWorksAndFarSpotDoesNot() {
        val session = GameSession(CharacterId.KUMON, GameMode.TRIAL)
        assertFalse(session.tryHideOrExit())
        val table = session.map.hideSpots.first { it.kind == HideKind.TABLE }
        session.debugSetPlayer(table.position)
        assertTrue(session.tryHideOrExit())
        assertTrue(session.player.hidden)
        assertEquals(table.id, session.player.hiddenSpotId)
        session.tick(0.05f, GameInput(moveX = 1f, moveY = 0f, sprintHeld = true))
        assertTrue("hidden player cannot walk", session.player.hidden)
        assertTrue(session.tryHideOrExit())
        assertFalse(session.player.hidden)
    }

    @Test
    fun hideInputLatchDoesNotToggleTwiceInOneHold() {
        val session = GameSession(CharacterId.HARUTO, GameMode.TRIAL)
        val locker = session.map.hideSpots.first { it.kind == HideKind.LOCKER }
        session.debugSetPlayer(locker.position)
        session.tick(0.05f, GameInput(hidePressed = true))
        assertTrue(session.player.hidden)
        session.tick(0.05f, GameInput(hidePressed = true))
        assertTrue("holding hide must not immediately exit", session.player.hidden)
        session.tick(0.05f, GameInput(hidePressed = false))
        session.tick(0.05f, GameInput(hidePressed = true))
        assertFalse(session.player.hidden)
    }
}
