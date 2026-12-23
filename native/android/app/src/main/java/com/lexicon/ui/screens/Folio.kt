package com.lexicon.ui.screens

import android.content.Intent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.*
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexicon.R
import com.lexicon.ui.theme.*
import com.lexicon.data.*
import com.lexicon.ui.components.VoiceSearchForm
import com.lexicon.ui.components.featherWatercolor
import com.lexicon.ui.components.WatercolorScene
import com.lexicon.ui.theme.BodyFontFamily
import com.lexicon.ui.theme.LongFontFamily

// Each atlas is shared by its visible crops. Keep a bounded cache across route changes.
private val sheets = android.util.LruCache<Int, ImageBitmap>(4)

@Composable
internal fun artSheet(id: Int): ImageBitmap {
    val resources = LocalContext.current.resources
    return remember(id, resources) {
        sheets.get(id) ?: ImageBitmap.imageResource(resources, id).also { sheets.put(id, it) }
    }
}
@Composable
internal fun folioPainter(subject: String, night: Boolean): BitmapPainter {
    val category = when {
        subject == "vocabulary" || subject.contains("dictionaries") -> 0
        subject == "geography" || subject == "culture_traditions" -> 1
        subject == "literature" || subject.contains("writing") || subject.contains("quill") -> 2
        subject == "science" || subject == "nature" -> 3
        else -> -1
    }
    val rect = when {
        category >= 0 && night -> intArrayOf(R.drawable.lexora_night_atlas,38+158*category,961,136,110)
        category >= 0 -> intArrayOf(R.drawable.lexora_daylight_atlas,44+192*category,1166,167,135)
        night && subject == "avatar" -> intArrayOf(R.drawable.lexora_night_atlas,620,88,56,56)
        night && subject == "crest" -> intArrayOf(R.drawable.lexora_night_atlas,96,81,76,68)
        night && subject.startsWith("article") -> intArrayOf(R.drawable.lexora_night_atlas,when(subject.last()){'1'->41;'2'->335;else->568},1219,81,142)
        night -> return nightSubject(subject).painter()
        subject == "avatar" -> intArrayOf(R.drawable.lexora_daylight_atlas,755,107,68,68)
        subject == "crest" -> intArrayOf(R.drawable.lexora_daylight_atlas,115,98,96,85)
        subject.startsWith("article") -> intArrayOf(R.drawable.lexora_daylight_atlas,when(subject.last()){'1'->55;'2'->409;else->693},1478,98,168)
        subject.contains("template-vocab") -> intArrayOf(R.drawable.folio_dictionary,355,510,320,166)
        subject.contains("template-exam") -> intArrayOf(R.drawable.folio_search,297,57,411,230)
        subject.contains("template-travel") || subject == "art_architecture" -> intArrayOf(R.drawable.folio_daily,388,1240,288,154)
        subject.contains("hero") || subject.contains("header") -> intArrayOf(R.drawable.folio_search,299,54,405,233)
        subject.contains("book") || subject.contains("study") || subject.contains("library") || subject == "philosophy" -> intArrayOf(R.drawable.folio_study,433,570,244,169)
        subject.contains("flower") || subject.contains("nature") -> intArrayOf(R.drawable.folio_study,39,1129,110,74)
        subject.contains("cottage") || subject.contains("history") -> intArrayOf(R.drawable.folio_search,287,54,415,233)
        subject.contains("bridge") -> intArrayOf(R.drawable.folio_daily,358,102,346,312)
        else -> intArrayOf(R.drawable.folio_dictionary,35,1249,641,109)
    }
    return BitmapPainter(artSheet(rect[0]), IntOffset(rect[1],rect[2]),IntSize(rect[3],rect[4]))
}

