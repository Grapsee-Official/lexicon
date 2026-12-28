package com.lexicon.ui.screens

import com.lexicon.ui.theme.DarkAccent
import com.lexicon.ui.theme.DarkSelected
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexicon.ui.theme.LongFontFamily
import kotlinx.coroutines.delay

private enum class Room { PORTRAIT, WORLD, ROAD, INVITATION, DESK, LETTER, REGISTER, OUTFIT, EXAM, CHARTER, SEAL, BOARD, ROUTE, TASK, JOURNAL, ENTRY, LICENCE, END }
private val pine = Color(0xFF234D42)
private val vellum = Color(0xFFFFF5DD)

@Composable
internal fun Expedition.GuildButton(label:String, primary:Boolean=false, enabled:Boolean=true, tap:()->Unit) {
    val bg = if (!primary) card else if (night) DarkSelected else pine
    val foreground = if (!primary || night) ink else vellum
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(bg)
        .border(1.dp,if (primary && night) DarkAccent else if (primary) bg else line,RoundedCornerShape(13.dp))
        .clickable(enabled=enabled,role=Role.Button,onClick=tap)
        .heightIn(min=if(state.largeTargets) 56.dp else 48.dp).padding(horizontal=16.dp,vertical=8.dp),
        verticalAlignment=Alignment.CenterVertically) {
        Text(label,Modifier.weight(1f),fontFamily=LongFontFamily,fontSize=16.sp,lineHeight=21.sp,
            color=foreground.copy(alpha=if(enabled) 1f else .6f))
        Icon(Icons.Outlined.ChevronRight,null,Modifier.size(19.dp),tint=if(primary) foreground else green)
    }
}

@Composable
private fun Expedition.Pick(label: String, values: List<String>, selected: Int, choose: (Int)->Unit) {
    Caption(label, size=13)
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        values.forEachIndexed { i, value ->
            FilterChip(selected=i==selected,onClick={choose(i)},label={ Text(value) },
                colors=FilterChipDefaults.filterChipColors(selectedContainerColor=if(night) DarkSelected else pine,selectedLabelColor=if(night) ink else vellum,labelColor=ink))
        }
    }
}

