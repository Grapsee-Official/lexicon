package com.lexicon.ui.screens

import android.content.Intent
import android.text.format.DateFormat
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.lexicon.R
import com.lexicon.data.*
import com.lexicon.ui.theme.*
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.TimeZone

internal data class DailyIssue(val day: Long) {
    val word = LexiconData.wordForDay(day)

    @Composable
    fun date(short: Boolean = false): String {
        val locale = LocalConfiguration.current.locales[0]
        return remember(locale, day, short) {
            val pattern = DateFormat.getBestDateTimePattern(locale, if (short) "dMMM" else "EEEEdMMMM")
            SimpleDateFormat(pattern, locale).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.format(Date(day * LexiconData.DAY_MILLIS))
        }
    }
}

@Composable
internal fun currentIssue(): DailyIssue {
    val day by produceState(System.currentTimeMillis() / LexiconData.DAY_MILLIS) {
        while (true) {
            val now = System.currentTimeMillis()
            value = now / LexiconData.DAY_MILLIS
            delay(LexiconData.DAY_MILLIS - now % LexiconData.DAY_MILLIS)
        }
    }
    return remember(day) { DailyIssue(day) }
}

// The inset rule turns inwards around the four corner stops. It follows the
// measured type, including a wrapped definition or a larger system font.
private fun Modifier.bookplate(night: Boolean, contrast: Boolean, accent: Color) = drawWithCache {
    val ground = if (night) listOf(Color(0xff172936), Color(0xff0e1c27), Color(0xff0b161f))
        else listOf(Color(0xfffff8e9), Color(0xfffff0d8), Color(0xfffae6c9))
    val wash = Brush.linearGradient(ground, Offset.Zero, Offset(size.width, size.height))
    val gilt = if (contrast) accent else if (night) DarkAccent else Color(0xff98682c)
    val rule = Brush.linearGradient(listOf(gilt, gilt.copy(.45f), gilt, gilt.copy(.63f)))
    val edge = .85.dp.toPx()
    val inset = 5.dp.toPx()
    val cut = 9.dp.toPx()
    val x = size.width - inset
    val y = size.height - inset
    val inner = Path().apply {
        moveTo(inset + cut, inset)
        lineTo(x - cut, inset)
        quadraticTo(x - cut, inset + cut, x, inset + cut)
        lineTo(x, y - cut)
        quadraticTo(x - cut, y - cut, x - cut, y)
        lineTo(inset + cut, y)
        quadraticTo(inset + cut, y - cut, inset, y - cut)
        lineTo(inset, inset + cut)
        quadraticTo(inset + cut, inset + cut, inset + cut, inset)
        close()
    }
    val corners = listOf(Offset(inset, inset), Offset(x, inset), Offset(x, y), Offset(inset, y))
    onDrawBehind {
        if (contrast) drawRect(if (night) DarkDeep else Color.White) else drawRect(wash)
        drawRoundRect(rule, topLeft = Offset(edge / 2, edge / 2),
            size = androidx.compose.ui.geometry.Size(size.width - edge, size.height - edge),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()), style = Stroke(edge))
        drawPath(inner, rule, alpha = .74f, style = Stroke(.55.dp.toPx()))
        corners.forEach { drawCircle(gilt, 1.15.dp.toPx(), it) }
    }
}

@Composable
internal fun Folio.DailyPreview(issue: DailyIssue, compact: Boolean) {
    val word = issue.word
    val open = stringResource(R.string.dict_read)
    val inset = if (compact) 16.dp else 20.dp
    Column(Modifier.fillMaxWidth().padding(top = 5.dp, bottom = 6.dp)
        .clip(RoundedCornerShape(8.dp)).bookplate(night, s.highContrast, green)
        .clickable(role = Role.Button, onClickLabel = open) {
            vm.navigate(ScreenRoute.WORD_OF_THE_DAY, word = word)
        }.padding(start = inset, end = inset, top = inset - 2.dp, bottom = 6.dp)) {
        IssueHeading(issue)
        Headword(word, preview = true)
        Text(word.definitions.firstOrNull().orEmpty(), Modifier.padding(top = 8.dp, bottom = 10.dp),
            color = ink, fontFamily = LongFontFamily, fontSize = 16.sp, lineHeight = 22.sp)
        HorizontalDivider(color = green.copy(.3f), thickness = .5.dp)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(open, color = green, fontFamily = LongFontFamily, fontSize = 15.sp)
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.padding(start = 8.dp).size(18.dp), tint = green)
            Spacer(Modifier.weight(1f))
            KeepWord(word, preview = true)
        }
    }
}