internal class Folio(val vm: LexiconViewModel, val s: LexiconUiState, val u: Dp, val sheet: ImageBitmap,val sourceId:Int) {
    val night = s.isDark
    val paper = if(night) DarkDeep else Color(0xFFFDEDD6)
    val ink = if(s.highContrast) (if(night) Color.White else Color.Black) else if(night) DarkForeground else Color(0xFF1D343A)
    val green = if(s.highContrast) (if(night) Color(0xFFFFE5AC) else Color(0xFF182604)) else if(night) DarkAccent else Color(0xFF505C38)
    val line = if(s.highContrast) (if(night) Color(0xFF9EA99A) else Color(0xFF797159)) else if(night) DarkSecondary.copy(alpha=.66f) else Color(0xFFE7D4B5)
    val surface = if(night) DarkMidnightPaper else Color(0xFFFCF0DE)
    val wash = if(night) DarkPrimary else Color(0xFFF1E5CA)
    val onFill = if(night) DarkDeep else Color.White
    fun fill(day:Color) = if(night) DarkAccent else day
    fun size(n:Int) = (u.value*n).sp
    fun Modifier.frame(radius:Int=25, bg:Color=surface) = clip(RoundedCornerShape(u*radius))
        .background(bg).border(u,line,RoundedCornerShape(u*radius))
    @Composable fun Label(value:String, n:Int=18, serif:Boolean=false, color:Color=ink, mod:Modifier=Modifier, italic:Boolean=false) {
        Text(value,mod,color,fontSize=size(n),fontFamily=if(serif) LongFontFamily else BodyFontFamily,
            fontStyle=if(italic) FontStyle.Italic else FontStyle.Normal,lineHeight=size(n+n/3))
    }
    @Composable fun Gap(n:Int) = Spacer(Modifier.height(u*n))
    @Composable fun Picture(y:Int,h:Int, mod:Modifier=Modifier) {
        Art(sheet,0,y,sheet.width,h,mod.fillMaxWidth().height(u*h))
    }
    @Composable fun Symbol(icon:ImageVector, label:String?, n:Int=26, mod:Modifier=Modifier) =
        Icon(icon,label,mod.size(u*n),tint=green)
    @Composable fun ButtonIcon(icon:ImageVector, label:String, click:()->Unit) {
        Box(Modifier.size(if(s.largeTargets) maxOf(u*60,48.dp) else u*60).clip(CircleShape).clickable(role=Role.Button,onClick=click),contentAlignment=Alignment.Center) {
            Symbol(icon,label,30)
        }
    }
    @Composable fun Heading(title:String, link:String="", action:()->Unit={}) {
        Row(Modifier.fillMaxWidth().heightIn(min=u*58),verticalAlignment=Alignment.CenterVertically) {
            Sprig(Modifier.size(u*32,u*40),night)
            Label(title,25,true,ink,Modifier.padding(start=u*12).weight(1f))
            if(link.isNotEmpty()) Row(Modifier.clickable(onClick=action).padding(vertical=u*12),verticalAlignment=Alignment.CenterVertically) {
                Label(link,16,color=green)
                Spacer(Modifier.width(u*10))
                Symbol(if(link=="Clear All") Icons.Outlined.DeleteOutline else Icons.AutoMirrored.Outlined.ArrowForward,null,21)
            }
        }
    }
    @Composable fun Chip(value:String, active:Boolean=false, icon:ImageVector?=null, click:()->Unit) {
        Row(Modifier.frame(36,if(active) fill(Color(0xFF626C43)) else surface).clickable(onClick=click)
            .padding(horizontal=u*17,vertical=u*11),verticalAlignment=Alignment.CenterVertically) {
            if(icon!=null) Icon(icon,null,Modifier.padding(end=u*9).size(u*22),tint=if(active) onFill else green)
            Label(value,16,color=if(active) onFill else ink)
        }
    }
    @Composable fun Section(mod: Modifier=Modifier, inset:Int=18, content:@Composable ColumnScope.()->Unit) {
        Column(mod.fillMaxWidth().frame().padding(horizontal=u*18,vertical=u*inset),verticalArrangement=Arrangement.spacedBy(u*10),content=content)
    }
    @Composable fun Header(title:String, subtitle:String, query:String, hint:String, change:(String)->Unit,
                           submit:()->Unit, tools:ImageVector, toolLabel:String, tool:()->Unit) {
        val result=s.route==ScreenRoute.SEARCH_RESULTS
        val history=s.route!=ScreenRoute.SEARCH_DISCOVERY
        fun openHistory() = vm.openChild(ChildPage(ChildKind.HISTORY,index=if(s.route==ScreenRoute.STUDY_LISTS) 1 else 0))
        // Follow each painting down past its field. Keep the fence, flowers and
        // natural watercolor wash at the sides of the interactive search bar.
        val fieldTop = when (s.route) {
            ScreenRoute.SEARCH_DISCOVERY -> 289
            ScreenRoute.STUDY_LISTS -> 290
            ScreenRoute.SEARCH_RESULTS -> 294
            else -> 292
        }
        val statusBand = 52
        val headerHeight = 316
        Box(Modifier.fillMaxWidth().height(u*headerHeight)) {
            if(!night) {
                Picture(statusBand,fieldTop + 87 - statusBand,Modifier
                    .wrapContentHeight(Alignment.Top,unbounded = true)
                    .featherWatercolor(top = 0f, bottom = .14f)
                    .semantics { contentDescription="$title. $subtitle" })
                if(history) Box(Modifier.align(Alignment.TopEnd).size(u*92,u*88)
                    .semantics {contentDescription="History"}.clickable {openHistory()})
            } else {
                Moonrise(Modifier.fillMaxWidth().height(u*246), wideTitle=result)
                Column(Modifier.padding(start=u*36,top=u*35).width(u*280)) {
                    Label(title,36,true,ink)
                    Gap(9)
                    Label(subtitle,18,true)
                }
                if(history) Box(Modifier.align(Alignment.TopEnd).padding(u*12)) {
                    ButtonIcon(Icons.Outlined.History,"History"){openHistory()}
                }
            }
            Row(Modifier.padding(start=u*30,end=u*26).offset(y=u*(fieldTop-statusBand-1))
                .fillMaxWidth().height(u*68).frame(40,surface).padding(horizontal=u*11),
                verticalAlignment=Alignment.CenterVertically) {
                ButtonIcon(Icons.Outlined.Search,"Submit search",submit)
                BasicTextField(query,change,Modifier.weight(1f).semantics{contentDescription=hint}
                    .onPreviewKeyEvent { event ->
                        // Submit hardware Enter on release so the same key cannot
                        // activate the first button on the newly opened page.
                        val key = event.nativeKeyEvent
                        when (key.keyCode) {
                            android.view.KeyEvent.KEYCODE_ENTER, android.view.KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                                if (key.action == android.view.KeyEvent.ACTION_UP && !key.isCanceled) submit()
                                true
                            }
                            else -> false
                        }
                    },singleLine=true,
                    textStyle=TextStyle(color=ink,fontFamily=BodyFontFamily,fontSize=size(19)),
                    keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),keyboardActions=KeyboardActions(onSearch={submit()}),
                    cursorBrush=SolidColor(green),decorationBox={ field -> Box {
                        if(query.isEmpty()) Label(hint,18,color=green.copy(alpha=.74f))
                        field()
                    }})
                if(query.isNotEmpty()) ButtonIcon(Icons.Outlined.Close,"Clear"){change("")}
                if(!result || query.isEmpty()) ButtonIcon(tools,toolLabel,tool)
            }
        }
    }
}

