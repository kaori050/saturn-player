package io.github.kaori050.xplayer

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import io.github.kaori050.xplayer.ThemedChip as FilterChip
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

private fun PlayerStyle.descriptionId()=when(this) {
    PlayerStyle.SATURN -> R.string.theme_saturn_description
    PlayerStyle.CLASSIC -> R.string.theme_classic_description
    PlayerStyle.MATERIAL -> R.string.theme_material_description
    PlayerStyle.CD -> R.string.theme_cd_description
    PlayerStyle.TURNTABLE -> R.string.theme_turntable_description
    PlayerStyle.VINYL -> R.string.theme_vinyl_description
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppearancePicker(theme:Int,style:PlayerStyle,onTheme:(Int)->Unit,onStyle:(PlayerStyle)->Unit,close:()->Unit) {
    val dark=designTokens.dark
    ModalBottomSheet(onDismissRequest=close,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true),
        shape=designTokens.shapes.extraLarge,containerColor=designTokens.colors.surface) {
        Column(Modifier.fillMaxWidth().padding(horizontal=16.dp).padding(bottom=24.dp),
            verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                SaturnText(tr(R.string.theme_gallery),Modifier.weight(1f),style=MaterialTheme.typography.headlineSmall)
                ThemedTextButton(close) { SaturnText(tr(R.string.ui_close_3)) }
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                listOf(tr(R.string.ui_system_4),tr(R.string.ui_light_5),tr(R.string.ui_dark_6)).forEachIndexed { i,name ->
                    FilterChip(theme==i,{ onTheme(i) },{ SaturnText(name) },modifier=Modifier.weight(1f))
                }
            }
            Column(Modifier.weight(1f,fill=false).verticalScroll(rememberScrollState()),
                verticalArrangement=Arrangement.spacedBy(10.dp)) {
                PlayerStyle.entries.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        pair.forEach { option ->
                            val active=option==style
                            val defaults=remember(option,dark) { design(option,dark) }
                            val sample=if(active) designTokens else defaults
                            Column(Modifier.weight(1f).clip(designTokens.shapes.medium)
                                .selectable(selected=active,role=Role.RadioButton,onClick={ onStyle(option) }).semantics { contentDescription=option.label }
                                .background(designTokens.colors.surfaceContainerHigh)
                                .border(if(active) 2.dp else 1.dp,if(active) designTokens.colors.primary else designTokens.colors.outlineVariant,designTokens.shapes.medium)
                                .padding(9.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                                ThemePreview(sample)
                                Row(verticalAlignment=Alignment.CenterVertically) {
                                    SaturnText(option.label,Modifier.weight(1f),style=MaterialTheme.typography.titleSmall)
                                    if(active) SaturnText("✓",color=designTokens.colors.primary)
                                }
                                SaturnText(tr(option.descriptionId()),style=MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                                    listOf(sample.colors.background,sample.colors.surface,sample.colors.secondaryContainer,sample.colors.primary,
                                        sample.colors.onSurface).forEach { color ->
                                        Box(Modifier.size(17.dp).clip(CircleShape).background(color).border(1.dp,designTokens.colors.outline,CircleShape))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A miniature design-system sample (not a device screenshot). */
@Composable
private fun ThemePreview(t:DesignTokens) {
    Canvas(Modifier.fillMaxWidth().height(104.dp).clip(t.shapes.medium).background(t.colors.background)) {
        val w=size.width; val h=size.height
        val panel=t.colors.surface; val accent=t.colors.primary; val ink=t.colors.onSurface
        val radius=t.artworkRadius.toPx().coerceAtMost(12.dp.toPx())
        fun rect(c:Color,x:Float,y:Float,width:Float,height:Float,r:Float=radius) =
            drawRoundRect(c,Offset(w*x,h*y),Size(w*width,h*height),CornerRadius(r))
        rect(ink,.07f,.07f,.34f,.045f)
        rect(t.colors.secondaryContainer,.07f,.17f,.86f,.13f)
        rect(accent,.11f,.22f,.33f,.035f)
        for(i in 0..1) {
            val y=.35f+i*.21f
            rect(panel,.07f,y,.86f,.17f)
            if(t.library==LibraryStyle.DISC || t.library==LibraryStyle.RECORD) {
                val center=Offset(w*.20f,h*(y+.085f)); val r=h*.066f
                drawCircle(if(t.library==LibraryStyle.RECORD) Color(0xff171717) else Color(0xffa7cadb),r,center)
                drawCircle(panel,r*.24f,center)
            } else rect(accent.copy(alpha=.6f),.12f,y+.025f,.16f,.12f)
            rect(ink.copy(alpha=.8f),.34f,y+.035f,.43f,.035f,1f)
            rect(ink.copy(alpha=.38f),.34f,y+.1f,.30f,.022f,1f)
        }
        rect(t.colors.secondaryContainer,.07f,.80f,.86f,.14f)
        rect(accent,.15f,.90f,.44f,.018f,1f)
        if(t.mechanical) rect(accent,.76f,.82f,.12f,.10f,2.dp.toPx())
        else drawCircle(accent,h*.045f,Offset(w*.82f,h*.87f))
    }
}
