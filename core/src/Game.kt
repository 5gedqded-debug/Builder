package com.buildalot.core

import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

enum class Result { OK, NO_MONEY, NO_WORKERS, NO_MATS, NO_WORKERS_MATS, BUSY, LOCKED, MAX, NEED_WORKSHOP, NEED_SAWMILL, INVALID }

enum class Status { RUNNING, WON, LOST }

class Game(val level: Level, seed: Long = level.index.toLong() * 7919 + 13) {
    val rnd = Random(seed)
    val lots = ArrayList<Lot>()
    var money = level.startMoney
    var workers = level.startWorkers
    var materials = level.startMats
    var time = 0f
    var rentTimer = 0f
    var donating = false
    var status = Status.RUNNING
    var matsOrder: Pair<Int, Float>? = null   // (кол-во, осталось секунд)
    var trainLeft = 0f
    var pendingWorkers = 0
    var lastRentIncome = 0
    // счётчики для целей
    var bought = 0; var constructed = 0; var sold = 0; var demolished = 0; var repaired = 0; var inspected = 0; var permitsBought = 0
    private var damageTimer = 45f; private var saleTimer = 20f; private var taxTimerGlobal = 60f

    companion object {
        const val RENT_PERIOD = 30f
        val MAT_PACKS = listOf(100 to 1500, 250 to 3500, 500 to 6500)
        const val WORKER_BASE = 3000
        const val PERMIT_COST = 20_000
    }

    init {
        val total = level.cols * level.rows
        val prem = (0 until total).shuffled(rnd).take(level.premierCount).toSet()
        for (i in 0 until total) lots.add(Lot(i, i % level.cols, i / level.cols, i in prem))
        val premList = lots.filter { it.premier }
        premList.take((premList.size * 0.6f).toInt().coerceAtLeast(if (premList.isNotEmpty()) 1 else 0)).forEach { it.playerOwned = true }
        val order = (0 until total).filter { !lots[it].premier }.shuffled(rnd)
        var k = 0
        // постройки, не являющиеся целью уровня, уже стоят (открыты на прошлых уровнях)
        val goalBuildings = level.goals.mapNotNull { it.building }.toSet()
        for (b in level.buildings) if (b !in goalBuildings && k < order.size) { val l = lots[order[k++]]; l.playerOwned = true; l.building = b }
        repeat(level.ownedHouses) { if (k < order.size) { val l = lots[order[k++]]; l.playerOwned = true; l.house = level.houses.first() } }
        repeat(level.ownedEmpty) { if (k < order.size) lots[order[k++]].playerOwned = true }
        while (k < order.size) { val l = lots[order[k++]]; if (rnd.nextFloat() < 0.7f) l.house = level.houses.random(rnd) }
        lots.filter { it.playerOwned && it.hasHouse }.take(level.damagedStart).forEach { it.damaged = true }
    }

    // ---------- Запросы ----------
    fun hasBuilding(b: BuildingType) = lots.any { it.building == b && it.job == null }
    val busyWorkers get() = lots.sumOf { it.job?.workers ?: 0 }
    val freeWorkers get() = workers - busyWorkers
    val rentIncome get() = lots.filter { it.playerOwned && it.hasHouse && !it.damaged && it.tax == 0 && it.job?.kind != JobKind.CONSTRUCT }.sumOf { it.rent() }
    val potentialIncome get() = lots.filter { it.playerOwned && it.hasHouse }.sumOf { it.rent() }
    fun workerPrice() = (WORKER_BASE * (workers + 1) / 2).let { if (hasBuilding(BuildingType.WORKSHOP)) it / 2 else it }
    fun matPrice(i: Int) = MAT_PACKS[i].second.let { if (hasBuilding(BuildingType.SAWMILL)) (it * 0.7f).toInt() else it }
    fun matTime(i: Int) = listOf(6f, 12f, 20f)[i] * (if (hasBuilding(BuildingType.SAWMILL)) 0.4f else 1f)

