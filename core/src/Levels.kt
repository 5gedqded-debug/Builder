package com.buildalot.core

import com.buildalot.core.BuildingType.*
import com.buildalot.core.GoalKind.*
import com.buildalot.core.HouseType.*

/** Индексы строк в strings.json (оригинал). Интро уровня i = 224+i, успех = 259+i, провал = 311+..., финал города = 294+town. */
object Texts {
    const val INTRO = 224; const val SUCCESS = 259; const val TOWN_END = 294; const val FAIL = 311
    val TOWNS = listOf(213, 214, 215, 216, 217, 218, 219, 220)
    val TOWN_LEVELS = listOf(3, 3, 4, 5, 5, 5, 5, 5)
    val MAYORS = listOf(0x42b, 0x42c, 0x42d, 0x42e, 0x42f, 0x430, 0x431, 0x432) // портреты r_<hex>_0.png
    val TOWN_CARDS = (0x423..0x42a).toList()
}

private val R = RAMBLER; private val C = COLONIAL; private val T = TUDOR; private val E = ESTATE; private val M = MANSION; private val K = CASTLE
private fun hs(upTo: HouseType) = HouseType.values().filter { it.ordinal <= upTo.ordinal }

private fun lv(i: Int, town: Int, top: HouseType, b: List<BuildingType>, cols: Int, rows: Int, prem: Int, money: Int, w: Int, mats: Int,
               oe: Int, oh: Int, dl: Float, goals: List<Goal>, dmg: Float = 0f, tax: Boolean = false, up: Int = 3, dmgStart: Int = 0, tut: Boolean = false) =
    Level(i, town, false, cols, rows, prem, hs(top), b, money, w, mats, oe, oh, dmgStart, dl, goals, up, tax, dmg, tut)

