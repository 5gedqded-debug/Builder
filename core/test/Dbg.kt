import com.buildalot.core.*
fun dbg(n: Int) {
    val l = PC_LEVELS[n - 1]; val g = Game(l); var t = 0f
    while (g.status == Status.RUNNING && t < l.time) { Bot.think(g); g.tick(0.5f); t += 0.5f }
    println("L$n bp=${g.blueprints} avail=${l.available}")
    g.lots.forEach { println("  lot${it.id} prem=${it.premier} mine=${it.playerOwned} model=${it.model} job=${it.job?.kind} up=${it.upgrades} dmg=${it.damaged}") }
    println("w=${g.workers} free=${g.freeWorkers} mats=${g.materials} money=${g.money}")
}