    private fun need(w: Int, m: Int): Result {
        val lw = freeWorkers < w; val lm = materials < m
        return if (lw && lm) Result.NO_WORKERS_MATS else if (lw) Result.NO_WORKERS else if (lm) Result.NO_MATS else Result.OK
    }
    private fun start(l: Lot, job: Job, m: Int): Result {
        val r = need(job.workers, m); if (r != Result.OK) return r
        materials -= m; l.job = job; return Result.OK
    }

    // ---------- Действия ----------
    fun construct(l: Lot, t: HouseType): Result {
        if (!l.playerOwned || !l.isEmpty || l.job != null) return Result.INVALID
        if (t !in level.houses) return Result.LOCKED
        val r = start(l, Job(JobKind.CONSTRUCT, t.time, t.workers, house = t), t.mats)
        return r
    }
    fun constructBuilding(l: Lot, b: BuildingType): Result {
        if (!l.playerOwned || !l.isEmpty || l.job != null) return Result.INVALID
        if (b !in level.buildings) return Result.LOCKED
        return start(l, Job(JobKind.CONSTRUCT, b.time, b.workers, building = b), b.mats)
    }
    fun upgradeCost(l: Lot) = (l.house!!.mats * 0.4f).toInt()
    fun upgrade(l: Lot): Result {
        val h = l.house ?: return Result.INVALID
        if (!l.playerOwned || l.job != null || l.damaged) return Result.INVALID
        if (l.upgrades >= level.maxUpgrades) return Result.MAX
        if (l.upgrades == 3) { if (!hasBuilding(BuildingType.SAWMILL)) return Result.NEED_SAWMILL; if (!l.permit) return Result.LOCKED }
        val r = start(l, Job(JobKind.UPGRADE, h.time * 0.5f, max(1, h.workers - 1)), upgradeCost(l))
        return r
    }
    fun buyPermit(l: Lot): Result {
        if (!l.playerOwned || !l.hasHouse || l.job != null) return Result.INVALID
        if (l.permit) return Result.MAX
        if (!hasBuilding(BuildingType.SAWMILL)) return Result.NEED_SAWMILL
        if (money < PERMIT_COST) return Result.NO_MONEY
        money -= PERMIT_COST; l.job = Job(JobKind.PERMIT, 5f, 0); return Result.OK
    }
    fun repair(l: Lot): Result {
        val h = l.house ?: return Result.INVALID
        if (!l.damaged || l.job != null) return Result.INVALID
        val f = if (l.damagedFor > 60f && level.damageRate > 1f) 2 else 1
        return start(l, Job(JobKind.REPAIR, 6f * f, f * max(1, h.workers / 2)), (h.mats * 0.2f * f).toInt())
    }
    fun inspect(l: Lot): Result {
        if (!l.playerOwned || !l.hasHouse || l.job != null) return Result.INVALID
        if (!hasBuilding(BuildingType.WORKSHOP)) return Result.NEED_WORKSHOP
        if (l.inspected) return Result.MAX
        return start(l, Job(JobKind.INSPECT, 5f, 1), 10)
    }
    fun demolish(l: Lot): Result {
        if (!l.playerOwned || l.isEmpty || l.job != null) return Result.INVALID
        return start(l, Job(JobKind.DEMOLISH, 6f, 1), 0)
    }
    fun listHouse(l: Lot, on: Boolean = true): Result {
        if (!l.playerOwned || !l.hasHouse || l.job != null) return Result.INVALID
        l.listed = on; l.offer = 0; l.listTimer = 0f; return Result.OK
    }
    fun acceptOffer(l: Lot): Result {
        if (l.offer <= 0) return Result.INVALID
        money += l.offer; sold++
        l.house = null; l.building = null; l.upgrades = 0; l.permit = false; l.inspected = false; l.damaged = false
        l.listed = false; l.offer = 0; l.tax = 0; l.playerOwned = true   // участок остаётся у игрока
        return Result.OK
    }
    fun rejectOffer(l: Lot) { l.offer = 0; l.listTimer = 0f }
    fun sellLot(l: Lot): Result {
        if (!l.playerOwned || !l.isEmpty || l.job != null) return Result.INVALID
        money += (l.lotPrice() * 0.75f).toInt(); l.playerOwned = false; return Result.OK
    }
    fun buyForSale(l: Lot): Result {
        if (l.forSalePrice <= 0) return Result.INVALID
        if (money < l.forSalePrice) return Result.NO_MONEY
        money -= l.forSalePrice; l.forSalePrice = 0; l.playerOwned = true; bought++; return Result.OK
    }
    fun buyLot(l: Lot): Result {   // покупка пустого чужого участка
        if (l.playerOwned || l.hasHouse) return Result.INVALID
        if (money < l.lotPrice()) return Result.NO_MONEY
        money -= l.lotPrice(); l.playerOwned = true; return Result.OK
    }
    fun payTax(l: Lot): Result {
        if (l.tax <= 0) return Result.INVALID
        if (money < l.tax) return Result.NO_MONEY
        money -= l.tax; l.tax = 0; return Result.OK
    }
    fun toggleDonate() { donating = !donating }

