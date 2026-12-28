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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.res.painterResource
import com.lexicon.R
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.foundation.text.selection.SelectionContainer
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
import com.lexicon.ui.theme.*
import com.lexicon.data.*
import com.lexicon.ui.components.VoiceSearchForm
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
internal fun folioPainter(subject: String, night: Boolean): Painter {
    val scene = when(subject) {
        "avatar", "crest" -> Moon.Leaf
        "article_1" -> Moon.Library
        "article_2" -> Moon.Willow
        "article_3" -> Moon.Robin
        else -> nightSubject(subject)
    }
    return if (night) scene.painter() else daylightSubject(scene)
}

internal enum class PageArt {
    Dictionary, Search, Result, Study, Daily, Collection, Editor, History, Profile, More, Access,
    Input, Privacy, Help, Appearance, Settings, Flashcards, ListDetail, Progress, Planner, Week,
    Shelf, Garden, Reader, Packs, Explorer, Italiano, Phrases, Roots
}

internal class Folio(val vm: LexiconViewModel, val s: LexiconUiState, val u: Dp, val sourceId:PageArt) {
    val night = s.isDark
    val paper = if(night) DarkDeep else Color(0xFFFDEDD6)
    val ink = if(s.highContrast) (if(night) Color.White else Color.Black) else if(night) DarkForeground else Color(0xFF1D343A)
    val green = if(s.highContrast) (if(night) DarkHighlight else Color(0xFF182604)) else if(night) DarkAccent else Color(0xFF505C38)
    val line = if(s.highContrast) (if(night) DarkMutedForeground else Color(0xFF797159)) else if(night) s.nightPaper.detail.copy(.24f) else Color(0xFFDDBE90)
    val surface = if(night) s.nightPaper.base else Color(0xFFFFF4E2)
    val wash = if(night) s.nightPaper.top else Color(0xFFF1E5CA)
    val onFill = if(night) DarkForeground else Color.White
    fun fill(day:Color) = if(night) DarkSelected else day
    fun size(n:Int) = (u.value*n).coerceAtLeast(if (night) 13f else 12f).sp
    fun Modifier.frame(radius:Int=25, bg:Color=if (night) surface else surface.copy(alpha=.48f)) : Modifier {
        val shape = RoundedCornerShape(u * radius)
        val clipped = clip(shape)
        return when {
            night && bg == surface -> clipped.nightPanel(s.nightPaper, shape, s.highContrast)
            night && bg == DarkSelected -> clipped
                .background(Brush.verticalGradient(listOf(DarkSelected, DarkSecondary)))
                .border(1.dp, if (s.highContrast) DarkForeground else DarkAccent, shape)
            else -> clipped.background(bg).border(u, line, shape)
        }
    }
    @Composable fun Label(value:String, n:Int=18, serif:Boolean=false, color:Color=ink, mod:Modifier=Modifier, italic:Boolean=false) {
        val typeSize = size(n)
        Text(value,mod,color,fontSize=typeSize,fontFamily=if(serif) LongFontFamily else BodyFontFamily,
            fontStyle=if(italic) FontStyle.Italic else FontStyle.Normal,
            lineHeight = if (night) typeSize * 1.36f else size(n+n/3))
    }
    @Composable fun Gap(n:Int) = Spacer(Modifier.height(u*n))
    @Composable fun Symbol(icon:ImageVector, label:String?, n:Int=26, mod:Modifier=Modifier) =
        Icon(icon,label,mod.size(maxOf(u*n,18.dp)),tint=green)
    @Composable fun ButtonIcon(icon:ImageVector, label:String, click:()->Unit) {
        Box(Modifier.size(if(s.largeTargets) 56.dp else 48.dp).clip(CircleShape).clickable(role=Role.Button,onClick=click),contentAlignment=Alignment.Center) {
            Symbol(icon,label,30)
        }
    }
    @Composable fun Heading(title:String, link:String="", action:()->Unit={}) {
        Row(Modifier.fillMaxWidth().heightIn(min=if (night) 48.dp else 42.dp),verticalAlignment=Alignment.CenterVertically) {
            Sprig(Modifier.size(18.dp,24.dp),night)
            Label(title,if (night) 38 else 34,true,ink,Modifier.padding(start=u*12).weight(1f))
            if(link.isNotEmpty()) Row(Modifier.widthIn(max=u*285).heightIn(min=48.dp).clickable(role=Role.Button,onClick=action).padding(vertical=u*12),verticalAlignment=Alignment.CenterVertically) {
                Label(link,16,color=green,mod=Modifier.weight(1f,fill=false))
                Spacer(Modifier.width(u*10))
                Symbol(if(link=="Clear All") Icons.Outlined.DeleteOutline else Icons.AutoMirrored.Outlined.ArrowForward,null,21)
            }
        }
    }
    @Composable fun Chip(value:String, active:Boolean=false, icon:ImageVector?=null, click:()->Unit) {
        Box(Modifier.sizeIn(minWidth=48.dp,minHeight=48.dp).semantics { selected = active }.clickable(role=Role.Button,onClick=click),
            contentAlignment=Alignment.Center) {
        Row(Modifier.frame(36,if(active) fill(Color(0xFF626C43)) else surface)
            .padding(horizontal=u*17,vertical=u*11),verticalAlignment=Alignment.CenterVertically) {
            if(icon!=null) Icon(icon,null,Modifier.padding(end=u*9).size(u*22),tint=if(active) onFill else green)
            Label(value,16,color=if(active) onFill else ink)
        }
        }
    }
    @Composable fun Section(mod: Modifier=Modifier, inset:Int=18, content:@Composable ColumnScope.()->Unit) {
        val sheet = if (night && sourceId == PageArt.Daily) Modifier.padding(bottom = 4.dp)
            else Modifier.frame().padding(horizontal = u * 18, vertical = u * inset)
        Column(mod.fillMaxWidth().then(sheet), verticalArrangement = Arrangement.spacedBy(u*10), content = content)
    }
    @Composable fun Header(title:String, subtitle:String, query:String, hint:String, change:(String)->Unit,
                           submit:()->Unit, tools:ImageVector, toolLabel:String, tool:()->Unit) {
        val result=s.route==ScreenRoute.SEARCH_RESULTS
        val history=s.route!=ScreenRoute.SEARCH_DISCOVERY
        fun openHistory() = vm.openChild(ChildPage(ChildKind.HISTORY,index=if(s.route==ScreenRoute.STUDY_LISTS) 1 else 0))
        Column(Modifier.fillMaxWidth()) {
            PageHeading(title,subtitle,back=result) {
                if(history) ButtonIcon(Icons.Outlined.History,"History"){openHistory()}
            }
            LookupField(query, hint, change, submit) {
                if (!result || query.isEmpty()) ButtonIcon(tools, toolLabel, tool)
            }
        }
    }

