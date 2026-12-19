package jp.horror.kamakiriotoko.engine

data class StoryBeat(
    val remainingAtOrBelow: Float,
    val speaker: String,
    val text: String,
)

data class HudMessage(
    val speaker: String,
    val text: String,
    val ttl: Float,
)

object OpeningStory {
    val panels: List<String> = listOf(
        "夕方。興味本位で足を踏み入れたのは、「恐怖の館」と呼ばれる心霊スポットだった。",
        "ゆきや、はると、くもん。三人の笑い声は、館の奥へ進むほど小さくなっていった。",
        "廊下の先で、異様な影が立ち上がる。鎌のような腕——カマキリ男だ。",
        "見つかった。三人は散り散りに逃げ、はるとが震える手で知り合いの霊能力者ミズキへ助けを求める。",
        "ミズキ「今から向かう！それまで、絶対に捕まるな！」",
        "ミズキが来るまで、逃げ切れ。",
    )
}

class StoryDirector(
    private val player: CharacterId,
    private val mode: GameMode,
) {
    private val fired = mutableSetOf<Int>()
    var current: HudMessage? = null
        private set

    fun reset() {
        fired.clear()
        current = null
    }

    fun beats(): List<StoryBeat> {
        val friends = Characters.others(player)
        val a = friends[0].displayName
        val b = friends[1].displayName
        val marks = if (mode == GameMode.MAIN) {
            listOf(240f, 180f, 120f, 60f, 30f)
        } else {
            listOf(48f, 36f, 24f, 12f, 6f)
        }
        return listOf(
            StoryBeat(marks[0], a, "まだ館の中にいる……！どこかに隠れて、息をひそめて！"),
            StoryBeat(marks[1], "ミズキ", "今向かってる！足音を立てすぎないで。あいつは音に寄ってくる！"),
            StoryBeat(marks[2], b, "カマキリ男が近くを通った……お願い、見つかないで！"),
            StoryBeat(marks[3], "ミズキ", "もうすぐ館の前に着く！あと1分耐えて！"),
            StoryBeat(marks[4], "ミズキ", "玄関が見えた！あと少し、そこにいろ！"),
        )
    }

    fun update(remaining: Float, dt: Float, elapsed: Float) {
        current = current?.let {
            val ttl = it.ttl - dt
            if (ttl <= 0f) null else it.copy(ttl = ttl)
        }
        if (elapsed < 1.2f) return
        beats().forEachIndexed { index, beat ->
            if (index !in fired && remaining <= beat.remainingAtOrBelow + 0.001f) {
                fired += index
                current = HudMessage(beat.speaker, beat.text, ttl = 5.4f)
            }
        }
    }

    fun firedCount(): Int = fired.size

    fun hasFired(index: Int): Boolean = index in fired
}

object EndingScript {
    val clearPanels: List<String> = listOf(
        "残り時間、00:00。館の扉が、内側からではなく外側から開いた。",
        "ミズキが踏み込む。掌に宿った霊力が、暗闇を裂く。",
        "カマキリ男の鎌が止まる。光に焼かれた影は、館の奥へ退いていった。",
        "ゆきや、はると、くもん。三人は互いの無事を確かめ、恐怖の館から逃げ出した。",
        "生き延びた。ミズキが、間に合った。",
    )
}
