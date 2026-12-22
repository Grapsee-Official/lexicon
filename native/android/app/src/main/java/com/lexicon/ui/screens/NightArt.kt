package com.lexicon.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.lexicon.R
import com.lexicon.data.ChildKind
import com.lexicon.data.ScreenRoute
import com.lexicon.ui.components.featherWatercolor
import com.lexicon.ui.theme.*

// Each plate contains complete watercolour night scenes. Index by subject,
// independently of the dimensions and text placement of the daytime sheets.
internal enum class Moon(val atlas: Int, val cell: Int) {
    Fields(R.drawable.night_horizons, 0),
    Crossing(R.drawable.night_horizons, 1),
    Village(R.drawable.night_horizons, 2),
    Coast(R.drawable.night_horizons, 3),
    Mill(R.drawable.night_haven, 0),
    Porch(R.drawable.night_haven, 1),
    Post(R.drawable.night_haven, 2),
    Gate(R.drawable.night_haven, 3),
    Shop(R.drawable.night_haven, 4),
    Manor(R.drawable.night_haven, 5),
    Journal(R.drawable.night_study, 0),
    Ink(R.drawable.night_study, 1),
    Study(R.drawable.night_study, 2),
    Willow(R.drawable.night_study, 3),
    Lantern(R.drawable.night_study, 4),
    Roses(R.drawable.night_study, 5),
    Library(R.drawable.night_voyage, 0),
    Garden(R.drawable.night_voyage, 1),
    Atlas(R.drawable.night_voyage, 2),
    Tuscany(R.drawable.night_voyage, 3),
    Satchel(R.drawable.night_voyage, 4),
    Robin(R.drawable.night_voyage, 5),
    Quill(R.drawable.night_lessons, 0),
    Church(R.drawable.night_lessons, 1),
    Progress(R.drawable.night_lessons, 2),
    Planner(R.drawable.night_lessons, 3),
    Cottage(R.drawable.night_lessons, 4),
    Brook(R.drawable.night_lessons, 5),
    River(R.drawable.night_paths, 0),
    BridgeBooks(R.drawable.night_paths, 1),
    Olive(R.drawable.night_paths, 2),
    Arch(R.drawable.night_paths, 3),
    Meadow(R.drawable.night_paths, 4),
    Lane(R.drawable.night_paths, 5),
    Cards(R.drawable.night_ink, 0),
    Calendar(R.drawable.night_ink, 1),
    Chart(R.drawable.night_ink, 2),
    Deck(R.drawable.night_ink, 3),
    Tea(R.drawable.night_ink, 4),
    Windmill(R.drawable.night_ink, 5),
    Letter(R.drawable.night_ink, 6),
    Nib(R.drawable.night_ink, 7),
    Books(R.drawable.night_ink, 8),
    Lavender(R.drawable.night_ink, 9),
    Leaf(R.drawable.night_ink, 10),
    Globe(R.drawable.night_ink, 11),
    Secret(R.drawable.night_ink, 12),
    Pride(R.drawable.night_ink, 13),
    Anne(R.drawable.night_ink, 14),
    Willows(R.drawable.night_ink, 15);

    val columns
        get() =
            when (atlas) {
                R.drawable.night_horizons -> 1
                R.drawable.night_ink -> 4
                else -> 2
            }

    val rows
        get() = if (columns == 2) 3 else 4

    @Composable
    fun painter(): BitmapPainter {
        val bitmap = artSheet(atlas)
        return remember(bitmap, this) {
            val w = bitmap.width / columns
            val h = bitmap.height / rows
            BitmapPainter(
                bitmap,
                IntOffset(cell % columns * w, cell / columns * h),
                IntSize(w, h),
                filterQuality = FilterQuality.Medium,
            )
        }
    }
}

internal fun nightSubject(subject: String): Moon {
    val key = subject.lowercase()
    fun has(vararg terms: String) = terms.any { it in key }
    return when {
        has("collection-favorites") -> Moon.Garden
        has("collection-studylist") -> Moon.Study
        has("collection-bookmarks") -> Moon.Journal
        has("notes-books") -> Moon.Books
        has("notes-lantern") -> Moon.Lantern
        has("study-vocab", "lavender", "flower", "nature", "science") -> Moon.Lavender
        has("study-exam", "template-exam") -> Moon.Windmill
        has("travel", "geography", "languages", "world", "culture") -> Moon.Globe
        has("template-writing", "quill", "literature", "desk") -> Moon.Nib
        has("template-vocab", "vocabulary", "dictionary", "dictionaries") -> Moon.Leaf
        has("create", "note", "writing", "draft") -> Moon.Ink
        has("bookmark", "favorite", "collection") -> Moon.Journal
        has("history", "river") -> Moon.Willow
        has("planner", "study", "practice") -> Moon.Planner
        has("companion", "letter", "correspondence", "communication") -> Moon.Post
        has("bridge", "conversation", "translation") -> Moon.Brook
        has("book", "library", "reading") -> Moon.Library
        has("lantern", "profile", "explore") -> Moon.Lantern
        has("cottage", "garden") -> Moon.Cottage
        has("church", "panorama", "banner") -> Moon.Meadow
        else -> Moon.Manor
    }
}