    @Composable fun LookupField(
        query: String, hint: String, change: (String) -> Unit, submit: () -> Unit,
        trailing: @Composable () -> Unit
    ) {
        val focusRequester = remember { androidx.compose.ui.focus.FocusRequester() }
        Row(Modifier.padding(horizontal=u*30).fillMaxWidth().heightIn(min=50.dp)
            .then(if (sourceId == PageArt.Dictionary && night) Modifier else Modifier.shadow(4.dp, CircleShape)).then(if (night) Modifier.nightSearch(CircleShape,s.highContrast)
                else Modifier.background(surface,CircleShape)).padding(horizontal=3.dp),verticalAlignment=Alignment.CenterVertically) {
            ButtonIcon(Icons.Outlined.Search,"Submit search") { if (query.isBlank()) focusRequester.requestFocus() else submit() }
            BasicTextField(query,change,Modifier.weight(1f).heightIn(min = 48.dp).focusRequester(focusRequester).semantics{contentDescription=hint}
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
                textStyle=TextStyle(color=ink,fontFamily=BodyFontFamily,fontSize=15.sp),
                keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),keyboardActions=KeyboardActions(onSearch={submit()}),
                cursorBrush=SolidColor(green),decorationBox={ field -> Box(contentAlignment = Alignment.CenterStart) {
                    if(query.isEmpty()) Text(hint,color=if (night) DarkMutedForeground else green.copy(alpha=.89f),fontSize=15.sp,fontFamily=BodyFontFamily)
                    field()
                }})
            if(query.isNotEmpty()) ButtonIcon(Icons.Outlined.Close,"Clear"){change("")}
            trailing()
        }
    }
}

@Composable internal fun Sprig(modifier:Modifier, night:Boolean) {
    Image(painterResource(R.drawable.foliole),null,modifier,
        colorFilter = if (night) ColorFilter.tint(DarkAccent) else null)
}

/** A single, content-sized toolbar for working pages. Only record metadata
 * belongs under the title. The rule meets the margins of the content below. */