    fun buyWorker(): Result {
        val p = workerPrice(); if (money < p) return Result.NO_MONEY
        if (trainLeft > 0) return Result.BUSY
        money -= p; trainLeft = if (hasBuilding(BuildingType.WORKSHOP)) 5f else 9f; pendingWorkers = 1; return Result.OK
    }
    fun buyMaterials(i: Int): Result {
        if (matsOrder != null) return Result.BUSY
        val p = matPrice(i); if (money < p) return Result.NO_MONEY
        money -= p; matsOrder = MAT_PACKS[i].first to matTime(i); return Result.OK
    }

    // ---------- Симуляция ----------
    fun tick(dt: Float) {
        if (status != Status.RUNNING) return
        time += dt
        matsOrder?.let { (n, left) -> if (left - dt <= 0) { materials += n; matsOrder = null } else matsOrder = n to left - dt }
        if (trainLeft > 0) { trainLeft -= dt; if (trainLeft <= 0) { workers += pendingWorkers; pendingWorkers = 0 } }
        for (l in lots) {
            l.job?.let { j -> j.left -= dt; if (j.left <= 0) finish(l, j) }
            if (l.damaged) l.damagedFor += dt
            if (l.tax > 0) { l.taxTimer += dt; if (l.taxTimer > 40f && level.index >= 23) { l.tax = (l.tax * 1.5f).toInt(); l.taxTimer = 0f } }
            if (l.forSalePrice > 0) { l.forSaleTimer -= dt; if (l.forSaleTimer <= 0) l.forSalePrice = 0 }
            if (l.listed) {
                if (l.offer > 0) { l.offerTimer -= dt; if (l.offerTimer <= 0) { l.offer = 0; l.listTimer = 0f } }
                else { l.listTimer += dt; if (l.listTimer > 6f + (l.id % 4)) { l.offer = (l.value() * (0.95f + rnd.nextFloat() * 0.25f)).toInt(); l.offerTimer = 20f } }
            }
        }
        rentTimer += dt
        if (rentTimer >= RENT_PERIOD) {
            rentTimer = 0f; lastRentIncome = rentIncome; money += lastRentIncome
            if (hasBuilding(BuildingType.BANK)) money += min((money * 0.01f).toInt(), 50_000)
        }
        // случайные события
        saleTimer -= dt
        if (saleTimer <= 0) {
            saleTimer = 25f + rnd.nextFloat() * 15f
            val c = lots.filter { !it.playerOwned && it.forSalePrice == 0 }
            if (c.isNotEmpty()) { val l = c.random(rnd); l.forSalePrice = if (l.hasHouse) (l.value().coerceAtLeast(l.house!!.value) * 0.85f).toInt() else l.lotPrice(); l.forSaleTimer = 40f }
        }
        if (level.damageRate > 0) {
            damageTimer -= dt
            if (damageTimer <= 0) {
                damageTimer = 45f / level.damageRate * (if (hasBuilding(BuildingType.FIRE_STATION)) 2f else 1f)
                val c = lots.filter { it.playerOwned && it.hasHouse && !it.damaged && !it.inspected && it.job == null }
                if (c.isNotEmpty()) c.random(rnd).apply { damaged = true; damagedFor = 0f }
            }
        }
        if (level.tax && !donating) {
            taxTimerGlobal -= dt
            if (taxTimerGlobal <= 0) {
                taxTimerGlobal = 70f
                val c = lots.filter { it.playerOwned && it.hasHouse && it.tax == 0 && it.job == null }
                if (c.isNotEmpty()) c.random(rnd).apply { tax = (value() * 0.05f).toInt(); taxTimer = 0f }
            }
        } else if (donating) lots.forEach { it.tax = 0 }
        // победа / поражение
        if (goalsDone() && lots.none { it.playerOwned && it.damaged }) status = Status.WON
        else if (level.deadline > 0 && time >= level.deadline) status = Status.LOST
    }

