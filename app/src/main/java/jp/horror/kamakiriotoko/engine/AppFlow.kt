package jp.horror.kamakiriotoko.engine

enum class AppScreen {
    TITLE,
    STORY,
    PLAYING,
    PAUSED,
    CLEAR,
    GAME_OVER,
}

/**
 * Crash-safe screen transitions. Illegal or repeated requests are ignored.
 */
class AppFlow(initial: AppScreen = AppScreen.TITLE) {
    var screen: AppScreen = initial
        private set

    var character: CharacterId = CharacterId.HARUTO
        private set

    var mode: GameMode = GameMode.MAIN
        private set

    fun selectCharacter(id: CharacterId): Boolean {
        if (screen != AppScreen.TITLE) return false
        character = id
        return true
    }

    fun selectMode(next: GameMode): Boolean {
        if (screen != AppScreen.TITLE) return false
        mode = next
        return true
    }

    fun startFromTitle(): Boolean = go(AppScreen.TITLE, AppScreen.STORY)

    fun skipOrFinishStory(): Boolean = go(AppScreen.STORY, AppScreen.PLAYING)

    fun pause(): Boolean = go(AppScreen.PLAYING, AppScreen.PAUSED)

    fun resume(): Boolean = go(AppScreen.PAUSED, AppScreen.PLAYING)

    fun toClear(): Boolean = go(AppScreen.PLAYING, AppScreen.CLEAR) || go(AppScreen.PAUSED, AppScreen.CLEAR)

    fun toGameOver(): Boolean = go(AppScreen.PLAYING, AppScreen.GAME_OVER)

    fun retry(): Boolean {
        return go(AppScreen.GAME_OVER, AppScreen.PLAYING) || go(AppScreen.CLEAR, AppScreen.STORY)
    }

    fun backToTitle(): Boolean {
        if (screen == AppScreen.TITLE) return false
        screen = AppScreen.TITLE
        return true
    }

    fun onHostBackground(): Boolean {
        return if (screen == AppScreen.PLAYING) pause() else false
    }

    private fun go(from: AppScreen, to: AppScreen): Boolean {
        if (screen != from) return false
        screen = to
        return true
    }
}

class ClickGuard(private val windowMs: Long = 380L) {
    private var lastAccepted = Long.MIN_VALUE / 4

    fun tryAccept(nowMs: Long): Boolean {
        if (nowMs - lastAccepted < windowMs) return false
        lastAccepted = nowMs
        return true
    }

    fun reset() {
        lastAccepted = Long.MIN_VALUE / 4
    }
}
