package com.buildalot.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.buildalot.core.*
import kotlin.math.floor
import kotlin.math.min

private enum class Panel { NONE, GOALS, WORKERS, MATS, PAUSE, CONFIRM_QUIT, CONFIRM_RESTART }
private enum class Sub { MAIN, HOUSES, BUILDINGS }

private class Action(val icon: Int, val label: String, val enabled: Boolean = true, val onClick: () -> Unit)

fun goalText(g: Goal, lv: Level): String {
    val plural = listOf(31, 32, 33, 34, 35, 36)
    val bplural = listOf(37, 38, 39, 40, 41, 42)
    val n = money(g.n)
    return when (g.kind) {
        GoalKind.BUY_HOUSES -> Assets.fmt(343, n)
        GoalKind.CONSTRUCT_HOUSES -> Assets.fmt(344, n)
        GoalKind.OWN_HOUSES -> Assets.fmt(345, n)
        GoalKind.DEMOLISH -> Assets.fmt(if (g.n == 1) 347 else 346, n)
        GoalKind.BANK_DONATING -> Assets.fmt(348, "1")
        GoalKind.EMPTY_LOTS -> if (g.n == 0) Assets.s(351) else Assets.fmt(349, n)
        GoalKind.STAR_HOUSES -> Assets.fmt(350, n)
        GoalKind.OWN_TYPE -> {
            val name = if (g.building != null) Assets.s(bplural[g.building.ordinal]) else Assets.s(plural[g.house!!.ordinal])
            if (g.premier) Assets.fmt(if (g.n == 1) 358 else 357, n, name) else Assets.fmt(352, n, name)
        }
        GoalKind.OWN_STARS -> Assets.fmt(364 + g.stars.coerceIn(1, 4), n, g.house?.let { Assets.s(plural[it.ordinal]) } ?: "houses")
        GoalKind.INSPECT -> Assets.fmt(if (g.n == 1) 354 else 353, n)
        GoalKind.CASH -> Assets.fmt(355, n)
        GoalKind.PERMITS -> Assets.fmt(356, n)
        GoalKind.PREMIER_LOTS -> Assets.fmt(359, n)
        GoalKind.RENT -> Assets.fmt(360, n)
        GoalKind.REPAIR -> Assets.fmt(361, n)
        GoalKind.SELL -> Assets.fmt(362, n)
        GoalKind.WORKERS -> Assets.fmt(364, n)
    }
}

private fun resultMsg(r: Result): String? = when (r) {
    Result.NO_MONEY -> Assets.s(115); Result.NO_WORKERS -> Assets.s(154); Result.NO_MATS -> Assets.s(155)
    Result.NO_WORKERS_MATS -> Assets.s(156); Result.LOCKED -> Assets.s(373); Result.MAX -> Assets.s(178)
    Result.NEED_WORKSHOP -> Assets.s(374); Result.NEED_SAWMILL -> Assets.s(375); Result.BUSY -> Assets.s(134)
    else -> null
}

