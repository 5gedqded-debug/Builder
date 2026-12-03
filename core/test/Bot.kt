import com.buildalot.core.*


/** Простой жадный бот — проверка, что уровни проходимы. */
object Bot {
    fun play(level: Level, maxTime: Float = 6000f): Pair<Status, Float> {
        val g = Game(level)
        var t = 0f
        while (g.status == Status.RUNNING && t < maxTime) {
            think(g); g.tick(0.5f); t += 0.5f
        }
        return g.status to g.time
    }

    fun think(g: Game) {
        val L = g.level
        for (l in g.lots) { if (l.offer > 0) g.acceptOffer(l) }
        for (l in g.lots) if (l.tax > 0) g.payTax(l)
        for (l in g.lots) if (l.damaged && l.job == null) g.repair(l)
        if (L.tax && !g.donating && g.hasBuilding(BuildingType.BANK)) g.toggleDonate()
        // покупка ресурсов
        if (g.materials < 400 && g.matsOrder == null) { for (i in 2 downTo 0) if (g.money > g.matPrice(i) + (if (g.materials < 100) 0 else 20000)) { g.buyMaterials(i); break } }
        val need = L.goals.filter { !g.done(it) }
        val wantWorkers = L.goals.filter { it.kind == GoalKind.WORKERS }.maxOfOrNull { it.n } ?: (4 + L.index / 3)
        if (g.workers < wantWorkers && g.money > g.workerPrice() + 30000) g.buyWorker()
        // цели: здания
        for (gl in need) {
            if (gl.kind == GoalKind.OWN_TYPE && gl.building != null) build(g) { l -> g.constructBuilding(l, gl.building) }
            if (gl.kind == GoalKind.INSPECT) g.lots.filter { it.playerOwned && it.hasHouse && !it.inspected }.firstOrNull()?.let { g.inspect(it) }
            if (gl.kind == GoalKind.PERMITS) g.lots.filter { it.playerOwned && it.hasHouse && it.upgrades == 3 && !it.permit }.firstOrNull()?.let { g.buyPermit(it) }
            if (gl.kind == GoalKind.DEMOLISH) g.lots.firstOrNull { it.playerOwned && it.hasHouse && it.job == null && it.house != HouseType.RAMBLER.takeIf { L.index == 99 } }?.let { if (g.demolished == 0) g.demolish(it) }
            if (gl.kind == GoalKind.BANK_DONATING && !g.donating) g.toggleDonate()
        }
        // покупка выставленных чужих объектов
        for (l in g.lots) if (l.forSalePrice > 0 && g.money > l.forSalePrice + 10000) g.buyForSale(l)
        for (l in g.lots) if (!l.playerOwned && !l.hasHouse && g.money > l.lotPrice() + 50000 && L.goals.any { it.kind == GoalKind.EMPTY_LOTS || it.kind == GoalKind.PREMIER_LOTS || it.kind == GoalKind.OWN_TYPE }) g.buyLot(l)
        for (l in g.lots) if (!l.playerOwned && l.premier && g.money > l.lotPrice() + 50000 && L.goals.any { it.kind == GoalKind.PREMIER_LOTS || it.premier }) { if (!l.hasHouse) g.buyLot(l) }
        // строим лучший дом, нужный для целей
        val wantType = need.filter { it.kind == GoalKind.OWN_TYPE && it.house != null }.map { it.house!! }.firstOrNull() ?: L.houses.last()
        val prem = need.any { it.premier }
        build(g, preferPremier = prem) { l -> g.construct(l, wantType) }
        // апгрейды
        if (L.maxUpgrades > 0) for (l in g.lots) if (l.playerOwned && l.hasHouse && l.job == null && !l.damaged && l.upgrades < L.maxUpgrades) {
            if (l.upgrades == 3 && !l.permit) { g.buyPermit(l); continue }
            g.upgrade(l)
        }
        // продажа для кэш-целей и пока нет места для лота
        if (L.casual || need.any { it.kind == GoalKind.CASH || it.kind == GoalKind.SELL }) {
            val maxVal = g.lots.filter { it.playerOwned && it.hasHouse && it.job == null && !it.listed }
            if (need.any { it.kind == GoalKind.SELL } || g.money < 0) maxVal.forEach { g.listHouse(it) }
            else if (L.casual || need.any { it.kind == GoalKind.CASH }) {
                // сохраняем ренту, продаём только полностью улучшенные
                maxVal.filter { it.upgrades >= L.maxUpgrades }.forEach { g.listHouse(it) }
            }
        }
        if (L.goals.any { it.kind == GoalKind.EMPTY_LOTS }) { /* строим везде */ }
    }

    private fun build(g: Game, preferPremier: Boolean = false, f: (Lot) -> Result) {
        val c = g.lots.filter { it.playerOwned && it.isEmpty && it.job == null }.sortedByDescending { it.premier && preferPremier }
        for (l in c) { val r = f(l); if (r == Result.OK) return; if (r == Result.NO_MATS || r == Result.NO_WORKERS || r == Result.NO_WORKERS_MATS) return }
    }
}

fun debugLevel(level: Level): String {
    val g = Game(level); var t = 0f
    while (g.status == Status.RUNNING && t < level.deadline) { Bot.think(g); g.tick(0.5f); t += 0.5f }
    return "money=${g.money} w=${g.workers} mats=${g.materials} dmg=${g.lots.count{it.damaged}} " + level.goals.joinToString { "${it.kind}:${g.progress(it)}" }
}
