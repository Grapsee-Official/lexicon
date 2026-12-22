package com.lexicon.ui.components

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import com.lexicon.data.ChildKind
import com.lexicon.data.ChildPage
import com.lexicon.ui.screens.folioPainter

internal fun heritageScene(page: ChildPage): String = when (page.kind) {
    ChildKind.STUDY_LIST, ChildKind.PRACTICE, ChildKind.ADD_TO_STUDY,
    ChildKind.NEW_STUDY_LIST, ChildKind.EDIT_STUDY_LIST, ChildKind.READING_LIBRARY -> "books"
    ChildKind.TRANSLATION, ChildKind.TRANSLATION_STUDIO, ChildKind.CONVERSATION -> "bridge"
    ChildKind.LANGUAGES, ChildKind.LANGUAGE, ChildKind.PROFILE, ChildKind.ONBOARDING -> "cottage"
    else -> "panorama"
}

@Composable
internal fun HeritageFrontispiece(scene:String, isDark:Boolean, modifier:Modifier = Modifier) {
    Image(folioPainter(scene,isDark), null, modifier, contentScale=ContentScale.Fit)
}
