import com.buildalot.core.*

/** Жадный бот: проверка проходимости реальных уровней PC-версии. */
object Bot {
    fun play(level: PcLevel): Pair<Status, Float> {
        val g = Game(level); var t = 0f
        while (g.status == Status.RUNNING && t < level.time + 5) { think(g); g.tick(0.5f); t += 0.5f }
        return g.status to g.time
    }

    fun think(g: Game) {
        val L = g.level
        g.collectAll()
        for (l in g.lots) { if (l.offer > 0) g.acceptOffer(l) }
        for (l in g.lots) if (l.tax > 0) g.payTax(l)
        for (l in g.lots) if (l.damaged && l.job == null) g.repair(l)
        if (L.tax && !g.donating && g.has(BANK)) g.toggleDonate()
        if (g.materials < 500 && g.matsOrder == null) for (i in 2 downTo 0) if (g.money > g.matPrice(i) + (if (g.materials < 150) 0 else 20000)) { g.buyMaterials(i); break }
        val need = L.goals.filter { !g.done(it) }
        val wantW = L.goals.filter { it.type == "WORKERS" }.maxOfOrNull { it.a } ?: (4 + L.n / 4)
        if (g.workers < wantW && g.money > g.workerPrice() + 30000) g.buyWorker()
        // нужные модели: из целей
        val wants = ArrayList<Pair<Int, Boolean>>() // модель, на premier?
        for (gl in need) when (gl.type) {
            "HOUSE" -> repeat(gl.b) { wants.add(gl.a to false) }
            "PREMIER" -> repeat(gl.b) { wants.add(gl.a to true) }
            "UPGRADE1", "UPGRADE2", "UPGRADE3", "UPGRADE4" -> repeat(gl.a) { wants.add(gl.b to false) }
            "BLUEPRINT" -> g.buyBlueprint(gl.a)
        }
        val pre = HashSet<Int>()
        for (gl in need) when (gl.type) { "INSPECT" -> pre.add(WORKSHOP); "PERMIT", "FOURSTAR", "UPGRADE4" -> pre.add(SAWMILL); "DONATE" -> pre.add(BANK) }
        for (m in pre) if (!g.has(m) && g.lots.none { it.model == m || it.job?.model == m }) wants.add(0, m to false)
        for (gl in need) when (gl.type) {
            "INSPECT" -> g.lots.filter { it.playerOwned && it.isHouse && !it.inspected }.firstOrNull()?.let { g.inspect(it) }
            "PERMIT" -> g.lots.filter { it.playerOwned && it.isHouse && it.upgrades == 3 && !it.permit }.firstOrNull()?.let { g.buyPermit(it) }
            "DEMOLISH" -> if (g.demolished == 0) g.lots.firstOrNull { it.playerOwned && it.model == 1 && it.job == null }?.let { g.demolish(it) }
            "DONATE" -> if (!g.donating) g.toggleDonate()
        }
        val topHouse = (L.available.filter { it in 1..6 }.maxOrNull() ?: 1)
        // покупка чужих
        for (l in g.lots) if (l.forSalePrice > 0 && g.money > l.forSalePrice + 20000) g.buyForSale(l)
        val wantPrime = need.any { it.type == "PRIME" || it.type == "PREMIER" }
        for (l in g.lots) if (!l.playerOwned && l.model == 0 && g.money > l.lotPrice() + 40000 && (wantPrime || need.any { it.type == "FULL" || it.type == "EMPTY" } || l.premier.not())) g.buyLot(l)
        // premier: купить пустые, снести свои ненужные дома на premier
        if (wantPrime) {
            val prem = g.lots.filter { it.premier }
            for (l in prem) if (!l.playerOwned && l.model == 0) g.buyLot(l)
            val primeModels = need.filter { it.type == "PREMIER" }.map { it.a }.toSet()
            for (l in prem) if (l.playerOwned && l.model != 0 && l.job == null && l.model !in primeModels && l.model !in listOf(BANK, WORKSHOP, SAWMILL, FIRE_STATION)) g.demolish(l)
        }
        // стройка по целям
        for ((m, prem) in wants) {
            if (m !in g.blueprints) { g.buyBlueprint(m); if (m !in g.blueprints) continue }
            val have = g.lots.count { it.playerOwned && it.model == m && (!prem || it.premier) }
            val cands = g.lots.filter { it.playerOwned && it.isEmpty && it.job == null && (!prem || it.premier) }
            if (cands.isEmpty() && !prem) {   // освободим место: снесём самый дешёвый дом
                g.lots.filter { it.playerOwned && it.model in 1..6 && it.model != m && it.job == null }.minByOrNull { it.model }?.let { g.demolish(it) }
            }
            val c = cands.firstOrNull() ?: continue
            if (g.construct(c, m) != Result.OK) break
        }
        // апгрейды под цели UPGRADE
        val upMax = need.filter { it.type.startsWith("UPGRADE") || it.type == "FOURSTAR" }.maxOfOrNull { if (it.type == "FOURSTAR") 4 else it.type.last() - '0' } ?: 0
        val upModels = need.filter { it.type.startsWith("UPGRADE") }.map { it.b }.toSet()
        for (l in g.lots) if (l.playerOwned && l.isHouse && l.job == null && !l.damaged && l.upgrades < upMax && (upModels.isEmpty() || l.model in upModels || need.any { it.type == "FOURSTAR" })) {
            if (l.upgrades == 3 && !l.permit) { g.buyPermit(l); continue }
            g.upgrade(l)
        }
        // заполнить участки лучшим домом ради ренты/денег
        val fill = need.any { it.type == "RENT" || it.type == "MONEY" || it.type == "FULL" }
        if (fill) for (l in g.lots) if (l.playerOwned && l.isEmpty && l.job == null) {
            val m = (topHouse downTo 1).firstOrNull { it in g.blueprints } ?: 1
            if (g.construct(l, m) != Result.OK) break
        }
        if (need.any { it.type == "RENT" || it.type == "MONEY" }) for (l in g.lots) if (l.playerOwned && l.isHouse && l.job == null && !l.damaged && l.upgrades < L.maxUpgrades && l.upgrades < 3) g.upgrade(l)
        // продажа
        if (need.any { it.type == "SELL" || it.type == "MONEY" }) {
            val c = g.lots.filter { it.playerOwned && it.isHouse && it.job == null && !it.listed }
            if (need.any { it.type == "SELL" }) c.forEach { g.listHouse(it) }
            else c.filter { it.upgrades >= 3 || g.money < 0 }.forEach { g.listHouse(it) }
        }
    }
}
