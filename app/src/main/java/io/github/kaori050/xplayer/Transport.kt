package io.github.kaori050.xplayer

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import io.github.kaori050.xplayer.ThemedIconButton as IconButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import io.github.kaori050.xplayer.library.*
import io.github.kaori050.xplayer.streaming.*
import io.github.kaori050.xplayer.audio.*
import kotlinx.coroutines.*
import kotlin.math.*

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState

@Composable
fun Symbol(label:String,kind:String,modifier:Modifier=Modifier,enabled:Boolean=true,action:()->Unit) {
    val tokens=designTokens
    val ink=MaterialTheme.colorScheme.onSurface.copy(alpha=if(enabled) 1f else .3f)
    val stroke=when(tokens.icons) { IconStyle.THIN->1.5f; IconStyle.MECHANICAL->2.4f; IconStyle.SOLID->2f }
    IconButton(action,modifier.semantics { contentDescription=label },enabled=enabled) {
        Crossfade(kind,animationSpec=tween(tokens.motion.duration),label="transport") { glyph ->
            Canvas(Modifier.size(24.dp)) {
                val u=size.width/24
                fun pt(x:Int,y:Int)=Offset(x*u,y*u)
                fun line(x:Int,y:Int,a:Int,b:Int)=drawLine(ink,pt(x,y),pt(a,b),stroke*u,if(tokens.mechanical) StrokeCap.Square else StrokeCap.Round)
                fun triangle(x:Int,y:Int,w:Int,h:Int) {
                    drawPath(Path().apply {
                        moveTo(x*u,(y-h)*u)
                        lineTo((x+w)*u,y*u)
                        lineTo(x*u,(y+h)*u)
                        close()
                    },ink)
                }
                when(glyph) {
                    "play" -> triangle(6,12,15,10)
                    "pause" -> for(x in listOf(6,14)) drawRoundRect(ink,pt(x,3),Size(4*u,18*u),CornerRadius(u))
                    "prev" -> { triangle(21,12,-9,6); triangle(12,12,-9,6) }
                    "next" -> { triangle(3,12,9,6); triangle(12,12,9,6) }
                    "down" -> { line(5,9,12,16); line(12,16,19,9) }
                    "menu" -> for(y in listOf(5,12,19)) drawCircle(ink,1.8f*u,pt(12,y))
                    "queue" -> for(y in listOf(6,12,18)) { drawCircle(ink,1.4f*u,pt(4,y)); line(9,y,21,y) }
                    "remove" -> { line(7,7,17,17); line(7,17,17,7) }
                    "drag" -> { line(5,10,19,10); line(5,14,19,14) }
                    "shuffle" -> {
                        line(3,6,7,6); line(7,6,16,18); line(3,18,7,18)
                        line(7,18,10,14); line(13,10,16,6)
                        for(y in listOf(6,18)) { line(16,y,21,y); line(18,y-3,21,y); line(18,y+3,21,y) }
                    }
                }
            }
        }
    }
}

@Composable
fun Play(p:Player,playing:Boolean,diameter:Dp,raised:Boolean,modifier:Modifier=Modifier,expressive:Boolean=false) {
    val source=remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val tkn=designTokens
    val scale by animateFloatAsState(if(pressed && tkn.motion.duration>0) .9f else 1f,tween(tkn.motion.duration),label="press")
    val palette=MaterialTheme.colorScheme
    val toggle={
        if(playing) p.pause() else {
            if(p.playbackState==Player.STATE_ENDED) p.seekToDefaultPosition(p.currentMediaItemIndex)
            if(p.playbackState==Player.STATE_IDLE) p.prepare()
            p.play()
        }
    }
    val corner by animateDpAsState(if(expressive && playing) 22.dp else diameter/2,label="play shape")
    val shape=if(expressive) RoundedCornerShape(corner) else if(tkn.mechanical || tkn.style==PlayerStyle.CLASSIC) tkn.shapes.medium else CircleShape
    Box(modifier.size(diameter).scale(scale).shadow(if(raised) tkn.elevation else 0.dp,shape)
        .background(if(raised) palette.primary else Color.Transparent,shape)
        .clip(shape).clickable(source,null,onClick=toggle)
        .semantics { contentDescription=if(playing) tr(R.string.ui_pause_38) else tr(R.string.ui_play_37) },contentAlignment=Alignment.Center) {
        val ink=if(raised) palette.onPrimary else palette.primary
        val t by animateFloatAsState(if(playing) 1f else 0f,tween(tkn.motion.duration),label="pause morph")
        Canvas(Modifier.size(diameter*.42f)) {
            val u=size.width
            fun bar(x:Float,end:Float,h:Float,e:Float) {
                drawPath(Path().apply {
                    moveTo(x*u,(.5f-h)*u)
                    lineTo(end*u,(.5f-e)*u)
                    lineTo(end*u,(.5f+e)*u)
                    lineTo(x*u,(.5f+h)*u)
                    close()
                },ink)
            }
            bar(.18f,.55f-.16f*t,.44f,.22f+.22f*t)
            bar(.54f+.07f*t,.92f-.10f*t,.22f+.22f*t,.44f*t)
        }
    }
}