@Composable internal fun Sprig(modifier:Modifier, night:Boolean) {
    if(night) {
        val atlas=artSheet(R.drawable.night_home)
        Canvas(modifier) {
            drawImage(atlas, srcOffset=IntOffset(252,829),srcSize=IntSize(34,34),
                dstSize=IntSize(size.width.toInt(),size.height.toInt()),blendMode=BlendMode.Lighten)
        }
    }
    else Art(artSheet(R.drawable.folio_search),30,461,29,39,modifier)
}

@Composable internal fun FolioPage(vm:LexiconViewModel, source:Int, body:@Composable Folio.()->Unit) {
    val s by vm.uiState.collectAsStateWithLifecycle()
    val sheet=artSheet(source)
    val density=LocalDensity.current.density
    CompositionLocalProvider(LocalDensity provides Density(density,1f)) {
        BoxWithConstraints(Modifier.fillMaxSize().background(if(s.isDark) DarkDeep else Color(0xFFFDEDD6))
            .imePadding()) {
            val f=Folio(vm,s,maxWidth/709f,sheet,source)
            val scroll = rememberScrollState()
            val sky = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            if (!s.isDark && sky > 0.dp && (source != R.drawable.folio_daily || s.detailWord.id == "serendipity")) {
                // Keep the treetops under the system inset. Mask the reference
                // clock and battery so Android supplies the only status icons.
                Art(sheet, 0, 0, sheet.width, 52, Modifier.fillMaxWidth().height(sky)
                    .graphicsLayer { alpha = (1f - scroll.value / sky.toPx()).coerceIn(0f, 1f) }
                    .drawWithContent {
                        drawContent()
                        drawRect(Brush.horizontalGradient(
                            .15f to f.paper, .34f to Color.Transparent,
                            .74f to Color.Transparent, .81f to f.paper
                        ))
                    })
            }
            Column(Modifier.fillMaxSize().then(
                    if (s.isDark) Modifier.nightScroll(scroll, sky)
                    else Modifier.statusBarsPadding().verticalScroll(scroll)
                )) {
                f.body()
                f.Gap(14)
            }
        }
    }
}

@Composable internal fun Sheet(title:String, dismiss:()->Unit, body:@Composable ColumnScope.()->Unit) {
    Dialog(onDismissRequest=dismiss) {
        Surface(shape=RoundedCornerShape(23.dp),color=MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().heightIn(max=520.dp).verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text(title,Modifier.weight(1f),fontFamily=LongFontFamily,fontSize=20.sp)
                    IconButton(onClick=dismiss){Icon(Icons.Outlined.Close,"Close")}
                }
                body()
            }
        }
    }
}

@Composable internal fun Option(text:String, click:()->Unit) {
    Text(text,Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick=click).padding(12.dp),
        fontFamily=BodyFontFamily,fontSize=15.sp)
}

@Composable internal fun VoicePanel(vm:LexiconViewModel, dismiss:()->Unit) {
    Sheet("Voice search",dismiss) {
        VoiceSearchForm(vm,MaterialTheme.colorScheme.onSurface,MaterialTheme.colorScheme.primary) { text ->
            dismiss()
            vm.setDiscoveryDraft(text)
            if(vm.uiState.value.route!=ScreenRoute.SEARCH_DISCOVERY) vm.openSearch()
        }
    }
}

@Composable fun DictionaryHomeScreen(viewModel:LexiconViewModel) = Lookup(viewModel,false)
@Composable fun SearchDiscoveryScreen(viewModel:LexiconViewModel) = Lookup(viewModel,true)

