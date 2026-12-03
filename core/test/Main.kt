import com.buildalot.core.*
fun main() {
    var bad = 0
    for (l in CAREER + CASUAL) {
        val (s, t) = Bot.play(l, if (l.deadline > 0) l.deadline * 1.5f else 6000f)
        val ok = s == Status.WON && (l.deadline == 0f || t <= l.deadline)
        if (!ok) { bad++; println("L${l.index} FAIL " + debugLevel(l)) }
    }
    println("failures: $bad")
}