@Composable
internal fun IndexBar(
    title: String,
    detail: String,
    accent: Color,
    ink: Color,
    leading: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val night = MaterialTheme.colorScheme.background == DarkBackground
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp)
            .padding(start = if (leading == null) 16.dp else 4.dp, end = 6.dp, top = 4.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            leading?.invoke()
            Column(Modifier.weight(1f).padding(vertical = 6.dp, horizontal = 3.dp)) {
                val font = when {
                    title.length > 23 -> 20
                    title.length > 15 -> 22
                    night && title.length <= 11 -> 28
                    else -> 25
                }
                Text(title, Modifier.semantics { heading() }, color = ink, fontFamily = if (night) ChapterFontFamily else LongFontFamily,
                    fontSize = font.sp, lineHeight = (font + if (night) 8 else 4).sp)
                if (detail.isNotBlank()) Text(detail.replace("\n", " · "), Modifier.padding(top = 3.dp),
                    color = accent, fontFamily = BodyFontFamily, fontSize = 13.sp, lineHeight = 18.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically, content = actions)
        }
        if (night) {
            ChapterRule(Modifier.padding(horizontal = 18.dp).fillMaxWidth())
        } else Spacer(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(1.dp)
            .background(Brush.horizontalGradient(listOf(accent.copy(.64f),accent.copy(.23f),accent.copy(.06f)))))
    }
}

@Composable internal fun Folio.PageHeading(
    title: String, subtitle: String, back: Boolean = true, onBack: () -> Unit = vm::navigateBack,
    actions: @Composable RowScope.() -> Unit = {}
) {
    if (sourceId != PageArt.Shelf) {
        val detail = when (sourceId) {
            PageArt.Daily, PageArt.Collection, PageArt.Garden, PageArt.Italiano -> subtitle
            else -> ""
        }
        IndexBar(title, detail, green, ink,
            leading = if (back) ({ ButtonIcon(Icons.AutoMirrored.Outlined.ArrowBack,"Back",onBack) }) else null,
            actions = actions)
        return
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val titleWidth = maxWidth * .49f - 16.dp
        val titleSize = when {
            title.length > 16 -> 19.sp
            title.length > 10 || titleWidth < 150.dp -> 22.sp
            else -> 25.sp
        }
        val measure = androidx.compose.ui.text.rememberTextMeasurer()
        val titleFamily = if (night) ChapterFontFamily else LongFontFamily
        val longest = title.split(" ").maxOf {
            measure.measure(it, TextStyle(fontFamily=titleFamily,fontSize=titleSize)).size.width
        }
        val wideText = LocalDensity.current.fontScale > 1.2f || title.length > 32 ||
            longest > with(LocalDensity.current) { titleWidth.roundToPx() }
        val height = (maxWidth * .45f).coerceIn(142.dp, 224.dp)
        val wide = title.length > 11 || subtitle.length > 27 || wideText
        Box(Modifier.fillMaxWidth().heightIn(min = height)) {
            HeaderWash(Modifier.align(Alignment.BottomEnd).fillMaxWidth().height(height), wide)
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().heightIn(min=46.dp).padding(horizontal=6.dp),
                    verticalAlignment=Alignment.CenterVertically) {
                    if (back) ButtonIcon(Icons.AutoMirrored.Outlined.ArrowBack,"Back",onBack)
                    Spacer(Modifier.weight(1f))
                    Row(Modifier.drawBehind {
                        val r = size.height * .52f
                        if (size.width > 0f) {
                            val count = (size.width / size.height).toInt().coerceAtLeast(1)
                            repeat(count) { i ->
                                val point = androidx.compose.ui.geometry.Offset(size.width * (i + .5f) / count, center.y)
                                drawCircle(Brush.radialGradient(0f to paper, .48f to paper.copy(.92f),
                                    1f to Color.Transparent, center=point, radius=r),r,point)
                            }
                        }
                    },verticalAlignment=Alignment.CenterVertically,content=actions)
                }
                Column(Modifier.padding(start=16.dp,end=8.dp)
                    .then(if (wideText) Modifier.fillMaxWidth() else Modifier.width(titleWidth))
                    .heightIn(min=if(wideText) 0.dp else height-60.dp)
                    .padding(bottom=12.dp),verticalArrangement=Arrangement.Center) {
                    Text(title,color=if (night) ink else green,fontFamily=titleFamily,
                        fontSize=titleSize,lineHeight=if (night) 31.sp else 26.sp)
                    if(subtitle.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(subtitle,color=if (night) DarkMutedForeground else ink,fontFamily=LongFontFamily,
                            fontStyle=if (night) FontStyle.Italic else FontStyle.Normal,fontSize=14.sp,lineHeight=19.sp)
                    }
                }
                if(wideText) Spacer(Modifier.height(height))
            }
        }
    }
}

