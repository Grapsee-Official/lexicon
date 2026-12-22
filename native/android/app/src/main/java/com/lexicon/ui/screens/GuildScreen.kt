package com.lexicon.ui.screens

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
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexicon.ui.theme.LongFontFamily
import kotlinx.coroutines.delay

private enum class Room { ROAD, INVITATION, DESK, REGISTER, OUTFIT, EXAM, CHARTER, SEAL, BOARD, ROUTE, TASK, JOURNAL, LICENCE, END }
private val pine = Color(0xFF234D42)
private val vellum = Color(0xFFFFF5DD)

@Composable
internal fun Expedition.GuildEntrance() {
    val ledger = remember { GuildLedger.get(context) }
    val r by ledger.record.collectAsStateWithLifecycle()
    LaunchedEffect(r?.seen) {
        if (r?.seen == false && vm.uiState.value.pageId == state.pageId) open("guild")
    }
    Row(Modifier.fillMaxWidth().padding(start=16.dp,end=16.dp,bottom=14.dp)
        .clip(RoundedCornerShape(14.dp)).background(Brush.horizontalGradient(listOf(pine,Color(0xFF416453))))
        .clickable { open("guild") }.padding(14.dp),verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Castle,null,Modifier.size(30.dp),tint = Color(0xFFEBC77D))
        Column(Modifier.weight(1f).padding(horizontal=12.dp)) {
            Title("Adventurers’ Guild",18,color=vellum)
            Caption(r?.takeIf { it.member }?.let { "${it.badge}  ·  ${it.day}/30" } ?: "Solo adventures or guild registration",color=vellum)
        }
        Icon(Icons.Outlined.ChevronRight,null,tint=vellum)
    }
}

@Composable
private fun Expedition.GuildButton(label:String, primary:Boolean=false, enabled:Boolean=true, tap:()->Unit) {
    val bg = if (primary) pine else card
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(bg)
        .border(1.dp,if (primary) pine else line,RoundedCornerShape(13.dp))
        .clickable(enabled=enabled,role=Role.Button,onClick=tap)
        .heightIn(min=if(state.largeTargets) 56.dp else 48.dp).padding(horizontal=16.dp,vertical=8.dp),
        verticalAlignment=Alignment.CenterVertically) {
        Text(label,Modifier.weight(1f),fontFamily=LongFontFamily,fontSize=16.sp,lineHeight=21.sp,
            color=if(primary) vellum.copy(alpha=if(enabled) 1f else .6f) else ink)
        Icon(Icons.Outlined.ChevronRight,null,Modifier.size(19.dp),tint=if(primary) vellum else green)
    }
}