@Composable private fun Lookup(vm:LexiconViewModel, discovery:Boolean) =
    FolioPage(vm,if(discovery) R.drawable.folio_search else R.drawable.folio_dictionary) {
        val q=if(discovery) s.discoveryDraft else s.browse.dictionaryDraft
        val focus=LocalFocusManager.current
        var filter by rememberSaveable { mutableStateOf("") }
        var voice by remember {mutableStateOf(false)}
        if(voice) VoicePanel(vm){voice=false}
        LaunchedEffect(discovery) { if(!discovery) vm.setSearchScopeTab("All") }
        fun submit(text:String) {
            focus.clearFocus()
            if(text.isNotBlank()) vm.submitSearch(text)
        }
        Header(if(discovery) "Search" else "Dictionary",if(discovery) "Find any word, explore its meaning, and discover more." else "Look up any word, anytime.",
            q,"Search for a word...",{if(discovery) vm.setDiscoveryDraft(it) else vm.updateBrowse { b-> b.copy(dictionaryDraft=it) }},
            {submit(q)},if(discovery) Icons.Outlined.Mic else Icons.Outlined.Tune,if(discovery) "Voice search" else "Search filters") {
            if(discovery) voice=true else filter="filters"
        }
        if(filter.isNotEmpty()) Sheet(if(filter=="filters") "Search filters" else "Choose "+filter,{filter=""}) {
            if(filter=="filters") {
                listOf("language","pos","difficulty","sort").forEachIndexed { i,k ->
                    Option(listOf("Language","Part of Speech","Difficulty","Sort by")[i]+" · "+listOf(s.filterLanguage,s.filterPos,s.filterDifficulty,s.filterSort)[i]) {filter=k}
                }
            } else {
                var find by remember(filter) { mutableStateOf("") }
                val options=vm.searchFilterOptions(filter)
                if(options.size>10) OutlinedTextField(find,{find=it},label={Text("Find an option")})
                options.filter { it.contains(find,true) }.take(100).forEach { v ->
                    Option(v) {vm.selectSearchFilter(filter,v);filter=""}
                }
            }
        }
        Column(Modifier.padding(horizontal=u*31)) {
            if(discovery) {
                Gap(9)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(u*11)) {
                    listOf("All","Words","Meanings","Examples","Idioms").forEachIndexed { i,t ->
                        Chip(t,s.searchScopeTab==t,listOf(null,Icons.AutoMirrored.Outlined.MenuBook,Icons.AutoMirrored.Outlined.List,Icons.Outlined.FormatQuote,Icons.Outlined.StarOutline)[i]) {vm.setSearchScopeTab(t)}
                    }
                }
                Gap(20)
            } else if(q.isBlank()) {
                Heading("Popular Searches",if(s.popularSearches.isEmpty()) "Restore" else "Clear All") {
                    if(s.popularSearches.isEmpty()) vm.restorePopularSearches() else vm.clearPopularSearches()
                }
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(u*10)) {
                    s.popularSearches.forEach { term -> Chip(term){submit(term)} }
                }
                Gap(21)
                if(!night) Art(sheet,32,504,647,176,Modifier.fillMaxWidth().height(u*176))
                else NightQuote("Words are doors to new worlds.")
                Gap(13)
            }
            if(q.isNotBlank()) {
                Heading("Search results")
                Matches(q){submit(it)}
            } else {
                val hasHistory=s.recentSearches.isNotEmpty()
                val terms=if(hasHistory) s.recentSearches else listOf("serendipity","tranquility","eloquence","nostalgia","wanderlust")
                Heading(if(!hasHistory) "Suggested Words" else if(discovery) "Recent Searches" else "Recently Searched",
                    if(discovery && hasHistory) "Clear All" else if(!discovery) "View all" else "") {
                    if(discovery) vm.clearRecentSearches() else if(hasHistory) vm.openChild(ChildPage(ChildKind.HISTORY)) else vm.openSearch()
                }
                RowList(terms.take(if(discovery) 5 else 3),discovery){submit(it)}
            }
            Gap(22)
            if(discovery) {
                Heading("Search Filters")
                val keys=listOf("language","pos","difficulty","sort")
                val values=listOf(s.filterLanguage,s.filterPos,s.filterDifficulty,s.filterSort)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(u*12)) {
                    keys.forEachIndexed { i,k ->
                        Column(Modifier.weight(1f).frame(22).clickable{filter=k}.padding(vertical=u*13),
                            horizontalAlignment=Alignment.CenterHorizontally) {
                            Symbol(listOf(Icons.Outlined.Language,Icons.AutoMirrored.Outlined.MenuBook,Icons.Outlined.BarChart,Icons.Outlined.StarOutline)[i],null)
                            Gap(5)
                            Label(listOf("Language","Part of Speech","Difficulty","Sort By")[i],15)
                            Label(values[i]+" ⌄",14,color=green)
                        }
                    }
                }
                Gap(27)
                if(!night) Art(sheet,31,1131,649,196,Modifier.fillMaxWidth().height(u*196))
                else NightQuote("A word is a doorway to a bigger world.")
            } else {
                Section {
                    Label("Quick Access",21,true,green)
                    Label("Jump to useful tools and features.",15)
                    Row(horizontalArrangement=Arrangement.spacedBy(u*10)) {
                        listOf("Word of\nthe Day","Favourite\nWords","Bookmarks","History").forEachIndexed { i,t ->
                            Column(Modifier.weight(1f).frame(19).clickable {
                                when(i) {
                                    0 -> vm.navigate(ScreenRoute.WORD_OF_THE_DAY)
                                    1,2 -> vm.openChild(ChildPage(ChildKind.COLLECTION,if(i==1) "Favorites" else "Bookmarks"))
                                    else -> vm.openChild(ChildPage(ChildKind.HISTORY))
                                }
                            }.height(u*92),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                                Symbol(listOf(Icons.AutoMirrored.Outlined.MenuBook,Icons.Outlined.StarOutline,Icons.Outlined.BookmarkBorder,Icons.Outlined.History)[i],null)
                                Gap(6); Label(t,15)
                            }
                        }
                    }
                }
                Gap(14)
                if(!night) Art(sheet,33,1247,645,114,Modifier.fillMaxWidth().height(u*114).featherWatercolor(top=.035f,bottom=.14f)) else Nocturne(Moon.Fields,Modifier.fillMaxWidth().height(u*114))
            }
        }
    }

@Composable private fun Folio.NightQuote(text:String) {
    Box(Modifier.fillMaxWidth().frame().heightIn(min=u*172),contentAlignment=Alignment.CenterStart) {
        NightInset(nightBanner,Modifier.matchParentSize())
        Label(text,22,true,ink,Modifier.fillMaxWidth(.5f).padding(u*26),true)
    }
}