@Composable internal fun FolioPage(vm:LexiconViewModel, source:PageArt, body:@Composable Folio.()->Unit) {
    val s by vm.uiState.collectAsStateWithLifecycle()
    BoxWithConstraints(Modifier.fillMaxSize().folioPaper(s.isDark, s.highContrast)
        .imePadding()) {
        val f=Folio(vm,s,maxWidth/709f,source)
        Column(Modifier.fillMaxSize().then(if(source == PageArt.Daily) Modifier.testTag("word-profile-scroll") else Modifier)
            .illustratedScroll(rememberScrollState(),WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),f.paper)) {
            f.body()
            f.Gap(20)
        }
    }
}

@Composable internal fun Sheet(title:String, dismiss:()->Unit, body:@Composable ColumnScope.()->Unit) {
    Dialog(onDismissRequest=dismiss) {
        val colors = MaterialTheme.colorScheme
        Surface(shape = RoundedCornerShape(20.dp), color = colors.surface,
            border = BorderStroke(1.dp, colors.primary.copy(alpha = .34f))) {
            Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).imePadding()) {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(title, Modifier.weight(1f).semantics { heading() }, fontFamily = DisplayFontFamily,
                        fontSize = 22.sp, lineHeight = 28.sp, maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    IconButton(onClick = dismiss) { Icon(Icons.Outlined.Close, "Close", tint = colors.primary) }
                }
                HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = colors.primary.copy(alpha = .32f))
                Column(Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    body()
                }
            }
        }
    }
}

@Composable internal fun Option(text:String, click:()->Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp))
        .clickable(role = Role.Button, onClick = click).padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), fontFamily = LongFontFamily, fontSize = 17.sp, lineHeight = 23.sp)
        Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
    }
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

@Composable internal fun Folio.FilterOptions(filter: String, title: String, close: () -> Unit) {
    Sheet(title, close) {
        var find by remember(filter) { mutableStateOf("") }
        val options=vm.searchFilterOptions(filter)
        if(options.size>10) OutlinedTextField(find,{find=it},label={Text("Find an option")})
        val matches = options.filter { it.contains(find, true) }
        if (matches.isEmpty()) Text("No matching options.")
        matches.forEach { value ->
            Option(value) { vm.selectSearchFilter(filter, value); close() }
        }
    }
}

@Composable fun SearchDiscoveryScreen(viewModel: LexiconViewModel) = FolioPage(viewModel, PageArt.Search) {
    val q = s.discoveryDraft
    val focus = LocalFocusManager.current
    var filter by rememberSaveable { mutableStateOf("") }
    var voice by remember { mutableStateOf(false) }
    if (voice) VoicePanel(vm) { voice = false }
    fun submit(text: String) {
        focus.clearFocus()
        if (text.isNotBlank()) vm.submitSearch(text)
    }
    Header("Search", "Find any word, explore its meaning, and discover more.",
        q, "Search for a word...", vm::setDiscoveryDraft, { submit(q) },
        Icons.Outlined.Mic, "Voice search") { voice = true }
    val labels = mapOf("language" to "Language", "pos" to "Part of Speech",
        "difficulty" to "Difficulty", "sort" to "Sort By")
    if (filter.isNotEmpty()) FilterOptions(filter, labels.getValue(filter)) { filter = "" }
    Column(Modifier.padding(horizontal = u * 31)) {
        Gap(9)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(u*11)) {
            listOf("All","Words","Meanings","Examples","Idioms").forEachIndexed { i,t ->
                Chip(t,s.searchScopeTab==t,listOf(null,Icons.AutoMirrored.Outlined.MenuBook,Icons.AutoMirrored.Outlined.List,Icons.Outlined.FormatQuote,Icons.Outlined.StarOutline)[i]) {vm.setSearchScopeTab(t)}
            }
        }
        Gap(20)
        if (q.isNotBlank()) {
            Heading("Search results")
            Matches(q)
        } else {
            val hasHistory = s.recentSearches.isNotEmpty()
            val terms = if (hasHistory) s.recentSearches else LexiconData.dictionary
                .asSequence().map { it.word }.filterNot { it.lowercase() in s.popularSearches }
                .distinct().take(5).toList()
            Heading(if (hasHistory) "Recent Searches" else "Browse words",
                if (hasHistory) "Clear All" else "") { vm.clearRecentSearches() }
            RowList(terms.take(5), true, hasHistory, ::submit)
        }
        Gap(22)
        Heading("Search Filters")
        val keys = if (s.searchScopeTab == "Idioms") listOf("language", "sort") else labels.keys.toList()
        val values=if (s.searchScopeTab == "Idioms") listOf(s.filterLanguage, s.filterSort) else listOf(s.filterLanguage,s.filterPos,s.filterDifficulty,s.filterSort)
        Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
            val icons = listOf(Icons.Outlined.Language,Icons.AutoMirrored.Outlined.MenuBook,
                Icons.Outlined.BarChart,Icons.Outlined.StarOutline)
            keys.indices.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(u*12)) {
                    pair.forEach { i ->
                        Column(Modifier.weight(1f).frame(22).clickable { filter=keys[i] }
                            .padding(vertical=u*13),horizontalAlignment=Alignment.CenterHorizontally) {
                            Symbol(icons[labels.keys.indexOf(keys[i])],null)
                            Gap(5)
                            Label(labels.getValue(keys[i]),15)
                            Label(values[i]+" ⌄",14,color=green)
                        }
                    }
                }
            }
        }
        Gap(27)
    }
}

