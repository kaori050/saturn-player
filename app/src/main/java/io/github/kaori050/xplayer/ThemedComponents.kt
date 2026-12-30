package io.github.kaori050.xplayer

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

@Composable
internal fun ThemedButton(onClick:()->Unit, modifier:Modifier=Modifier, enabled:Boolean=true, content:@Composable RowScope.()->Unit) {
    val t=designTokens
    Button(onClick,modifier.then(if(t.border) Modifier.border(1.dp,t.colors.outline,t.shapes.small) else Modifier),
        enabled=enabled,shape=t.shapes.small,
        elevation=ButtonDefaults.buttonElevation(defaultElevation=t.elevation),content=content)
}
@Composable
internal fun ThemedTextButton(onClick:()->Unit,modifier:Modifier=Modifier,enabled:Boolean=true,content:@Composable RowScope.()->Unit) {
    val t=designTokens
    TextButton(onClick,modifier,enabled=enabled,shape=t.shapes.small,
        colors=ButtonDefaults.textButtonColors(containerColor=if(t.mechanical) t.colors.surfaceContainerHigh else Color.Transparent),
        contentPadding=PaddingValues(horizontal=12.dp,vertical=7.dp),content=content)
}
@Composable
internal fun ThemedIconButton(onClick:()->Unit,modifier:Modifier=Modifier,enabled:Boolean=true,content:@Composable ()->Unit) {
    val t=designTokens
    val backing=when {
        t.mechanical -> Modifier.padding(3.dp).background(t.colors.surfaceContainerHigh,t.shapes.small)
            .border(1.dp,t.colors.outline,t.shapes.small)
        t.style==PlayerStyle.MATERIAL -> Modifier.padding(3.dp).background(t.colors.secondaryContainer,CircleShape)
        else -> Modifier
    }
    IconButton(onClick,modifier.then(backing),enabled=enabled,content=content)
}
@Composable
internal fun ThemedSlider(value:Float,onValueChange:(Float)->Unit,modifier:Modifier=Modifier,valueRange:ClosedFloatingPointRange<Float> = 0f..1f) {
    val t=designTokens
    Slider(value,onValueChange,modifier,valueRange=valueRange,
        colors=SliderDefaults.colors(thumbColor=t.colors.primary,activeTrackColor=t.colors.primary,inactiveTrackColor=t.colors.secondaryContainer))
}
@Composable
internal fun ThemedSearchBar(value:String,onValueChange:(String)->Unit,modifier:Modifier=Modifier,
    hint:String,submit:(()->Unit)?=null,submitLabel:String=tr(R.string.ui_search_66)) {
    val t=designTokens
    OutlinedTextField(value,onValueChange,modifier,shape=if(t.style==PlayerStyle.MATERIAL) RoundedCornerShape(32.dp) else t.shapes.medium,
        singleLine=true,label={ SaturnText(hint) },
        trailingIcon=if(submit==null) null else { { ThemedTextButton(submit,enabled=value.isNotBlank()) { SaturnText(submitLabel) } } },
        keyboardOptions=if(submit!=null) KeyboardOptions(imeAction=androidx.compose.ui.text.input.ImeAction.Search) else KeyboardOptions.Default,
        keyboardActions=KeyboardActions(onSearch={ submit?.invoke() }),
        colors=OutlinedTextFieldDefaults.colors(focusedContainerColor=t.colors.surface,unfocusedContainerColor=t.colors.surface,
            unfocusedBorderColor=t.colors.outline,focusedBorderColor=t.colors.primary))
}
@Composable
internal fun ThemedDialog(onDismissRequest:()->Unit,confirmButton:@Composable ()->Unit,
    modifier:Modifier=Modifier,dismissButton:(@Composable ()->Unit)?=null,title:(@Composable ()->Unit)?=null,
    text:(@Composable ()->Unit)?=null) {
    val t=designTokens
    AlertDialog(onDismissRequest,confirmButton,modifier,dismissButton= dismissButton,title=title,text=text,
        shape=t.shapes.extraLarge,containerColor=t.colors.surfaceContainerHigh,titleContentColor=t.colors.onSurface,
        textContentColor=t.colors.onSurface,tonalElevation=0.dp)
}
@Composable
internal fun ThemedSurfaceRow(modifier:Modifier=Modifier, selected:Boolean=false, content:@Composable RowScope.()->Unit) {
    val t=designTokens
    val decorated=t.library!=LibraryStyle.SIMPLE || selected
    val fill=if(selected) t.colors.secondaryContainer else t.colors.surface
    Row(modifier.fillMaxWidth().padding(vertical=if(decorated) 2.dp else 0.dp)
        .clip(t.shapes.medium).then(if(decorated) Modifier.background(fill) else Modifier)
        .then(if(t.border) Modifier.border(1.dp,if(selected) t.colors.primary else t.colors.outlineVariant,t.shapes.medium) else Modifier)
        .padding(horizontal=if(decorated) 8.dp else 0.dp,vertical=t.spacing.row),
        verticalAlignment=Alignment.CenterVertically,content=content)
}
@Composable
internal fun ThemedTrackRow(title:String,subtitle:String,source:String,duration:String?,enabled:Boolean=true,
    selected:Boolean?=null, onClick:()->Unit, trailing:(@Composable RowScope.()->Unit)?=null) {
    val t=designTokens
    ThemedSurfaceRow(selected=selected==true) {
        Row(Modifier.weight(1f).heightIn(min=44.dp).clickable(enabled=enabled,onClick=onClick),
            verticalAlignment=Alignment.CenterVertically) {
            if(selected!=null) Checkbox(selected,null,Modifier.padding(end=8.dp))
            Thumbnail(source,if(t.style==PlayerStyle.CLASSIC) 36.dp else 44.dp)
            Column(Modifier.weight(1f).padding(end=6.dp)) {
                SaturnText(title,maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.titleSmall)
                SaturnText(subtitle,maxLines=2,overflow=TextOverflow.Ellipsis,color=t.colors.onSurfaceVariant,style=MaterialTheme.typography.bodySmall)
            }
            duration?.let { SaturnText(it,style=MaterialTheme.typography.labelMedium.copy(fontFamily=t.numericFont),color=t.colors.onSurfaceVariant) }
        }
        trailing?.invoke(this)
    }
}
@Composable
internal fun ThemedAlbumCard(title:String,detail:String,source:String,grid:Boolean,onClick:()->Unit,modifier:Modifier=Modifier) {
    val t=designTokens
    if(grid) {
        Column(modifier.fillMaxWidth().padding(3.dp).clip(t.shapes.medium).clickable(onClick=onClick)
            .background(t.colors.surface).then(if(t.border) Modifier.border(1.dp,t.colors.outlineVariant,t.shapes.medium) else Modifier)
            .padding(8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            val windowHeight=with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
            BoxWithConstraints(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
                // Leave room for the album and artist labels on shorter displays, especially
                // when the Material navigation bar and mini player are both present.
                val limit=if(windowHeight<780.dp) {
                    if(t.navigation==NavigationStyle.MATERIAL) 112.dp else 136.dp
                } else 220.dp
                ThemedArtwork(source,Modifier.size(minOf(maxWidth,limit)),edgePx=320,album=true)
            }
            SaturnText(title,maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.titleMedium)
            SaturnText(detail,maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodySmall,color=t.colors.onSurfaceVariant)
        }
    } else ThemedSurfaceRow(Modifier.clickable(onClick=onClick)) {
        ThemedArtwork(source,Modifier.size(if(t.library==LibraryStyle.SLEEVE) 58.dp else 44.dp),album=true)
        Column(Modifier.weight(1f).padding(start=t.spacing.gap)) {
            SaturnText(title,style=MaterialTheme.typography.titleMedium,maxLines=2,overflow=TextOverflow.Ellipsis)
            SaturnText(detail,style=MaterialTheme.typography.bodySmall,maxLines=2,overflow=TextOverflow.Ellipsis,color=t.colors.onSurfaceVariant)
        }
    }
}

// Artwork remains user/source-owned. The geometric CD hub and grooves are drawn,
// not textures; thumbnail decode size stays independent of the current theme.
@Composable
internal fun ThemedArtwork(source:String,modifier:Modifier=Modifier,edgePx:Int=160,album:Boolean=false,rotation:State<Float>?=null) {
    val t=designTokens
    val disc=t.library==LibraryStyle.DISC
    val record=t.library==LibraryStyle.RECORD
    val sleeve=t.library==LibraryStyle.SLEEVE && album
    val shape=if(disc || record) CircleShape else RoundedCornerShape(t.artworkRadius.coerceAtMost(18.dp))
    Box(modifier,contentAlignment=Alignment.Center) {
        if(sleeve) Canvas(Modifier.fillMaxSize(.88f).align(Alignment.CenterEnd)) {
            drawCircle(Color(0xff191715))
            for(i in 18..46 step 4) drawCircle(Color.White.copy(alpha=.18f),size.minDimension*i*.01f,style=Stroke(.7.dp.toPx()))
        }
        Box(Modifier.fillMaxSize(if(sleeve) .88f else 1f).then(if(sleeve) Modifier.align(Alignment.CenterStart) else Modifier)
            .clip(shape).graphicsLayer { rotationZ=rotation?.value ?: 0f }.background(Color(0xff242424)),contentAlignment=Alignment.Center) {
            if(record) {
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(Color(0xff181715))
                    for(i in 16..48 step 4) drawCircle(Color.White.copy(alpha=.14f),size.minDimension*i*.01f,style=Stroke(.7.dp.toPx()))
                }
                Box(Modifier.fillMaxSize(.43f).clip(CircleShape)) { Picture(source,edgePx) }
            } else Picture(source,edgePx)
            if(disc || record) Canvas(Modifier.fillMaxSize()) {
                if(disc) {
                    drawCircle(Brush.sweepGradient(listOf(Color(0x55B5E5FF),Color.Transparent,Color(0x55E9DAFF),Color.Transparent,Color(0x55B5E5FF))))
                    drawCircle(Color(0xFFC9D8E1),size.minDimension*.13f,style=Stroke(1.dp.toPx()))
                }
                drawCircle(t.colors.surface,size.minDimension*(if(disc) .065f else .025f))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ThemedNavigationBar(online:Boolean,select:(Boolean)->Unit,modifier:Modifier=Modifier) {
    val t=designTokens
    val labels=listOf(tr(R.string.ui_my_music_0),tr(R.string.ui_streaming_1))
    when(t.navigation) {
        NavigationStyle.MATERIAL -> NavigationBar(modifier,containerColor=t.colors.surfaceContainerHigh) {
            labels.forEachIndexed { i,label ->
                NavigationBarItem(selected=online==(i==1),onClick={ select(i==1) },
                    icon={ NavGlyph(i==1) },label={ SaturnText(label,maxLines=2) },alwaysShowLabel=true)
            }
        }
        NavigationStyle.TABS -> PrimaryTabRow(selectedTabIndex=if(online) 1 else 0,modifier=modifier) {
            labels.forEachIndexed { i,label -> Tab(online==(i==1),{ select(i==1) },text={ SaturnText(label) }) }
        }
        else -> Row(modifier.padding(3.dp).clip(t.shapes.medium).background(t.colors.surfaceContainer)
            .then(if(t.border) Modifier.border(1.dp,t.colors.outline,t.shapes.medium) else Modifier),verticalAlignment=Alignment.CenterVertically) {
            labels.forEachIndexed { i,label ->
                val selected=online==(i==1)
                Column(Modifier.weight(1f).clip(t.shapes.small).selectable(selected=selected,onClick={ select(i==1) },role=Role.Tab)
                    .background(if(selected) t.colors.secondaryContainer else Color.Transparent)
                    .padding(horizontal=4.dp,vertical=8.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    if(t.navigation==NavigationStyle.HARDWARE) NavGlyph(i==1)
                    SaturnText(label,style=if(t.navigation==NavigationStyle.EDITORIAL) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelLarge,
                        maxLines=2)
                    if(t.navigation==NavigationStyle.EDITORIAL) Box(Modifier.padding(top=4.dp).width(28.dp).height(2.dp)
                        .background(if(selected) t.colors.primary else Color.Transparent))
                }
            }
        }
    }
}
@Composable
private fun NavGlyph(online:Boolean) {
    val ink=LocalContentColor.current
    Canvas(Modifier.size(20.dp)) {
        val w=size.width; val h=size.height
        if(online) {
            for(i in 1..4) {
                val x=w*i/5; val length=h*(if(i%2==0) .72f else .42f)
                drawLine(ink,Offset(x,(h-length)/2),Offset(x,(h+length)/2),2.dp.toPx(),StrokeCap.Round)
            }
        } else {
            for(i in 1..3) drawRoundRect(ink,Offset(w*i/5,h*.17f),Size(w*.11f,h*.66f),CornerRadius(1.dp.toPx()))
        }
    }
}

@Composable
internal fun ThemedSwitch(checked:Boolean,onCheckedChange:((Boolean)->Unit)?,modifier:Modifier=Modifier,
    enabled:Boolean=true) {
    val t=designTokens
    Switch(checked,onCheckedChange,modifier,enabled=enabled,
        thumbContent=if(t.mechanical) { { Canvas(Modifier.size(12.dp)) {
            val ink=if(checked) t.colors.primary else t.colors.surface
            drawLine(ink,Offset(size.width*.5f,size.height*.17f),Offset(size.width*.5f,size.height*.83f),1.5.dp.toPx(),StrokeCap.Round)
        } } } else null,
        colors=SwitchDefaults.colors(checkedThumbColor=t.colors.onPrimary,checkedTrackColor=t.colors.primary,
            uncheckedThumbColor=t.colors.onSurfaceVariant,uncheckedTrackColor=t.colors.surfaceContainerHighest,uncheckedBorderColor=t.colors.outline))
}

@Composable
internal fun ThemedChip(selected:Boolean,onClick:()->Unit,label:@Composable ()->Unit,modifier:Modifier=Modifier,enabled:Boolean=true) {
    val t=designTokens
    FilterChip(selected,onClick,label,modifier,enabled=enabled,shape=t.shapes.small,
        colors=FilterChipDefaults.filterChipColors(containerColor=if(t.mechanical) t.colors.surface else Color.Transparent,
            selectedContainerColor=t.colors.secondaryContainer,selectedLabelColor=t.colors.onSecondaryContainer,
            labelColor=t.colors.onSurface))
}
