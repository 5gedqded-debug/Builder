import com.buildalot.core.*
fun main(a: Array<String>) {
    if (a.isNotEmpty()) { dbg(a[0].toInt()); return }
    var bad = 0
    for (l in PC_LEVELS) {
        val (s, t) = Bot.play(l)
        val ok = s == Status.WON
        if (!ok) {
            bad++
            val g = Game(l); var tt = 0f; while (g.status == Status.RUNNING && tt < l.time) { Bot.think(g); g.tick(0.5f); tt += 0.5f }
            println("L${l.n} FAIL time=${l.time} plots=${l.plots.size} money=${g.money} w=${g.workers} mats=${g.materials} " + l.goals.joinToString { "${it.type}:${g.progress(it)}" })
        } else println("L${l.n} ok t=${t.toInt()}/${l.time} (expert ${l.expert})")
    }
    println("failures: $bad")
}
