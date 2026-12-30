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
import io.github.kaori050.xplayer.SaturnText as Text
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

class Sleeve(private val fraction:Float):Shape {
    override fun createOutline(size:Size,layoutDirection:LayoutDirection,density:Density):Outline {
        val w=size.width
        val h=size.height
        val top=min(w,h)*.2f*(1-fraction)
        val r=top+w*.5f*fraction
        return Outline.Generic(Path().apply {
            moveTo(top,0f)
            lineTo(w-top,0f)
            if(top>0) arcTo(Rect(w-2*top,0f,w,2*top),-90f,90f,false)
            lineTo(w,h-r)
            arcTo(Rect(w-2*r,h-2*r,w,h),0f,90f,false)
            if(w>2*r) lineTo(r,h)
            arcTo(Rect(0f,h-2*r,2*r,h),90f,90f,false)
            lineTo(0f,top)
            if(top>0) arcTo(Rect(0f,0f,2*top,2*top),180f,90f,false)
            close()
        })
    }
}

internal val MediaItem.artSource: String get() =
    if (mediaId.startsWith("stream:")) mediaMetadata.artworkUri?.toString()
        ?.takeIf { it.startsWith("https://") }.orEmpty() else mediaId

@Composable
internal fun Thumbnail(source: String, size: Dp = 44.dp) {
    ThemedArtwork(source,Modifier.padding(end=designTokens.spacing.gap).size(size))
}

@Composable
internal fun BoxScope.Picture(source: String, edge: Int, fraction: Float = 0f) {
    val context = LocalContext.current.applicationContext
    // Reset synchronously on track changes. The small preview may only belong to this source.
    key(source) {
        var picture by remember { mutableStateOf(artwork.cached(source, edge) ?: artwork.cached(source, 160)) }
        LaunchedEffect(edge) {
            val result = artwork.load(context, source, edge)
            ensureActive()
            if (result != null) picture = result
        }
        val bitmap = picture
        if (bitmap == null) {
            Image(androidx.compose.ui.res.painterResource(R.drawable.saturn_foreground),
                null, Modifier.fillMaxWidth().aspectRatio(1f).offset(y=(-16*fraction).dp).scale(1.25f))
        } else {
            val duration=designTokens.motion.duration
            val opacity = remember { Animatable(if(duration==0) 1f else 0f) }
            LaunchedEffect(duration) { if(duration==0) opacity.snapTo(1f) else opacity.animateTo(1f,tween(duration)) }
            Image(bitmap.asImageBitmap(), null, Modifier.fillMaxSize().graphicsLayer { alpha = opacity.value },
                contentScale = ContentScale.Crop)
        }
    }
}

@Composable
fun Cover(item:MediaItem,fraction:Float,modifier:Modifier) {
    val shape=Sleeve(fraction)
    // The title inside the clipped sleeve can be omitted from the accessibility tree.
    // Expose the full artwork's metadata at the artwork container as well.
    val accessible=if(fraction>.95f) Modifier.semantics { contentDescription=item.titleText+" — "+item.subtitle } else Modifier
    Box(modifier.then(accessible).shadow(18.dp*fraction,shape).clip(shape).background(Color(0xff242424)),
        contentAlignment = Alignment.Center) {
        Picture(item.artSource, if (fraction > .05f) 960 else 160, fraction)
        if (fraction > .45f) {
            Box(Modifier.fillMaxWidth().fillMaxHeight(.72f).align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(0f to Color.Transparent,
                    .46f to Color.Black.copy(alpha=.68f), 1f to Color.Black.copy(alpha=.91f))))
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth(.77f)
                .padding(bottom=42.dp*fraction).alpha(((fraction-.45f)/.55f).coerceIn(0f,1f)),
                horizontalAlignment=Alignment.CenterHorizontally) {
                Text(item.titleText, color=Color.White,fontWeight=FontWeight.SemiBold,fontSize=18.sp,
                    maxLines=1,overflow=TextOverflow.Ellipsis)
                Text(item.subtitle,color=Color.White,fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
            }
        }
    }
}

