package com.lexicon.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.ui.platform.LocalContext
import com.lexicon.R
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lexicon.ui.theme.LongFontFamily
import com.lexicon.world.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.*

@Composable
internal fun Expedition.GuildWalk(
    r: GuildRecord, reduced: Boolean, active: Boolean, error: Boolean,
    save: (Journey) -> Unit, back: () -> Unit, board: () -> Unit,
    desk: () -> Unit, chapters: () -> Unit, portrait: () -> Unit,
) {
    val j = r.journey
    val area = j.area
    var target by remember(area) { mutableStateOf<Point?>(null) }
    var sheet by rememberSaveable { mutableStateOf("") }
    var atlas by rememberSaveable { mutableStateOf(false) }
    var labels by rememberSaveable { mutableStateOf(true) }
    var blocked by remember(area) { mutableStateOf(false) }
    var position by remember(area) { mutableStateOf(j.feet) }
    var stride by remember { mutableFloatStateOf(0f) }
    var facing by remember { mutableIntStateOf(1) }
    val moving = target != null
    val destination = area.stops.values.firstOrNull { it.at == target }
    val next = area.stops[j.guide]
    fun visit(place: Stop) {
        blocked = false
        if (!moving && j.at(place.id)) sheet = "place" else target = place.at
    }
    fun travel() {
        if (j.at("quay") || j.at("jetty")) atlas = true else save(j.cross())
    }
    val tapGround by rememberUpdatedState<(Point) -> Unit> { p ->
        val place = area.atTap(p)
        when {
            place != null -> visit(place)
            p in area.ground -> { blocked = false; target = p }
            else -> blocked = true
        }
    }
    val path = remember(area,target) { target?.let { area.ground.route(position,it) } }
    LaunchedEffect(target, active, reduced, area) {
        val endpoint = target ?: return@LaunchedEffect
        if (!active) return@LaunchedEffect
        val leg = area.ground.route(position,endpoint)
        if (leg == null) {
            blocked = true
            position = j.feet
            target = null
            stride = 0f
            return@LaunchedEffect
        }
        if (!reduced) {
            val startStride = stride
            Animatable(0f).animateTo(leg.length, tween((leg.length * 3.4).roundToInt(), easing = LinearEasing)) {
                val spot = leg.position(value)
                if (abs(spot.x - position.x) > .02f) facing = if (spot.x >= position.x) 1 else -1
                position = spot
                stride = startStride + value / 6f
            }
        }
        val arrival = j.walkTo(endpoint)
        position = arrival.feet
        stride = 0f
        target = null
        blocked = false
        save(arrival)
        if (arrival.roam == null) sheet = "place"
    }
    if (atlas) {
        HeronReach(j,active,reduced,{ atlas = false },
            { atlas = false; visit(it) }, { atlas = false; save(j.cross()) })
        return
    }
    Column(Modifier.fillMaxSize().background(paper).safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = green) }
            Title(area.name, 21, Modifier.weight(1f), center = true)
            IconButton(onClick = { atlas = true }, enabled = !moving) {
                Icon(Icons.Outlined.Map, "Heron Reach sea chart", tint = green)
            }
            IconButton(onClick = portrait, enabled = !moving,
                modifier = Modifier.semantics { contentDescription = "Choose your portrait" }) {
                PortraitBadge(r, Modifier.size(38.dp))
            }
            IconButton(onClick = { sheet = "log" }, enabled = !moving) {
                Icon(Icons.AutoMirrored.Outlined.MenuBook, "Field journal", tint = green)
            }
        }
        Column(Modifier.widthIn(max = 520.dp).verticalScroll(rememberScrollState())) {
            BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(Alderwick.WIDTH.toFloat() / Alderwick.HEIGHT)) {
                val pixels = constraints.maxWidth.coerceIn(480, 1440)
                val unit = maxWidth / Alderwick.WIDTH
                val resources = LocalContext.current.resources
                key(area, pixels) {
                    val painting by produceState<Pair<ImageBitmap, HallWriting?>?>(null) {
                        value = withContext(Dispatchers.Default) {
                            val bitmap = if (area == Alderwick.house) {
                                val options = BitmapFactory.Options().apply {
                                    inSampleSize = if (pixels <= 800) 2 else 1
                                }
                                BitmapFactory.decodeResource(resources, R.drawable.heron_hall, options)
                            } else drawAtlas(area, pixels)
                            val writing = when (area) {
                                Alderwick.house -> HallWriting(BitmapFactory.decodeResource(resources, R.drawable.heron_clerks))
                                Alderwick.pilots -> HallWriting(null)
                                else -> null
                            }
                            bitmap.asImageBitmap() to writing
                        }
                    }
                    val map = painting?.first
                    if (map == null) {
                        Caption("Opening the atlas…", Modifier.align(Alignment.Center))
                    } else {
                        Image(map, null, Modifier.fillMaxSize().pointerInput(area) {
                            detectTapGestures { tap ->
                                tapGround(Point(tap.x * Alderwick.WIDTH / size.width,
                                    tap.y * Alderwick.HEIGHT / size.height))
                            }
                        }, contentScale = ContentScale.FillBounds)
                        val painter = remember(r.portrait) { Traveller(Travellers[r.portrait]) }
                        val clerks = painting?.second
                        val clock = remember { mutableLongStateOf(0L) }
                        LaunchedEffect(active, reduced, clerks) {
                            if (clerks != null && active && !reduced) {
                                val start = withFrameMillis { it } - clock.longValue
                                while (true) {
                                    withFrameMillis { clock.longValue = it - start }
                                    kotlinx.coroutines.delay(50)
                                }
                            }
                        }
                        Canvas(Modifier.fillMaxSize()) {
                            val canvas = drawContext.canvas.nativeCanvas
                            canvas.save()
                            val scale = size.width / Alderwick.WIDTH
                            canvas.scale(scale, scale)
                            if (path != null) {
                                val brush = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                                var d = 0f
                                while (d < path.length) {
                                    val mark = path.position(d)
                                    brush.color = 0xA63D4027.toInt()
                                    canvas.drawCircle(mark.x, mark.y, 5f, brush)
                                    brush.color = 0xFFFFE7A1.toInt()
                                    canvas.drawCircle(mark.x, mark.y, 3f, brush)
                                    d += 17f
                                }
                            }
                            clerks?.draw(canvas, clock.longValue, position, sheet == "place", reduced)
                            if (area == Alderwick.house) {
                                val depth = (.68f + position.y / 2300f).coerceIn(.75f, 1.07f)
                                canvas.scale(depth, depth, position.x, position.y)
                            }
                            painter.draw(canvas, position, stride, facing, r.cloth, r.gear, j.weapon)
                            canvas.restore()
                        }
                        IconButton(onClick = { labels = !labels }, modifier = Modifier.align(Alignment.TopEnd)
                            .padding(4.dp).background(paper.copy(alpha = .92f), RoundedCornerShape(24.dp))) {
                            Icon(if (labels) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                if (labels) "Hide place names" else "Show place names", tint = green)
                        }
                        if (labels) for (place in area.stops.values) {
                            val selected = if (moving) place == destination else j.at(place.id)
                            val name = if (place == next) "✦ " + place.name else place.name
                            val labelWidth = minOf(maxWidth * .31f, 120.dp)
                            val x = (unit * place.at.x - labelWidth / 2).coerceIn(0.dp, maxWidth - labelWidth)
                            val y = (unit * (place.at.y + 32) - 24.dp).coerceIn(0.dp, maxHeight - 48.dp)
                            val bg = when {
                                night && selected -> green
                                night && place == next -> wash
                                night -> paper
                                selected -> Color(0xFF20493D)
                                place == next -> Color(0xFFFFDF90)
                                else -> Color(0xF7FFF3D5)
                            }
                            Box(Modifier.offset(x,y).size(labelWidth,48.dp), contentAlignment = Alignment.Center) {
                                Text(name, Modifier
                                    .semantics { if (selected) stateDescription = if (moving) "Destination" else "You are here" }
                                    .clickable(role = Role.Button) { visit(place) }
                                    .clip(RoundedCornerShape(12.dp)).background(bg)
                                    .border(1.dp, if (night) green else Color(0x99755330), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                                    fontSize = with(LocalDensity.current) { 12.dp.toSp() },
                                    lineHeight = with(LocalDensity.current) { 14.dp.toSp() },
                                    fontFamily = LongFontFamily, color = when {
                                        night && selected -> paper
                                        night -> ink
                                        selected -> Color.White
                                        else -> Color(0xFF302D1D)
                                    })
                            }
                        }
                    }
                }
            }
            Column(Modifier.padding(16.dp,12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (error) GuildButton("Save failed · Retry", enabled = !moving) { save(j) }
                Title(when {
                    destination != null -> "Walking to ${destination.name}…"
                    moving -> "Walking…"
                    else -> j.location
                }, 22)
                Caption(when {
                    blocked -> "No footing there. Tap a path or a clear patch of ground."
                    moving -> "Tap another spot to change course."
                    j.roam != null -> "Tap open ground to walk, or a landmark to visit."
                    else -> r.encounter()
                }, size = 14)
                GuildButton(when {
                    moving -> "On the road"
                    j.roam != null -> "Walk to ${(next ?: j.nearest).name}"
                    next == null -> j.crossing() ?: "Explore ${j.here.name}"
                    next == j.here && j.workHere != null -> j.workHere!!.title
                    next == j.here && j.crew.collected -> "Deliver the cargo"
                    next == j.here && j.rescue.leg == TideLeg.LENS -> "Choose a rescue route"
                    next == j.here -> j.task?.title ?: j.watchHere?.title ?: j.crossing() ?: "Deliver the signal book"
                    else -> "Walk to ${next.name}"
                }, primary = true, enabled = !moving) {
                    if (j.roam == null && (next == null || next == j.here) && j.crossing() != null &&
                        j.workHere == null && j.task == null && j.watchHere == null) travel()
                    else visit(next ?: j.nearest)
                }
                Caption(j.pilotGoal ?: if (j.reward == null) "✦  The bell at low water   ·   ${j.finds.length} of ${errands.size} clues"
                    else "The bell at low water   ·   ${j.reward}", color = green)
                if (j.pilotGoal == null) {
                    val goal = if (j.rescue.finished && !j.rescue.pilot && r.member) "captain" else "roll"
                    val port = area.stops.getValue(j.routeTo(goal))
                    GuildButton(if (area == Alderwick.pilots) "Visit the ${port.name.lowercase()}"
                        else "Pilots’ Guild  ·  via ${port.name}", enabled = !moving) {
                        if (j.at(port.id) && port.id != goal) travel() else visit(port)
                    }
                }
                RuleLine()
                if (j.roam == null && next != null && next != j.here) {
                    GuildButton(j.crossing() ?: "Explore ${j.here.name}", enabled = !moving) {
                        if (j.crossing() != null) travel() else sheet = "place"
                    }
                }
                GuildButton("Field journal", enabled = !moving) { sheet = "log" }
                GuildButton("Expedition chapters", enabled = !moving, tap = chapters)
            }
        }
    }
    if (sheet.isNotEmpty()) WalkSheet(r, sheet, { sheet = "" }, save, board, desk, chapters, ::travel)
}