@Composable
fun GameScreen(level: Level, audio: Audio, onWin: () -> Unit, onNext: () -> Unit, onQuit: () -> Unit) {
    var attempt by remember { mutableIntStateOf(0) }
    val game = remember(level, attempt) { Game(level) }
    var hud by remember(game) { mutableIntStateOf(0) }
    var frame by remember(game) { mutableLongStateOf(0L) }
    var selected by remember(game) { mutableIntStateOf(-1) }
    var panel by remember(game) { mutableStateOf(Panel.NONE) }
    var sub by remember(game) { mutableStateOf(Sub.MAIN) }
    var intro by remember(game) { mutableStateOf(true) }
    var toast by remember(game) { mutableStateOf<String?>(null) }
    var cam by remember(game) { mutableStateOf(Offset.Zero) }
    var resultHandled by remember(game) { mutableStateOf(false) }
    val density = LocalDensity.current
    val tw = with(density) { 104.dp.toPx() }; val th = tw / 2f
    val cols = level.cols; val rows = level.rows

    LaunchedEffect(game) { audio.music(0x12e + (level.town % 8)) }
    BackHandler { if (panel == Panel.NONE) panel = Panel.PAUSE else panel = Panel.NONE }

    val running = !intro && panel != Panel.PAUSE && panel != Panel.CONFIRM_QUIT && panel != Panel.CONFIRM_RESTART && game.status == Status.RUNNING
    LaunchedEffect(game, running) {
        if (!running) return@LaunchedEffect
        var last = 0L; var acc = 0f
        while (true) {
            withFrameNanos { n ->
                if (last != 0L) { val dt = min((n - last) / 1e9f, 0.1f); game.tick(dt); acc += dt }
                last = n; frame = n
                if (acc > 0.15f || game.status != Status.RUNNING) { acc = 0f; hud++ }
            }
        }
    }
    LaunchedEffect(toast) { if (toast != null) { kotlinx.coroutines.delay(1800); toast = null } }
    val status = game.status
    LaunchedEffect(status) {
        if (status == Status.WON && !resultHandled) { resultHandled = true; onWin(); audio.play(Sfx.WIN); audio.vibrate(120) }
        if (status == Status.LOST) { audio.play(Sfx.LOSE); audio.vibrate(200) }
    }
    @Suppress("UNUSED_VARIABLE") val h = hud

    fun act(r: Result, okSfx: Int = Sfx.CLICK) {
        if (r == Result.OK) { audio.play(okSfx); audio.vibrate(15) } else { audio.play(Sfx.ERROR); resultMsg(r)?.let { toast = it } }
        sub = Sub.MAIN
    }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF7EC8F0), Color(0xFFBFE6F8), Color(0xFF4F8F3E))))) {
        // ---------- Карта ----------
        Canvas(Modifier.fillMaxSize()
            .pointerInput(game) { detectDragGestures { _, d -> cam += d } }
            .pointerInput(game, cols, rows) {
                detectTapGestures { p ->
                    val ox = size.width / 2f + cam.x; val oy = size.height * 0.32f + cam.y
                    val dx = (p.x - ox) / (tw / 2f); val dy = (p.y - oy) / (th / 2f)
                    val c = floor((dx + dy) / 2f).toInt(); val r = floor((dy - dx) / 2f).toInt()
                    // спрайт выступает вверх: проверяем и клетку «ниже» по экрану
                    val cand = listOf(c to r, c + 1 to r + 1).filter { it.first in 0 until cols && it.second in 0 until rows }
                    val hit = cand.lastOrNull { (cc, rr) -> game.lots[rr * cols + cc].let { it.house != null || it.building != null || it.job != null } } ?: cand.firstOrNull { it.first == c && it.second == r }
                    selected = hit?.let { it.second * cols + it.first } ?: -1; sub = Sub.MAIN; if (selected >= 0) audio.play(Sfx.CLICK)
                }
            }) {
            frame.let { }  // подписка на кадр
            drawMap(game, cols, rows, tw, th, cam, selected)
        }

        // ---------- HUD ----------
        HudBar(game, level)

        // Правая колонка вкладок
        Column(Modifier.align(Alignment.CenterEnd).padding(end = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Sprite(0x468, Modifier.width(66.dp).clickable { panel = Panel.GOALS })
            Sprite(0x453, Modifier.width(66.dp).clickable { panel = Panel.WORKERS })
            Sprite(0x464, Modifier.width(66.dp).clickable { panel = Panel.MATS })
            if (game.hasBuilding(BuildingType.BANK)) Box(Modifier.size(66.dp, 36.dp).background(if (game.donating) Color(0xFFB02020) else Color(0xFF555555), RoundedCornerShape(8.dp))
                .border(2.dp, Gold, RoundedCornerShape(8.dp)).clickable { game.toggleDonate(); toast = Assets.s(if (game.donating) 201 else 203) }, Alignment.Center) { Sprite(0x3df, Modifier.size(30.dp)) }
        }
        Box(Modifier.align(Alignment.TopStart).padding(top = 58.dp, start = 6.dp).clickable { panel = Panel.PAUSE }) { Sprite(0x3e8, Modifier.size(44.dp)) }

        // ---------- Контекстная панель ----------
        val lot = game.lots.getOrNull(selected)
        if (lot != null && !intro) ActionBar(game, lot, sub, { sub = it }, ::act, Modifier.align(Alignment.BottomCenter))

        toast?.let { Box(Modifier.align(Alignment.Center).background(Color(0xCC000000), RoundedCornerShape(10.dp)).padding(12.dp)) { GText(it, 16.sp) } }

        // ---------- Диалоги ----------
        if (intro) MayorDialog(level.town, if (level.casual) Assets.s(304) else Assets.s(Texts.INTRO + level.index), Assets.s(371) + ": " + (if (level.casual) Assets.fmt(212, money(level.casualGoal)) else "")) { intro = false }
        when (panel) {
            Panel.GOALS -> Overlay({ panel = Panel.NONE }) { GoalsPanel(game, level) { panel = Panel.NONE } }
            Panel.WORKERS -> Overlay({ panel = Panel.NONE }) {
                GText(Assets.fmt(110, game.workers, game.freeWorkers), 17.sp); Spacer(Modifier.height(6.dp))
                if (game.trainLeft > 0) GText(Assets.s(175) + " ${game.trainLeft.toInt()}s", 14.sp, Gold)
                GButton(Assets.fmt(111, "$" + money(game.workerPrice()))) { act(game.buyWorker(), Sfx.MONEY) }
                Spacer(Modifier.height(8.dp)); GButton(Assets.s(7)) { panel = Panel.NONE }
            }
            Panel.MATS -> Overlay({ panel = Panel.NONE }) {
                GText(Assets.fmt(109, game.materials), 17.sp)
                game.matsOrder?.let { GText(Assets.s(174) + " ${it.second.toInt()}s", 14.sp, Gold) }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Game.MAT_PACKS.forEachIndexed { i, p -> GButton(Assets.fmt(113, p.first) + "\n$" + money(game.matPrice(i))) { act(game.buyMaterials(i), Sfx.MONEY) } }
                }
                Spacer(Modifier.height(8.dp)); GButton(Assets.s(7)) { panel = Panel.NONE }
            }
            Panel.PAUSE -> Overlay(null) {
                GText(Assets.s(76), 22.sp); Spacer(Modifier.height(8.dp))
                GButton(Assets.s(78), Modifier.width(200.dp)) { panel = Panel.NONE }
                Spacer(Modifier.height(6.dp)); GButton(Assets.s(205), Modifier.width(200.dp)) { panel = Panel.CONFIRM_RESTART }
                Spacer(Modifier.height(6.dp)); GButton(Assets.s(81), Modifier.width(200.dp)) { panel = Panel.CONFIRM_QUIT }
            }
            Panel.CONFIRM_QUIT -> Overlay(null) { GText(Assets.s(83), 18.sp); Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { GButton(Assets.s(3)) { onQuit() }; GButton(Assets.s(4)) { panel = Panel.PAUSE } } }
            Panel.CONFIRM_RESTART -> Overlay(null) { GText(Assets.s(206), 18.sp); Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { GButton(Assets.s(3)) { attempt++ }; GButton(Assets.s(4)) { panel = Panel.PAUSE } } }
            Panel.NONE -> {}
        }
        if (status == Status.WON) ResultDialog(level, true, Assets.s(if (level.casual) 305 else Texts.SUCCESS + level.index), onNext, onQuit)
        if (status == Status.LOST) ResultDialog(level, false, Assets.s(208), { attempt++ }, onQuit)
    }
}

