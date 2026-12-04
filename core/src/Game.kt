package com.buildalot.core

import kotlin.math.max
import kotlin.random.Random

enum class Result { OK, NO_MONEY, NO_WORKERS, NO_MATS, NO_WORKERS_MATS, BUSY, LOCKED, MAX, NEED_WORKSHOP, NEED_SAWMILL, NEED_BLUEPRINT, INVALID }
enum class Status { RUNNING, WON, LOST }

class Game(val level: PcLevel, seed: Long = level.n * 7919L + 13) {
    val rnd = Random(seed)
    val lots = ArrayList<Lot>()
    var money = level.money
    var workers = level.workers
    var materials = level.mats
    var time = 0f
    var rentTimer = 0f
    var donating = false
    var status = Status.RUNNING
    var matsOrder: Pair<Int, Float>? = null
    var trainLeft = 0f
    var pendingWorkers = 0
    val blueprints = HashSet<Int>(level.blueprints)
    val boughtBlueprints = HashSet<Int>()
    var constructed = 0; var sold = 0; var demolished = 0; var repaired = 0; var inspected = 0; var permitsBought = 0
    var collected = 0
    private var damageTimer = 40f; private var saleTimer = 18f; private var taxTimerGlobal = 60f

    companion object {
        const val RENT_PERIOD = 30f
        val MAT_PACKS = listOf(100 to 1500, 250 to 3500, 500 to 6500)
        const val WORKER_BASE = 3000
        const val PERMIT_COST = 20_000
    }

    init {
        val order = level.plots.indices.shuffled(rnd)
        level.plots.forEachIndexed { i, p -> lots.add(Lot(i, p.x, p.y, p.prime == 1)) }
        var k = 0
        fun give(counts: List<Int>, mine: Boolean) {
            for (m in counts.indices) repeat(counts[m]) { if (k < order.size) { val l = lots[order[k++]]; l.playerOwned = mine; l.model = m } }
        }
        // чужие дома не ставим на золотые (premier) участки — их можно купить пустыми
        val primeFirst = order.sortedByDescending { lots[it].premier }
        var kk = 0
        fun giveP(counts: List<Int>, mine: Boolean) {
            for (m in counts.indices) repeat(counts[m]) { if (kk < primeFirst.size) { val l = lots[primeFirst[kk++]]; l.playerOwned = mine; l.model = m } }
        }
        if (false) give(level.playerModels, true)
        // игроку — модели из layout (сначала пустые участки на premier), остальным — на обычные
        run {
            val prime = order.filter { lots[it].premier }; val norm = order.filter { !lots[it].premier }
            val pl = ArrayList<Int>(); level.playerModels.forEachIndexed { m, c -> repeat(c) { pl.add(m) } }
            val ot = ArrayList<Int>(); level.gameModels.forEachIndexed { m, c -> repeat(c) { ot.add(m) } }
            pl.sort(); // пустые (0) идут первыми -> на premier
            val slots = (prime + norm).toMutableList()
            for (m in pl) if (slots.isNotEmpty()) { val l = lots[slots.removeAt(0)]; l.playerOwned = true; l.model = m }
            // чужие: сначала на обычные участки
            val rest = slots.sortedBy { lots[it].premier }.toMutableList()
            for (m in ot.sortedDescending()) if (rest.isNotEmpty()) { val l = lots[rest.removeAt(0)]; l.playerOwned = false; l.model = if (l.premier) 0 else m }
            k = order.size
        }
        while (k < order.size) { lots[order[k++]].model = 0 }
    }

    // ---------- Запросы ----------
    fun has(model: Int) = lots.any { it.model == model && it.job == null }
    val busyWorkers get() = lots.sumOf { it.job?.workers ?: 0 }
    val freeWorkers get() = workers - busyWorkers
    val rentIncome get() = lots.filter { it.playerOwned && it.isHouse && !it.damaged && it.tax == 0 && it.job?.kind != JobKind.CONSTRUCT }.sumOf { it.rent() }
    val potentialIncome get() = lots.filter { it.playerOwned && it.isHouse }.sumOf { it.rent() }
    fun workerPrice() = (WORKER_BASE * (workers + 1) / 2).let { if (has(WORKSHOP)) it / 2 else it }
    fun matPrice(i: Int) = MAT_PACKS[i].second.let { if (has(SAWMILL)) (it * 0.7f).toInt() else it }
    fun matTime(i: Int) = listOf(6f, 12f, 20f)[i] * (if (has(SAWMILL)) 0.4f else 1f)
    fun upgradeCost(l: Lot) = ((l.info?.mats ?: 0) * 0.4f).toInt()

    private fun need(w: Int, m: Int): Result {
        val lw = freeWorkers < w; val lm = materials < m
        return if (lw && lm) Result.NO_WORKERS_MATS else if (lw) Result.NO_WORKERS else if (lm) Result.NO_MATS else Result.OK
    }
    private fun start(l: Lot, job: Job, m: Int): Result {
        val r = need(job.workers, m); if (r != Result.OK) return r
        materials -= m; l.job = job; return Result.OK
    }

