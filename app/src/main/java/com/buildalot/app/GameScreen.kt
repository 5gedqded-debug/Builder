package com.buildalot.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.buildalot.core.*

private val HOME_ICON = mapOf(1 to "rambler", 2 to "colonial", 3 to "tudor", 4 to "estate", 5 to "victorian", 6 to "castle", 7 to "bank", 8 to "workshop",
    9 to "lumbermill", 10 to "postoffice", 11 to "library", 12 to "firestation", 13 to "museum", 14 to "icerink", 15 to "surfshop", 16 to "cinema", 17 to "marina")
private val TABS = listOf("Участок", "Чертежи", "Рабочие", "Материалы", "Цели")

private fun resText(r: Result) = when (r) {
    Result.OK -> ""; Result.NO_MONEY -> "Не хватает денег"; Result.NO_WORKERS -> "Нет свободных рабочих"; Result.NO_MATS -> "Не хватает материалов"
    Result.NO_WORKERS_MATS -> "Не хватает рабочих и материалов"; Result.BUSY -> "Участок занят"; Result.LOCKED -> "Недоступно"; Result.MAX -> "Максимум улучшений"
    Result.NEED_WORKSHOP -> "Нужна мастерская"; Result.NEED_SAWMILL -> "Нужна лесопилка"; Result.NEED_BLUEPRINT -> "Сначала купите чертёж"; Result.INVALID -> "Нельзя"
}

private fun lotSprite(model: Int, owned: Boolean): String {
    val base = "game/images/houses/models/normal/house$model"
    val p = if (owned) "$base/blue01" else "$base/none00"
    return if (Pic.get(p) != null) p else if (Pic.get("$base/game00") != null) "$base/game00" else "$base/blue01"
}

private fun goalText(g: PG, gm: Game): String {
    val (a, b) = gm.progress(g)
    val m = MODELS[g.b]?.name ?: MODELS[g.a]?.name ?: ""
    val t = when {
        g.type == "HOUSE" || g.type == "PREMIER" -> "Построить: ${MODELS[g.a]?.name ?: g.a}"
        g.type.startsWith("UPGRADE") -> "Улучшить «$m» до ${g.type.last()} зв."
        g.type == "RENT" -> "Рента в секунду/цикл"
        g.type == "MONEY" -> "Накопить денег"
        g.type == "SELL" -> "Продать домов"
        else -> g.type + " " + m
    }
    return "$t: $a / $b"
}