    private fun finish(l: Lot, j: Job) {
        l.job = null
        when (j.kind) {
            JobKind.CONSTRUCT -> { l.house = j.house; l.building = j.building; l.upgrades = 0; if (j.house != null) constructed++ }
            JobKind.UPGRADE -> { l.upgrades++; l.inspected = l.inspected && false; l.permit = false }
            JobKind.REPAIR -> { l.damaged = false; l.damagedFor = 0f; repaired++ }
            JobKind.DEMOLISH -> { l.house = null; l.building = null; l.upgrades = 0; l.permit = false; l.inspected = false; l.damaged = false; l.listed = false; l.offer = 0; l.tax = 0; demolished++ }
            JobKind.INSPECT -> { l.inspected = true; inspected++ }
            JobKind.PERMIT -> { l.permit = true; permitsBought++ }
        }
    }

    // ---------- Цели ----------
    private fun owned() = lots.filter { it.playerOwned && it.hasHouse && it.job?.kind != JobKind.CONSTRUCT }
    fun progress(g: Goal): Pair<Int, Int> {
        val cur = when (g.kind) {
            GoalKind.BUY_HOUSES -> bought
            GoalKind.CONSTRUCT_HOUSES -> constructed
            GoalKind.OWN_HOUSES -> owned().size
            GoalKind.DEMOLISH -> demolished
            GoalKind.BANK_DONATING -> if (donating && hasBuilding(BuildingType.BANK)) 1 else 0
            GoalKind.EMPTY_LOTS -> lots.count { it.playerOwned && it.isEmpty }.let { if (g.n == 0) (if (it == 0) 0 else -1) else it }
            GoalKind.STAR_HOUSES -> owned().count { it.upgrades >= 4 }
            GoalKind.OWN_TYPE -> if (g.building != null) lots.count { it.playerOwned && it.building == g.building && it.job == null }
                else owned().count { it.house == g.house && (!g.premier || it.premier) }
            GoalKind.OWN_STARS -> owned().count { (g.house == null || it.house == g.house) && it.upgrades >= g.stars }
            GoalKind.INSPECT -> inspected
            GoalKind.CASH -> money
            GoalKind.PERMITS -> permitsBought
            GoalKind.PREMIER_LOTS -> lots.count { it.playerOwned && it.premier }
            GoalKind.RENT -> potentialIncome
            GoalKind.REPAIR -> repaired
            GoalKind.SELL -> sold
            GoalKind.WORKERS -> workers
        }
        return if (g.kind == GoalKind.EMPTY_LOTS && g.n == 0) (if (cur == 0) 1 else 0) to 1 else cur to g.n
    }
    fun done(g: Goal) = progress(g).let { it.first >= it.second }
    fun goalsDone(): Boolean {
        if (level.casual) return money >= level.casualGoal
        return level.goals.all { done(it) }
    }
}
