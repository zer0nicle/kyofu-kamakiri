package jp.horror.kamakiriotoko.engine

import kotlin.math.max
import kotlin.random.Random

enum class MantisMind {
    PATROL,
    INVESTIGATE,
    CHASE,
}

data class MantisState(
    val position: Vec2,
    val facing: Float,
    val mind: MantisMind,
    val waypointIndex: Int,
    val investigateTarget: Vec2?,
    val lastSeenPlayer: Vec2?,
    val loseSightTimer: Float,
    val searchTimer: Float,
    val idleTimer: Float,
    val witnessedHideId: Int?,
    val animTime: Float,
    val catchWindup: Float,
    val investigateAge: Float = 0f,
)

data class MantisSense(
    val playerPosition: Vec2,
    val playerHidden: Boolean,
    val playerSprinting: Boolean,
    val playerMoving: Boolean,
    val hiddenSpotId: Int?,
    val hideStealth: Float,
    val remainingSeconds: Float,
    val dt: Float,
)

class MantisAi(
    private val map: MansionMap,
    private val rng: Random = Random(7),
) {
    val radius: Float = 18f
    val catchRadius: Float = 30f

    fun spawn(): MantisState = MantisState(
        position = map.mantisSpawn,
        facing = 1.6f,
        mind = MantisMind.PATROL,
        waypointIndex = 1,
        investigateTarget = null,
        lastSeenPlayer = null,
        loseSightTimer = 0f,
        searchTimer = 0f,
        idleTimer = 0.4f,
        witnessedHideId = null,
        animTime = 0f,
        catchWindup = 0f,
        investigateAge = 0f,
    )

    fun detectRange(remaining: Float): Float {
        val base = 268f
        return when {
            remaining <= 30f -> base + 46f
            remaining <= 60f -> base + 28f
            else -> base
        }
    }

    fun hearRange(remaining: Float): Float {
        val base = 390f
        return if (remaining <= 60f) base + 50f else base
    }

    fun speed(mind: MantisMind, remaining: Float): Float {
        val patrol = 108f
        val investigate = 132f
        val chase = 168f
        val raw = when (mind) {
            MantisMind.PATROL -> patrol
            MantisMind.INVESTIGATE -> investigate
            MantisMind.CHASE -> chase
        }
        val scale = when {
            remaining <= 30f -> 1.28f
            remaining <= 60f -> 1.16f
            remaining <= 120f -> 1.06f
            else -> 1f
        }
        return raw * scale
    }

    fun canSeePlayer(state: MantisState, sense: MantisSense): Boolean {
        if (sense.playerHidden) {
            val stealth = sense.hideStealth.coerceAtLeast(0.5f)
            val hiddenRange = 54f / stealth
            val close = state.position.distanceTo(sense.playerPosition) <= hiddenRange
            val witnessed = sense.hiddenSpotId != null && sense.hiddenSpotId == state.witnessedHideId
            return close && (witnessed || state.mind == MantisMind.CHASE && state.loseSightTimer < 0.35f)
        }
        val dist = state.position.distanceTo(sense.playerPosition)
        if (dist > detectRange(sense.remainingSeconds)) return false
        return Collision.hasLineOfSight(state.position, sense.playerPosition, map.walls)
    }

    fun hearsSprint(state: MantisState, sense: MantisSense): Boolean {
        if (sense.playerHidden || !sense.playerSprinting || !sense.playerMoving) return false
        return state.position.distanceTo(sense.playerPosition) <= hearRange(sense.remainingSeconds)
    }

    fun update(state: MantisState, sense: MantisSense): MantisState {
        val dt = sense.dt
        var mind = state.mind
        var waypointIndex = state.waypointIndex
        var investigateTarget = state.investigateTarget
        var lastSeen = state.lastSeenPlayer
        var loseSight = state.loseSightTimer
        var searchTimer = state.searchTimer
        var idleTimer = state.idleTimer
        var witnessed = state.witnessedHideId
        var facing = state.facing
        var catchWindup = state.catchWindup
        var investigateAge = state.investigateAge

        val sees = canSeePlayer(state, sense)
        val hears = hearsSprint(state, sense)

        if (!sense.playerHidden) {
            witnessed = if (sees) witnessed else witnessed
        }

        if (sees && !sense.playerHidden) {
            mind = MantisMind.CHASE
            lastSeen = sense.playerPosition
            investigateTarget = sense.playerPosition
            loseSight = 0f
            searchTimer = 0f
        } else if (mind == MantisMind.CHASE) {
            loseSight += dt
            if (loseSight >= 1.15f) {
                mind = MantisMind.INVESTIGATE
                investigateTarget = lastSeen ?: sense.playerPosition
                searchTimer = 0f
            }
        } else if (hears && mind != MantisMind.CHASE) {
            mind = MantisMind.INVESTIGATE
            investigateTarget = sense.playerPosition
            searchTimer = 0f
        }

        if (sense.playerHidden && witnessed != null && sense.hiddenSpotId == witnessed) {
            mind = MantisMind.INVESTIGATE
            val spot = map.hideSpots.firstOrNull { it.id == witnessed }
            if (spot != null) investigateTarget = spot.position
        }

        var target: Vec2? = null
        when (mind) {
            MantisMind.PATROL -> {
                investigateAge = 0f
                if (idleTimer > 0f) {
                    idleTimer -= dt
                } else {
                    val wp = map.patrolWaypoints[waypointIndex % map.patrolWaypoints.size]
                    target = wp
                    if (state.position.distanceTo(wp) < 22f) {
                        waypointIndex = nextWaypoint(waypointIndex, sense.remainingSeconds)
                        idleTimer = if (sense.remainingSeconds <= 60f) 0.12f else 0.45f
                    }
                }
            }
            MantisMind.INVESTIGATE -> {
                investigateAge += dt
                val dest = investigateTarget ?: lastSeen ?: map.patrolWaypoints[waypointIndex]
                target = steerTarget(state.position, dest)
                val arrived = state.position.distanceTo(dest) < 28f
                if (arrived) {
                    searchTimer += dt
                }
                val searchNeed = when {
                    sense.playerHidden && witnessed != null && sense.hiddenSpotId == witnessed -> 1.35f
                    sense.remainingSeconds <= 60f -> 1.5f
                    else -> 2.1f
                }
                val giveUp = investigateAge >= 8.5f
                if ((arrived && searchTimer >= searchNeed) || giveUp) {
                    mind = MantisMind.PATROL
                    investigateTarget = null
                    searchTimer = 0f
                    investigateAge = 0f
                    if (!(sense.playerHidden && witnessed != null && sense.hiddenSpotId == witnessed)) {
                        witnessed = null
                    }
                }
            }
            MantisMind.CHASE -> {
                investigateAge = 0f
                val chaseDest = if (sees) sense.playerPosition else (lastSeen ?: sense.playerPosition)
                target = if (sees) chaseDest else steerTarget(state.position, chaseDest)
            }
        }

        var position = state.position
        if (target != null && idleTimer <= 0f) {
            val dir = (target - position)
            val dist = dir.length()
            if (dist > 2f) {
                val step = speed(mind, sense.remainingSeconds) * dt
                val move = dir.normalized() * minOf(step, dist)
                position = Collision.moveWithSlide(
                    position,
                    move,
                    radius,
                    map.walls,
                    map.worldWidth,
                    map.worldHeight,
                )
                facing = approachAngle(facing, dir.angle(), 8f * dt)
            }
        } else if (mind == MantisMind.INVESTIGATE) {
            facing += dt * 2.4f
        }

        val distToPlayer = position.distanceTo(sense.playerPosition)
        val touching = distToPlayer <= catchRadius + 4f
        catchWindup = if (!sense.playerHidden && touching && (sees || distToPlayer <= catchRadius)) {
            catchWindup + dt
        } else if (sense.playerHidden && witnessed != null && sense.hiddenSpotId == witnessed &&
            distToPlayer <= 42f && searchTimer > 0.9f
        ) {
            catchWindup + dt
        } else {
            max(0f, catchWindup - dt * 1.6f)
        }

        return state.copy(
            position = position,
            facing = facing,
            mind = mind,
            waypointIndex = waypointIndex,
            investigateTarget = investigateTarget,
            lastSeenPlayer = lastSeen,
            loseSightTimer = loseSight,
            searchTimer = searchTimer,
            idleTimer = idleTimer,
            witnessedHideId = witnessed,
            animTime = state.animTime + dt,
            catchWindup = catchWindup,
            investigateAge = investigateAge,
        )
    }

    private fun steerTarget(from: Vec2, dest: Vec2): Vec2 {
        if (Collision.hasLineOfSight(from, dest, map.walls) || from.distanceTo(dest) < 36f) {
            return dest
        }
        val visible = map.patrolWaypoints.filter { Collision.hasLineOfSight(from, it, map.walls) }
        if (visible.isEmpty()) return dest
        return visible.minBy { it.distanceTo(dest) + it.distanceTo(from) * 0.2f }
    }

    fun markWitnessedHide(state: MantisState, hideId: Int, mantisSeesHide: Boolean): MantisState {
        return if (mantisSeesHide) {
            state.copy(
                witnessedHideId = hideId,
                mind = MantisMind.INVESTIGATE,
                investigateTarget = map.hideSpots.first { it.id == hideId }.position,
                lastSeenPlayer = map.hideSpots.first { it.id == hideId }.position,
                searchTimer = 0f,
            )
        } else {
            state
        }
    }

    fun isCatching(state: MantisState, sense: MantisSense): Boolean {
        val dist = state.position.distanceTo(sense.playerPosition)
        if (!sense.playerHidden && dist <= catchRadius && state.catchWindup >= 0.08f) return true
        if (sense.playerHidden &&
            state.witnessedHideId != null &&
            sense.hiddenSpotId == state.witnessedHideId &&
            dist <= 44f &&
            state.searchTimer >= 1.2f
        ) {
            return true
        }
        return false
    }

    private fun nextWaypoint(current: Int, remaining: Float): Int {
        val size = map.patrolWaypoints.size
        return if (remaining <= 60f && rng.nextFloat() < 0.45f) {
            rng.nextInt(size)
        } else {
            (current + 1) % size
        }
    }
}