@Composable
fun Transport(p:Player,playing:Boolean,shuffle:Boolean,q:Float,skip:(Boolean)->Unit,queue:()->Unit) {
    val palette=MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(horizontal=10.dp).height(78.dp),
        horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
        Symbol(tr(R.string.ui_shuffle_41),"shuffle",Modifier.background(if(shuffle) palette.secondaryContainer else Color.Transparent,CircleShape)) {
            p.shuffleModeEnabled=!shuffle
        }
        Box(Modifier.weight(1f).widthIn(max=210.dp),contentAlignment=Alignment.Center) {
            Row(Modifier.widthIn(max=208.dp).fillMaxWidth().height(50.dp)
                .background(palette.surface.copy(alpha=1-q),CircleShape).padding(horizontal=4.dp),
                horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                SeekTrackButton(p,false) { skip(false) }
                SeekTrackButton(p,true) { skip(true) }
            }
            Play(p,playing,(72-24*q).dp,true)
        }
        Symbol(tr(R.string.ui_queue_42),"queue",Modifier.alpha(1-.42f*q),action=queue)
    }
}

@Composable
internal fun SeekTrackButton(p:Player,forward:Boolean,modifier:Modifier=Modifier,diameter:Dp=48.dp,skip:()->Unit) {
    val label=if(forward) tr(R.string.ui_next_40) else tr(R.string.ui_previous_39)
    val active=(if(forward) p.hasNextMediaItem() else p.hasPreviousMediaItem()) || p.isCurrentMediaItemSeekable
    val currentSkip by rememberUpdatedState(skip)
    val ink=MaterialTheme.colorScheme.onSurface.copy(alpha=if(active) 1f else .3f)
    val tkn=designTokens
    val shape=if(tkn.mechanical || tkn.style==PlayerStyle.CLASSIC) tkn.shapes.small else CircleShape
    Box(modifier.size(diameter).clip(shape).then(if(tkn.mechanical) Modifier.background(tkn.colors.surfaceContainerHigh,shape).border(1.dp,tkn.colors.outline,shape) else Modifier).semantics {
        contentDescription=label
        if(active) onClick { currentSkip(); true }
        else disabled()
    }.pointerInput(p,forward,active) {
        if(!active) return@pointerInput
        val timeout=viewConfiguration.longPressTimeoutMillis
        coroutineScope {
            awaitEachGesture {
                val down=awaitFirstDown(requireUnconsumed=false)
                down.consume()
                var held=false
                val repeat=launch {
                    delay(timeout)
                    held=true
                    while(isActive) {
                        if(p.isCurrentMediaItemSeekable && p.duration>0) {
                            p.seekTo((p.currentPosition+if(forward) 5000 else -5000).coerceIn(0L,p.duration))
                        }
                        delay(300)
                    }
                }
                // AwaitPointerEventScope is restricted: cancel the repeating job on every exit.
                try {
                    val up=waitForUpOrCancellation()
                    repeat.cancel()
                    if(up!=null && !held) { up.consume(); currentSkip() }
                } finally { repeat.cancel() }
            }
        }
    },contentAlignment=Alignment.Center) {
        Canvas(Modifier.size(24.dp)) {
            val u=size.width/24f
            for(x in if(forward) listOf(3,12) else listOf(21,12)) {
                drawPath(Path().apply {
                    moveTo(x*u,6*u); lineTo((x+if(forward) 9 else -9)*u,12*u)
                    lineTo(x*u,18*u); close()
                },ink)
            }
        }
    }
}