@Composable private fun Folio.RowList(terms:List<String>,joined:Boolean,open:(String)->Unit) {
    Column(if(joined) Modifier.frame() else Modifier,verticalArrangement=Arrangement.spacedBy(if(joined) 0.dp else u*7)) {
        terms.forEachIndexed { i,t ->
            val entry=LexiconData.dictionary.firstOrNull {it.word.equals(t,true)}
            Row(Modifier.fillMaxWidth().then(if(joined) Modifier else Modifier.frame()).clickable {open(t)}
                .heightIn(min=u*79).padding(horizontal=u*30,vertical=u*8),verticalAlignment=Alignment.CenterVertically) {
                Symbol(Icons.Outlined.History,null,31)
                Column(Modifier.weight(1f).padding(horizontal=u*38)) {
                    Label(t,21,true)
                    if(entry!=null) Label(entry.partOfSpeechLabel.lowercase()+"  ·  "+entry.phonetic,16,color=green,italic=true)
                }
                Symbol(Icons.Outlined.ChevronRight,null)
            }
            if(joined && i<terms.lastIndex) HorizontalDivider(Modifier.padding(horizontal=u*20),u,line)
        }
    }
}

@Composable private fun Folio.Matches(q:String,open:(String)->Unit) {
    if(s.searchScopeTab=="Idioms") {
        val idioms=LexiconData.idiomsAndPhrases.filter { it.phrase.contains(q,true)||it.meaning.contains(q,true) }
        if(idioms.isEmpty()) Label("No matching idioms.",18)
        idioms.forEach { phrase -> Option(phrase.phrase){vm.openChild(ChildPage(ChildKind.IDIOM,phrase.id))} }
    } else {
        val hits=remember(q,s.searchScopeTab,s.filterLanguage,s.filterPos,s.filterDifficulty,s.filterSort,s.catalogInfo) {vm.searchWords(q,8)}
        if(hits.isEmpty()) Label("No matches. Try another word or change your filters.",18)
        hits.forEach { word ->
            Row(Modifier.fillMaxWidth().clickable {open(word.word)}.padding(vertical=u*14),verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Label(word.word,23,true)
                    Label(word.definitions.firstOrNull().orEmpty(),16)
                }
                Symbol(Icons.Outlined.ChevronRight,null)
            }
            HorizontalDivider(thickness=u,color=line)
        }
    }
}