    // ---------- Действия ----------
    fun buyBlueprint(model: Int): Result {
        val mi = MODELS[model] ?: return Result.INVALID
        if (model in blueprints) return Result.MAX
        if (model !in level.available) return Result.LOCKED
        if (money < mi.blueprint) return Result.NO_MONEY
        money -= mi.blueprint; blueprints.add(model); boughtBlueprints.add(model); return Result.OK
    }
    fun construct(l: Lot, model: Int): Result {
        val mi = MODELS[model] ?: return Result.INVALID
        if (!l.playerOwned || !l.isEmpty || l.job != null) return Result.INVALID
        if (model !in blueprints) return Result.NEED_BLUEPRINT
        return start(l, Job(JobKind.CONSTRUCT, mi.time, mi.workers, model), mi.mats)
    }
    fun upgrade(l: Lot): Result {
        val mi = l.info ?: return Result.INVALID
        if (!mi.house || !l.playerOwned || l.job != null || l.damaged) return Result.INVALID
        if (l.upgrades >= level.maxUpgrades) return Result.MAX
        if (l.upgrades == 3) { if (!has(SAWMILL)) return Result.NEED_SAWMILL; if (!l.permit) return Result.LOCKED }
        return start(l, Job(JobKind.UPGRADE, mi.time * 0.5f, max(1, mi.workers - 1)), upgradeCost(l))
    }
    fun buyPermit(l: Lot): Result {
        if (!l.playerOwned || !l.isHouse || l.job != null) return Result.INVALID
        if (l.permit) return Result.MAX
        if (!has(SAWMILL)) return Result.NEED_SAWMILL
        if (money < PERMIT_COST) return Result.NO_MONEY
        money -= PERMIT_COST; l.job = Job(JobKind.PERMIT, 5f, 0); return Result.OK
    }
    fun repair(l: Lot): Result {
        val mi = l.info ?: return Result.INVALID
        if (!l.damaged || l.job != null) return Result.INVALID
        val f = if (l.damagedFor > 60f && level.n >= 19) 2 else 1
        return start(l, Job(JobKind.REPAIR, 6f * f, f * max(1, mi.workers / 2)), (mi.mats * 0.2f * f).toInt())
    }
    fun inspect(l: Lot): Result {
        if (!l.playerOwned || !l.isHouse || l.job != null) return Result.INVALID
        if (!has(WORKSHOP)) return Result.NEED_WORKSHOP
        if (l.inspected) return Result.MAX
        return start(l, Job(JobKind.INSPECT, 5f, 1), 10)
    }
    fun demolish(l: Lot): Result {
        if (!l.playerOwned || l.isEmpty || l.job != null) return Result.INVALID
        return start(l, Job(JobKind.DEMOLISH, 6f, 1), 0)
    }
    fun collect(l: Lot): Int { val r = l.rentReady; if (r > 0) { money += r; collected += r; l.rentReady = 0 }; return r }
    fun collectAll(): Int = lots.filter { it.playerOwned }.sumOf { collect(it) }
    fun listHouse(l: Lot, on: Boolean = true): Result {
        if (!l.playerOwned || !l.isHouse || l.job != null) return Result.INVALID
        l.listed = on; l.offer = 0; l.listTimer = 0f; return Result.OK
    }
    fun acceptOffer(l: Lot): Result {
        if (l.offer <= 0) return Result.INVALID
        money += l.offer; sold++; clear(l); return Result.OK
    }
    fun rejectOffer(l: Lot) { l.offer = 0; l.listTimer = 0f }
    private fun clear(l: Lot) { l.model = 0; l.upgrades = 0; l.permit = false; l.inspected = false; l.damaged = false; l.listed = false; l.offer = 0; l.tax = 0; l.rentReady = 0 }
    fun sellLot(l: Lot): Result {
        if (!l.playerOwned || !l.isEmpty || l.job != null) return Result.INVALID
        money += (l.lotPrice() * 0.75f).toInt(); l.playerOwned = false; return Result.OK
    }
    fun buyForSale(l: Lot): Result {
        if (l.forSalePrice <= 0) return Result.INVALID
        if (money < l.forSalePrice) return Result.NO_MONEY
        money -= l.forSalePrice; l.forSalePrice = 0; l.playerOwned = true; return Result.OK
    }
    fun buyLot(l: Lot): Result {
        if (l.playerOwned || l.model != 0) return Result.INVALID
        if (money < l.lotPrice()) return Result.NO_MONEY
        money -= l.lotPrice(); l.playerOwned = true; return Result.OK
    }
    fun payTax(l: Lot): Result {
        if (l.tax <= 0) return Result.INVALID
        if (money < l.tax) return Result.NO_MONEY
        money -= l.tax; l.tax = 0; return Result.OK
    }
    fun toggleDonate(): Result { if (!has(BANK)) return Result.LOCKED; donating = !donating; return Result.OK }
    fun buyWorker(): Result {
        val p = workerPrice(); if (money < p) return Result.NO_MONEY
        if (trainLeft > 0) return Result.BUSY
        money -= p; trainLeft = if (has(WORKSHOP)) 5f else 9f; pendingWorkers = 1; return Result.OK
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
            if (l.tax > 0) { l.taxTimer += dt; if (l.taxTimer > 40f && level.n >= 24) { l.tax = (l.tax * 1.5f).toInt(); l.taxTimer = 0f } }
            if (l.forSalePrice > 0) { l.forSaleTimer -= dt; if (l.forSaleTimer <= 0) l.forSalePrice = 0 }
            if (l.listed) {
                if (l.offer > 0) { l.offerTimer -= dt; if (l.offerTimer <= 0) { l.offer = 0; l.listTimer = 0f } }
                else { l.listTimer += dt; if (l.listTimer > 6f + (l.id % 4)) { l.offer = (l.value() * (0.95f + rnd.nextFloat() * 0.25f)).toInt(); l.offerTimer = 20f } }
            }
        }
        rentTimer += dt
        if (rentTimer >= RENT_PERIOD) {
            rentTimer = 0f
            for (l in lots) if (l.playerOwned && l.isHouse && !l.damaged && l.tax == 0 && l.job == null) l.rentReady += l.rent()
            if (has(BANK)) money += minOf((money * 0.01f).toInt(), 50_000)
        }
        saleTimer -= dt
        if (saleTimer <= 0) {
            saleTimer = 20f + rnd.nextFloat() * 15f
            val c = lots.filter { !it.playerOwned && it.forSalePrice == 0 }
            if (c.isNotEmpty()) { val l = c.random(rnd); l.forSalePrice = if (l.model != 0) (l.info!!.value.coerceAtLeast(20_000) * 0.7f).toInt() else l.lotPrice(); l.forSaleTimer = 40f }
        }
        if (level.damage) {
            damageTimer -= dt
            if (damageTimer <= 0) {
                damageTimer = (if (level.n >= 16) 30f else 45f) * (if (has(FIRE_STATION)) 2f else 1f)
                val c = lots.filter { it.playerOwned && it.isHouse && !it.damaged && !it.inspected && it.job == null }
                if (c.isNotEmpty()) c.random(rnd).apply { damaged = true; damagedFor = 0f }
            }
        }
        if (level.tax && !donating) {
            taxTimerGlobal -= dt
            if (taxTimerGlobal <= 0) {
                taxTimerGlobal = 70f
                val c = lots.filter { it.playerOwned && it.isHouse && it.tax == 0 && it.job == null }
                if (c.isNotEmpty()) c.random(rnd).apply { tax = (value() * 0.02f).toInt(); taxTimer = 0f }
            }
        } else if (donating) lots.forEach { it.tax = 0 }
        if (goalsDone() && lots.none { it.playerOwned && it.damaged }) status = Status.WON
        else if (time >= level.time) status = Status.LOST
    }

    private fun finish(l: Lot, j: Job) {
        l.job = null
        when (j.kind) {
            JobKind.CONSTRUCT -> { l.model = j.model; l.upgrades = 0; if (MODELS[j.model]?.house == true) constructed++ }
            JobKind.UPGRADE -> { l.upgrades++; l.permit = false }
            JobKind.REPAIR -> { l.damaged = false; l.damagedFor = 0f; repaired++ }
            JobKind.DEMOLISH -> { clear(l); demolished++ }
            JobKind.INSPECT -> { l.inspected = true; inspected++ }
            JobKind.PERMIT -> { l.permit = true; permitsBought++ }
        }
    }

    // ---------- Цели ----------
    private fun mine() = lots.filter { it.playerOwned && it.model != 0 && it.job?.kind != JobKind.CONSTRUCT }
    fun progress(g: PG): Pair<Int, Int> {
        val own = mine()
        return when (g.type) {
            "BLUEPRINT" -> (if (g.a in boughtBlueprints) 1 else 0) to 1
            "HOUSE" -> own.count { it.model == g.a } to g.b
            "PREMIER" -> own.count { it.model == g.a && it.premier } to g.b
            "PRIME" -> lots.count { it.playerOwned && it.premier } to g.a
            "UPGRADE1", "UPGRADE2", "UPGRADE3", "UPGRADE4" -> {
                val st = g.type.last() - '0'; own.count { it.model == g.b && it.upgrades >= st } to g.a }
            "FOURSTAR" -> own.count { it.upgrades >= 4 } to g.a
            "RENT" -> potentialIncome to g.a
            "MONEY" -> money to g.a
            "WORKERS" -> workers to g.a
            "INSPECT" -> inspected to g.a
            "DONATE" -> (if (donating && has(BANK)) 1 else 0) to 1
            "DEMOLISH" -> demolished to g.a
            "REPAIR" -> repaired to g.a
            "PERMIT" -> permitsBought to g.a
            "SELL" -> sold to g.a
            "FULL" -> (if (lots.none { it.model == 0 && it.job == null }) 1 else 0) to 1
            "EMPTY" -> lots.count { it.playerOwned && (it.model == 0 || it.model == BANK) && it.job == null } to g.a
            "COUNT" -> own.count { MODELS[it.model]?.house == true } to g.a
            else -> 1 to 1
        }
    }
    fun done(g: PG) = progress(g).let { it.first >= it.second }
    fun goalsDone() = level.goals.all { done(it) }
}