@Composable
private fun Expedition.Pick(label: String, values: List<String>, selected: Int, choose: (Int)->Unit) {
    Caption(label, size=13)
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        values.forEachIndexed { i, value ->
            FilterChip(selected=i==selected,onClick={choose(i)},label={ Text(value) },
                colors=FilterChipDefaults.filterChipColors(selectedContainerColor=pine,selectedLabelColor=vellum,labelColor=ink))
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
    var room by rememberSaveable { mutableStateOf(if (r.seen) Room.BOARD else if (reduced) Room.INVITATION else Room.ROAD) }
    var solo by rememberSaveable { mutableIntStateOf(-1) }
    var outfitOnly by rememberSaveable { mutableStateOf(false) }
    var sector by rememberSaveable { mutableIntStateOf((r.day/5).coerceAtMost(5)) }
    var name by rememberSaveable { mutableStateOf(r.name) }
    var result by rememberSaveable { mutableStateOf("") }

    val cinematic = room in listOf(Room.ROAD,Room.INVITATION,Room.DESK,Room.REGISTER,Room.OUTFIT,Room.EXAM,Room.CHARTER,Room.SEAL)
    fun go(to:Room){result="";room=to}
    fun exit() {
        if (!r.seen) ledger.save(r.copy(seen=true))
        vm.navigateBack()
    }
    fun back() {
        when(room){
            Room.ROAD,Room.INVITATION -> if(r.seen) go(Room.BOARD) else exit()
            Room.BOARD -> exit()
            Room.REGISTER -> go(Room.DESK)
            Room.OUTFIT -> go(if(outfitOnly) Room.BOARD else Room.REGISTER)
            Room.TASK -> go(if(solo<0) Room.ROUTE else Room.BOARD)
            Room.DESK -> go(if(r.seen) Room.BOARD else Room.INVITATION)
            Room.CHARTER,Room.EXAM -> go(Room.DESK)
            else -> go(Room.BOARD)
        }
    }
    BackHandler { back() }
    var ready by remember(cinematic) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(cinematic) {
        if (cinematic) {
            delay(10000)
            if (ready == null) ready = false
        }
    }
    LaunchedEffect(ready,room) {
        if(room==Room.ROAD && ready!=null){
            if(ready==true) delay(7700)
            go(Room.INVITATION)
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(paper)) {
        val maxPanel = maxHeight * if(room == Room.INVITATION) .54f else .66f
        if (cinematic) {
            val stage = when(room){Room.ROAD -> 0; Room.INVITATION -> 3; Room.OUTFIT -> 2; else -> 1}
            GuildStage(stage,r,reduced,Modifier.fillMaxSize()) { ready=it }
            if (ready!=true) Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFA9C7CD),vellum)))) {
                GuildMap(r, sector, Modifier.fillMaxWidth().align(Alignment.TopCenter).statusBarsPadding().padding(top=62.dp))
            }
        }
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(12.dp,6.dp),verticalAlignment=Alignment.CenterVertically) {
                IconButton(onClick={back()},modifier=Modifier.background(card.copy(alpha=.93f),CircleShape)){
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack,"Back",tint=ink)
                }
                Spacer(Modifier.weight(1f))
                if(room==Room.ROAD) TextButton(onClick={go(Room.INVITATION)},modifier=Modifier.background(card,CircleShape)){
                    Text("Skip",color=green)
                } else if(!cinematic) {
                    Caption(if(r.member) r.badge else "Free Traveller",size=13,color=green)
                    IconButton(onClick={go(Room.JOURNAL)}){Icon(Icons.AutoMirrored.Outlined.MenuBook,"Field journal",tint=green)}
                }
            }
            if(error) GuildButton("Save failed · Retry") { ledger.save(r) }
            if(cinematic) Spacer(Modifier.weight(1f))
            if(room==Room.ROAD) {
                Caption(if(ready==null) "Opening the road…" else "Alderwick  ·  The south road",
                    Modifier.align(Alignment.CenterHorizontally).padding(bottom=24.dp).background(pine,CircleShape).padding(18.dp,10.dp),14,vellum)
            } else key(room) {
                val panel = if (cinematic) Modifier.heightIn(max=maxPanel).padding(12.dp)
                    .clip(RoundedCornerShape(22.dp)).background(Brush.verticalGradient(listOf(card,paper)))
                    .border(1.dp,line,RoundedCornerShape(22.dp)) else Modifier.weight(1f)
                Column(panel.fillMaxWidth().verticalScroll(rememberScrollState()).padding(19.dp,16.dp),
                    verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    when(room) {
                        Room.ROAD -> Unit
                        Room.INVITATION -> {
                            Title("A letter for you",27,color=green)
                            Caption("Beyond these familiar roads lies a world yet unwritten. Would you care to begin your journey, traveller?",size=15,color=ink)
                            if (r.member) GuildButton("Return to the board",true){go(Room.BOARD)}
                            else {
                                GuildButton("Join the Adventurers’ Guild",true){go(Room.DESK)}
                                GuildButton("Explore as a Free Traveller"){exit()}
                            }
                            if (!r.member) Caption("You can join later. All language tools stay open.")
                        }
                        Room.DESK -> {
                            Caption("NELL  ·  REGISTRAR",color=green)
                            Title("Mind the wet ink.",26)
                            Caption("“You’re just in time. A letter came back this morning from a town that isn’t on any map. I need someone who can read between the lines.”",size=15,color=ink)
                            Caption("Membership opens the 30-part expedition, your licence and ranks H through S. Solo trails need no licence.")
                            GuildButton(if(r.trials.isEmpty()) "Open the register" else "Resume registration",true){
                                go(when(r.trials.length){0->Room.REGISTER;4->Room.CHARTER;else->Room.EXAM})
                            }
                            GuildButton("Travel independently"){exit()}
                        }
                        Room.REGISTER -> {
                            Title("Sign the ledger",24)
                            OutlinedTextField(name,{if(it.length<=28)name=it},Modifier.fillMaxWidth(),singleLine=true,
                                label={Text("Traveller’s name")},colors=OutlinedTextFieldDefaults.colors(focusedTextColor=ink,unfocusedTextColor=ink,focusedBorderColor=green,focusedLabelColor=green))
                            Pick("Language to practise",road.languages,r.language){ledger.save(r.copy(language=it))}
                            Pick("What draws you here?",road.interests,r.interest){ledger.save(r.copy(interest=it))}
                            Pick("Calling",road.roles,r.role){ledger.save(r.copy(role=it))}
                            GuildButton("Choose your travelling kit",true,name.isNotBlank()){
                                ledger.save(r.copy(name=name.trim()));outfitOnly=false;go(Room.OUTFIT)
                            }
                        }
                        Room.OUTFIT -> {
                            Title("At the outfitter’s",23)
                            Pick("Cloak",road.cloaks,r.cloth){ledger.save(r.copy(cloth=it))}
                            Pick("Equipment",road.gear,r.gear){ledger.save(r.copy(gear=it))}
                            GuildButton(if(outfitOnly)"Return to the board" else "Begin the assessment",true){go(if(outfitOnly) Room.BOARD else Room.EXAM)}
                        }
                        Room.EXAM -> {
                            val tests=road.trials(r.language)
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
                                Column(Modifier.weight(1f)){
                                    Title(r.name,26)
                                    Caption("${road.roles[r.role]} · ${road.languages[r.language]} · ${road.interests[r.interest]}")
                                    Caption(r.badge,size=14,color=green)
                                }
                                Box(Modifier.size(58.dp).graphicsLayer {scaleX=stamp.value;scaleY=stamp.value;rotationZ=-9f}
                                    .background(Color(0xFF943E2B),CircleShape).padding(4.dp).border(1.dp,Color(0xFFEAC481),CircleShape),
                                    contentAlignment=Alignment.Center){Title(road.letters[r.rank].toString(),25,color=vellum)}
                            }
                            if(room==Room.SEAL) {
                                Caption("“There. Let the wax cool, ${r.name}. The first letter is yours.”",size=15)
                                GuildButton("Take the first letter",true){solo=-1;go(Room.TASK)}
                            } else {
                                road.ranks.forEachIndexed { i,title ->
                                    Caption("${road.letters[i]}   ·   $title    /    ${road.thresholds[i]} points",size=15,color=if(i==r.rank)green else muted)
                                }
                                Caption("Each new dispatch earns 10 points. Your assessment contributed ${r.score/2*20}.")
                                GuildButton("Return to the board"){go(Room.BOARD)}
                            }
                        }
                        Room.BOARD -> {
                            Title("The notice board",30,color=green)
                            if(r.member){
                                Title(road.saga,22)
                                Caption("${r.day} of 30 dispatches  ·  ${r.points} points")
                                LinearProgressIndicator(progress={r.day/30f},modifier=Modifier.fillMaxWidth(),color=green,trackColor=wash)
                                GuildButton(if(r.finished) "Read the ending" else if(r.pending) "Make your decision" else "Continue · ${r.next?.title}",true){
                                    solo=-1;go(if(r.finished) Room.END else Room.TASK)
                                }
                                GuildButton("Your licence and ranks"){go(Room.LICENCE)}
                            } else {
                                Caption("Travel the valley on your own, or join Nell to trace a missing kingdom across six regions.",size=15)
                                GuildButton("Join the Adventurers’ Guild",true){go(Room.DESK)}
                            }
                            GuildButton("Map of the valley"){go(Room.ROUTE)}
                            GuildButton("Change travelling kit"){outfitOnly=true;go(Room.OUTFIT)}
                            Title("Solo adventures",22)
                            road.solo.forEachIndexed { i,m ->
                                GuildButton(m.title+if(m.id in r.completed) "  ·  Read again" else "") {solo=i;go(Room.TASK)}
                            }
                            GuildButton("Field journal"){go(Room.JOURNAL)}
                            if(!reduced) GuildButton("Walk the south road again"){go(Room.ROAD)}
                            GuildButton("Return to Explore"){exit()}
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
                                    if(m.id in r.completed) Caption("✓  ${m.title}",size=14)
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
                                        ledger.save(changed);sector=changed.decisions.length.coerceAtMost(5)
                                        go(if(changed.finished) Room.END else Room.ROUTE)
                                    }
                                }
                            } else if(mission!=null) key(mission.id) {
                                if(solo<0){
                                    val chapter=r.day/5
                                    Caption("DISPATCH ${r.day+1} OF 30  ·  ${road.provinces[chapter].place}",color=green)
                                    if(r.day%5==0 && chapter>0) Caption(r.consequence(chapter-1),size=14)
                                } else Caption("SOLO ADVENTURE",color=green)
                                Title(mission.title,28)
                                Text(mission.passage,fontFamily=LongFontFamily,fontSize=20.sp,lineHeight=29.sp,color=ink)
                                HorizontalDivider(color=line)
                                Title(mission.prompt,19)
                                if(result==mission.answer){
                                    Caption(mission.discovery,size=16,color=green)
                                    GuildButton("Enter in the journal",true){
                                        val next=r.solve(mission,result)
                                        ledger.save(next);sector=((next.day-1).coerceAtLeast(0)/5)
                                        go(if(solo>=0) Room.BOARD else Room.ROUTE)
                                    }
                                } else {
                                    mission.options.forEach { option -> GuildButton(option){result=option} }
                                    if(result.isNotEmpty()) Caption("“$result” doesn’t fit the passage. Read it once more.",size=14)
                                }
                            } else GuildButton("Return to the board"){go(Room.BOARD)}
                        }
                        Room.JOURNAL -> {
                            Title("Field journal",28,color=green)
                            if(r.completed.isEmpty()) Caption("Your first discovery will go here.")
                            r.journal.forEach {
                                Title(it.title,19);Caption(it.discovery,size=15,color=ink);HorizontalDivider(color=line)
                            }
                            GuildButton("Return to the board"){go(Room.BOARD)}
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