@Composable fun StudyListsScreen(viewModel:LexiconViewModel) = FolioPage(viewModel,R.drawable.folio_study) {
    val query=s.browse.studyQuery
    val filter=s.browse.studyFilter
    val lists=s.studyLists.filter { it.title.contains(query,true) && when(filter) {
        "In progress" -> it.completedWords in 1 until it.totalWords
        "Completed" -> it.totalWords>0 && it.completedWords>=it.totalWords
        else -> true
    }}
    var panel by rememberSaveable {mutableStateOf("")}
    val total=s.studyLists.sumOf{it.totalWords}
    val completed=s.studyLists.sumOf{it.completedWords}
    val progress=if(total==0) 0 else completed*100/total
    val focus=LocalFocusManager.current
    LaunchedEffect(vm) { while(true){vm.refreshStudyDay();kotlinx.coroutines.delay(60000)} }
    Header("Study List","Learn, practice and grow one word at a time.",query,"Search your study lists...",
        {vm.updateBrowse { b->b.copy(studyQuery=it) }},{focus.clearFocus()},Icons.Outlined.Tune,"Filter lists"){panel="Filter"}
    if(panel=="Filter") Sheet("Study lists",{panel=""}) {
        listOf("All lists","In progress","Completed").forEach { name ->
            Option(name){vm.updateBrowse {it.copy(studyFilter=name)};panel=""}
        }
        Option("Create study list"){panel="";vm.openChild(ChildPage(ChildKind.NEW_STUDY_LIST))}
    } else if(panel=="Today") Sheet("Today’s Study",{panel=""}) {
        Text("${s.todayStudiedWords} of ${s.todayGoalWords} words · ${s.dayStreak} day streak")
        Option("Flashcards & Review"){panel="";vm.openChild(ChildPage(ChildKind.PRACTICE))}
        listOf("Learning goals","Learning progress","Personal study plan").forEachIndexed { i,label ->
            Option(label){panel="";vm.openChild(ChildPage(ChildKind.STUDY_LIST,index=i+1))}
        }
    } else s.studyLists.firstOrNull {it.id==panel}?.let { list ->
        Sheet(list.title,{panel=""}) {
            Option("Study list details"){panel="";vm.openChild(ChildPage(ChildKind.STUDY_LIST,list.id))}
            Option("Edit list"){panel="";vm.openChild(ChildPage(ChildKind.EDIT_STUDY_LIST,list.id))}
            Option("Review words"){panel="";vm.openChild(ChildPage(ChildKind.PRACTICE,list.id,1))}
        }
    }
    Column(Modifier.padding(horizontal=u*31)) {
        Gap(9)
        Row(horizontalArrangement=Arrangement.spacedBy(u*10)) {
            val counts=listOf(s.studyLists.count {it.completedWords<it.totalWords}.toString(),total.toString(),"$progress%",s.dayStreak.toString())
            listOf("Active Lists","Total Words","Overall Progress","Day Streak").forEachIndexed { i,name ->
                Column(Modifier.weight(1f).height(u*120).frame().clickable{panel="Today"},
                    verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally) {
                    Symbol(listOf(Icons.AutoMirrored.Outlined.MenuBook,Icons.Outlined.CheckCircleOutline,Icons.Outlined.BarChart,Icons.Outlined.StarOutline)[i],null,32)
                    Gap(6);Label(counts[i],21);Gap(4);Label(name,14,color=green)
                }
            }
        }
        Gap(14)
        Box(Modifier.fillMaxWidth().height(u*226).frame().clickable{panel="Today"}) {
            if(!night) Art(sheet,427,568,252,173,Modifier.align(Alignment.BottomEnd).size(u*252,u*173).featherWatercolor(top=.14f,bottom=.05f,left=.14f))
            else Nocturne(Moon.Books,Modifier.align(Alignment.BottomEnd).size(u*245,u*165))
            Column(Modifier.padding(horizontal=u*16,vertical=u*7)) {
                Heading("Today’s Study","View details"){panel="Today"}
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Box(Modifier.width(u*155).height(u*140),contentAlignment=Alignment.Center) {
                        CircularProgressIndicator(progress={s.todayStudiedWords.toFloat().div(s.todayGoalWords.coerceAtLeast(1)).coerceIn(0f,1f)},
                            modifier=Modifier.size(u*128),color=green,trackColor=line,strokeWidth=u*10,strokeCap=StrokeCap.Round)
                        Column(horizontalAlignment=Alignment.CenterHorizontally) {
                            Label("${s.todayStudiedWords}/${s.todayGoalWords}",26); Label("words",15)
                        }
                    }
                    Spacer(Modifier.padding(horizontal=u*19).width(u).height(u*120).background(line))
                    Column(Modifier.width(u*193),horizontalAlignment=Alignment.CenterHorizontally) {
                        Label(if(s.todayStudiedWords>=s.todayGoalWords) "Goal reached!" else "Keep going!",22,true)
                        Gap(14);Label("“Small steps lead to big progress.”",17,true,green)
                    }
                }
            }
        }
        Gap(10)
        Heading("Your Study Lists",if(s.browse.studyShowAll) "Show less" else "View all"){vm.updateBrowse {it.copy(studyShowAll=!it.studyShowAll)}}
        Gap(6)
        lists.take(if(s.browse.studyShowAll) Int.MAX_VALUE else 4).forEach { list ->
            val index=s.studyLists.indexOf(list)%4
            Row(Modifier.fillMaxWidth().heightIn(min=u*86).frame().clickable {vm.openChild(ChildPage(ChildKind.STUDY_LIST,list.id))}
                .padding(u*5),verticalAlignment=Alignment.CenterVertically) {
                val thumb=Modifier.size(u*110,u*76).clip(RoundedCornerShape(u*15))
                if(!night) Art(sheet,39,listOf(830,930,1030,1129)[index],109,76,thumb)
                else Nocturne(listOf(Moon.Lavender,Moon.Cottage,Moon.Books,Moon.Leaf)[index],thumb)
                Column(Modifier.weight(1f).padding(horizontal=u*17)) {
                    Label(list.title,20,true)
                    Gap(5);Label("${list.totalWords} words · ${list.percentComplete}% complete",14,color=green)
                }
                Box(Modifier.width(u*161).height(u*8).clip(CircleShape).background(line)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth((list.percentComplete/100f).coerceIn(0f,1f)).background(green))
                }
                Spacer(Modifier.width(u*16))
                ButtonIcon(Icons.Outlined.PlayCircle,"Study "+list.title){vm.openChild(ChildPage(ChildKind.PRACTICE,list.id,if(list.completedWords>=list.totalWords) 1 else 0))}
                ButtonIcon(Icons.Outlined.MoreVert,"Options for "+list.title){panel=list.id}
            }
            Gap(9)
        }
        if(lists.isEmpty()) Label("No study lists match.",18)
        if(!night) Art(sheet,31,1223,651,152,Modifier.fillMaxWidth().height(u*152))
        else NightQuote("Knowledge is a journey, not a destination.")
        if(s.browse.studyShowAll || lists.isEmpty()) Option("Create study list"){vm.openChild(ChildPage(ChildKind.NEW_STUDY_LIST))}
    }
}

