package jp.horror.kamakiriotoko.engine

enum class CharacterId {
    HARUTO,
    YUKIYA,
    KUMON,
}

data class CharacterTraits(
    val id: CharacterId,
    val displayName: String,
    val traitLabel: String,
    val traitDescription: String,
    val walkSpeed: Float,
    val sprintSpeed: Float,
    val staminaMax: Float,
    val staminaDrainPerSec: Float,
    val staminaWalkRegenPerSec: Float,
    val staminaStandRegenPerSec: Float,
    val hideStealth: Float,
    val bodyColor: Long,
    val accentColor: Long,
)

object Characters {
    val HARUTO = CharacterTraits(
        id = CharacterId.HARUTO,
        displayName = "はると",
        traitLabel = "バランス型",
        traitDescription = "速さもスタミナも平均的。どんな状況にも対応しやすい。",
        walkSpeed = 148f,
        sprintSpeed = 236f,
        staminaMax = 100f,
        staminaDrainPerSec = 28f,
        staminaWalkRegenPerSec = 16f,
        staminaStandRegenPerSec = 24f,
        hideStealth = 1.0f,
        bodyColor = 0xFF2C4A7C,
        accentColor = 0xFFD9C7A3,
    )

    val YUKIYA = CharacterTraits(
        id = CharacterId.YUKIYA,
        displayName = "ゆきや",
        traitLabel = "足が少し速い",
        traitDescription = "移動とダッシュが少し速い。息が上がりやすいのでスタミナ管理が大事。",
        walkSpeed = 168f,
        sprintSpeed = 268f,
        staminaMax = 92f,
        staminaDrainPerSec = 31f,
        staminaWalkRegenPerSec = 15f,
        staminaStandRegenPerSec = 22f,
        hideStealth = 0.94f,
        bodyColor = 0xFF2F6F62,
        accentColor = 0xFFE8D7B0,
    )

    val KUMON = CharacterTraits(
        id = CharacterId.KUMON,
        displayName = "くもん",
        traitLabel = "スタミナが多い・息をひそめやすい",
        traitDescription = "長く走れて、隠れているあいだ見つかりにくい。足は少し控えめ。",
        walkSpeed = 140f,
        sprintSpeed = 226f,
        staminaMax = 142f,
        staminaDrainPerSec = 21f,
        staminaWalkRegenPerSec = 18f,
        staminaStandRegenPerSec = 28f,
        hideStealth = 1.28f,
        bodyColor = 0xFF6A4A2A,
        accentColor = 0xFFE6C9A0,
    )

    val ALL = listOf(HARUTO, YUKIYA, KUMON)

    fun of(id: CharacterId): CharacterTraits = when (id) {
        CharacterId.HARUTO -> HARUTO
        CharacterId.YUKIYA -> YUKIYA
        CharacterId.KUMON -> KUMON
    }

    fun others(id: CharacterId): List<CharacterTraits> = ALL.filter { it.id != id }
}

enum class GameMode(val durationSeconds: Float, val label: String, val description: String) {
    MAIN(300f, "本番モード", "5分間逃げ切れ！"),
    TRIAL(60f, "おためしモード", "1分間で全体の流れを確認"),
}