@Composable private fun Folio.RowList(terms:List<String>,joined:Boolean,history:Boolean=true,open:(String)->Unit) {
    val grouped = joined || night
    Column(if(grouped) Modifier.frame() else Modifier,verticalArrangement=Arrangement.spacedBy(if(grouped) 0.dp else u*7)) {
        terms.forEachIndexed { i,t ->
            val entry=LexiconData.dictionary.firstOrNull {it.word.equals(t,true)}
            Row(Modifier.fillMaxWidth().then(if(grouped) Modifier else Modifier.frame()).clickable {open(t)}
                .heightIn(min=if (night) 57.dp else u*79).padding(horizontal=u*30,vertical=u*8),verticalAlignment=Alignment.CenterVertically) {
                Symbol(if(history) Icons.Outlined.History else Icons.AutoMirrored.Outlined.MenuBook,null,31)
                Column(Modifier.weight(1f).padding(horizontal=u*38)) {
                    Label(t,if (night) 34 else 30,true)
                    if(entry!=null) Label(entry.partOfSpeechLabel.lowercase()+"  ·  "+entry.phonetic,16,color=if (night) s.nightPaper.detail else green,italic=true)
                }
                Symbol(Icons.Outlined.ChevronRight,null)
            }
            if(grouped && i<terms.lastIndex) HorizontalDivider(Modifier.padding(start=if(night) 52.dp else u*20,end=u*20),u,line)
        }
    }
}