private fun Journey.crossing() = when (stop) {
    "inn" -> "Enter the Pilots’ Guild"
    "slip" -> "Back to Thorn Ferry"
    "hall" -> "Enter Heron Hall"
    "entry" -> "Return to Alderwick"
    "quay" -> "Sail to Thorn Ferry"
    "jetty" -> "Sail to Alderwick"
    else -> null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Expedition.WalkSheet(r: GuildRecord, page: String, close: () -> Unit,
    save: (Journey) -> Unit, board: () -> Unit, desk: () -> Unit, chapters: () -> Unit, travel: () -> Unit) {
    val j = r.journey
    val task = j.workHere ?: j.task
    var feedback by rememberSaveable { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = close, containerColor = card, dragHandle = null,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp,12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val label = when {
                    page == "log" -> "FIELD JOURNAL"
                    j.at("dispatch") -> "IRIS   ·   DISPATCHES"
                    else -> j.here.name.uppercase()
                }
                Caption(label, Modifier.weight(1f), 12, green)
                IconButton(onClick = close) { Icon(Icons.Outlined.Close, "Close", tint = green) }
            }
            if (page == "log") {
                Title("The missing lamplighter", 23)
                Caption("Pilots’ Guild  ·  ${j.rescue.standing}  ·  ${j.crew.coins} coins", color = green)
                if (j.rescue.finished) Caption("${j.rescue.outcome}  ·  ${j.rescue.keepsake}")
                Caption(j.pilotGoal ?: if (!j.rescue.finished) "Ask Linn about Tess at the crew desk on Thorn Ferry."
                    else "${j.crew.delivered.size} of ${cargoes.size} cargoes delivered")
                RuleLine()
                Title("The bell at low water", 23)
                Caption("Carrying  ·  " + listOfNotNull(j.weapon,j.reward).joinToString(" and "), size = 14)
                errands.take(j.finds.length).forEach { entry ->
                    RuleLine()
                    Title(entry.title,17)
                    Caption(entry.clue, size = 14)
                }
                if (j.reward == null) {
                    val id = j.objective?.where ?: "dispatch"
                    Caption("Next stop  ·  ${Alderwick.district(id).name}  /  ${Alderwick.places.getValue(id).name}", size = 15, color = green)
                } else Caption(if (j.ending == "village") "The village shares the watch." else "The pilots keep the code.",size = 15)
                j.watch?.let { watch ->
                    RuleLine()
                    Title(watch.title, 18)
                    Caption(if (j.signalled) watch.result else "Take your ${j.reward} to ${Alderwick.places.getValue(watch.where).name}.", size = 15)
                }
                GuildButton("Return to the map", true, tap = close)
                GuildButton("Expedition chapters", tap = chapters)
                return@Column
            }
            if (j.at("dispatch")) {
                Image(
                    painterResource(R.drawable.heron_iris),
                    "Iris holds out a letter sealed with the brass heron.",
                    Modifier.align(Alignment.CenterHorizontally).widthIn(max = 460.dp)
                        .fillMaxWidth().aspectRatio(1.5f).clip(RoundedCornerShape(14.dp)),
                    contentScale = ContentScale.Fit
                )
            }
            if (j.stop == "beacon" && j.rescue.leg == TideLeg.LENS) {
                Title("A light in the rain", 24)
                Caption("Tess is stranded between the reeds and the cairn. The tide is turning. There’s time to try one route.")
                GuildButton("Guide her along the ridge", true) { save(j.chooseRoute("light")); close() }
                GuildButton("Take the skiff into the reeds") { save(j.chooseRoute("boat")); close() }
                return@Column
            }
            val watch = j.watchHere.takeIf { j.workHere == null }
            if (watch != null) {
                Title(watch.title, 24)
                Caption(watch.message, size = 16, color = ink)
                if (feedback.isNotEmpty()) Caption(feedback, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, 15, green)
                val choices = listOf(watch.answer, watch.other)
                for (choice in if (j.ending == "pilot") choices.reversed() else choices) {
                    GuildButton(choice) {
                        val after = j.signal(choice)
                        if (after == j) feedback = watch.hint
                        else {
                            feedback = ""
                            save(after)
                        }
                    }
                }
            } else if (task != null) {
                Title(task.title, 24)
                Caption(task.clue, size = 16, color = ink)
                Title(task.question, 18)
                if (feedback.isNotEmpty()) Caption(feedback, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, 15, green)
                val choices = listOf(task.solution,task.wrong)
                for (choice in if (if (j.workHere != null) task.seal in setOf("1","4","6","P") else j.finds.length in listOf(0,2,5)) choices.reversed() else choices) {
                    GuildButton(choice) {
                        val after = when (task) {
                            j.rescue.task -> j.rescueAnswer(choice)
                            j.crew.contract?.task -> j.collectFreight(choice)
                            else -> j.answer(choice)
                        }
                        if (after == j) feedback = task.hint
                        else {
                            save(after)
                            feedback = when {
                                after.crew.collected -> "Cargo aboard. Return to the crew desk."
                                after.rescue.finished && !j.rescue.finished -> "Tess is home. Eda gives you the ${after.rescue.keepsake}."
                                else -> "Clue recorded  ·  ${task.solution}"
                            }
                        }
                    }
                }
            } else {
                if (feedback.isNotEmpty()) Caption(feedback, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, 14, green)
                if (j.stop == "dispatch" && j.objective == null && j.reward == null) {
                    Title("Who keeps the signal book?", 23)
                    Caption("“A bell reaches every cottage,” Iris says. “A whistle reaches the pilot in the fog. Who will take the watch?”", size = 16)
                    GuildButton("Share it with the village") { save(j.decide("village")) }
                    GuildButton("Leave it with the pilots") { save(j.decide("pilot")) }
                    return@Column
                }
                Caption(r.encounter(), size = 16, color = ink)
                j.crossing()?.let { label -> GuildButton(label, true) { travel(); close() } }
                PilotActions(r, save, desk, close)
                when (j.stop) {
                    "smith", "arms" -> {
                        Title("Carrying · ${j.weapon}", 20)
                        j.kit.chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                for (item in pair) Box(Modifier.weight(1f)) {
                                    GuildButton(item, item == j.weapon) { save(j.equip(item)) }
                                }
                            }
                        }
                    }
                    "desks" -> GuildButton(if (r.member) "Show licence" else "Open the register", true, tap = desk)
                    "dispatch" -> GuildButton("Notice board", true, tap = board)
                    "master" -> GuildButton("Expedition chapters", true, tap = chapters)
                }
                GuildButton("Back to the map", tap = close)
            }
        }
    }
}