// ================= Отрисовка карты =================
private fun DrawScope.drawMap(game: Game, cols: Int, rows: Int, tw: Float, th: Float, cam: Offset, selected: Int) {
    val ox = size.width / 2f + cam.x; val oy = size.height * 0.32f + cam.y
    for (s in 0..(cols + rows - 2)) for (r in 0 until rows) {
        val c = s - r; if (c !in 0 until cols) continue
        val lot = game.lots[r * cols + c]
        val cx = ox + (c - r) * tw / 2f; val top = oy + (c + r) * th / 2f
        val path = Path().apply { moveTo(cx, top); lineTo(cx + tw / 2f, top + th / 2f); lineTo(cx, top + th); lineTo(cx - tw / 2f, top + th / 2f); close() }
        val base = when { lot.playerOwned -> Color(0xFF4C8FD8); else -> if ((c + r) % 2 == 0) Color(0xFF58A044) else Color(0xFF4E9340) }
        drawPath(path, base)
        drawPath(path, if (lot.premier) Gold else Color(0x66000000), style = Stroke(if (lot.premier) 4f else 1.5f))
        if (lot.id == selected) drawPath(path, Color.White, style = Stroke(5f))
        val iconId = lot.job?.house?.icon ?: lot.job?.building?.icon ?: lot.house?.icon ?: lot.building?.icon
        val img = iconId?.let { Assets.img(it) }
        if (img != null) {
            val w = tw * 0.95f; val h = w * img.height / img.width
            val constructing = lot.job?.kind == JobKind.CONSTRUCT
            drawImage(img, IntOffset.Zero, IntSize(img.width, img.height), IntOffset((cx - w / 2f).toInt(), (top + th * 0.62f - h).toInt()),
                IntSize(w.toInt(), h.toInt()), alpha = if (constructing) 0.45f else 1f, filterQuality = FilterQuality.None)
        }
        lot.job?.let { j ->
            val p = 1f - j.left / j.total; val bw = tw * 0.5f
            drawRect(Color.Black, Offset(cx - bw / 2, top + th * 0.62f), Size(bw, 9f)); drawRect(Color(0xFFFFC400), Offset(cx - bw / 2 + 1, top + th * 0.62f + 1), Size((bw - 2) * p, 7f))
        }
        // значки: 0x16 гаечный ключ, 0x14 «продаётся», 0x15 телефон
        val badge = when { lot.damaged -> 0x16; lot.offer > 0 -> 0x15; lot.forSalePrice > 0 -> 0x14; lot.listed -> 0x14; else -> null }
        if (badge != null) Assets.img(badge)?.let { b -> drawImage(b, IntOffset.Zero, IntSize(b.width, b.height), IntOffset((cx - tw * 0.1f).toInt(), (top - th * 0.35f).toInt()), IntSize((b.width * 1.5f).toInt(), (b.height * 1.5f).toInt()), filterQuality = FilterQuality.None) }
        if (lot.tax > 0) drawCircle(Color(0xFFD02020), 11f, Offset(cx + tw * 0.25f, top + th * 0.15f))
    }
}