// Preserve whole titles and dates. Give the printer's rule only the space
// left over by those two lines of type, even with a non-English month.
@Composable
private fun Folio.IssueHeading(issue: DailyIssue) {
    val title = stringResource(R.string.wotd_label)
    val date = issue.date(short = true).uppercase(LocalConfiguration.current.locales[0])
    val headingStyle = TextStyle(color = green, fontFamily = LongFontFamily,
        fontStyle = FontStyle.Italic, fontSize = 15.sp, lineHeight = 21.sp)
    val dateStyle = TextStyle(color = green, fontFamily = BodyFontFamily,
        fontSize = 12.sp, letterSpacing = 1.2.sp, lineHeight = 18.sp)
    val measure = rememberTextMeasurer()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val space = constraints.maxWidth - measure.measure(title, headingStyle).size.width -
            measure.measure(date, dateStyle).size.width
        if (space < with(LocalDensity.current) { 12.dp.roundToPx() }) {
            Column {
                Text(title, style = headingStyle)
                Text(date, style = dateStyle)
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = headingStyle)
                Spacer(Modifier.weight(1f).padding(horizontal = 9.dp).height(7.dp).drawWithCache {
                    val mid = Offset(size.width / 2, size.height / 2)
                    val r = 2.3.dp.toPx()
                    val gap = r * 2.5f
                    val ink = green.copy(.66f)
                    val mark = Path().apply {
                        moveTo(mid.x, mid.y - r)
                        lineTo(mid.x + r, mid.y)
                        lineTo(mid.x, mid.y + r)
                        lineTo(mid.x - r, mid.y)
                        close()
                    }
                    onDrawBehind {
                        if (size.width > 28.dp.toPx()) {
                            drawLine(ink, Offset(0f, mid.y), Offset(mid.x - gap, mid.y), .5.dp.toPx())
                            drawPath(mark, green)
                            drawLine(ink, Offset(mid.x + gap, mid.y), Offset(size.width, mid.y), .5.dp.toPx())
                        } else if (size.width > 0f) {
                            drawLine(ink, Offset(0f, mid.y), Offset(size.width, mid.y), .5.dp.toPx())
                        }
                    }
                })
                Text(date, style = dateStyle)
            }
        }
    }
}

@Composable
private fun Folio.KeepWord(word: WordEntry, preview: Boolean) {
    val saved = word.id in s.savedWordIds
    val label = if (preview) stringResource(if (saved) R.string.dict_unsave else R.string.dict_save, word.word)
        else stringResource(if (saved) R.string.daily_remove else R.string.daily_bookmark)
    IconButton(onClick = { vm.toggleSave(word.id) }, modifier = Modifier.size(target)) {
        Icon(if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, label,
            Modifier.size(22.dp), tint = green)
    }
}