@Composable private fun Folio.Matches(q:String) {
    if(s.searchScopeTab=="Idioms") {
        val idioms = LexiconData.expressionsMatching(q, s.filterLanguage, s.filterSort == "Alphabetical")
        if(idioms.isEmpty()) Label("No matching idioms.",18)
        idioms.forEach { phrase ->
            HorizontalDivider(color = line)
            PreferenceRow(s, Icons.Outlined.FormatQuote, phrase.phrase,
                phrase.language + " · " + phrase.meaning) { vm.openChild(ChildPage(ChildKind.IDIOM, phrase.id)) }
        }
    } else {
        val hits=remember(q,s.searchScopeTab,s.filterLanguage,s.filterPos,s.filterDifficulty,s.filterSort,s.catalogInfo) {vm.searchWords(q,8)}
        if(hits.isEmpty()) Label("No matches. Try another word or change your filters.",18)
        hits.forEach { word ->
            Row(Modifier.fillMaxWidth().clickable {vm.addRecentSearch(word.word); vm.openWord(word)}.padding(vertical=u*14),verticalAlignment=Alignment.CenterVertically) {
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

@Composable
fun StudyListsScreen(viewModel: LexiconViewModel) = FolioPage(viewModel, PageArt.Study) {
    val query = s.browse.studyQuery
    val filter = s.browse.studyFilter
    var panel by rememberSaveable { mutableStateOf("") }
    val lists = s.studyLists.filter { list ->
        list.title.contains(query.trim(), true) && when (filter) {
            "In progress" -> list.completedWords in 1 until list.totalWords
            "Completed" -> list.totalWords > 0 && list.completedWords >= list.totalWords
            else -> true
        }
    }
    fun create() = vm.openChild(ChildPage(ChildKind.NEW_STUDY_LIST))
    LaunchedEffect(vm) {
        while (true) {
            vm.refreshStudyDay()
            kotlinx.coroutines.delay(60000)
        }
    }
    PageHeading("Study Lists", "", back = s.routeHistory.isNotEmpty()) {
        ButtonIcon(Icons.Outlined.History, "Study history") { vm.openChild(ChildPage(ChildKind.HISTORY, index = 1)) }
        ButtonIcon(Icons.Outlined.Add, "Create study list", ::create)
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PreferenceSearch("Search your study lists...", query) { value ->
            vm.updateBrowse { it.copy(studyQuery = value) }
        }
        LibraryFilters(s, listOf("All lists", "In progress", "Completed"), filter) { value ->
            vm.updateBrowse { it.copy(studyFilter = value) }
        }
        if (query.isBlank() && filter == "All lists") {
            LibrarySummary(
                "Today’s study",
                "${s.todayStudiedWords} of ${s.todayGoalWords} words studied",
                s.todayStudiedWords.toFloat() / s.todayGoalWords.coerceAtLeast(1), "Open practice",
            ) { panel = "Today" }
        }
        SettingsSection("Your study lists", s.libraryInk)
        Column {
            val expanded = s.browse.studyShowAll || query.isNotBlank() || filter != "All lists"
            lists.take(if (expanded) lists.size else 5).forEach { list ->
                val starter = LexiconData.defaultStudyLists.any { it.id == list.id && it.title == list.title }
                HorizontalDivider(color = s.libraryLine)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(
                        Modifier.weight(1f).heightIn(min = 66.dp).clip(RoundedCornerShape(8.dp))
                            .clickable(role = Role.Button) { vm.openChild(ChildPage(ChildKind.STUDY_LIST, list.id)) }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(list.title, fontFamily = LongFontFamily, color = s.libraryInk, fontSize = 22.sp, lineHeight = 28.sp)
                        Text(
                            settingsCount(R.plurals.library_words, list.totalWords) +
                                (if (starter) " · Starter list" else ""),
                            fontSize = 14.sp, lineHeight = 20.sp, color = s.libraryAccent,
                        )
                        if (list.completedWords > 0) Text(
                            "${list.completedWords} of ${list.totalWords} studied in order",
                            fontSize = 13.sp, lineHeight = 18.sp, color = s.libraryAccent,
                        )
                    }
                    if (list.totalWords > 0) ButtonIcon(Icons.Outlined.PlayCircle, "Study " + list.title) {
                        vm.openChild(ChildPage(ChildKind.PRACTICE, list.id, if (list.completedWords >= list.totalWords) 1 else 0))
                    }
                    Box {
                        ButtonIcon(Icons.Outlined.MoreVert, "Options for " + list.title) { panel = list.id }
                        FolioMenu(panel == list.id, { panel = "" }, buildList {
                            add("Study list details" to { vm.openChild(ChildPage(ChildKind.STUDY_LIST, list.id)) })
                            add("Edit list" to { vm.openChild(ChildPage(ChildKind.EDIT_STUDY_LIST, list.id)) })
                            if (list.totalWords > 0) add("Review words" to { vm.openChild(ChildPage(ChildKind.PRACTICE, list.id, 1)) })
                        })
                    }
                }
            }
            if (!expanded && lists.size > 5) TextButton(onClick = {
                vm.updateBrowse { it.copy(studyShowAll = true) }
            }) { Text("Show all study lists") }
            if (lists.isEmpty()) {
                Text("No study lists match.", color = s.libraryInk, fontSize = 16.sp)
                if (query.isNotBlank() || filter != "All lists") TextButton(onClick = {
                    vm.updateBrowse { it.copy(studyQuery = "", studyFilter = "All lists") }
                }) { Text("Clear filters") }
                else LibraryButton(s, "Create study list", ::create)
            }
        }
    }
    if (panel == "Today") Sheet("Today’s study", { panel = "" }) {
        Option("Flashcards & Review") { panel = ""; vm.openChild(ChildPage(ChildKind.PRACTICE)) }
        listOf("Learning goals", "Learning progress", "Personal study plan").forEachIndexed { index, label ->
            Option(label) { panel = ""; vm.openChild(ChildPage(ChildKind.STUDY_LIST, index = index + 1)) }
        }
    }
}

@Composable fun SearchResultsScreen(viewModel:LexiconViewModel)=FolioPage(viewModel,PageArt.Result) {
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
            Matches(q)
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
                    val openWord = Modifier.weight(1f).clickable { vm.openWord(w) }
                    if (night) Text(w.word, openWord, color = ink, fontFamily = LongFontFamily,
                        fontSize = 28.sp, lineHeight = 34.sp)
                    else Label(w.word.lowercase(),39,true,ink,openWord)
                    Label(w.partOfSpeechLabel.lowercase(),18,color=green,mod=Modifier.frame(26,wash).padding(horizontal=u*17,vertical=u*7),italic=true)
                }
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Label(w.phonetic,20, color = if (night) s.nightPaper.detail else ink, mod = Modifier.weight(1f, fill = false))
                    ButtonIcon(Icons.AutoMirrored.Outlined.VolumeUp,"Pronounce"){vm.pronounce(w.word,w.language)}
                }
                HorizontalDivider(thickness=u,color=line)
                Gap(13)
                val meaning = w.definitions.firstOrNull().orEmpty()
                val openDetails = Modifier.clickable { vm.openWord(w) }
                if (night) Text(meaning, openDetails, color = ink, fontFamily = LongFontFamily,
                    fontSize = 18.sp, lineHeight = 25.sp)
                else Label(meaning,25,true,ink,openDetails)
                Gap(17)
                w.examples.firstOrNull()?.let { example ->
                    Row(Modifier.fillMaxWidth().frame(21,wash).padding(u*18)) {
                        Symbol(Icons.Outlined.FormatQuote,null,30)
                        if (night) Text("“$example”", Modifier.padding(start = 8.dp), color = s.nightPaper.detail,
                            fontFamily = LongFontFamily, fontStyle = FontStyle.Italic, fontSize = 16.sp, lineHeight = 22.sp)
                        else Label("“$example”",21,true,ink,Modifier.padding(start=u*20),true)
                    }
                }
                Gap(12)
                listOf("Synonyms","Antonyms","Etymology","Related Words").forEach { title ->
                    val values=w.sectionItems(title)
                    if(values.isNotEmpty()) Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clickable{expanded=title}.padding(vertical=u*10),
                        verticalAlignment=Alignment.CenterVertically) {
                        Sprig(Modifier.size(u*30,u*39),night)
                        Column(Modifier.weight(1f).padding(horizontal=u*16)) {
                            if (night) Text(title, Modifier.padding(bottom = 3.dp), color = green,
                                fontFamily = BodyFontFamily, fontSize = 14.sp, lineHeight = 19.sp)
                            else Label(title,22,true)
                            if(title=="Related Words") Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(u*8)) {
                                values.forEach { term -> Chip(term){vm.submitSearch(term,true)} }
                            } else if (night) Text(values.take(3).joinToString(", "), color = ink,
                                fontFamily = LongFontFamily, fontSize = 16.sp, lineHeight = 22.sp)
                            else Label(values.take(3).joinToString(", "),18,true)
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
            if(hits.size>1) {
                Heading("Other matches")
                hits.drop(1).forEach { match -> Option(match.word+" · "+match.language){vm.openWord(match)} }
            }
            Option("Full word details"){vm.openWord(w)}
        }
    }
}

