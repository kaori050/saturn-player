package io.github.kaori050.xplayer

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit

// Material components dim disabled labels via LocalContentColor. Keep their semantics
// and use opaque text on dark surfaces, including labels inside dialogs and menus.
@Composable
internal fun SaturnText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    maxLines: Int = Int.MAX_VALUE,
    style: TextStyle = LocalTextStyle.current
) {
    val scheme = MaterialTheme.colorScheme
    androidx.compose.material3.Text(text, modifier,
        color = if (scheme.background.luminance() < .5f) scheme.onSurface else color,
        fontSize = fontSize, fontWeight = fontWeight, lineHeight = lineHeight,
        overflow = overflow, maxLines = maxLines, style = style)
}