@Composable
private fun Folio.Headword(word: WordEntry, preview: Boolean) {
    val measure = rememberTextMeasurer()
    val type = TextStyle(fontFamily = ChapterFontFamily, fontSize = if (preview) 32.sp else 40.sp, color = ink)
    Row(Modifier.fillMaxWidth().padding(top = if (preview) 3.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        BoxWithConstraints(Modifier.weight(1f, fill = false)) {
            val width = measure.measure(word.word, type, softWrap = false).size.width.coerceAtLeast(1)
            val size = (type.fontSize.value * constraints.maxWidth / width).coerceIn(21f, type.fontSize.value)
            Text(word.word, Modifier.semantics { heading() },
                style = type.copy(fontSize = size.sp, lineHeight = (size * 1.32f).sp))
        }
        IconButton(onClick = { vm.pronounce(word.word, word.language) }, modifier = Modifier.size(target)) {
            Icon(Icons.AutoMirrored.Outlined.VolumeUp,
                if (preview) stringResource(R.string.dict_pronounce, word.word) else stringResource(R.string.daily_listen),
                Modifier.size(22.dp), tint = green)
        }
    }
    Text(buildAnnotatedString {
        withStyle(SpanStyle(fontFamily = LongFontFamily, fontStyle = FontStyle.Italic, color = green)) {
            append(word.partOfSpeechLabel)
        }
        if (word.phonetic.isNotBlank()) append("   ·   " + word.phonetic)
    }, color = secondaryInk, fontFamily = BodyFontFamily, fontSize = 15.sp, lineHeight = 22.sp)
}

@Composable
fun WordOfTheDayScreen(viewModel: LexiconViewModel) = FolioPage(viewModel, PageArt.Daily) {
    val word = s.detailWord
    val context = LocalContext.current
    val share = stringResource(R.string.daily_share)
    Row(Modifier.fillMaxWidth().padding(horizontal = 5.dp).heightIn(min = 58.dp),
        verticalAlignment = Alignment.CenterVertically) {
        ButtonIcon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.daily_back), vm::navigateBack)
        Text(stringResource(R.string.wotd_label), Modifier.weight(1f).semantics { heading() },
            color = ink, fontFamily = ChapterFontFamily, fontSize = 21.sp, lineHeight = 28.sp, textAlign = TextAlign.Center)
        ButtonIcon(Icons.Outlined.Share, share) {
            val intent = Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, word.word + " — " + word.definitions.joinToString("\n"))
            context.startActivity(Intent.createChooser(intent, share))
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = (u * 38).coerceIn(16.dp, 32.dp))) {
        HorizontalDivider(color = green.copy(.7f))
        HorizontalDivider(Modifier.padding(top = 3.dp), color = line, thickness = .5.dp)
        IssuePicker(word)
        Headword(word, preview = false)
        Chapter(R.string.daily_meanings, "Meanings") {
            SelectionContainer {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    word.definitions.forEachIndexed { index, definition ->
                        Row {
                            Text((index + 1).toString() + ".", Modifier.padding(end = 11.dp), color = green,
                                fontFamily = LongFontFamily, fontSize = 17.sp, lineHeight = 25.sp)
                            Text(definition, Modifier.weight(1f), color = ink,
                                fontFamily = LongFontFamily, fontSize = 17.sp, lineHeight = 25.sp)
                        }
                    }
                }
            }
        }
        if (word.examples.isNotEmpty()) Chapter(R.string.daily_usage, "Usage Examples") {
            SelectionContainer {
                Column(Modifier.fillMaxWidth().drawWithCache {
                    val bar = 1.5.dp.toPx()
                    onDrawBehind { drawLine(green.copy(.72f), Offset.Zero, Offset(0f, size.height), bar) }
                }.padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    word.examples.forEach { example ->
                        Text(buildAnnotatedString {
                            append("“" + example + "”")
                            val at = example.indexOf(word.word, ignoreCase = true)
                            if (at >= 0) addStyle(SpanStyle(color = green), at + 1, at + 1 + word.word.length)
                        }, color = ink, fontFamily = LongFontFamily, fontStyle = FontStyle.Italic,
                            fontSize = 17.sp, lineHeight = 25.sp)
                    }
                }
            }
        }
        if (word.etymology.isNotBlank()) Chapter(R.string.daily_origin, "Etymology") {
            SelectionContainer {
                Text(word.etymology, color = ink, fontFamily = LongFontFamily, fontSize = 16.sp, lineHeight = 24.sp)
            }
        }
        if (word.didYouKnow.isNotBlank()) {
            Text(stringResource(R.string.daily_note), Modifier.padding(top = 16.dp).semantics { heading() },
                color = green, fontFamily = LongFontFamily, fontStyle = FontStyle.Italic, fontSize = 16.sp)
            SelectionContainer {
                Text(word.didYouKnow, Modifier.padding(top = 5.dp), color = ink,
                    fontFamily = LongFontFamily, fontSize = 16.sp, lineHeight = 24.sp)
            }
        }
        val facts = listOf(word.language.substringBefore(" ("), word.originPeriod, word.level,
            if (word.frequency.isBlank()) "" else stringResource(R.string.daily_frequency, word.frequency))
        Column(Modifier.padding(vertical = 16.dp)) {
            facts.chunked(2).forEach { pair ->
                val line = pair.filter { it.isNotBlank() }.joinToString("  ·  ")
                if (line.isNotBlank()) Text(line, fontFamily = BodyFontFamily, fontSize = 13.sp,
                    lineHeight = 21.sp, color = secondaryInk)
            }
        }
        HorizontalDivider(color = line)
        Terms(R.string.daily_synonyms, "Synonyms", word)
        Terms(R.string.daily_antonyms, "Antonyms", word)
        Terms(R.string.daily_related, "Related Words", word)
        Spacer(Modifier.height(12.dp))
        ActionLine(R.string.daily_study, Icons.Outlined.School) {
            vm.openChild(ChildPage(ChildKind.ADD_TO_STUDY), word)
        }
        ActionLine(R.string.daily_translate, Icons.Outlined.Translate) { vm.openWordExpanded(word) }
        ActionLine(R.string.daily_tools, Icons.Outlined.MoreHoriz, Modifier.testTag("word-keep")) {
            vm.openChild(ChildPage(ChildKind.WORD_ACTIONS), word)
        }
        ActionLine(R.string.daily_sources, Icons.Outlined.Info) { vm.openChild(ChildPage(ChildKind.SOURCES), word) }
    }
}