private val Journey.workHere get() =
    crew.contract?.task?.takeIf { !crew.collected && at(it.where) }
        ?: rescue.task?.takeIf { at(it.where) }

private val Journey.pilotGoal: String? get() {
    val id = crew.destination ?: rescue.leg.destination ?: return null
    val name = crew.contract?.task?.title ?: "The missing lamplighter"
    return "$name  ·  ${Alderwick.district(id).name} / ${Alderwick.places.getValue(id).name}"
}

@Composable
private fun Expedition.PilotActions(r: GuildRecord, save: (Journey) -> Unit, desk: () -> Unit, close: () -> Unit) {
    val j = r.journey
    val crew = j.crew
    if (j.area == Alderwick.pilots) {
        Caption("${j.rescue.standing}  ·  ${crew.coins} coins", color = green)
        j.pilotGoal?.let { Caption(it) }
    }
    if (j.stop == "roll") {
        when {
            j.rescue.leg == TideLeg.UNREAD -> {
                Title("The missing lamplighter", 22)
                Caption("Tess has missed the tide. Help Linn bring her home. Free travellers can take the watch too.")
                GuildButton("Read the crew book", true) { save(j.beginRescue()) }
            }
            !j.rescue.finished -> Unit
            !j.rescue.pilot -> Caption("Sign with Captain Eda to take paid deliveries.")
            crew.collected -> GuildButton("Deliver ${crew.order}  ·  +${crew.contract!!.fare} coins",true) {
                save(j.deliverFreight())
            }
            crew.contract == null -> {
                Title("Cargo book", 20)
                if (crew.delivered.size == cargoes.size) Caption("All three receipts are signed. The stores are full.")
                for (order in cargoes.filterNot { it.id in crew.delivered }) {
                    GuildButton("${order.id.replaceFirstChar { it.uppercase() }} from ${Alderwick.places.getValue(order.task.where).name}  ·  ${order.fare} coins") {
                        save(j.takeFreight(order.id)); close()
                    }
                }
            }
        }
    }
    if (j.stop == "captain" && j.rescue.finished) {
        Caption(j.rescue.outcome)
        if (!r.member) GuildButton("Apply for a guild licence", tap = desk)
    }
    val transfer = r.transfer()
    if (transfer != r) {
        Caption("Your rank, discoveries and equipment travel with you.")
        GuildButton(if (j.rescue.pilot) "Rejoin Heron Hall" else "Join the Pilots’ Guild", true) {
            save(transfer.journey)
        }
    } else if (j.stop == "master" && crew.order.isNotEmpty()) Caption("Deliver the cargo before changing guilds.")
    if (j.stop == "stores" && j.rescue.finished) {
        Title("Pilot’s kit", 20)
        for ((item, price) in crewOutfit) {
            if (item in crew.owned) GuildButton(item, item == j.weapon) { save(j.equip(item)) }
            else GuildButton("Buy ${item.lowercase()}  ·  $price coins", enabled = crew.coins >= price) { save(j.buyGear(item)) }
        }
    }
}