@Composable
internal fun Expedition.GuildScreen() {
    val ledger = remember { GuildLedger.get(context) }
    val current by ledger.record.collectAsStateWithLifecycle()
    val error by ledger.error.collectAsStateWithLifecycle()
    val r = current
    if (r == null) {
        Column(Modifier.fillMaxSize().background(paper).safeDrawingPadding().padding(22.dp),verticalArrangement=Arrangement.Center){
            if (error) GuildButton("Retry opening the journal") { ledger.load() } else Caption("Opening the guild ledger…")
            GuildButton("Back to Explore"){vm.navigateBack()}
        }
        return
    }
    val road = AlderRoad
    val reduced = remember {
        context.getSharedPreferences("appearance",0).getBoolean("reduceMotion",false) ||
            Settings.Global.getFloat(context.contentResolver,Settings.Global.ANIMATOR_DURATION_SCALE,1f)==0f
    }
    val assessmentRoom = if (r.trials.length == 4) Room.CHARTER else Room.EXAM
    val start = when {
        key == "guild/continue" && r.registrationPending -> assessmentRoom
        r.needsInvitation -> if (reduced) Room.INVITATION else Room.ROAD
        key == "guild/map" -> Room.WORLD
        key == "guild/journal" -> Room.JOURNAL
        key == "guild/continue" && r.member -> if (r.finished) Room.END else Room.TASK
        else -> Room.BOARD
    }
    var path by rememberSaveable { mutableStateOf(arrayListOf(start)) }
    val room = path.last()
    val savedRooms = rememberSaveableStateHolder()
    var entryId by rememberSaveable { mutableStateOf("") }
    var draft by rememberSaveable { mutableStateOf("") }
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    var solo by rememberSaveable { mutableIntStateOf(-1) }
    var outfitOnly by rememberSaveable { mutableStateOf(false) }
    var sector by rememberSaveable { mutableIntStateOf(r.region) }
    var name by rememberSaveable { mutableStateOf(r.name) }
    var portraitDraft by rememberSaveable { mutableStateOf(r.portrait) }
    var result by rememberSaveable { mutableStateOf("") }

    val view = when (room) {
        Room.ROAD -> GuildView.ROAD
        Room.INVITATION -> GuildView.DOOR
        Room.DESK, Room.CHARTER, Room.SEAL -> GuildView.NELL
        Room.LETTER, Room.REGISTER, Room.EXAM -> GuildView.LETTER
        Room.OUTFIT -> GuildView.KIT
        else -> null
    }
    val cinematic = view != null
    fun go(to: Room) {
        if (to == Room.PORTRAIT) portraitDraft = r.portrait
        if (to == Room.TASK) result = ""
        // A completed assessment or a delivered letter must never reappear on Back.
        path = when {
            to == Room.BOARD -> arrayListOf(Room.BOARD)
            to == Room.SEAL -> arrayListOf(Room.BOARD, Room.SEAL)
            to in path -> ArrayList(path.take(path.indexOf(to) + 1))
            room == Room.ROAD || room == Room.SEAL || (room == Room.TASK && to != Room.JOURNAL) ||
                (room == Room.EXAM && to == Room.CHARTER) -> ArrayList(path.dropLast(1) + to)
            else -> ArrayList(path + to)
        }
    }
    fun readEntry(m: Dispatch) {
        entryId = m.id
        draft = r.notes[m.id].orEmpty()
        go(Room.ENTRY)
    }
    fun exit() {
        if (!r.seen) ledger.save(r.copy(seen = true))
        vm.navigateBack()
    }
    fun pop() {
        if (path.size == 1) exit() else {
            path = ArrayList(path.dropLast(1))
        }
    }
    fun back() {
        if (room == Room.ENTRY && draft.trim() != r.notes[entryId].orEmpty()) confirmLeave = true
        else pop()
    }
    fun saveNote() {
        draft = draft.trim()
        ledger.save(r.annotate(entryId, draft))
    }
    BackHandler { back() }
    if (confirmLeave) AlertDialog(
        onDismissRequest = { confirmLeave = false }, containerColor = card,
        title = { Title("Keep your changes?") },
        text = { Caption("Save this note or restore the last saved version.", size = 15) },
        confirmButton = { TextButton(onClick = {
            confirmLeave = false
            saveNote()
            pop()
        }) { Text("Save", color = green) } },
        dismissButton = { TextButton(onClick = {
            confirmLeave = false
            pop()
        }) { Text("Discard changes", color = green) } }
    )
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val active = lifecycle == Lifecycle.State.RESUMED
    if (room == Room.WORLD) {
        GuildWalk(r, reduced, active, error, { ledger.save(r.copy(journey = it)) },
            ::back, { go(Room.BOARD) }, { go(if (r.member) Room.LICENCE else Room.DESK) },
            { sector = r.region; go(Room.ROUTE) }, { go(Room.PORTRAIT) })
        return
    }
    var remaining by rememberSaveable { mutableLongStateOf(APPROACH_MS) }
    var sound by remember { mutableStateOf(prefs.getBoolean("guild_ambience", false)) }
    fun setAmbience(value: Boolean) {
        sound = value
        prefs.edit().putBoolean("guild_ambience", value).apply()
    }
    if (sound && active && cinematic) {
        GuildAmbience(view == GuildView.ROAD || view == GuildView.DOOR) { setAmbience(false) }
    }
    LaunchedEffect(room, active) {
        if (room == Room.ROAD && active) {
            val started = android.os.SystemClock.elapsedRealtime()
            try {
                if (!reduced) delay(remaining)
                go(Room.INVITATION)
            } finally {
                remaining = (remaining - (android.os.SystemClock.elapsedRealtime() - started)).coerceAtLeast(0L)
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(if (night) Color.Transparent else paper)) {
        val split = cinematic && maxWidth > maxHeight
        val compactKit = room == Room.OUTFIT && maxHeight < 680.dp
        val maxPanel = when {
            split -> maxHeight
            room == Room.INVITATION -> maxHeight * .54f
            compactKit -> maxHeight * .43f
            room == Room.OUTFIT -> (maxHeight - maxWidth * 1.04f).coerceIn(maxHeight * .39f, maxHeight * .6f)
            else -> maxHeight * .66f
        }
        var panelTop by remember { mutableFloatStateOf(0f) }
        if (view != null) {
            val scene = Modifier.fillMaxHeight().fillMaxWidth(if (split && room != Room.ROAD) .46f else 1f)
            GuildStage(view, active && !reduced, APPROACH_MS - remaining,
                if (split || room == Room.ROAD) 0f else panelTop, scene, r) { cloak, i ->
                ledger.save(if (cloak) r.copy(cloth = i) else r.copy(gear = i))
            }
            val shade = if (night) paper.copy(.86f) else Color(0xE6FFF6DE)
            Box(Modifier.fillMaxWidth().height(WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 18.dp)
                .background(Brush.verticalGradient(0f to shade, .48f to shade.copy(alpha = .65f), 1f to shade.copy(alpha = 0f))))
        }
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(12.dp,6.dp),verticalAlignment=Alignment.CenterVertically) {
                IconButton(onClick={back()},modifier=Modifier.background(card.copy(alpha=.93f),CircleShape)){
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack,"Back",tint=ink)
                }
                Spacer(Modifier.weight(1f))
                if (cinematic) {
                    IconButton(onClick = { setAmbience(!sound) }, modifier = Modifier.background(card.copy(alpha=.93f), CircleShape)) {
                        Icon(if (sound) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff,
                            if (sound) "Mute ambience" else "Play ambience", tint = ink)
                    }
                    Spacer(Modifier.width(8.dp))
                }
                if(room==Room.ROAD) TextButton(onClick={go(Room.INVITATION)},modifier=Modifier.background(card,CircleShape)){
                    Text("Skip",color=green)
                } else if(!cinematic) {
                    Caption(if(r.member) r.badge else "Free Traveller",size=13,color=green)
                    if (room != Room.JOURNAL && room != Room.ENTRY) IconButton(onClick={go(Room.JOURNAL)}){Icon(Icons.AutoMirrored.Outlined.MenuBook,"Field journal",tint=green)}
                }
            }
            if(error) GuildButton("Save failed · Retry") { ledger.save(r) }
            if(cinematic && (!split || room == Room.ROAD)) Spacer(Modifier.weight(1f))
            if(room==Room.ROAD) {
                Caption("Alderwick  ·  The south road",
                    Modifier.align(Alignment.CenterHorizontally).padding(bottom=24.dp).background(if (night) card else pine,CircleShape).padding(18.dp,10.dp),14,if (night) green else vellum)
            } else savedRooms.SaveableStateProvider(when (room) {
                Room.TASK -> "task-$solo-${r.day}-${r.decisions.length}"
                Room.ENTRY -> "entry-$entryId"
                Room.EXAM -> "trial-${r.trials.length}"
                else -> room.name
            }) {
                val panel = if (cinematic) Modifier.align(Alignment.End)
                    .fillMaxWidth(if (split) .54f else 1f)
                    .heightIn(max=maxPanel).padding(12.dp)
                    .onGloballyPositioned { panelTop = it.positionInRoot().y }
                    .clip(RoundedCornerShape(22.dp)).background(Brush.verticalGradient(listOf(card,paper)))
                    .border(1.dp,line,RoundedCornerShape(22.dp)) else Modifier.weight(1f)
                Column(panel.fillMaxWidth().verticalScroll(rememberScrollState()).padding(19.dp, if (compactKit) 8.dp else 16.dp),
                    verticalArrangement=Arrangement.spacedBy(if (compactKit) 2.dp else 10.dp)) {
                    when(room) {
                        Room.ROAD, Room.WORLD -> Unit
                        Room.PORTRAIT -> PortraitBook(r, portraitDraft, { portraitDraft = it }) {
                            ledger.save(r.copy(portrait = portraitDraft))
                            pop()
                        }
                        Room.INVITATION -> {
                            Title("A letter for you",27,color=green)
                            Caption("Beyond these familiar roads lies a world yet unwritten. Would you care to begin your journey, traveller?",size=15,color=ink)
                            if (r.member) {
                                GuildButton("Visit Nell",true){go(Room.DESK)}
                                GuildButton("Return to the board"){go(Room.BOARD)}
                            }
                            else {
                                GuildButton("Join the Adventurers’ Guild",true){go(Room.DESK)}
                                GuildButton("Explore as a Free Traveller"){exit()}
                            }
                            if (!r.member) Caption("You can join later. All language tools stay open.")
                        }
                        Room.DESK -> {
                            Caption("NELL  ·  REGISTRAR",color=green)
                            Title("Mind the wet ink.",26)
                            Caption("“A rider brought this back at dawn. He’s carried the post for thirty years. Today he couldn’t find the town.”", size=16, color=ink)
                            GuildButton("Look at the letter", true) { go(Room.LETTER) }
                            GuildButton(if (r.member) "Return to the board" else "Travel independently") {
                                if (r.member) go(Room.BOARD) else exit()
                            }
                        }
                        Room.LETTER -> {
                            Caption("NELL  ·  REGISTRAR", color=green)
                            Title("The missing address", 24)
                            Caption("“See that pale strip? Run a finger across it. The paper’s thinner there.”", size=16, color=ink)
                            if (r.member) {
                                GuildButton("Return to the board",true){go(Room.BOARD)}
                            } else {
                                Caption("Join for a licence, ranks H to S and a 30-part expedition. You can take solo trails without signing.")
                                GuildButton(if(r.trials.isEmpty()) "Open the register" else "Resume registration",true){
                                    go(if (r.registrationPending) assessmentRoom else Room.REGISTER)
                                }
                                GuildButton("Travel independently"){exit()}
                            }
                        }
                        Room.REGISTER -> {
                            Title("Sign the ledger",24)
                            PortraitLink(r) { go(Room.PORTRAIT) }
                            OutlinedTextField(name,{if(it.length<=28)name=it},Modifier.fillMaxWidth(),singleLine=true,
                                label={Text("Traveller’s name")},colors=OutlinedTextFieldDefaults.colors(focusedTextColor=ink,unfocusedTextColor=ink,focusedBorderColor=green,focusedLabelColor=green))
                            if (r.trials.isNotEmpty()) Caption("Changing your language, interest or calling restarts the assessment.")
                            Pick("Language to practise",road.languages,r.language){ledger.save(r.preferences(language=it))}
                            Pick("What draws you here?",road.interests,r.interest){ledger.save(r.preferences(interest=it))}
                            Pick("Calling",road.roles,r.role){ledger.save(r.preferences(role=it))}
                            GuildButton("Choose your travelling kit",true,name.isNotBlank()){
                                ledger.save(r.copy(name=name.trim()));outfitOnly=false;go(Room.OUTFIT)
                            }
                        }
                        Room.OUTFIT -> {
                            if (!compactKit) Title("At the outfitter’s",23)
                            Pick("Cloak",road.cloaks,r.cloth){ledger.save(r.copy(cloth=it))}
                            Pick("Equipment",road.gear,r.gear){ledger.save(r.copy(gear=it))}
                            val action = when {
                                outfitOnly -> "Return to the board"
                                assessmentRoom == Room.CHARTER -> "Review the charter"
                                r.registrationPending -> "Resume assessment"
                                else -> "Begin the assessment"
                            }
                            GuildButton(action, true) { go(if (outfitOnly) Room.BOARD else assessmentRoom) }
                        }
                        Room.EXAM -> {
                            val tests=r.assessment
                            val q=tests.getOrNull(r.trials.length)
                            if(q==null) LaunchedEffect(Unit){go(Room.CHARTER)}
                            else {
                                Caption("ASSESSMENT   ${r.trials.length+1} / 4",color=green)
                                Title(q.title,22)
                                Caption(q.passage,size=15,color=ink)
                                Title(q.prompt,17)
                                q.options.forEach { option -> GuildButton(option) {ledger.save(r.trial(option))} }
                            }
                        }
                        Room.CHARTER -> {
                            Title("The guild charter",24)
                            val placed=r.join()
                            Caption("${r.score} of 4 correct  ·  ${placed.badge}",size=14,color=green)
                            Caption("“Carry each message faithfully. Ask before sharing a name. Leave a clear record for the next traveller.”",size=16,color=ink)
                            Caption("Your licence and journal stay on this device. You can still travel independently.")
                            GuildButton("Accept and seal my licence",true){ledger.save(placed);go(Room.SEAL)}
                            GuildButton("Decide later"){exit()}
                        }
                        Room.SEAL,Room.LICENCE -> {
                            val stamp=remember { Animatable(if(reduced||room==Room.LICENCE)1f else 1.9f) }
                            LaunchedEffect(Unit){stamp.animateTo(1f,tween(if(reduced) 0 else 490))}
                            Caption("ALDERWICK   /   ADVENTURER’S LICENCE",color=green)
                            Row(verticalAlignment=Alignment.CenterVertically){
                                PortraitBadge(r, Modifier.size(62.dp))
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)){
                                    Title(r.name,26)
                                    Caption("${road.roles[r.role]} · ${road.languages[r.language]} · ${road.interests[r.interest]}")
                                    Caption(r.badge,size=14,color=green)
                                    Caption(r.affiliation, size=14, color=green)
                                }
                                Box(Modifier.size(58.dp).graphicsLayer {scaleX=stamp.value;scaleY=stamp.value;rotationZ=-9f}
                                    .background(if (night) DarkSelected else Color(0xFF943E2B),CircleShape).padding(4.dp).border(1.dp,if (night) DarkAccent else Color(0xFFEAC481),CircleShape),
                                    contentAlignment=Alignment.Center){Title(road.letters[r.rank].toString(),25,color=if (night) ink else vellum)}
                            }
                            if(room==Room.SEAL) {
                                Caption("“There. Let the wax cool, ${r.name}. The first letter is yours.”",size=15)
                                GuildButton("Take the first letter",true){solo=-1;go(Room.TASK)}
                            } else {
                                RankMeter(r)
                                road.ranks.forEachIndexed { i,title ->
                                    Caption("${road.letters[i]}   ·   $title    /    ${road.thresholds[i]} points",size=15,color=if(i==r.rank)green else muted)
                                }
                                Caption("Each new dispatch earns 10 points. Your assessment contributed ${r.score/2*20}.")
                                Title("Your assessment", 21)
                                if ('0' in r.trials) Caption("Try missed questions again. Practice leaves your original score unchanged.")
                                r.assessment.forEachIndexed { i, q ->
                                    ReviewTrial(q, r.trials[i] == '1')
                                    RuleLine()
                                }
                                GuildButton("Return to the board"){go(Room.BOARD)}
                            }
                        }
                        Room.BOARD -> {
                            fun replay() {
                                remaining = APPROACH_MS
                                go(if (reduced) Room.INVITATION else Room.ROAD)
                            }
                            BoardHeading(r, ::replay)
                            if (r.member) {
                                GuildButton(when {
                                    r.finished -> "Read the ending"
                                    r.pending -> "Make your decision"
                                    else -> "Continue · ${r.next?.title}"
                                }, true) { solo = -1; go(if (r.finished) Room.END else Room.TASK) }
                            } else {
                                GuildButton(if (r.trials.isEmpty()) "Join the Adventurers’ Guild" else "Resume registration", true) {
                                    go(if (r.registrationPending) assessmentRoom else Room.DESK)
                                }
                            }
                            ListPanel {
                                Option("Walk the valley", "${r.journey.area.name}  ·  ${r.journey.location}") { go(Room.WORLD) }
                                RuleLine()
                                Option("Expedition chapters", road.provinces[r.region].place) { sector = r.region; go(Room.ROUTE) }
                                if (r.member) {
                                    RuleLine()
                                    Option("Your licence and ranks", "${r.affiliation}  ·  ${r.badge}  ·  ${r.points} points") { go(Room.LICENCE) }
                                }
                                RuleLine()
                                PortraitLink(r) { go(Room.PORTRAIT) }
                                RuleLine()
                                Option("Travelling kit", "${road.cloaks[r.cloth]} cloak  ·  ${road.gear[r.gear]}") {
                                    outfitOnly = true; go(Room.OUTFIT)
                                }
                            }
                            SoloList(r) { i ->
                                val m = road.solo[i]
                                if (m.id in r.completed) readEntry(m)
                                else { solo = i; go(Room.TASK) }
                            }
                            GuildButton("Field journal") { go(Room.JOURNAL) }
                            ButtonText("Walk the south road again") { replay() }
                            ButtonText("Return to Explore") { exit() }
                        }
                        Room.ROUTE -> {
                            Title("The Alder valley",27,color=green)
                            GuildMap(r,sector,Modifier.fillMaxWidth()){sector=it}
                            val area=road.provinces[sector]
                            Caption("REGION ${sector+1}   /   ${area.keeper}",color=green)
                            Title(area.place,24)
                            Caption(area.history,size=15,color=ink)
                            Title(area.name,20)
                            if(!r.member) GuildButton("Visit the registrar"){go(Room.DESK)}
                            else if(sector*5>r.day || sector>r.decisions.length) Caption("Finish the preceding chapter to enter this region.")
                            else {
                                repeat(5) { offset ->
                                    val m = r.dispatch(sector*5 + offset)
                                    if(m.id in r.completed) GuildButton("✓  ${m.title}") { readEntry(m) }
                                    else if(m==r.next) GuildButton(m.title,true){solo=-1;go(Room.TASK)}
                                }
                                if(r.pending&&r.decisions.length==sector) GuildButton("Make your decision",true){solo=-1;go(Room.TASK)}
                                if(sector<r.decisions.length) Caption(r.consequence(sector),size=15)
                            }
                            GuildButton("Return to the board"){go(Room.BOARD)}
                        }
                        Room.TASK -> {
                            val mission=road.solo.getOrNull(solo) ?: r.next
                            if(solo<0 && r.pending){
                                val area=road.provinces[r.decisions.length]
                                Title(area.place,26,color=green)
                                Caption(area.history,size=15)
                                Title(area.decision,22)
                                Caption("Your choice stays in the chronicle.")
                                listOf(area.publicChoice,area.privateChoice).forEachIndexed { i,label ->
                                    GuildButton(label){
                                        val changed=r.choose(i==0)
                                        ledger.save(changed);sector=changed.region
                                        go(if(changed.finished) Room.END else Room.ROUTE)
                                    }
                                }
                            } else if(mission!=null) key(mission.id) {
                                if(solo<0){
                                    val chapter=r.day/5
                                    Caption("DISPATCH ${r.day+1} OF 30  ·  ${road.provinces[chapter].place}",color=green)
                                    if(r.day%5==0 && chapter>0) Caption(r.consequence(chapter-1),size=14)
                                } else Caption("SOLO ADVENTURE",color=green)
                                if (mission.id == "m01") LetterDetail()
                                Title(mission.title,28)
                                Text(mission.passage,fontFamily=LongFontFamily,fontSize=20.sp,lineHeight=29.sp,color=ink)
                                HorizontalDivider(color=line)
                                Title(mission.prompt,19)
                                if(result==mission.answer){
                                    Caption(mission.discovery,size=16,color=green)
                                    mission.fieldWord?.let { WordSlip(it) }
                                    GuildButton("Enter in the journal",true){
                                        val next=r.solve(mission,result)
                                        ledger.save(next);sector=next.region
                                        go(if(solo>=0) Room.BOARD else Room.ROUTE)
                                    }
                                } else {
                                    mission.options.forEach { option -> GuildButton(option){result=option} }
                                    if(result.isNotEmpty()) Caption("“$result” doesn’t fit the passage. Read it once more.",size=14)
                                }
                            } else GuildButton("Return to the board"){go(Room.BOARD)}
                        }
                        Room.JOURNAL -> FieldJournal(r, ::readEntry) { go(Room.BOARD) }
                        Room.ENTRY -> {
                            val m = r.journal.find { it.id == entryId }
                            if (m != null) {
                                val committed by ledger.committed.collectAsStateWithLifecycle()
                                FieldEntry(r, m, draft, committed == r, { draft = it }, ::saveNote)
                            }
                            else GuildButton("Return to the journal") { go(Room.JOURNAL) }
                        }
                        Room.END -> {
                            Title("Avenmere",30,color=green)
                            Caption("Nell enters ${r.name} in the guild record. Beside your name she draws a small heron.",size=16,color=ink)
                            r.decisions.indices.forEach { i -> Title(road.provinces[i].place,19);Caption(r.consequence(i),size=15) }
                            Title(if(r.decisions.count{it=='1'}>=4) "Keeper of the public record" else "Keeper of the valley’s trust",21)
                            GuildButton("Return to the guild",true){go(Room.BOARD)}
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Expedition.ReviewTrial(q: Dispatch, correct: Boolean) {
    var attempt by rememberSaveable(q.id) { mutableStateOf("") }
    val solved = correct || attempt == q.answer
    Caption(q.title + when {
        correct -> "   ·   Correct"
        solved -> "   ·   Practised"
        else -> "   ·   Review"
    }, color = green)
    Caption(q.passage, size = 15, color = ink)
    Title(q.prompt, 17)
    if (solved) {
        Title(q.answer, 17, color = green)
        Caption(q.discovery, size = 14)
    } else {
        q.options.forEach { option ->
            GuildButton(option, enabled = option != attempt) { attempt = option }
        }
        if (attempt.isNotEmpty()) Caption("“$attempt” doesn’t fit. Read the passage again.", size = 14)
    }
}