@Composable fun SearchResultsScreen(viewModel:LexiconViewModel)=FolioPage(viewModel,R.drawable.folio_result) {
    var q by rememberSaveable(s.searchQuery){mutableStateOf(s.searchQuery)}
    val hits=remember(q,s.searchScopeTab,s.filterLanguage,s.filterPos,s.filterDifficulty,s.filterSort,s.catalogInfo){vm.searchWords(q,8)}
    val focus=LocalFocusManager.current
    var voice by remember {mutableStateOf(false)}
    if(voice) VoicePanel(vm){voice=false}
    Header("Dictionary Search","Look up any word and explore its full meaning.",q,"Search for a word...",{q=it},
        {focus.clearFocus();vm.submitSearch(q)},Icons.Outlined.Mic,"Voice search"){voice=true}
    Column(Modifier.padding(horizontal=u*30)) {
        Gap(14)
        if(q.isBlank()) {
            Heading("Search history","View all"){vm.openChild(ChildPage(ChildKind.HISTORY))}
            RowList(s.recentSearches,true){vm.submitSearch(it)}
        } else if(s.searchScopeTab=="Idioms" || hits.isEmpty()) {
            Matches(q){vm.submitSearch(it)}
            Option("Change search filters"){vm.setDiscoveryDraft(q);vm.openSearch()}
        } else {
            val w=hits.first()
            val saved=w.id in s.favoriteWordIds
            var expanded by remember(q){mutableStateOf("")}
            if(expanded.isNotBlank()) Sheet(expanded,{expanded=""}) {
                w.sectionItems(expanded).forEach { item ->
                    if(expanded=="Etymology") Text(item) else Option(item){expanded="";vm.submitSearch(item,true)}
                }
            }
            Column(Modifier.fillMaxWidth().frame(30).padding(horizontal=u*27,vertical=u*17)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Label(w.word.lowercase(),39,true,ink,Modifier.weight(1f).clickable {vm.openWord(w)})
                    Label(w.partOfSpeechLabel.lowercase(),18,color=green,mod=Modifier.frame(26,wash).padding(horizontal=u*17,vertical=u*7),italic=true)
                }
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Label(w.phonetic,20)
                    ButtonIcon(Icons.AutoMirrored.Outlined.VolumeUp,"Pronounce"){vm.pronounce(w.word,w.language)}
                }
                HorizontalDivider(thickness=u,color=line)
                Gap(13)
                Label(w.definitions.firstOrNull().orEmpty(),25,true,ink,Modifier.clickable {vm.openWord(w)})
                Gap(17)
                w.examples.firstOrNull()?.let { example ->
                    Row(Modifier.fillMaxWidth().frame(21,wash).padding(u*18)) {
                        Symbol(Icons.Outlined.FormatQuote,null,30)
                        Label("“$example”",21,true,ink,Modifier.padding(start=u*20),true)
                    }
                }
                Gap(12)
                listOf("Synonyms","Antonyms","Etymology","Related Words").forEach { title ->
                    val values=w.sectionItems(title)
                    if(values.isNotEmpty()) Row(Modifier.fillMaxWidth().heightIn(min=u*82).clickable{expanded=title}.padding(vertical=u*10),
                        verticalAlignment=Alignment.CenterVertically) {
                        Sprig(Modifier.size(u*30,u*39),night)
                        Column(Modifier.weight(1f).padding(horizontal=u*16)) {
                            Label(title,22,true)
                            if(title=="Related Words") Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(u*8)) {
                                values.forEach { term -> Chip(term){vm.submitSearch(term,true)} }
                            } else Label(values.take(3).joinToString(", "),18,true)
                        }
                        Symbol(Icons.Outlined.ChevronRight,null)
                    }
                }
                Gap(10)
                Row(Modifier.fillMaxWidth().frame(33).clickable{vm.toggleFavorite(w.id)}.padding(vertical=u*12),
                    horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically) {
                    Symbol(if(saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,null)
                    Label(if(saved) "  Remove from Favorites" else "  Add to Favorites",17)
                }
            }
            Gap(12)
            if(!night) Art(sheet,30,1197,650,160,Modifier.fillMaxWidth().height(u*160))
            else NightQuote("Discover the beauty in every word.")
            if(hits.size>1) {
                Heading("Other matches")
                hits.drop(1).forEach { match -> Option(match.word+" · "+match.language){vm.openWord(match)} }
            }
            Option("Full word details"){vm.openWord(w)}
        }
    }
}

@Composable fun WordOfTheDayScreen(viewModel:LexiconViewModel) = WordPage(viewModel,true)
@Composable fun WordDetailProfileScreen(viewModel:LexiconViewModel) = WordPage(viewModel,false)

