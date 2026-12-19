package jp.horror.kamakiriotoko.engine

import kotlin.math.atan2
import kotlin.random.Random

enum class SessionOutcome {
    RUNNING,
    CLEARED,
    CAUGHT,
}

data class GameInput(
    val moveX: Float = 0f,
    val moveY: Float = 0f,
    val sprintHeld: Boolean = false,
    val hidePressed: Boolean = false,
)

data class PlayerState(
    val position: Vec2,
    val facing: Float,
    val hidden: Boolean,
    val hiddenSpotId: Int?,
    val stamina: StaminaState,
    val moving: Boolean,
    val sprinting: Boolean,
)

data class GameSnapshot(
    val character: CharacterTraits,
    val mode: GameMode,
    val player: PlayerState,
    val mantis: MantisState,
    val remainingSeconds: Float,
    val elapsedSeconds: Float,
    val durationSeconds: Float,
    val outcome: SessionOutcome,
    val roomName: String,
    val nearbyHide: HideSpot?,
    val hudMessage: HudMessage?,
    val heartbeat: Float,
    val chaseAlert: Boolean,
    val map: MansionMap,
)

class GameSession(
    val characterId: CharacterId,
    val mode: GameMode,
    val map: MansionMap = MansionMap.default(),
    rng: Random = Random(11),
) {
    val traits: CharacterTraits = Characters.of(characterId)
    val playerRadius: Float = 14f
    private val ai = MantisAi(map, rng)
    private val story = StoryDirector(characterId, mode)

    var player: PlayerState = PlayerState(
        position = map.playerSpawn,
        facing = -1.57f,
        hidden = false,
        hiddenSpotId = null,
        stamina = Stamina.initial(traits),
        moving = false,
        sprinting = false,
    )
        private set

    var mantis: MantisState = ai.spawn()
        private set

    var remainingSeconds: Float = mode.durationSeconds
        private set

    var elapsedSeconds: Float = 0f
        private set

    var outcome: SessionOutcome = SessionOutcome.RUNNING
        private set

    var paused: Boolean = false

    private var hideLatch: Boolean = false
    private var chaseAlert: Boolean = false

    fun snapshot(): GameSnapshot {
        val nearby = if (player.hidden) {
            map.hideSpots.firstOrNull { it.id == player.hiddenSpotId }
        } else {
            map.nearestHideSpot(player.position)
        }
        val dist = player.position.distanceTo(mantis.position)
        val heartbeat = ((1f - (dist / 420f)).coerceIn(0f, 1f)).let { it * it }
        return GameSnapshot(
            character = traits,
            mode = mode,
            player = player,
            mantis = mantis,
            remainingSeconds = remainingSeconds.coerceAtLeast(0f),
            elapsedSeconds = elapsedSeconds,
            durationSeconds = mode.durationSeconds,
            outcome = outcome,
            roomName = map.roomNameAt(player.position),
            nearbyHide = nearby,
            hudMessage = story.current,
            heartbeat = heartbeat,
            chaseAlert = chaseAlert,
            map = map,
        )
    }

    fun tick(dtRaw: Float, input: GameInput) {
        if (paused || outcome != SessionOutcome.RUNNING) return
        val dt = dtRaw.coerceIn(0f, 0.05f)
        if (dt <= 0f) return

        elapsedSeconds += dt
        remainingSeconds = (mode.durationSeconds - elapsedSeconds).coerceAtLeast(0f)
        story.update(remainingSeconds, dt, elapsedSeconds)

        handleHide(input)
        movePlayer(dt, input)

        val sense = currentSense(dt)
        val previousMind = mantis.mind
        mantis = ai.update(mantis, sense)
        chaseAlert = mantis.mind == MantisMind.CHASE && previousMind != MantisMind.CHASE

        if (ai.isCatching(mantis, currentSense(dt))) {
            outcome = SessionOutcome.CAUGHT
            return
        }

        if (remainingSeconds <= 0f) {
            remainingSeconds = 0f
            outcome = SessionOutcome.CLEARED
        }
    }

    fun forceElapsed(seconds: Float) {
        elapsedSeconds = seconds.coerceAtLeast(0f)
        remainingSeconds = (mode.durationSeconds - elapsedSeconds).coerceAtLeast(0f)
    }

    fun debugSetPlayer(position: Vec2, hidden: Boolean = false, hideId: Int? = null) {
        player = player.copy(
            position = position,
            hidden = hidden,
            hiddenSpotId = hideId,
        )
    }

    fun debugSetMantis(position: Vec2, mind: MantisMind = mantis.mind) {
        mantis = mantis.copy(position = position, mind = mind)
    }

    fun storyFiredCount(): Int = story.firedCount()

    fun tryHideOrExit(): Boolean {
        if (outcome != SessionOutcome.RUNNING || paused) return false
        return if (player.hidden) {
            exitHide()
        } else {
            enterHide()
        }
    }

    private fun handleHide(input: GameInput) {
        if (input.hidePressed && !hideLatch) {
            tryHideOrExit()
            hideLatch = true
        } else if (!input.hidePressed) {
            hideLatch = false
        }
    }

    private fun enterHide(): Boolean {
        val spot = map.nearestHideSpot(player.position) ?: return false
        val sees = Collision.hasLineOfSight(mantis.position, player.position, map.walls) &&
            mantis.position.distanceTo(player.position) <= ai.detectRange(remainingSeconds)
        val tooClose = mantis.position.distanceTo(player.position) < 92f
        val witnessed = sees || tooClose
        player = player.copy(
            position = spot.position,
            hidden = true,
            hiddenSpotId = spot.id,
            moving = false,
            sprinting = false,
        )
        mantis = ai.markWitnessedHide(mantis, spot.id, witnessed)
        if (!witnessed) {
            // Hid before being seen: mantis may search nearby last known area, then leave.
            if (mantis.mind == MantisMind.CHASE) {
                mantis = mantis.copy(
                    mind = MantisMind.INVESTIGATE,
                    investigateTarget = mantis.lastSeenPlayer ?: player.position,
                    loseSightTimer = 1.2f,
                )
            }
        }
        return true
    }

    private fun exitHide(): Boolean {
        val spot = map.hideSpots.firstOrNull { it.id == player.hiddenSpotId }
        val exitPos = if (spot != null) {
            val candidate = spot.position + Vec2(0f, 28f)
            if (map.isWalkable(candidate, playerRadius)) candidate else spot.position
        } else {
            player.position
        }
        player = player.copy(
            position = exitPos,
            hidden = false,
            hiddenSpotId = null,
        )
        return true
    }

    private fun movePlayer(dt: Float, input: GameInput) {
        if (player.hidden) {
            val stamina = Stamina.update(player.stamina, traits, dt, sprinting = false, moving = false, hidden = true)
            player = player.copy(stamina = stamina, moving = false, sprinting = false)
            return
        }

        val stick = Vec2(input.moveX, input.moveY)
        val mag = stick.length().coerceAtMost(1f)
        val moving = mag > 0.12f
        val wantsSprint = input.sprintHeld && moving && player.stamina.canSprint
        val speed = if (wantsSprint) traits.sprintSpeed else traits.walkSpeed
        val delta = if (moving) stick.normalized() * (speed * mag * dt) else Vec2.ZERO
        val next = Collision.moveWithSlide(
            player.position,
            delta,
            playerRadius,
            map.walls,
            map.worldWidth,
            map.worldHeight,
        )
        val facing = if (moving) atan2(stick.y, stick.x) else player.facing
        val stamina = Stamina.update(player.stamina, traits, dt, wantsSprint, moving, hidden = false)
        player = player.copy(
            position = next,
            facing = facing,
            stamina = stamina,
            moving = moving,
            sprinting = wantsSprint,
        )
    }

    private fun currentSense(dt: Float) = MantisSense(
        playerPosition = player.position,
        playerHidden = player.hidden,
        playerSprinting = player.sprinting,
        playerMoving = player.moving,
        hiddenSpotId = player.hiddenSpotId,
        hideStealth = traits.hideStealth,
        remainingSeconds = remainingSeconds,
        dt = dt,
    )

    companion object {
        fun formatTime(seconds: Float): String {
            val total = seconds.coerceAtLeast(0f).toInt()
            val m = total / 60
            val s = total % 60
            return "%d:%02d".format(m, s)
        }

        fun formatTimePrecise(seconds: Float): String {
            val clamped = seconds.coerceAtLeast(0f)
            val m = (clamped / 60f).toInt()
            val s = clamped % 60f
            return "%d:%04.1f".format(m, s)
        }
    }
}