val CAREER: List<Level> = listOf(
    // Meadow Dale (обучение)
    lv(0, 0, R, listOf(), 3, 2, 0, 20_000, 2, 160, 3, 0, 600f, listOf(Goal(CONSTRUCT_HOUSES, 2)), tut = true),
    lv(1, 0, R, listOf(), 3, 3, 0, 40_000, 2, 200, 1, 2, 600f, listOf(Goal(BUY_HOUSES, 2), Goal(RENT, 4000)), tut = true),
    lv(2, 0, R, listOf(), 3, 3, 0, 20_000, 3, 40, 2, 0, 900f, listOf(Goal(CONSTRUCT_HOUSES, 2), Goal(SELL, 2), Goal(CASH, 115_000)), tut = true),
    // Pleasant Valley
    lv(3, 1, C, listOf(), 4, 3, 0, 60_000, 3, 400, 4, 2, 900f, listOf(Goal(OWN_TYPE, 1, C))),
    lv(4, 1, C, listOf(), 4, 3, 0, 60_000, 3, 600, 4, 2, 1200f, listOf(Goal(OWN_TYPE, 3, C), Goal(REPAIR, 2)), dmg = 1f, dmgStart = 2),
    lv(5, 1, C, listOf(), 4, 3, 0, 80_000, 4, 800, 4, 3, 1200f, listOf(Goal(OWN_TYPE, 5, C), Goal(RENT, 9000)), dmg = 1f),
    // River Glen
    lv(6, 2, T, listOf(), 4, 4, 0, 80_000, 4, 800, 4, 4, 1500f, listOf(Goal(OWN_TYPE, 3, T), Goal(DEMOLISH, 1))),
    lv(7, 2, T, listOf(), 4, 4, 0, 100_000, 4, 900, 4, 4, 1500f, listOf(Goal(OWN_TYPE, 4, T), Goal(CASH, 150_000))),
    lv(8, 2, T, listOf(WORKSHOP), 4, 4, 0, 100_000, 4, 900, 5, 4, 1500f, listOf(Goal(OWN_TYPE, 1, null, WORKSHOP), Goal(OWN_HOUSES, 6)), dmg = 1f),
    lv(9, 2, T, listOf(WORKSHOP), 4, 4, 0, 100_000, 5, 1000, 4, 6, 1500f, listOf(Goal(OWN_STARS, 3, null, null, 2)), dmg = 1f),
    // Evergreen Park
    lv(10, 3, E, listOf(WORKSHOP), 5, 4, 0, 150_000, 5, 1200, 5, 6, 1800f, listOf(Goal(OWN_TYPE, 3, E)), dmg = 1f),
    lv(11, 3, E, listOf(WORKSHOP), 5, 4, 0, 150_000, 5, 1200, 5, 6, 1800f, listOf(Goal(INSPECT, 3), Goal(OWN_TYPE, 4, E)), dmg = 1.5f),
    lv(12, 3, E, listOf(WORKSHOP, BANK), 5, 4, 0, 150_000, 5, 1300, 5, 6, 2100f, listOf(Goal(OWN_TYPE, 1, null, BANK), Goal(CASH, 800_000)), dmg = 1f),
    lv(13, 3, E, listOf(WORKSHOP, BANK), 5, 4, 0, 200_000, 5, 1300, 5, 6, 2100f, listOf(Goal(OWN_TYPE, 5, E), Goal(RENT, 30_000)), dmg = 1f, tax = true),
    lv(14, 3, E, listOf(WORKSHOP, BANK), 5, 4, 0, 200_000, 5, 1300, 5, 6, 2100f, listOf(Goal(BANK_DONATING, 1), Goal(CASH, 1_000_000)), dmg = 1f, tax = true),
    // Lakeside
    lv(15, 4, T, listOf(WORKSHOP, BANK), 5, 4, 5, 150_000, 5, 1200, 5, 6, 1800f, listOf(Goal(OWN_TYPE, 2, T, null, 0, true), Goal(PREMIER_LOTS, 3)), dmg = 1f),
    lv(16, 4, M, listOf(WORKSHOP, BANK), 5, 4, 5, 250_000, 6, 1600, 5, 6, 2400f, listOf(Goal(OWN_TYPE, 1, M), Goal(CASH, 1_000_000)), dmg = 1f, tax = true),
    lv(17, 4, M, listOf(WORKSHOP, BANK), 5, 4, 5, 250_000, 6, 1600, 5, 6, 2400f, listOf(Goal(OWN_TYPE, 3, M), Goal(EMPTY_LOTS, 0)), dmg = 1.5f, tax = true),
    lv(18, 4, M, listOf(WORKSHOP, BANK), 5, 4, 5, 300_000, 6, 1600, 5, 6, 2400f, listOf(Goal(OWN_TYPE, 4, M, null, 0, true), Goal(REPAIR, 3)), dmg = 2f, tax = true),
    lv(19, 4, M, listOf(WORKSHOP, BANK, SAWMILL), 5, 4, 5, 300_000, 6, 1600, 5, 6, 2400f, listOf(Goal(OWN_TYPE, 1, null, SAWMILL), Goal(RENT, 60_000)), dmg = 1.5f, tax = true),
    // Granite Springs
    lv(20, 5, M, listOf(WORKSHOP, BANK, SAWMILL, FIRE_STATION), 5, 5, 0, 300_000, 6, 1800, 6, 8, 2400f, listOf(Goal(OWN_TYPE, 1, null, FIRE_STATION)), dmg = 1.5f, tax = true),
    lv(21, 5, M, listOf(WORKSHOP, BANK, SAWMILL, FIRE_STATION), 5, 5, 0, 400_000, 7, 2000, 6, 8, 2700f, listOf(Goal(STAR_HOUSES, 2), Goal(PERMITS, 2)), dmg = 1.5f, tax = true, up = 4),
    lv(22, 5, M, listOf(WORKSHOP, BANK, SAWMILL, FIRE_STATION), 5, 5, 5, 400_000, 7, 2000, 6, 8, 2700f, listOf(Goal(OWN_TYPE, 3, M, null, 0, true)), dmg = 1.5f, tax = true, up = 4),
    lv(23, 5, M, listOf(WORKSHOP, BANK, SAWMILL, FIRE_STATION), 5, 5, 5, 400_000, 7, 2000, 6, 8, 2700f, listOf(Goal(CASH, 3_000_000), Goal(OWN_HOUSES, 10)), dmg = 1.5f, tax = true, up = 4),
    lv(24, 5, M, listOf(WORKSHOP, BANK, SAWMILL, FIRE_STATION), 5, 5, 5, 400_000, 7, 2000, 6, 8, 2700f, listOf(Goal(RENT, 120_000)), dmg = 1.5f, tax = true, up = 4),
    // Summit Ridge
    lv(25, 6, K, listOf(WORKSHOP, BANK, SAWMILL, FIRE_STATION), 5, 5, 0, 500_000, 8, 2500, 6, 8, 2700f, listOf(Goal(OWN_TYPE, 1, K)), dmg = 1.5f, tax = true, up = 4),
    lv(26, 6, K, listOf(WORKSHOP, BANK, SAWMILL, FIRE_STATION), 5, 5, 0, 500_000, 8, 2500, 6, 8, 2700f, listOf(Goal(OWN_TYPE, 3, K), Goal(RENT, 200_000)), dmg = 1.5f, tax = true, up = 4),
    lv(27, 6, K, listOf(WORKSHOP, BANK, SAWMILL, FIRE_STATION), 5, 5, 0, 500_000, 8, 2500, 6, 8, 2700f, listOf(Goal(OWN_TYPE, 1, null, SAWMILL), Goal(OWN_TYPE, 4, K)), dmg = 1.5f, tax = true, up = 4),
    lv(28, 6, K, listOf(WORKSHOP, BANK, SAWMILL, FIRE_STATION, ICE_RINK), 5, 5, 0, 600_000, 8, 2500, 6, 8, 3000f, listOf(Goal(OWN_TYPE, 1, null, BANK), Goal(CASH, 5_000_000)), dmg = 1.5f, tax = true, up = 4),
    lv(29, 6, K, listOf(WORKSHOP, BANK, SAWMILL, FIRE_STATION, ICE_RINK), 5, 5, 0, 600_000, 8, 2500, 6, 8, 3000f, listOf(Goal(OWN_TYPE, 1, null, ICE_RINK)), dmg = 1.5f, tax = true, up = 4),
    // Palm Grove
    lv(30, 7, K, listOf(WORKSHOP, BANK, SAWMILL, FIRE_STATION, CINEMA), 6, 5, 5, 600_000, 8, 2500, 8, 8, 3000f, listOf(Goal(WORKERS, 12)), dmg = 1.5f, tax = true, up = 4),
    lv(31, 7, K, listOf(WORKSHOP, BANK, SAWMILL, FIRE_STATION, CINEMA), 6, 5, 5, 600_000, 10, 3000, 8, 8, 3000f, listOf(Goal(OWN_TYPE, 4, K), Goal(OWN_TYPE, 3, M)), dmg = 1.5f, tax = true, up = 4),
    lv(32, 7, K, listOf(WORKSHOP, BANK, SAWMILL, FIRE_STATION, CINEMA), 6, 5, 5, 700_000, 10, 3000, 8, 8, 3300f, listOf(Goal(OWN_TYPE, 1, null, CINEMA)), dmg = 1.5f, tax = true, up = 4),
    lv(33, 7, K, listOf(WORKSHOP, BANK, SAWMILL, FIRE_STATION, CINEMA), 6, 5, 5, 700_000, 10, 3000, 8, 8, 3300f, listOf(Goal(CASH, 10_000_000)), dmg = 1.5f, tax = true, up = 4),
    lv(34, 7, K, listOf(WORKSHOP, BANK, SAWMILL, FIRE_STATION, CINEMA), 6, 5, 5, 800_000, 10, 3000, 8, 8, 3600f, listOf(Goal(OWN_TYPE, 6, K), Goal(RENT, 250_000), Goal(WORKERS, 14)), dmg = 2f, tax = true, up = 4),
)

val CASUAL: List<Level> = listOf(250_000, 500_000, 1_000_000, 2_500_000, 5_000_000, 10_000_000).mapIndexed { i, g ->
    val top = HouseType.values()[minOf(5, i + 1)]
    Level(100 + i, i, true, 5, 4, 4, hs(top), BuildingType.values().toList(), 100_000, 4 + i, 1000, 5, 5, 0, 0f, emptyList(), 3 + (if (i > 2) 1 else 0), i > 1, 1f, false, g)
}

fun unlockedCareer(done: Int) = minOf(done, CAREER.size - 1)
