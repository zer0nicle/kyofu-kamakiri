package jp.horror.kamakiriotoko.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerStoryFlowTest {
    @Test
    fun mainModeWinsAtFiveMinutes() {
        val session = GameSession(CharacterId.HARUTO, GameMode.MAIN)
        session.debugSetMantis(session.map.mantisSpawn)
        session.debugSetPlayer(session.map.playerSpawn)
        session.forceElapsed(299.96f)
        session.tick(0.05f, GameInput())
        assertEquals(0f, session.remainingSeconds, 0.001f)
        assertEquals(SessionOutcome.CLEARED, session.outcome)
        assertEquals(300f, session.mode.durationSeconds, 0.001f)
    }

    @Test
    fun trialModeWinsAtOneMinute() {
        val session = GameSession(CharacterId.YUKIYA, GameMode.TRIAL)
        session.forceElapsed(59.97f)
        session.tick(0.05f, GameInput())
        assertEquals(SessionOutcome.CLEARED, session.outcome)
    }

    @Test
    fun countdownDoesNotWinEarly() {
        val session = GameSession(CharacterId.HARUTO, GameMode.MAIN)
        session.forceElapsed(120f)
        session.tick(0.05f, GameInput())
        assertEquals(SessionOutcome.RUNNING, session.outcome)
        assertTrue(session.remainingSeconds > 179f)
    }

    @Test
    fun storyTriggersFireAtMainModeMarks() {
        val session = GameSession(CharacterId.HARUTO, GameMode.MAIN)
        session.forceElapsed(1.3f)
        session.tick(0.05f, GameInput())
        assertEquals(0, session.storyFiredCount())

        session.forceElapsed(60.1f) // remaining 239.9 -> 4:00 beat
        session.tick(0.05f, GameInput())
        assertTrue(session.storyFiredCount() >= 1)
        assertNotNull(session.snapshot().hudMessage)

        session.forceElapsed(120.1f)
        session.tick(0.05f, GameInput())
        session.forceElapsed(180.1f)
        session.tick(0.05f, GameInput())
        session.forceElapsed(240.1f)
        session.tick(0.05f, GameInput())
        session.forceElapsed(270.1f)
        session.tick(0.05f, GameInput())
        assertEquals(5, session.storyFiredCount())
        val last = session.snapshot().hudMessage
        assertNotNull(last)
        assertEquals("ミズキ", last!!.speaker)
        assertTrue(last.text.contains("あと少し") || last.text.contains("玄関"))
    }

    @Test
    fun mizukiOneMinuteLineExists() {
        val director = StoryDirector(CharacterId.HARUTO, GameMode.MAIN)
        val beat = director.beats().first { it.remainingAtOrBelow == 60f }
        assertEquals("ミズキ", beat.speaker)
        assertTrue(beat.text.contains("あと1分耐えて"))
    }

    @Test
    fun gameOverRecordsElapsedSurvival() {
        val session = GameSession(CharacterId.KUMON, GameMode.MAIN)
        session.forceElapsed(42f)
        session.debugSetMantis(session.player.position + Vec2(8f, 0f), MantisMind.CHASE)
        repeat(10) { session.tick(0.05f, GameInput()) }
        assertEquals(SessionOutcome.CAUGHT, session.outcome)
        assertTrue(session.elapsedSeconds >= 42f)
        assertTrue(session.elapsedSeconds < 300f)
    }

    @Test
    fun pauseStopsTheCountdown() {
        val session = GameSession(CharacterId.HARUTO, GameMode.MAIN)
        session.tick(0.05f, GameInput())
        val elapsed = session.elapsedSeconds
        session.paused = true
        session.tick(0.05f, GameInput(moveX = 1f))
        assertEquals(elapsed, session.elapsedSeconds, 0.0001f)
    }

    @Test
    fun clickGuardRejectsDoubleTaps() {
        val guard = ClickGuard(400L)
        assertTrue(guard.tryAccept(1_000L))
        assertFalse(guard.tryAccept(1_100L))
        assertFalse(guard.tryAccept(1_399L))
        assertTrue(guard.tryAccept(1_400L))
    }

    @Test
    fun appFlowIgnoresIllegalAndRepeatedTransitions() {
        val flow = AppFlow()
        assertFalse(flow.pause())
        assertFalse(flow.toGameOver())
        assertFalse(flow.skipOrFinishStory())
        assertTrue(flow.selectCharacter(CharacterId.YUKIYA))
        assertTrue(flow.selectMode(GameMode.TRIAL))
        assertTrue(flow.startFromTitle())
        assertFalse(flow.startFromTitle())
        assertEquals(AppScreen.STORY, flow.screen)
        assertFalse(flow.selectCharacter(CharacterId.KUMON))
        assertTrue(flow.skipOrFinishStory())
        assertEquals(AppScreen.PLAYING, flow.screen)
        assertTrue(flow.pause())
        assertFalse(flow.pause())
        assertTrue(flow.resume())
        assertTrue(flow.toGameOver())
        assertFalse(flow.toClear())
        assertTrue(flow.retry())
        assertEquals(AppScreen.PLAYING, flow.screen)
        assertTrue(flow.toClear())
        assertTrue(flow.backToTitle())
        assertEquals(AppScreen.TITLE, flow.screen)
        assertEquals(CharacterId.YUKIYA, flow.character)
        assertEquals(GameMode.TRIAL, flow.mode)
    }

    @Test
    fun hostBackgroundPausesOnlyDuringPlay() {
        val flow = AppFlow()
        assertFalse(flow.onHostBackground())
        flow.startFromTitle()
        flow.skipOrFinishStory()
        assertTrue(flow.onHostBackground())
        assertEquals(AppScreen.PAUSED, flow.screen)
        assertFalse(flow.onHostBackground())
    }

    @Test
    fun openingAndEndingCopyArePresent() {
        assertTrue(OpeningStory.panels.size >= 5)
        assertTrue(OpeningStory.panels.any { it.contains("恐怖の館") })
        assertTrue(OpeningStory.panels.any { it.contains("カマキリ男") })
        assertTrue(OpeningStory.panels.any { it.contains("ミズキ") })
        assertTrue(EndingScript.clearPanels.any { it.contains("ミズキ") })
        assertTrue(EndingScript.clearPanels.any { it.contains("逃げ出した") })
    }
}