@Composable fun WordDetailProfileScreen(viewModel: LexiconViewModel) = FolioPage(viewModel, PageArt.Daily) {
    val w=s.detailWord
    val saved=w.id in s.savedWordIds
    val context=LocalContext.current
    val facts = listOf(
        Triple("Language", w.language.substringBefore(" ("), Icons.AutoMirrored.Outlined.MenuBook),
        Triple("Origin", w.originPeriod, Icons.Outlined.Language),
        Triple("Frequency", w.frequency, Icons.Outlined.StarOutline),
        Triple("Level", w.level, Icons.Outlined.Spa),
    ).filter { it.second.isNotBlank() }
    val share={
        val intent=Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,w.word+" — "+w.definitions.joinToString("\n"))
        context.startActivity(Intent.createChooser(intent,"Share word"))
    }
    PageHeading(w.word, w.language) {
        ButtonIcon(if(saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
            if(saved) "Remove bookmark" else "Bookmark"){vm.toggleSave(w.id)}
        ButtonIcon(Icons.Outlined.Share,"Share",share)
    }
    Column(Modifier.padding(horizontal=u*31),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            if (night) Text(w.partOfSpeechLabel, fontFamily = LongFontFamily, fontStyle = FontStyle.Italic,
                fontSize = 17.sp, color = green)
            else Label(w.partOfSpeechLabel,21,true,green,Modifier.frame(25,wash).padding(8.dp))
            Label(w.phonetic,21,true,green,Modifier.weight(1f).padding(start=10.dp),true)
            ButtonIcon(Icons.AutoMirrored.Outlined.VolumeUp,"Pronounce"){vm.pronounce(w.word,w.language)}
        }
        Section {
            Heading("Meanings","Details"){vm.openChild(ChildPage(ChildKind.WORD_SECTION,"Meanings"),w)}
            SelectionContainer {
                Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    w.definitions.forEachIndexed { i,value ->
                        if (night) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (w.definitions.size > 1) Text((i + 1).toString().padStart(2,'0'),
                                Modifier.padding(top = 2.dp), color = green, fontSize = 15.sp, fontFamily = LongFontFamily, fontStyle = FontStyle.Italic)
                            Text(value, Modifier.weight(1f), color = ink, fontSize = 17.sp,
                                lineHeight = 24.sp, fontFamily = LongFontFamily)
                        } else Label(if(w.definitions.size==1) value else "${i+1}.  $value",27,true)
                    }
                }
            }
        }
        if (night && facts.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().ledgerEdges(s.highContrast).padding(vertical = 8.dp)) {
                facts.chunked(if (LocalDensity.current.fontScale > 1.15f) 1 else 2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        pair.forEach { (name, value, icon) ->
                            Row(Modifier.weight(1f).padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(icon, null, Modifier.size(19.dp), tint = green)
                                Column(Modifier.padding(start = 10.dp)) {
                                    Text(name, color = DarkMutedForeground, fontSize = 12.sp, lineHeight = 17.sp)
                                    Text(value, color = ink, fontFamily = LongFontFamily, fontSize = 16.sp, lineHeight = 22.sp)
                                }
                            }
                        }
                    }
                }
            }
        } else facts.chunked(2).forEach { pair ->
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                pair.forEach { (name,value,icon) ->
                    Row(Modifier.weight(1f).frame().padding(8.dp),verticalAlignment=Alignment.CenterVertically) {
                        Symbol(icon,null)
                        Column(Modifier.padding(start=8.dp)) { Label(name,18,color=green); Label(value,21,true) }
                    }
                }
            }
        }
        listOf("Synonyms","Antonyms").forEach { title ->
            val terms=w.sectionItems(title)
            if(terms.isNotEmpty()) Section(inset=9) {
                Row(Modifier.fillMaxWidth().testTag("word-section:$title").clickable {
                    vm.openChild(ChildPage(ChildKind.WORD_SECTION,title),w)
                }.heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically) {
                    SectionTitle(title)
                    Spacer(Modifier.weight(1f))
                    Symbol(Icons.Outlined.ChevronRight,null)
                }
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(u*12)) {
                    terms.forEach { term -> Chip(term){vm.submitSearch(term,true)} }
                }
            }
        }
        for ((name,values) in listOf("Etymology" to listOf(w.etymology).filter {it.isNotBlank()}, "Usage Examples" to w.examples)) {
            if(values.isNotEmpty()) Section {
                Heading(name,"Details"){vm.openChild(ChildPage(ChildKind.WORD_SECTION,name),w)}
                SelectionContainer { Label(values.joinToString("\n\n"),23,true,italic=name=="Usage Examples") }
            }
        }
        if(w.didYouKnow.isNotBlank()) Section {
            SectionTitle("Did You Know?")
            Label(w.didYouKnow,17)
        }
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(u*12)) {
            Chip("Add to study"){vm.openChild(ChildPage(ChildKind.ADD_TO_STUDY),w)}
            Chip("Translations"){vm.openWordExpanded(w)}
            TextButton({vm.openChild(ChildPage(ChildKind.WORD_ACTIONS),w)},Modifier.testTag("word-keep")) { Label("Word tools",19,color=green) }
            Chip("Sources"){vm.openChild(ChildPage(ChildKind.SOURCES),w)}
        }
    }
}

@Composable private fun Folio.SectionTitle(title:String) {
    Row(verticalAlignment=Alignment.CenterVertically) {
        Sprig(Modifier.size(u*25,u*30),night)
        Label(title,if (night) 32 else 20,true,ink,Modifier.padding(start=u*12))
    }
}