@Composable private fun WordPage(vm:LexiconViewModel,daily:Boolean)=FolioPage(vm,R.drawable.folio_daily) {
    val w=s.detailWord
    val saved=w.id in s.savedWordIds
    val context=LocalContext.current
    val facts = listOf(
        Triple("Language", w.language.substringBefore(" ("), Icons.AutoMirrored.Outlined.MenuBook),
        Triple("Origin", w.originPeriod, Icons.Outlined.Language),
        Triple("Frequency", w.frequency, Icons.Outlined.StarOutline),
        Triple("Level", w.level, Icons.Outlined.Spa),
    ).filter { it.second.isNotBlank() }
    val reference=w.id=="serendipity" && !night
    val share={
        val intent=Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,w.word+" — "+w.definitions.joinToString("\n"))
        context.startActivity(Intent.createChooser(intent,"Share word"))
    }
    Box(Modifier.fillMaxWidth()) {
        if(reference) {
            Picture(52,494,Modifier.semantics {contentDescription="Word of the Day. ${w.word}, ${w.phonetic}. ${w.partOfSpeechLabel}. ${w.definitions.first()}. ${w.language}, ${w.originPeriod}, ${w.frequency}, ${w.level}"})
            Box(Modifier.offset(u*283,u*124).size(u*78,u*85).semantics{contentDescription="Pronounce"}.clickable{vm.pronounce(w.word,w.language)})
        } else {
            Column {
                Box(Modifier.fillMaxWidth()) {
                    if(night) Moonrise(Modifier.fillMaxWidth().height(u*389), wideTitle=true) else WatercolorScene(folioPainter("bridge",false),Modifier.align(Alignment.TopEnd)
                        .padding(top=u*62).size(u*355,u*327))
                    Column(Modifier.padding(start=u*35,top=u*77).width(u*331)) {
                        Label(if(daily) "Word of the Day" else if(facts.size == 1) "${facts.single().second} dictionary" else "Dictionary",19,true,green)
                        Gap(17)
                        Label(w.word,if(w.word.length>11) 32 else 42,true,green)
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            Label(w.phonetic,20,true,green,Modifier.weight(1f),true)
                            ButtonIcon(Icons.AutoMirrored.Outlined.VolumeUp,"Pronounce"){vm.pronounce(w.word,w.language)}
                        }
                        Label(w.partOfSpeechLabel,18,color=green,mod=Modifier.frame(25,wash).padding(horizontal=u*15,vertical=u*6))
                        Gap(15)
                        Label(w.definitions.firstOrNull().orEmpty(),22,true)
                        Gap(20)
                    }
                }
                if (facts.size > 1) Row(Modifier.padding(horizontal=u*30),horizontalArrangement=Arrangement.spacedBy(u*10)) {
                    facts.forEach { (name, value, icon) ->
                        Column(Modifier.weight(1f).frame().heightIn(min=u*110).padding(u*8),horizontalAlignment=Alignment.CenterHorizontally) {
                            Symbol(icon,null)
                            Label(name,16)
                            Label(value,15,color=green)
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal=u*20,vertical=u*2)) {
            if(reference) {
                Box(Modifier.size(u*65).semantics{contentDescription="Back"}.clickable {vm.navigateBack()})
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(u*57,u*62).semantics{contentDescription=if(saved) "Remove bookmark" else "Bookmark"}.clickable {vm.toggleSave(w.id)},contentAlignment=Alignment.Center) {
                    if(saved) Box(Modifier.offset(x=u*6).size(u*39).background(Color(0xFFFAF2E4),CircleShape),contentAlignment=Alignment.Center) {
                        Symbol(Icons.Filled.Bookmark,null,37)
                    }
                }
                Box(Modifier.size(u*54,u*62).semantics{contentDescription="Share"}.clickable(onClick=share))
            } else {
                ButtonIcon(Icons.AutoMirrored.Outlined.ArrowBack,"Back"){vm.navigateBack()}
                Spacer(Modifier.weight(1f))
                ButtonIcon(if(saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,"Bookmark"){vm.toggleSave(w.id)}
                ButtonIcon(Icons.Outlined.Share,"Share",share)
            }
        }
    }
    Column(Modifier.padding(horizontal=u*31),verticalArrangement=Arrangement.spacedBy(u*8)) {
        if (w.definitions.size > 1) Section(inset=14) {
            SectionTitle("Meanings")
            val meanings=w.definitions.drop(1)
            meanings.forEachIndexed { i,value ->
                Row(Modifier.clickable {vm.openChild(ChildPage(ChildKind.WORD_SECTION,"Meanings"),w)}) {
                    Label((i+1).toString(),16,color=green,mod=Modifier.frame(22,wash).padding(horizontal=u*13,vertical=u*5))
                    Column(Modifier.padding(start=u*18)) {
                        Label(value,19,true)
                        w.examples.getOrNull(i)?.let { Label("“$it”",16,color=green) }
                    }
                }
            }
        }
        listOf("Synonyms","Antonyms").forEach { title ->
            val terms=w.sectionItems(title)
            if(terms.isNotEmpty()) Section(inset=9) {
                SectionTitle(title)
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(u*12)) {
                    terms.forEach { term -> Chip(term){vm.submitSearch(term,true)} }
                }
            }
        }
        Row(horizontalArrangement=Arrangement.spacedBy(u*13)) {
            if(reference) {
                Art(sheet,31,999,345,216,Modifier.weight(1.19f).height(u*216).semantics{contentDescription="Etymology. "+w.etymology}
                    .clickable {vm.openChild(ChildPage(ChildKind.WORD_SECTION,"Etymology"),w)})
                Art(sheet,389,999,289,223,Modifier.weight(1f).height(u*223).semantics{contentDescription="Usage Examples. "+w.examples.joinToString()}
                    .clickable {vm.openChild(ChildPage(ChildKind.WORD_SECTION,"Usage Examples"),w)})
            } else {
                if(w.etymology.isNotBlank()) Section(Modifier.weight(1f)){SectionTitle("Etymology"); Label(w.etymology,17,true)}
                if(w.examples.isNotEmpty()) Section(Modifier.weight(1f)){SectionTitle("Usage Examples");w.examples.take(2).forEach { Label(it,17,true,italic=true) }}
            }
        }
        if(reference) Art(sheet,31,1238,648,159,Modifier.fillMaxWidth().height(u*159).semantics{contentDescription=w.didYouKnow})
        else if(w.didYouKnow.isNotBlank()) Section {
            SectionTitle("Did You Know?")
            Label(w.didYouKnow,17)
            if(night && w.id=="serendipity") Nocturne(Moon.Coast,Modifier.fillMaxWidth().aspectRatio(6f))
        }
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(u*12)) {
            Chip("Add to study"){vm.openChild(ChildPage(ChildKind.ADD_TO_STUDY),w)}
            Chip("Translations"){vm.openWordExpanded(w)}
            Chip("Word tools"){vm.openChild(ChildPage(ChildKind.WORD_ACTIONS),w)}
            Chip("Sources"){vm.openChild(ChildPage(ChildKind.SOURCES),w)}
        }
    }
}

@Composable private fun Folio.SectionTitle(title:String) {
    Row(verticalAlignment=Alignment.CenterVertically) {
        Sprig(Modifier.size(u*25,u*30),night)
        Label(title,20,true,ink,Modifier.padding(start=u*12))
    }
}
