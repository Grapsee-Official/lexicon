package com.lexicon.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lexicon.data.Category
import com.lexicon.ui.theme.*

@Composable
internal fun CategoryRow(category: Category, dark: Boolean, open: () -> Unit) {
    val ink = if (dark) DarkForeground else DeepForest
    val accent = if (dark) DarkAccent else BrandGreen
    Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = open)
        .padding(horizontal = 18.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(category.title, fontFamily = LongFontFamily, fontSize = 19.sp, color = ink)
                Text(category.subtitle, fontFamily = BodyFontFamily, fontSize = 13.sp,
                    lineHeight = 18.sp, color = accent)
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = accent)
        }
        HorizontalDivider(color = accent.copy(alpha = .18f))
    }
}