@Composable
fun GameScreen(level: PcLevel, audio: Audio, onWin: () -> Unit, onNext: () -> Unit, onQuit: () -> Unit) {
    val gm = remember(level) { Game(level) }
    var tick by remember { mutableIntStateOf(0) }
    var sel by remember(level) { mutableStateOf<Lot?>(null) }
    var tab by remember { mutableIntStateOf(0) }
    var msg by remember { mutableStateOf("") }
    var dialog by remember(level) { mutableStateOf<String?>("intro") }
    var finished by remember(level) { mutableStateOf(false) }
    @Suppress("UNUSED_EXPRESSION") tick

    LaunchedEffect(level) { audio.music("play" + ((level.n - 1) / 5 % 8 + 1)) }
    LaunchedEffect(level, dialog) {
        var last = 0L
        while (dialog == null && gm.status == Status.RUNNING) {
            withFrameNanos { n ->
                if (last != 0L) { gm.tick(((n - last) / 1e9f).coerceAtMost(0.25f)); tick++ }
                last = n
            }
        }
    }
    LaunchedEffect(gm.status, tick) {
        if (gm.status != Status.RUNNING && !finished) {
            finished = true
            if (gm.status == Status.WON) { audio.play("levelpass"); onWin() } else audio.play("levelfail")
            dialog = if (gm.status == Status.WON) "pass" else "fail"
        }
    }
    fun act(r: Result) { msg = resText(r); if (r == Result.OK) audio.play("buttonclick") else audio.play("badclick"); tick++ }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        val s = minOf(maxWidth.value / 1024f, maxHeight.value / 768f)
        Box(Modifier.size((1024 * s).dp, (768 * s).dp)) {
            Img("maps/images/level%02d".format(level.n), Modifier.fillMaxSize(), ContentScale.FillBounds)
            // участки
            for (l in gm.lots) {
                val m = l.model
                val sp = if (m != 0) lotSprite(m, l.playerOwned) else null
                Box(Modifier.offset(((l.x - 73) * s).dp, ((l.y - 124) * s).dp).size((146 * s).dp, (149 * s).dp)
                    .clickable { sel = l; tab = 0; gm.takeIf { l.playerOwned && l.rentReady > 0 }?.collect(l)?.let { if (it > 0) audio.play("moneyadd") }; tick++ },
                    contentAlignment = Alignment.BottomCenter) {
                    if (sp != null) Img(sp, Modifier.fillMaxSize())
                    else Box(Modifier.offset(y = (-25 * s).dp).size((60 * s).dp, (30 * s).dp)
                        .background(if (l.playerOwned) Color(0x99FFD24A) else Color(0x66FFFFFF), CircleShape))
                    val ic = when {
                        l.playerOwned && l.rentReady > 0 -> "him/icons/rent/gold00"
                        l.damaged -> "him/icons/wrench/frame00"
                        l.offer > 0 -> "him/icons/offer/frame00"
                        l.forSalePrice > 0 && !l.playerOwned -> "him/icons/forsale/frame00"
                        l.tax > 0 -> "him/icons/taxes/frame00"
                        else -> null
                    }
                    if (ic != null) Img(ic, Modifier.align(Alignment.TopCenter).size((44 * s).dp))
                    l.job?.let { j -> Box(Modifier.align(Alignment.TopCenter).offset(y = (20 * s).dp).width((70 * s).dp).height((8 * s).dp).background(Color(0xAA000000))) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(1f - (j.left / j.total).coerceIn(0f, 1f)).background(Color(0xFF58B04A))) } }
                    if (l === sel) Box(Modifier.fillMaxSize().border(2.dp, Gold))
                }
            }
            // HUD
            Row(Modifier.fillMaxWidth().background(Color(0xCC000000)).padding(horizontal = (10 * s).dp, vertical = (4 * s).dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                GText("$ " + money(gm.money), (24 * s).sp, Gold)
                val left = (level.time - gm.time).toInt().coerceAtLeast(0)
                GText("⏱ %d:%02d".format(left / 60, left % 60), (22 * s).sp, if (left < 60) Color(0xFFFF6666) else Color.White)
                GText("👷 ${gm.freeWorkers}/${gm.workers}", (22 * s).sp)
                GText("🪵 ${gm.materials}", (22 * s).sp)
                GText("Рента: ${money(gm.rentIncome)}", (20 * s).sp)
                Spacer(Modifier.weight(1f))
                GButton("Собрать", Modifier) { val c = gm.collectAll(); if (c > 0) audio.play("moneyadd"); tick++ }
                GButton("Выход", Modifier) { onQuit() }
            }
            if (msg.isNotEmpty()) GText(msg, (22 * s).sp, Color(0xFFFFAA66), Modifier.align(Alignment.TopCenter).offset(y = (60 * s).dp))
            // нижняя панель
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height((133 * s + 34).dp).background(Color(0xE63A2410))) {
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TABS.forEachIndexed { i, t -> GButton(t, Modifier.weight(1f, false)) { tab = i; audio.play("tink") } }
                    }
                    Row(Modifier.fillMaxSize().horizontalScroll(rememberScrollState()).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        when (tab) {
                            0 -> PlotTab(gm, level, sel, ::act, { tick++ })
                            1 -> level.available.sorted().forEach { id ->
                                val mi = MODELS[id]!!; val has = id in gm.blueprints
                                ActBtn(id, if (has) "${mi.name} ✔" else "${mi.name}\n${money(mi.blueprint)}", enabled = !has) { act(gm.buyBlueprint(id)) }
                            }
                            2 -> { GText("Рабочих: ${gm.workers}", 16.sp); ActBtn(null, "Нанять\n${money(gm.workerPrice())}", "buy") { act(gm.buyWorker()) } }
                            3 -> { GText("Материалы: ${gm.materials}", 16.sp)
                                Game.MAT_PACKS.indices.forEach { i -> ActBtn(null, "+${Game.MAT_PACKS[i].first}\n${money(gm.matPrice(i))}", "materials") { act(gm.buyMaterials(i)) } }
                                gm.matsOrder?.let { GText("Доставка: ${it.second.toInt()} c", 14.sp) } }
                            else -> Column(Modifier.verticalScroll(rememberScrollState())) {
                                level.goals.forEach { g -> GText((if (gm.done(g)) "✔ " else "• ") + goalText(g, gm), 14.sp, if (gm.done(g)) Color(0xFF8CE07A) else Color.White) } }
                        }
                    }
                }
            }
            // диалог мэра
            val d = dialog
            if (d != null) {
                Box(Modifier.fillMaxSize().background(Color(0x99000000)).clickable(enabled = false) {}, contentAlignment = Alignment.Center) {
                    WoodPanel(Modifier.fillMaxWidth(0.8f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val mood = when (d) { "pass" -> "happy02"; "fail" -> "concerned03"; else -> "normal00" }
                            Img("him/mayors/${level.mayor}/$mood", Modifier.size((120 * s).dp, (149 * s).dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                GText("${level.town} — уровень ${level.n}", 16.sp, Gold)
                                Column(Modifier.heightIn(max = (330 * s).dp).verticalScroll(rememberScrollState())) {
                                    GText(Pic.talk(level.n, d).ifEmpty { if (d == "pass") "Уровень пройден!" else if (d == "fail") "Время вышло." else "" }, (16 * s).sp, bold = false)
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            when (d) {
                                "intro" -> GButton("Начать") { dialog = null }
                                "pass" -> { GButton("Дальше") { onNext() }; GButton("К карте") { onQuit() } }
                                else -> { GButton("К карте") { onQuit() } }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActBtn(model: Int?, label: String, icon: String? = null, enabled: Boolean = true, onClick: () -> Unit) {
    val base = if (model != null) "him/barbuttons/homes/${HOME_ICON[model]}" else "him/barbuttons/${icon ?: "buy"}"
    Column(Modifier.width(92.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        SpriteButton(base, "", Modifier, 54.dp, enabled, onClick)
        GText(label, 11.sp, align = TextAlign.Center)
    }
}

@Composable
private fun PlotTab(gm: Game, level: PcLevel, l: Lot?, act: (Result) -> Unit, refresh: () -> Unit) {
    if (l == null) { GText("Выберите участок на карте", 16.sp); return }
    when {
        l.job != null -> GText("Идут работы…", 16.sp)
        l.forSalePrice > 0 && !l.playerOwned -> ActBtn(null, "Купить\n${money(l.forSalePrice)}", "buy") { act(gm.buyForSale(l)) }
        !l.playerOwned && l.model == 0 -> ActBtn(null, "Купить участок\n${money(l.lotPrice())}", "buy") { act(gm.buyLot(l)) }
        !l.playerOwned -> GText("Чужой дом", 16.sp)
        l.model == 0 -> {
            level.available.sorted().forEach { id ->
                val mi = MODELS[id]!!
                ActBtn(id, mi.name + "\n" + (if (id in gm.blueprints) money(mi.mats) + " мат." else "нет чертежа"), enabled = true) { act(gm.construct(l, id)) }
            }
        }
        else -> {
            val mi = l.info!!
            GText("${mi.name} ${"★".repeat(l.upgrades)}\nРента ${money(l.rent())}", 14.sp)
            if (l.offer > 0) { ActBtn(null, "Принять\n${money(l.offer)}", "accept") { act(gm.acceptOffer(l)) }; ActBtn(null, "Отклонить", "reject") { gm.rejectOffer(l); refresh() } }
            if (mi.house) {
                if (l.damaged) ActBtn(null, "Починить", "repair") { act(gm.repair(l)) }
                if (l.tax > 0) ActBtn(null, "Налог\n${money(l.tax)}", "paytaxes") { act(gm.payTax(l)) }
                if (level.damage && !l.inspected) ActBtn(null, "Проверить", "inspect") { act(gm.inspect(l)) }
                if (l.upgrades < level.maxUpgrades) ActBtn(null, "Улучшить\n${money(gm.upgradeCost(l))} мат.", "upgrade") { act(gm.upgrade(l)) }
                if (l.upgrades >= 3 && !l.permit) ActBtn(null, "Разрешение", "permit") { act(gm.buyPermit(l)) }
                ActBtn(null, if (l.listed) "Снять" else "Продать", "sell") { act(gm.listHouse(l, !l.listed)) }
            }
            ActBtn(null, "Снести", "demolish") { act(gm.demolish(l)) }
        }
    }
}