// ================= HUD =================
@Composable
private fun HudBar(game: Game, level: Level) {
    Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.displayCutout).background(Color(0xAA000000)).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { Sprite(0x445, Modifier.size(22.dp)); Spacer(Modifier.width(4.dp)); GText("$" + money(game.money), 15.sp, Gold) }
        Row(verticalAlignment = Alignment.CenterVertically) { Sprite(0x405, Modifier.size(28.dp, 22.dp)); GText(" ${game.freeWorkers}/${game.workers}", 15.sp) }
        Row(verticalAlignment = Alignment.CenterVertically) { Sprite(0x3fa, Modifier.size(28.dp, 22.dp)); GText(" ${game.materials}", 15.sp) }
        Column(Modifier.weight(1f)) {
            GText(Assets.fmt(105, money(game.rentIncome)) + "  " + Assets.fmt(106, money(game.potentialIncome)), 11.sp)
            Meter(game.rentTimer / Game.RENT_PERIOD, Color(0xFF3FBF3F))
        }
        if (level.deadline > 0) Column(Modifier.width(130.dp)) {
            val left = ((level.deadline - game.time) / level.deadline).coerceIn(0f, 1f)
            val sec = (level.deadline - game.time).toInt().coerceAtLeast(0)
            GText("%d:%02d".format(sec / 60, sec % 60), 11.sp); Meter(left, if (left > 0.25f) Color(0xFFE0B020) else Color(0xFFD03030))
        }
    }
}

