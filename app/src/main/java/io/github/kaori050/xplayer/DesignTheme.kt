package io.github.kaori050.xplayer

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal enum class NavigationStyle { TABS, SEGMENTED, HARDWARE, EDITORIAL, MATERIAL }
internal enum class LibraryStyle { SIMPLE, TILES, DISC, RECORD, SLEEVE }
internal enum class MiniPlayerStyle { SATURN, CLASSIC, EXPRESSIVE, DISC, ANALOG, SLEEVE }
internal enum class EqualizerStyle { CLEAN, EXPRESSIVE, DIGITAL, ANALOG, EDITORIAL }
internal enum class IconStyle { THIN, SOLID, MECHANICAL }
internal data class Motion(val duration:Int,val wave:Boolean,val rotate:Boolean)
internal data class Spacing(val edge:Dp,val row:Dp,val gap:Dp)

internal data class DesignTokens(
    val style:PlayerStyle,val dark:Boolean,val colors:ColorScheme,val typography:Typography,val shapes:Shapes,
    val spacing:Spacing,val icons:IconStyle,val elevation:Dp,val motion:Motion,val navigation:NavigationStyle,
    val miniPlayer:MiniPlayerStyle,val nowPlaying:PlayerStyle,val library:LibraryStyle,val equalizer:EqualizerStyle,
    val artworkRadius:Dp,val numericFont:FontFamily,val border:Boolean,val miniHeight:Dp
) {
    val mechanical get()=icons==IconStyle.MECHANICAL
}
internal val LocalDesign=compositionLocalOf { design(PlayerStyle.SATURN,false) }
/** Full-screen dialogs can hide the player while its MediaSession continues. */
internal val LocalPlaybackMotionVisible=compositionLocalOf { true }
internal val designTokens:DesignTokens @Composable get()=LocalDesign.current
private data class Palette(val background:Long,val surface:Long,val panel:Long,val accent:Long,val muted:Long)
private fun palette(style:PlayerStyle,dark:Boolean):Palette=when(style) {
    PlayerStyle.SATURN->if(dark) Palette(0xFF101010,0xFF1B1B1B,0xFF262626,0xFFF7F7F7,0xFFD8D8D8) else Palette(0xFFF2F2F2,0xFFFFFFFF,0xFFE4E4E4,0xFF151515,0xFF595959)
    PlayerStyle.CLASSIC->if(dark) Palette(0xFF141719,0xFF202427,0xFF2C3134,0xFFE4E7E9,0xFFD8DBDD) else Palette(0xFFF8F9FA,0xFFFFFFFF,0xFFEAEDF0,0xFF343E46,0xFF53616B)
    PlayerStyle.MATERIAL->if(dark) Palette(0xFF201C29,0xFF2A2535,0xFF383047,0xFFD6C7FF,0xFFDBD2EB) else Palette(0xFFF8F3FF,0xFFFFFBFF,0xFFECE4F9,0xFF65479C,0xFF62576D)
    PlayerStyle.CD->if(dark) Palette(0xFF151F29,0xFF25323D,0xFF314654,0xFF9DE5FF,0xFFD4E5EF) else Palette(0xFFDDE7ED,0xFFF3F8FC,0xFFC9DCE8,0xFF005472,0xFF39586A)
    PlayerStyle.TURNTABLE->if(dark) Palette(0xFF191916,0xFF292822,0xFF37352C,0xFFFFB375,0xFFE9E2D3) else Palette(0xFFE6DFCF,0xFFF5EFE3,0xFFD5C9B3,0xFF934315,0xFF655747)
    PlayerStyle.VINYL->if(dark) Palette(0xFF241F1D,0xFF312A26,0xFF403631,0xFFEEC4A6,0xFFE9D9CF) else Palette(0xFFF5EFE4,0xFFFFFAF1,0xFFE8DCCC,0xFF784B37,0xFF6F594B)
}
internal fun contrast(a:Color,b:Color):Float {
    val x=a.luminance(); val y=b.luminance()
    return (maxOf(x,y)+.05f)/(minOf(x,y)+.05f)
}
private fun readable(candidate:Color,backgrounds:List<Color>):Color {
    if(backgrounds.all { contrast(candidate,it)>=4.5f }) return candidate
    val fallback=listOf(Color.Black,Color.White).maxBy { c->backgrounds.minOf { contrast(c,it) } }
    for(i in 1..20) {
        val c=lerp(candidate,fallback,i/20f)
        if(backgrounds.all { contrast(c,it)>=4.5f }) return c
    }
    return fallback
}
internal fun artworkAdaptive(style:PlayerStyle)=style==PlayerStyle.MATERIAL || style==PlayerStyle.VINYL
internal fun design(style:PlayerStyle,dark:Boolean,art:Color?=null):DesignTokens {
    val p=palette(style,dark); val hue=art?.takeIf { artworkAdaptive(style) }
    fun tint(c:Long,weight:Float)=hue?.let { lerp(Color(c),it,weight) } ?: Color(c)
    val bg=tint(p.background,if(dark) .09f else .10f)
    val surface=tint(p.surface,if(dark) .08f else .07f)
    val panel=tint(p.panel,if(dark) .11f else .15f)
    val fg=if(dark) Color.White else Color(0xFF17191B)
    val onSurface=readable(fg,listOf(surface,bg,panel))
    val subtle=if(dark) Color.White else readable(Color(p.muted),listOf(surface,bg,panel))
    val accent=readable(tint(p.accent,.50f),listOf(bg,surface,panel))
    val onAccent=readable(if(dark) Color.Black else Color.White,listOf(accent))
    val border=lerp(panel,onSurface,if(dark) .28f else .25f)
    val primaryContainer=lerp(panel,accent,.13f)
    val onContainer=readable(onSurface,listOf(primaryContainer))
    val error=readable(if(dark) Color(0xFFFFB4AB) else Color(0xFF9E2522),listOf(bg,surface))
    val cs=(if(dark) darkColorScheme() else lightColorScheme()).copy(
        primary=accent,onPrimary=onAccent,primaryContainer=primaryContainer,onPrimaryContainer=onContainer,
        secondary=accent,onSecondary=onAccent,secondaryContainer=panel,onSecondaryContainer=onSurface,
        tertiary=accent,onTertiary=onAccent,tertiaryContainer=primaryContainer,onTertiaryContainer=onContainer,
        background=bg,onBackground=onSurface,surface=surface,onSurface=onSurface,surfaceVariant=panel,onSurfaceVariant=subtle,
        surfaceTint=Color.Transparent,outline=border,outlineVariant=lerp(border,surface,.50f),
        surfaceContainerLowest=bg,surfaceContainerLow=lerp(bg,surface,.60f),surfaceContainer=surface,
        surfaceContainerHigh=lerp(surface,panel,.55f),surfaceContainerHighest=panel,
        inverseSurface=onSurface,inverseOnSurface=surface,inversePrimary=onAccent,
        error=error,onError=readable(if(dark) Color.Black else Color.White,listOf(error)),
        errorContainer=panel,onErrorContainer=onSurface,surfaceBright=surface,surfaceDim=bg)
    val radius=when(style) { PlayerStyle.SATURN->18; PlayerStyle.CLASSIC->4; PlayerStyle.MATERIAL->30; PlayerStyle.CD->9; PlayerStyle.TURNTABLE->6; PlayerStyle.VINYL->3 }
    val shape=Shapes(extraSmall=RoundedCornerShape((radius/3).coerceAtLeast(2).dp),
        small=RoundedCornerShape((radius/2).coerceAtLeast(3).dp),medium=RoundedCornerShape(radius.dp),
        large=RoundedCornerShape((radius+4).dp),extraLarge=RoundedCornerShape((radius+10).dp))
    val heading=when(style) { PlayerStyle.VINYL->FontFamily.Serif; PlayerStyle.CD->FontFamily.Monospace; else->FontFamily.SansSerif }
    val body=FontFamily.SansSerif
    val numeric=if(style==PlayerStyle.CD || style==PlayerStyle.TURNTABLE) FontFamily.Monospace else body
    val t=Typography()
    fun TextStyle.head(size:Int,weight:FontWeight=FontWeight.Bold)=copy(fontFamily=heading,fontSize=size.sp,lineHeight=(size+6).sp,fontWeight=weight,letterSpacing=0.sp)
    fun TextStyle.body(size:Int)=copy(fontFamily=body,fontSize=size.sp,lineHeight=(size+6).sp)
    val h=when(style) { PlayerStyle.VINYL->30; PlayerStyle.MATERIAL->29; PlayerStyle.CLASSIC->21; PlayerStyle.CD->22; else->25 }
    val typography=t.copy(displayLarge=t.displayLarge.head(h+22),displayMedium=t.displayMedium.head(h+14),displaySmall=t.displaySmall.head(h+8),
        headlineLarge=t.headlineLarge.head(h+8),headlineMedium=t.headlineMedium.head(h+4),headlineSmall=t.headlineSmall.head(h),
        titleLarge=t.titleLarge.head(h-2,FontWeight.SemiBold),titleMedium=t.titleMedium.head(16,FontWeight.SemiBold),titleSmall=t.titleSmall.head(14,FontWeight.Medium),
        bodyLarge=t.bodyLarge.body(16),bodyMedium=t.bodyMedium.body(14),bodySmall=t.bodySmall.body(12),
        labelLarge=t.labelLarge.copy(fontFamily=if(style==PlayerStyle.CD) numeric else body,fontWeight=FontWeight.SemiBold),
        labelMedium=t.labelMedium.copy(fontFamily=numeric),labelSmall=t.labelSmall.copy(fontFamily=numeric))
    val spacing=when(style) {
        PlayerStyle.CLASSIC->Spacing(12.dp,5.dp,5.dp); PlayerStyle.MATERIAL->Spacing(20.dp,9.dp,10.dp)
        PlayerStyle.CD->Spacing(14.dp,6.dp,6.dp); PlayerStyle.TURNTABLE->Spacing(16.dp,7.dp,8.dp)
        PlayerStyle.VINYL->Spacing(20.dp,10.dp,10.dp); else->Spacing(20.dp,8.dp,8.dp)
    }
    return DesignTokens(style,dark,cs,typography,shape,spacing,
        when(style) { PlayerStyle.SATURN,PlayerStyle.VINYL->IconStyle.THIN; PlayerStyle.CD,PlayerStyle.TURNTABLE->IconStyle.MECHANICAL; else->IconStyle.SOLID },
        when(style) { PlayerStyle.CLASSIC->0.dp; PlayerStyle.VINYL->4.dp; PlayerStyle.MATERIAL->2.dp; else->3.dp },
        Motion(if(style==PlayerStyle.CLASSIC) 0 else if(style==PlayerStyle.MATERIAL) 260 else 160,
            style==PlayerStyle.MATERIAL || style==PlayerStyle.VINYL,style in listOf(PlayerStyle.CD,PlayerStyle.TURNTABLE,PlayerStyle.VINYL)),
        when(style) { PlayerStyle.SATURN->NavigationStyle.TABS; PlayerStyle.CLASSIC->NavigationStyle.SEGMENTED; PlayerStyle.MATERIAL->NavigationStyle.MATERIAL; PlayerStyle.VINYL->NavigationStyle.EDITORIAL; else->NavigationStyle.HARDWARE },
        MiniPlayerStyle.entries[style.ordinal],style,
        when(style) { PlayerStyle.CD->LibraryStyle.DISC; PlayerStyle.TURNTABLE->LibraryStyle.RECORD; PlayerStyle.VINYL->LibraryStyle.SLEEVE; PlayerStyle.MATERIAL->LibraryStyle.TILES; else->LibraryStyle.SIMPLE },
        when(style) { PlayerStyle.CD->EqualizerStyle.DIGITAL; PlayerStyle.TURNTABLE->EqualizerStyle.ANALOG; PlayerStyle.VINYL->EqualizerStyle.EDITORIAL; PlayerStyle.MATERIAL->EqualizerStyle.EXPRESSIVE; else->EqualizerStyle.CLEAN },
        radius.dp,numeric,style==PlayerStyle.CD || style==PlayerStyle.TURNTABLE || style==PlayerStyle.VINYL,
        if(style==PlayerStyle.SATURN) 94.dp else if(style==PlayerStyle.CLASSIC) 108.dp else 116.dp)
}
@Composable
internal fun SaturnTheme(style:PlayerStyle,dark:Boolean,player:Player?,content:@Composable ()->Unit) {
    var source by remember(player) { mutableStateOf(player?.currentMediaItem?.artSource.orEmpty()) }
    DisposableEffect(player) {
        val listener=object:Player.Listener {
            override fun onEvents(player:Player,events:Player.Events) { source=player.currentMediaItem?.artSource.orEmpty() }
        }
        player?.addListener(listener)
        onDispose { player?.removeListener(listener) }
    }
    val context=LocalContext.current.applicationContext
    val adaptive=artworkAdaptive(style)
    val art=key(source,adaptive) {
        produceState<Color?>(null) {
            if(adaptive && source.isNotBlank()) {
                val bitmap=artwork.load(context,source,160)
                value=withContext(Dispatchers.Default) { bitmap?.let(::representativeColor) }
            }
        }.value
    }
    val tokens=remember(style,dark,art) { design(style,dark,art) }
    val opacity=remember { Animatable(1f) }
    val motionAllowed=remember { android.animation.ValueAnimator.areAnimatorsEnabled() }
    LaunchedEffect(style,dark) {
        if(tokens.motion.duration>0 && motionAllowed) {
            opacity.snapTo(.86f); opacity.animateTo(1f,tween(tokens.motion.duration))
        } else opacity.snapTo(1f)
    }
    CompositionLocalProvider(LocalDesign provides tokens) {
        MaterialTheme(colorScheme=tokens.colors,shapes=tokens.shapes,typography=tokens.typography) {
            // MaterialTheme supplies palette tokens but does not set the root content color.
            // Uncontained text (mini player, artwork controls, timers) must inherit onBackground,
            // while Material surfaces and filled controls can override it with their on-color.
            CompositionLocalProvider(LocalContentColor provides tokens.colors.onBackground) {
                Box(Modifier.fillMaxSize().graphicsLayer { alpha=opacity.value }) { content() }
            }
        }
    }
}
private fun representativeColor(bitmap:Bitmap):Color? {
    var r=0f; var g=0f; var b=0f; var weight=0f
    for(y in 0 until bitmap.height step maxOf(1,bitmap.height/16)) for(x in 0 until bitmap.width step maxOf(1,bitmap.width/16)) {
        val p=bitmap.getPixel(x,y)
        if(android.graphics.Color.alpha(p)<128) continue
        val red=android.graphics.Color.red(p); val green=android.graphics.Color.green(p); val blue=android.graphics.Color.blue(p)
        val w=1f+(maxOf(red,green,blue)-minOf(red,green,blue))/64f
        r+=red*w; g+=green*w; b+=blue*w; weight+=w
    }
    return if(weight==0f) null else Color((r/weight).toInt(),(g/weight).toInt(),(b/weight).toInt())
}
