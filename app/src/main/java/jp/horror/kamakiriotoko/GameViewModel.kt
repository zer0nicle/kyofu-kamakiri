package jp.horror.kamakiriotoko

import android.app.Application
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import jp.horror.kamakiriotoko.audio.HorrorAudio
import jp.horror.kamakiriotoko.data.CharacterRecord
import jp.horror.kamakiriotoko.data.RecordsStore
import jp.horror.kamakiriotoko.engine.AppFlow
import jp.horror.kamakiriotoko.engine.AppScreen
import jp.horror.kamakiriotoko.engine.CharacterId
import jp.horror.kamakiriotoko.engine.ClickGuard
import jp.horror.kamakiriotoko.engine.EndingScript
import jp.horror.kamakiriotoko.engine.GameInput
import jp.horror.kamakiriotoko.engine.GameMode
import jp.horror.kamakiriotoko.engine.GameSession
import jp.horror.kamakiriotoko.engine.GameSnapshot
import jp.horror.kamakiriotoko.engine.OpeningStory
import jp.horror.kamakiriotoko.engine.SessionOutcome

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val records = RecordsStore(application)
    private val audio = HorrorAudio()
    private val clickGuard = ClickGuard()
    val flow = AppFlow()

    var screen by mutableStateOf(flow.screen)
        private set
    var character by mutableStateOf(flow.character)
        private set
    var mode by mutableStateOf(flow.mode)
        private set
    var soundOn by mutableStateOf(records.soundEnabled())
        private set
    var storyIndex by mutableIntStateOf(0)
        private set
    var endingIndex by mutableIntStateOf(0)
        private set
    var snapshot by mutableStateOf<GameSnapshot?>(null)
        private set
    var frame by mutableIntStateOf(0)
        private set
    var surviveRecord by mutableFloatStateOf(0f)
        private set
    var bestRecord by mutableFloatStateOf(0f)
        private set

    var moveX by mutableFloatStateOf(0f)
    var moveY by mutableFloatStateOf(0f)
    var sprintHeld by mutableStateOf(false)
    private var hideQueued = false
    private var lastHideMs = 0L

    private var session: GameSession? = null
    private var lastHeartbeatHaptic = 0L
    private var outcomeSubmitted = false

    init {
        audio.muted = !soundOn
        audio.start()
    }

    fun guarded(nowMs: Long, action: () -> Unit) {
        if (clickGuard.tryAccept(nowMs)) action()
    }

    fun selectCharacter(id: CharacterId) {
        if (flow.selectCharacter(id)) character = flow.character
    }

    fun selectMode(next: GameMode) {
        if (flow.selectMode(next)) mode = flow.mode
    }

    fun startGame() {
        if (flow.startFromTitle()) {
            storyIndex = 0
            screen = flow.screen
        }
    }

    fun advanceStory() {
        if (flow.screen != AppScreen.STORY) return
        if (storyIndex < OpeningStory.panels.lastIndex) {
            storyIndex += 1
        } else {
            beginPlay()
        }
    }

    fun skipStory() {
        beginPlay()
    }

    fun beginPlay() {
        if (flow.screen == AppScreen.STORY) {
            flow.skipOrFinishStory()
        } else if (flow.screen == AppScreen.GAME_OVER) {
            flow.retry()
        } else if (flow.screen != AppScreen.PLAYING) {
            return
        }
        session = GameSession(flow.character, flow.mode)
        snapshot = session?.snapshot()
        outcomeSubmitted = false
        hideQueued = false
        sprintHeld = false
        moveX = 0f
        moveY = 0f
        screen = flow.screen
        audio.setHeartbeat(0f)
    }

    fun queueHide() {
        val now = SystemClock.uptimeMillis()
        if (now - lastHideMs < 320L) return
        lastHideMs = now
        hideQueued = true
    }

    fun pause() {
        if (flow.pause()) {
            session?.paused = true
            screen = flow.screen
            audio.setHeartbeat(0f)
        }
    }

    fun resume() {
        if (flow.resume()) {
            session?.paused = false
            screen = flow.screen
        }
    }

    fun toggleSound() {
        soundOn = !soundOn
        records.setSoundEnabled(soundOn)
        audio.muted = !soundOn
        if (!soundOn) audio.setHeartbeat(0f)
    }

    fun backToTitle() {
        flow.backToTitle()
        session = null
        snapshot = null
        screen = flow.screen
        audio.setHeartbeat(0f)
        endingIndex = 0
        storyIndex = 0
    }

    fun retry() {
        if (flow.screen == AppScreen.GAME_OVER) {
            beginPlay()
        }
    }

    fun advanceEnding() {
        if (flow.screen != AppScreen.CLEAR) return
        if (endingIndex < EndingScript.clearPanels.lastIndex) {
            endingIndex += 1
        } else {
            backToTitle()
        }
    }

    fun onHostBackground() {
        if (flow.onHostBackground()) {
            session?.paused = true
            screen = flow.screen
            audio.setHeartbeat(0f)
        }
    }

    fun tick(dt: Float, nowMs: Long) {
        val current = session ?: return
        if (flow.screen != AppScreen.PLAYING) return
        val hide = hideQueued
        hideQueued = false
        current.tick(
            dt,
            GameInput(
                moveX = moveX,
                moveY = moveY,
                sprintHeld = sprintHeld,
                hidePressed = hide,
            ),
        )
        val snap = current.snapshot()
        snapshot = snap
        frame += 1
        audio.setHeartbeat(if (soundOn) snap.heartbeat else 0f)
        if (snap.chaseAlert) {
            audio.playAlert()
            Haptics.tick(getApplication(), 40)
        }
        if (snap.heartbeat > 0.55f && nowMs - lastHeartbeatHaptic > 700) {
            lastHeartbeatHaptic = nowMs
            Haptics.tick(getApplication(), 18)
        }
        when (snap.outcome) {
            SessionOutcome.CLEARED -> finishClear(snap)
            SessionOutcome.CAUGHT -> finishCaught(snap)
            SessionOutcome.RUNNING -> Unit
        }
    }

    fun recordFor(id: CharacterId, gameMode: GameMode): CharacterRecord = records.record(id, gameMode)

    private fun finishClear(snap: GameSnapshot) {
        if (!flow.toClear()) return
        submit(snap, cleared = true)
        endingIndex = 0
        screen = flow.screen
        audio.setHeartbeat(0f)
        audio.playClear()
        Haptics.tick(getApplication(), 60)
    }

    private fun finishCaught(snap: GameSnapshot) {
        if (!flow.toGameOver()) return
        submit(snap, cleared = false)
        surviveRecord = snap.elapsedSeconds
        bestRecord = records.record(flow.character, flow.mode).bestSurviveSeconds
        screen = flow.screen
        audio.setHeartbeat(0f)
        audio.playCaught()
        Haptics.tick(getApplication(), 90)
    }

    private fun submit(snap: GameSnapshot, cleared: Boolean) {
        if (outcomeSubmitted) return
        outcomeSubmitted = true
        records.submitRun(flow.character, flow.mode, snap.elapsedSeconds, cleared)
        surviveRecord = snap.elapsedSeconds
        bestRecord = records.record(flow.character, flow.mode).bestSurviveSeconds
    }

    override fun onCleared() {
        audio.release()
        super.onCleared()
    }
}