@Composable
private fun Meter(p: Float, c: Color) {
    Box(Modifier.fillMaxWidth().height(8.dp).background(Color(0xFF222222), RoundedCornerShape(4.dp))) {
        Box(Modifier.fillMaxWidth(p.coerceIn(0f, 1f)).fillMaxHeight().background(c, RoundedCornerShape(4.dp)))
    }
}

// ================= Контекстные действия =================
@Composable
private fun ActionBar(game: Game, lot: Lot, sub: Sub, setSub: (Sub) -> Unit, act: (Result, Int) -> Unit, modifier: Modifier) {
    val level = game.level
    val acts = ArrayList<Action>()
    var info = ""
    fun A(icon: Int, label: String, enabled: Boolean = true, f: () -> Unit) = acts.add(Action(icon, label, enabled, f))
    when {
        sub == Sub.HOUSES -> { info = Assets.s(151)
            level.houses.forEach { t -> A(t.icon, Assets.s(t.titleIdx) + "\n${t.mats}m/${t.workers}w") { act(game.construct(lot, t), Sfx.BUILD) } }
            A(0x3e8, Assets.s(157)) { setSub(Sub.MAIN) } }
        sub == Sub.BUILDINGS -> { info = Assets.s(152)
            level.buildings.filter { b -> game.lots.none { it.building == b || it.job?.building == b } }.forEach { b -> A(b.icon, Assets.s(b.titleIdx) + "\n${b.mats}m/${b.workers}w") { act(game.constructBuilding(lot, b), Sfx.BUILD) } }
            A(0x3e8, Assets.s(157)) { setSub(Sub.MAIN) } }
        lot.job != null -> info = jobName(lot.job!!.kind) + " " + lot.job!!.left.toInt() + "s"
        !lot.playerOwned && lot.forSalePrice > 0 -> { info = Assets.fmt(200, money(lot.forSalePrice)); A(0x3d2, Assets.fmt(193, money(lot.forSalePrice))) { act(game.buyForSale(lot), Sfx.MONEY) } }
        !lot.playerOwned && !lot.hasHouse -> { info = Assets.s(171); A(0x3d2, Assets.fmt(193, money(lot.lotPrice()))) { act(game.buyLot(lot), Sfx.MONEY) } }
        !lot.playerOwned -> info = Assets.s(194)
        lot.isEmpty -> { info = Assets.s(171)
            A(0x3d4, Assets.s(151)) { setSub(Sub.HOUSES) }
            if (level.buildings.isNotEmpty()) A(0x3d1, Assets.s(152)) { setSub(Sub.BUILDINGS) }
            A(0x3e1, Assets.s(153)) { act(game.sellLot(lot), Sfx.MONEY) } }
        lot.building != null -> { info = Assets.s(lot.building!!.titleIdx); A(0x3d3, Assets.s(137)) { act(game.demolish(lot), Sfx.CLICK) } }
        else -> { // дом игрока
            info = Assets.s(lot.house!!.titleIdx) + "  " + "★".repeat(lot.upgrades) + "  " + Assets.fmt(131, "$" + money(lot.rent()), "$" + money(lot.value()))
            if (lot.tax > 0) A(0x3d2, Assets.s(190) + " $" + money(lot.tax)) { act(game.payTax(lot), Sfx.MONEY) }
            if (lot.offer > 0) { A(0x3e5, Assets.fmt(184, money(lot.offer))) { act(game.acceptOffer(lot), Sfx.MONEY) }; A(0x3e4, Assets.fmt(185, money(lot.offer))) { game.rejectOffer(lot) } }
            if (lot.damaged) A(0x3de, Assets.s(138)) { act(game.repair(lot), Sfx.BUILD) }
            else {
                A(0x3e3, Assets.s(135) + "\n" + (if (lot.upgrades >= level.maxUpgrades) Assets.s(178) else "${game.upgradeCost(lot)}m")) { act(game.upgrade(lot), Sfx.BUILD) }
                if (level.maxUpgrades >= 4 && lot.upgrades == 3) A(0x3dd, Assets.s(139)) { act(game.buyPermit(lot), Sfx.MONEY) }
                if (level.buildings.contains(BuildingType.WORKSHOP)) A(0x3e2, Assets.s(140)) { act(game.inspect(lot), Sfx.CLICK) }
            }
            if (lot.listed) A(0x3e6, Assets.s(133)) { game.listHouse(lot, false) } else A(0x3e1, Assets.s(132)) { act(game.listHouse(lot), Sfx.CLICK) }
            A(0x3d3, Assets.s(136)) { act(game.demolish(lot), Sfx.CLICK) }
        }
    }
    Column(modifier.windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (info.isNotEmpty()) Box(Modifier.background(Color(0xCC000000), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 3.dp)) { GText(info, 13.sp) }
        Spacer(Modifier.height(3.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.background(Color(0xAA2A1A0A), RoundedCornerShape(10.dp)).padding(6.dp)) {
            items(acts) { a ->
                Column(Modifier.width(78.dp).clickable(enabled = a.enabled) { a.onClick() }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Sprite(a.icon, Modifier.size(52.dp, 48.dp)); GText(a.label, 10.sp, align = TextAlign.Center)
                }
            }
        }
    }
}

private fun jobName(k: JobKind) = Assets.s(when (k) { JobKind.CONSTRUCT -> 170; JobKind.UPGRADE -> 150; JobKind.REPAIR -> 148; JobKind.DEMOLISH -> 147; JobKind.INSPECT -> 149; JobKind.PERMIT -> 177 })

// ================= Диалоги =================
@Composable
private fun Overlay(onDismiss: (() -> Unit)?, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0x88000000)).clickable(enabled = onDismiss != null) { onDismiss?.invoke() }, Alignment.Center) {
        WoodPanel(Modifier.widthIn(min = 240.dp, max = 460.dp).clickable(enabled = false) {}, content)
    }
}