internal val Folio.nightScene: Moon
    get() =
        when (sourceId) {
            R.drawable.folio_settings -> Moon.Mill
            R.drawable.folio_access -> Moon.Porch
            R.drawable.folio_input -> Moon.Post
            R.drawable.folio_privacy -> Moon.Gate
            R.drawable.folio_help -> Moon.Shop
            R.drawable.folio_appearance -> Moon.Roses
            R.drawable.folio_more -> Moon.Lantern
            R.drawable.folio_profile ->
                if (s.childPage?.kind == ChildKind.ONBOARDING) Moon.Manor else Moon.Roses
            R.drawable.folio_history -> Moon.Willow
            R.drawable.folio_editor -> Moon.Ink
            R.drawable.folio_collection -> Moon.Journal
            R.drawable.folio_list_detail -> Moon.Study
            R.drawable.folio_flashcards -> Moon.Church
            R.drawable.folio_progress -> Moon.Progress
            R.drawable.folio_planner,
            R.drawable.folio_week -> Moon.Planner
            R.drawable.folio_shelf -> Moon.Library
            R.drawable.folio_garden -> Moon.Garden
            R.drawable.folio_explorer -> Moon.Atlas
            R.drawable.folio_italiano -> if (s.childPage?.key == "it") Moon.Tuscany else Moon.Atlas
            R.drawable.folio_packs -> Moon.Satchel
            R.drawable.folio_phrases -> Moon.Robin
            R.drawable.folio_roots -> Moon.Quill
            R.drawable.folio_dictionary -> Moon.Cottage
            R.drawable.folio_result -> Moon.Ink
            R.drawable.folio_study -> Moon.Study
            R.drawable.folio_search -> Moon.Lantern
            R.drawable.folio_daily ->
                when (s.route) {
                    ScreenRoute.WORD_OF_THE_DAY -> Moon.Brook
                    ScreenRoute.EXPANDED_EXPLORATION -> Moon.Atlas
                    else -> Moon.Willow
                }
            else -> Moon.Manor
        }

internal val Folio.nightBanner
    get() =
        when (sourceId) {
            R.drawable.folio_garden -> Moon.Arch
            R.drawable.folio_packs,
            R.drawable.folio_result -> Moon.Meadow
            R.drawable.folio_explorer,
            R.drawable.folio_dictionary,
            R.drawable.folio_progress -> Moon.BridgeBooks
            R.drawable.folio_week,
            R.drawable.folio_planner,
            R.drawable.folio_roots -> Moon.Lane
            else -> Moon.River
        }

// Measure the vignette inside the available space before applying the mask.
// Otherwise a tall image in a wide slot has unmasked edges inside the letterbox.
@Composable
internal fun NightVignette(
    art: Painter,
    modifier: Modifier,
    alignment: Alignment = Alignment.Center,
    left: Float = .19f,
    edge: Float = .18f,
) {
    Box(modifier, contentAlignment = alignment) {
        Image(
            art,
            null,
            Modifier.aspectRatio(art.intrinsicSize.width / art.intrinsicSize.height)
                .featherWatercolor(edge, edge, left, edge),
            contentScale = ContentScale.Fit,
        )
    }
}

@Composable
internal fun Folio.Nocturne(scene: Moon, mod: Modifier, ratio: Float? = null, left: Float = .19f) {
    val bounds = if (ratio == null) mod else mod.aspectRatio(ratio)
    val panorama = scene.columns == 1
    NightVignette(
        scene.painter(),
        bounds.alpha(if (s.quietArtwork) .4f else 1f),
        left = if (panorama) .075f else left,
        edge = if (panorama) .09f else .18f,
    )
}

@Composable
internal fun Folio.Moonrise(mod: Modifier, wideTitle: Boolean = false) {
    NightLandscape(nightScene, mod, s.quietArtwork, wideTitle)
}
