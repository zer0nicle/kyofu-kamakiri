package jp.horror.kamakiriotoko.engine

data class StaminaState(
    val current: Float,
    val max: Float,
) {
    val ratio: Float get() = if (max <= 0f) 0f else (current / max).coerceIn(0f, 1f)
    val canSprint: Boolean get() = current > 4f
}

object Stamina {
    fun initial(traits: CharacterTraits) = StaminaState(traits.staminaMax, traits.staminaMax)

    fun update(
        state: StaminaState,
        traits: CharacterTraits,
        dt: Float,
        sprinting: Boolean,
        moving: Boolean,
        hidden: Boolean,
    ): StaminaState {
        val next = when {
            hidden -> state.current + traits.staminaStandRegenPerSec * 1.15f * dt
            sprinting && moving && state.canSprint -> state.current - traits.staminaDrainPerSec * dt
            moving -> state.current + traits.staminaWalkRegenPerSec * dt
            else -> state.current + traits.staminaStandRegenPerSec * dt
        }
        return state.copy(current = next.coerceIn(0f, state.max))
    }
}