val MediaItem.titleText get()=mediaMetadata.title?.toString().orEmpty()
val MediaItem.byline get()=mediaMetadata.artist?.toString().orEmpty()
val MediaItem.subtitle get()=byline.ifBlank {
    if(mediaId.startsWith("stream:")) Catalog.valueOf(mediaId.split(':',limit=3)[1]).label
    else mediaMetadata.subtitle?.toString().orEmpty()
}
fun clock(time:Long):String=if(time<0) "—" else "%02d:%02d".format(time/60000,time/1000%60)

@Composable
fun Progress(p:Player,item:MediaItem,mini:Boolean,modifier:Modifier) {
    if(mini) {
        LinearSeek(p,item,modifier,wavy=false,times=false,miniTime=true)
        return
    }
    var position by remember(item) { mutableLongStateOf(p.currentPosition) }
    var duration by remember(item) { mutableLongStateOf(p.duration) }
    var buffered by remember(item) { mutableLongStateOf(p.bufferedPosition) }
    var seekable by remember(item) { mutableStateOf(p.isCurrentMediaItemSeekable) }
    var preview by remember(item) { mutableStateOf<Float?>(null) }
    val visible=LocalPlaybackMotionVisible.current
    LaunchedEffect(p,item,visible) {
        if(!visible) return@LaunchedEffect
        while(isActive) {
            duration=p.duration.takeIf { it>0 } ?: item.mediaMetadata.durationMs ?: -1
            position=p.currentPosition.coerceAtLeast(0)
            buffered=p.bufferedPosition
            seekable=p.isCurrentMediaItemSeekable && p.duration>0
            delay(if(p.isPlaying) 200 else 500)
        }
    }
    val raw=if(duration>0) (position.toFloat()/duration).coerceIn(0f,1f) else 0f
    val animated by animateFloatAsState(raw,tween(190,easing=LinearEasing),label="time")
    val f=preview ?: animated
    val ink=MaterialTheme.colorScheme.primary
    val time=clock(preview?.let { (duration*it).toLong() } ?: position)+" / "+clock(duration)
    val haptic=LocalHapticFeedback.current
    Column(modifier,horizontalAlignment=Alignment.CenterHorizontally) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(1.70f).semantics {
            progressBarRangeInfo=ProgressBarRangeInfo(f,0f..1f)
            if(seekable) setProgress { p.seekTo((duration*it.coerceIn(0f,1f)).toLong()); true }
        }.pointerInput(item,seekable,duration) {
            if(!seekable) return@pointerInput
            awaitEachGesture {
                val down=awaitFirstDown()
                val center=Offset(size.width/2f,24.dp.toPx())
                val r=center.x-24.dp.toPx()
                fun fraction(pt:Offset):Float {
                    val delta=pt-center
                    return (atan2(max(0f,delta.y),-delta.x)/PI).toFloat()
                }
                if(abs((down.position-center).getDistance()-r)>24.dp.toPx()) return@awaitEachGesture
                down.consume()
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                preview=fraction(down.position)
                try {
                    while(true) {
                        val change=awaitPointerEvent().changes.firstOrNull { it.id==down.id } ?: break
                        if(change.isConsumed) break
                        preview=fraction(change.position)
                        change.consume()
                        if(!change.pressed) {
                            position=(duration*(preview ?: 0f)).toLong()
                            p.seekTo(position)
                            break
                        }
                    }
                } finally { preview=null }
            }
        }) {
            val r=size.width/2-24.dp.toPx()
            val center=Offset(size.width/2,24.dp.toPx())
            fun arc(amount:Float,color:Color,width:Float) {
                drawArc(color,180f,-180f*amount,false,center-Offset(r,r),Size(r*2,r*2),
                    style=Stroke(width.dp.toPx(),cap=StrokeCap.Round))
            }
            arc(1f,ink.copy(alpha=.15f),2f)
            if(item.mediaId.startsWith("stream:") && duration>0) arc((buffered.toFloat()/duration).coerceIn(0f,1f),ink.copy(alpha=.38f),2f)
            if(duration>0) {
                arc(f,ink,4f)
                val point=center+Offset(-cos(PI*f).toFloat()*r,sin(PI*f).toFloat()*r)
                drawCircle(ink,10.dp.toPx(),point)
                drawCircle(if(ink.luminance()<.5f) Color.White else Color.Black,5.dp.toPx(),point)
            }
        }
        Text(time,fontSize=14.sp)
    }
}
