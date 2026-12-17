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
    val ink=MaterialTheme.colorScheme.onSurface.copy(alpha=if(enabled) 1f else .3f)
    IconButton(action,modifier.semantics { contentDescription=label },enabled=enabled) {
        Crossfade(kind,label="transport") { glyph ->
            Canvas(Modifier.size(24.dp)) {
                val u=size.width/24
                fun pt(x:Int,y:Int)=Offset(x*u,y*u)
                fun line(x:Int,y:Int,a:Int,b:Int)=drawLine(ink,pt(x,y),pt(a,b),1.8f*u,StrokeCap.Round)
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
fun Play(p:Player,playing:Boolean,diameter:Dp,raised:Boolean,modifier:Modifier=Modifier) {
    val source=remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if(pressed) .9f else 1f,label="press")
    val palette=MaterialTheme.colorScheme
    val toggle={
        if(playing) p.pause() else {
            if(p.playbackState==Player.STATE_ENDED) p.seekToDefaultPosition(0)
            if(p.playbackState==Player.STATE_IDLE) p.prepare()
            p.play()
        }
    }
    Box(modifier.size(diameter).scale(scale).shadow(if(raised) 15.dp else 0.dp,CircleShape)
        .background(if(raised) palette.primary else Color.Transparent,CircleShape)
        .clip(CircleShape).clickable(source,null,onClick=toggle)
        .semantics { contentDescription=if(playing) "Пауза" else "Играть" },contentAlignment=Alignment.Center) {
        val ink=if(raised) palette.onPrimary else palette.primary
        val t by animateFloatAsState(if(playing) 1f else 0f,label="pause morph")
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
        Symbol("Перемешать","shuffle",Modifier.background(if(shuffle) palette.secondaryContainer else Color.Transparent,CircleShape)) {
            p.shuffleModeEnabled=!shuffle
        }
        Box(Modifier.weight(1f).widthIn(max=210.dp),contentAlignment=Alignment.Center) {
            Row(Modifier.widthIn(max=208.dp).fillMaxWidth().height(50.dp)
                .background(palette.surface.copy(alpha=1-q),CircleShape).padding(horizontal=4.dp),
                horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                Symbol("Предыдущий","prev",enabled=p.hasPreviousMediaItem() || p.isCurrentMediaItemSeekable) { skip(false) }
                Symbol("Следующий","next",enabled=p.hasNextMediaItem()) { skip(true) }
            }
            Play(p,playing,(72-24*q).dp,true)
        }
        Symbol("Очередь","queue",Modifier.alpha(1-.42f*q),action=queue)
    }
}