@Composable
private fun Folio.IssuePicker(word: WordEntry) {
    val today = currentIssue()
    val editions = remember(today) { List(LexiconData.dailyCount) { DailyIssue(today.day - it) } }
    val current = editions.firstOrNull { it.word.id == word.id }
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            Row(Modifier.clickable(role = Role.Button, onClickLabel = stringResource(R.string.daily_archive)) {
                open = true
            }.testTag("daily-archive").heightIn(min = target), verticalAlignment = Alignment.CenterVertically) {
                Text(current?.date() ?: stringResource(R.string.daily_archive),
                    Modifier.weight(1f, fill = false), color = green, fontSize = 15.sp,
                    fontFamily = LongFontFamily, fontStyle = FontStyle.Italic)
                Icon(Icons.Outlined.ExpandMore, null, Modifier.padding(start = 6.dp).size(19.dp), tint = green)
            }
            DropdownMenu(open, { open = false }, containerColor = surface,
                shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, line)) {
                editions.forEachIndexed { index, edition ->
                    DropdownMenuItem(text = {
                        Column(Modifier.padding(vertical = 7.dp)) {
                            Text(edition.date(), color = secondaryInk, fontFamily = BodyFontFamily, fontSize = 13.sp)
                            Text(edition.word.word, color = ink, fontFamily = LongFontFamily, fontSize = 18.sp)
                        }
                    }, trailingIcon = { if (edition == current) Icon(Icons.Outlined.Check, null, tint = green) },
                        modifier = Modifier.testTag("daily-choice-$index").semantics { selected = edition == current },
                        onClick = {
                            open = false
                            if (edition != current) vm.navigate(ScreenRoute.WORD_OF_THE_DAY, word = edition.word)
                        })
                }
            }
        }
        KeepWord(word, preview = false)
    }
}

@Composable
private fun Folio.Chapter(label: Int, key: String, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().testTag("word-section:$key").clickable(role = Role.Button) {
        vm.openChild(ChildPage(ChildKind.WORD_SECTION, key), s.detailWord)
    }.heightIn(min = target), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), Modifier.semantics { heading() }, fontFamily = ChapterFontFamily,
            fontSize = 20.sp, lineHeight = 28.sp, color = ink)
        HorizontalDivider(Modifier.weight(1f).padding(start = 12.dp, end = 6.dp), color = line, thickness = .5.dp)
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(18.dp), tint = green)
    }
    content()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Folio.Terms(label: Int, key: String, word: WordEntry) {
    val terms = word.sectionItems(key)
    if (terms.isEmpty()) return
    Chapter(label, key) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            terms.forEach { term ->
                Box(Modifier.clickable(role = Role.Button) { vm.submitSearch(term, true) }
                    .heightIn(min = target), contentAlignment = Alignment.CenterStart) {
                    Text(term, color = green, fontFamily = LongFontFamily, fontSize = 16.sp, fontStyle = FontStyle.Italic)
                }
            }
        }
    }
    HorizontalDivider(color = line, thickness = .5.dp)
}

@Composable
private fun Folio.ActionLine(label: Int, icon: androidx.compose.ui.graphics.vector.ImageVector,
                            modifier: Modifier = Modifier, click: () -> Unit) {
    Row(modifier.fillMaxWidth().clickable(role = Role.Button, onClick = click).heightIn(min = target),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(20.dp), tint = green)
        Text(stringResource(label), Modifier.weight(1f).padding(horizontal = 12.dp), color = ink,
            fontFamily = LongFontFamily, fontSize = 16.sp)
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(18.dp), tint = green)
    }
    HorizontalDivider(color = line, thickness = .5.dp)
}
