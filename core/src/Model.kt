package com.buildalot.core

/** Модель дома/здания PC-версии: id совпадает с HOUSE<id> в ресурсах и с Data в файлах уровней. */
class ModelInfo(val id: Int, val name: String, val house: Boolean, val mats: Int, val workers: Int, val time: Float,
                val rent: Int, val value: Int, val blueprint: Int, val frames: Int)

val MODELS: Map<Int, ModelInfo> = listOf(
    ModelInfo(1, "Rambler", true, 75, 1, 12f, 750, 60_000, 0, 7),
    ModelInfo(2, "Colonial", true, 110, 2, 16f, 1_500, 120_000, 15_000, 7),
    ModelInfo(3, "Tudor", true, 150, 2, 20f, 3_000, 240_000, 30_000, 9),
    ModelInfo(4, "Estate", true, 220, 3, 26f, 6_000, 480_000, 60_000, 8),
    ModelInfo(5, "Mansion", true, 320, 4, 32f, 12_000, 950_000, 120_000, 9),
    ModelInfo(6, "Castle", true, 480, 5, 40f, 24_000, 1_900_000, 250_000, 12),
    ModelInfo(7, "Bank", false, 350, 3, 32f, 0, 0, 50_000, 8),
    ModelInfo(8, "Workshop", false, 250, 2, 26f, 0, 0, 25_000, 9),
    ModelInfo(9, "Sawmill", false, 300, 3, 30f, 0, 0, 40_000, 9),
    ModelInfo(10, "Post Office", false, 200, 2, 22f, 0, 0, 20_000, 6),
    ModelInfo(11, "Library", false, 260, 2, 26f, 0, 0, 30_000, 7),
    ModelInfo(12, "Fire Station", false, 300, 3, 30f, 0, 0, 60_000, 7),
    ModelInfo(13, "Wild West Museum", false, 400, 3, 36f, 0, 0, 80_000, 7),
    ModelInfo(14, "Ice Rink", false, 450, 4, 36f, 0, 0, 120_000, 9),
    ModelInfo(15, "Surf Shop", false, 300, 3, 28f, 0, 0, 100_000, 7),
    ModelInfo(16, "Cinema", false, 500, 4, 40f, 0, 0, 200_000, 8),
    ModelInfo(17, "Marina", false, 450, 4, 36f, 0, 0, 250_000, 7),
).associateBy { it.id }

const val BANK = 7; const val WORKSHOP = 8; const val SAWMILL = 9; const val FIRE_STATION = 12

val STAR_MULT = floatArrayOf(1.0f, 1.2f, 1.45f, 1.75f, 2.1f)

/** Участок на карте 1024×768 (xMap,yMap — центр основания дома). prime = «золотой» (Premier). */
class Pt(val x: Int, val y: Int, val prime: Int)
/** Цель из файла уровня: type = BLUEPRINT/HOUSE/RENT/..., a/b = Data1/Data2. */
class PG(val type: String, val a: Int, val b: Int)

class PcLevel(
    val n: Int, val town: String, val mayor: String, val time: Int, val expert: Int,
    val money: Int, val mats: Int, val workers: Int,
    val goals: List<PG>, val plots: List<Pt>,
    val gameModels: List<Int>, val playerModels: List<Int>, val blueprints: List<Int>,
) {
    val casual get() = false
    /** Модели, доступные для покупки чертежа/постройки на этом уровне. */
    val available: Set<Int> get() {
        val s = HashSet<Int>(blueprints)
        for (g in goals) when (g.type) { "HOUSE", "PREMIER", "BLUEPRINT" -> s.add(g.a); "UPGRADE2", "UPGRADE3", "UPGRADE4" -> s.add(g.b) }
        val maxHouse = s.filter { it in 1..6 }.maxOrNull() ?: 1
        for (i in 1..maxHouse) s.add(i)
        s.retainAll(MODELS.keys); return s
    }
    val damage get() = n >= 5
    val tax get() = n >= 14
    val maxUpgrades get() = if (n >= 22) 4 else 3
}

enum class JobKind { CONSTRUCT, UPGRADE, REPAIR, DEMOLISH, INSPECT, PERMIT }

class Job(val kind: JobKind, val total: Float, val workers: Int, val model: Int = 0) { var left = total }

class Lot(val id: Int, val x: Int, val y: Int, val premier: Boolean) {
    var playerOwned = false
    var model = 0                 // 0 = пустой участок
    var upgrades = 0
    var damaged = false; var damagedFor = 0f
    var permit = false; var inspected = false
    var listed = false; var listTimer = 0f; var offer = 0; var offerTimer = 0f
    var forSalePrice = 0; var forSaleTimer = 0f
    var tax = 0; var taxTimer = 0f
    var rentReady = 0             // накопленная, ещё не собранная рента
    var job: Job? = null

    val info get() = MODELS[model]
    val isEmpty get() = model == 0 && job?.kind != JobKind.CONSTRUCT
    val isHouse get() = info?.house == true
    private val pm get() = if (premier) 1.35f else 1f
    fun value(): Int = info?.let { (it.value * STAR_MULT[upgrades] * pm).toInt() } ?: 0
    fun rent(): Int = info?.let { if (it.house) (it.rent * STAR_MULT[upgrades] * pm).toInt() else 0 } ?: 0
    fun lotPrice(): Int = if (premier) 40_000 else 20_000
}
