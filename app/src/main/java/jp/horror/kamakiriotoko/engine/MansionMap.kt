package jp.horror.kamakiriotoko.engine

enum class HideKind(val label: String) {
    LOCKER("ロッカー"),
    CLOSET("クローゼット"),
    TABLE("テーブルの下"),
}

data class HideSpot(
    val id: Int,
    val kind: HideKind,
    val position: Vec2,
    val interactRadius: Float = 46f,
)

data class RoomDef(
    val name: String,
    val bounds: Aabb,
)

data class MansionMap(
    val tileSize: Float,
    val cols: Int,
    val rows: Int,
    val tiles: List<String>,
    val walls: List<Aabb>,
    val hideSpots: List<HideSpot>,
    val rooms: List<RoomDef>,
    val patrolWaypoints: List<Vec2>,
    val playerSpawn: Vec2,
    val mantisSpawn: Vec2,
) {
    val worldWidth: Float get() = cols * tileSize
    val worldHeight: Float get() = rows * tileSize

    fun roomNameAt(position: Vec2): String {
        return rooms.firstOrNull { it.bounds.contains(position) }?.name ?: "恐怖の館"
    }

    fun nearestHideSpot(position: Vec2): HideSpot? {
        return hideSpots
            .filter { it.position.distanceTo(position) <= it.interactRadius }
            .minByOrNull { it.position.distanceTo(position) }
    }

    fun isWalkable(position: Vec2, radius: Float): Boolean {
        return !Collision.blocked(position.x, position.y, radius, walls, worldWidth, worldHeight)
    }

    companion object {
        const val TILE = 64f

        /**
         * 恐怖の館。# 壁 / . 床 / D 扉 / H ロッカー / C クローゼット / T テーブル /
         * S プレイヤー開始 / M カマキリ男開始
         */
        val LAYOUT: List<String> = listOf(
            "################################",
            "#..........##........##........#",
            "#..........##...M....##........#",
            "#....H.....##....C...##....C...#",
            "#..........##........##........#",
            "#..........D.........D.........#",
            "#####D##############D#####D#####",
            "#..............................#",
            "#..............................#",
            "#..............................#",
            "####D#######D########D####D#####",
            "#..........#........#..........#",
            "#..........#........#..........#",
            "#...T......#........#.....H....#",
            "#......T...#...S....#..........#",
            "#..........D........D..........#",
            "#..........#........#..........#",
            "####D######D########D#####D#####",
            "#..........#........#..........#",
            "#..........#........#..........#",
            "#..........#........D..........#",
            "#..........#........#..........#",
            "###########D####################",
            "#..............................#",
            "#..............................#",
            "#..............H...............#",
            "#..............................#",
            "################################",
        )

        fun default(): MansionMap = parse(LAYOUT)

        fun parse(layout: List<String>): MansionMap {
            require(layout.isNotEmpty()) { "map is empty" }
            val rows = layout.size
            val cols = layout.first().length
            require(layout.all { it.length == cols }) { "map rows must share a width" }

            val walls = mutableListOf<Aabb>()
            val hideSpots = mutableListOf<HideSpot>()
            var playerSpawn = Vec2(TILE * 1.5f, TILE * 1.5f)
            var mantisSpawn = Vec2(TILE * 16.5f, TILE * 2.5f)
            var hideId = 0

            for (r in 0 until rows) {
                val line = layout[r]
                var c = 0
                while (c < cols) {
                    val ch = line[c]
                    if (ch == '#') {
                        var end = c + 1
                        while (end < cols && line[end] == '#') end++
                        walls += Aabb(
                            left = c * TILE,
                            top = r * TILE,
                            right = end * TILE,
                            bottom = (r + 1) * TILE,
                        )
                        c = end
                        continue
                    }
                    val center = Vec2((c + 0.5f) * TILE, (r + 0.5f) * TILE)
                    when (ch) {
                        'H' -> hideSpots += HideSpot(hideId++, HideKind.LOCKER, center)
                        'C' -> hideSpots += HideSpot(hideId++, HideKind.CLOSET, center)
                        'T' -> hideSpots += HideSpot(hideId++, HideKind.TABLE, center)
                        'S' -> playerSpawn = center
                        'M' -> mantisSpawn = center
                    }
                    c++
                }
            }

            val rooms = listOf(
                RoomDef("物置", tileBounds(1, 1, 10, 5)),
                RoomDef("書斎", tileBounds(12, 1, 20, 5)),
                RoomDef("寝室", tileBounds(22, 1, 30, 5)),
                RoomDef("北廊下", tileBounds(1, 7, 30, 9)),
                RoomDef("食堂", tileBounds(1, 11, 10, 16)),
                RoomDef("玄関ホール", tileBounds(12, 11, 20, 16)),
                RoomDef("応接間", tileBounds(22, 11, 30, 16)),
                RoomDef("台所", tileBounds(1, 18, 10, 21)),
                RoomDef("南廊下", tileBounds(12, 18, 20, 21)),
                RoomDef("階段の間", tileBounds(22, 18, 30, 21)),
                RoomDef("中庭・バルコニー", tileBounds(1, 23, 30, 26)),
            )

            val waypoints = listOf(
                tileCenter(5, 3),
                tileCenter(16, 3),
                tileCenter(26, 3),
                tileCenter(6, 8),
                tileCenter(16, 8),
                tileCenter(26, 8),
                tileCenter(5, 13),
                tileCenter(16, 13),
                tileCenter(26, 13),
                tileCenter(5, 19),
                tileCenter(16, 19),
                tileCenter(26, 19),
                tileCenter(8, 24),
                tileCenter(16, 25),
                tileCenter(24, 24),
                tileCenter(16, 8),
            )

            return MansionMap(
                tileSize = TILE,
                cols = cols,
                rows = rows,
                tiles = layout,
                walls = walls,
                hideSpots = hideSpots,
                rooms = rooms,
                patrolWaypoints = waypoints,
                playerSpawn = playerSpawn,
                mantisSpawn = mantisSpawn,
            )
        }

        private fun tileBounds(c0: Int, r0: Int, c1: Int, r1: Int) = Aabb(
            left = c0 * TILE,
            top = r0 * TILE,
            right = (c1 + 1) * TILE,
            bottom = (r1 + 1) * TILE,
        )

        private fun tileCenter(c: Int, r: Int) = Vec2((c + 0.5f) * TILE, (r + 0.5f) * TILE)
    }
}
