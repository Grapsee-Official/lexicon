package com.lexicon.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.MaterialTheme
import com.lexicon.ui.theme.OldWoodGold
import com.lexicon.ui.screens.Sprig

@Composable
fun LeafSprig(modifier: Modifier = Modifier, color: Color = OldWoodGold) {
    Sprig(modifier, MaterialTheme.colorScheme.background.luminance() < .4f)
}