@Composable
private fun GoalsPanel(game: Game, level: Level, close: () -> Unit) {
    GText(Assets.s(371), 20.sp, Gold); Spacer(Modifier.height(6.dp))
    if (level.casual) GText(Assets.fmt(212, money(level.casualGoal)) + "  (" + money(game.money) + ")", 15.sp)
    level.goals.forEach { g ->
        val (c, n) = game.progress(g); val ok = game.done(g)
        GText((if (ok) "✔ " else "▢ ") + goalText(g, level) + (if (n > 1 && !ok) "  (${money(c.coerceAtLeast(0))}/${money(n)})" else ""), 14.sp, if (ok) Color(0xFF7CFF7C) else Color.White)
    }
    if (game.goalsDone() && game.lots.any { it.playerOwned && it.damaged }) GText(Assets.s(370), 13.sp, Gold, align = TextAlign.Center)
    Spacer(Modifier.height(8.dp)); GButton(Assets.s(7)) { close() }
}

@Composable
private fun MayorDialog(town: Int, text: String, hint: String, onOk: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0x99000000)), Alignment.Center) {
        WoodPanel(Modifier.widthIn(max = 560.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Sprite(Texts.MAYORS[town], Modifier.size(87.dp, 95.dp)); Spacer(Modifier.width(12.dp))
                Column { GText(text, 14.sp, bold = false) }
            }
            Spacer(Modifier.height(8.dp)); GButton(Assets.s(6)) { onOk() }
        }
    }
}

@Composable
private fun ResultDialog(level: Level, won: Boolean, text: String, primary: () -> Unit, quit: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0xAA000000)), Alignment.Center) {
        WoodPanel(Modifier.widthIn(max = 560.dp)) {
            GText(Assets.s(if (won) 222 else 221), 22.sp, Gold); Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Sprite(Texts.MAYORS[level.town], Modifier.size(87.dp, 95.dp)); Spacer(Modifier.width(12.dp)); GText(text, 14.sp, bold = false)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { GButton(if (won) Assets.s(6) else Assets.s(205), onClick = primary); GButton(Assets.s(56), onClick = quit) }
        }
    }
}
