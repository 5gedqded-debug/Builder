package com.buildalot.core

enum class HouseType(val titleIdx: Int, val mats: Int, val workers: Int, val time: Float, val value: Int, val rent: Int, val icon: Int) {
    RAMBLER(119, 75, 1, 12f, 60_000, 750, 0x3d4),
    COLONIAL(120, 110, 2, 16f, 110_000, 1300, 0x3d5),
    TUDOR(121, 150, 2, 20f, 180_000, 2000, 0x3d6),
    ESTATE(122, 220, 3, 26f, 300_000, 3200, 0x3d7),
    MANSION(123, 320, 4, 32f, 520_000, 5200, 0x3d8),
    CASTLE(124, 480, 5, 40f, 900_000, 8500, 0x3d9);
}

enum class BuildingType(val titleIdx: Int, val mats: Int, val workers: Int, val time: Float, val icon: Int) {
    SAWMILL(125, 300, 3, 30f, 0x3da),
    BANK(126, 350, 3, 32f, 0x3cc),
    WORKSHOP(127, 250, 2, 26f, 0x3cb),
    FIRE_STATION(128, 300, 3, 30f, 0x3ce),
    CINEMA(129, 500, 4, 40f, 0x3d0),
    ICE_RINK(130, 450, 4, 36f, 0x3cf);
}

/** Множители дохода/стоимости по числу апгрейдов (0..4). 750 -> 900 как в туториале. */
val STAR_MULT = floatArrayOf(1.0f, 1.2f, 1.45f, 1.75f, 2.1f)

enum class JobKind { CONSTRUCT, UPGRADE, REPAIR, DEMOLISH, INSPECT, PERMIT }

class Job(val kind: JobKind, val total: Float, val workers: Int, val house: HouseType? = null, val building: BuildingType? = null) {
    var left = total
}

class Lot(val id: Int, val col: Int, val row: Int, val premier: Boolean) {
    var playerOwned = false
    var house: HouseType? = null
    var building: BuildingType? = null
    var upgrades = 0
    var damaged = false
    var damagedFor = 0f
    var permit = false
    var inspected = false
    var listed = false          // игрок выставил на продажу
    var listTimer = 0f
    var offer = 0               // предложение покупателя
    var offerTimer = 0f
    var forSalePrice = 0        // чужой объект выставлен на продажу
    var forSaleTimer = 0f
    var tax = 0
    var taxTimer = 0f
    var job: Job? = null

    val isEmpty get() = house == null && building == null && job?.kind != JobKind.CONSTRUCT
    val hasHouse get() = house != null
    private val pm get() = if (premier) 1.35f else 1f
    fun value(): Int = (house?.let { it.value * STAR_MULT[upgrades] * pm } ?: 0f).toInt()
    fun rent(): Int = (house?.let { it.rent * STAR_MULT[upgrades] * pm } ?: 0f).toInt()
    fun lotPrice(): Int = if (premier) 40_000 else 20_000
}

enum class GoalKind { BUY_HOUSES, CONSTRUCT_HOUSES, OWN_HOUSES, DEMOLISH, BANK_DONATING, EMPTY_LOTS, STAR_HOUSES, OWN_TYPE,
    INSPECT, CASH, PERMITS, PREMIER_LOTS, RENT, REPAIR, SELL, WORKERS, OWN_STARS }

data class Goal(val kind: GoalKind, val n: Int = 1, val house: HouseType? = null, val building: BuildingType? = null,
                val stars: Int = 0, val premier: Boolean = false)

data class Level(
    val index: Int, val town: Int, val casual: Boolean = false,
    val cols: Int, val rows: Int, val premierCount: Int,
    val houses: List<HouseType>, val buildings: List<BuildingType>,
    val startMoney: Int, val startWorkers: Int, val startMats: Int,
    val ownedEmpty: Int, val ownedHouses: Int, val damagedStart: Int = 0,
    val deadline: Float, val goals: List<Goal>,
    val maxUpgrades: Int = 3, val tax: Boolean = false, val damageRate: Float = 0f,
    val tutorial: Boolean = false, val casualGoal: Int = 0,
)
