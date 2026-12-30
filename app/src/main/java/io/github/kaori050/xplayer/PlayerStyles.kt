package io.github.kaori050.xplayer

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import io.github.kaori050.xplayer.SaturnText as Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import io.github.kaori050.xplayer.library.MusicViewModel
import io.github.kaori050.xplayer.streaming.StreamViewModel
import kotlinx.coroutines.*
import kotlin.math.*

enum class PlayerStyle(val label:String) {
    SATURN("Saturn"), CLASSIC("Classic"), MATERIAL("Material 3"),
    CD("Compact Disc"), TURNTABLE("Turntable"), VINYL("Vinyl Sleeve")
}

@Composable
internal fun AppearancePicker(theme:Int,style:PlayerStyle,onTheme:(Int)->Unit,onStyle:(PlayerStyle)->Unit,close:()->Unit) {
    AlertDialog(onDismissRequest=close,title={ Text(tr(R.string.ui_appearance_113)) },text={
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Row(horizontalArrangement=Arrangement.spacedBy(3.dp)) {
                listOf(tr(R.string.ui_system_4),tr(R.string.ui_light_5),tr(R.string.ui_dark_6)).forEachIndexed { i,name ->
                    FilterChip(theme==i,{ onTheme(i) },{ Text(name) })
                }
            }
            PlayerStyle.entries.chunked(2).forEach { pair ->
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    pair.forEach { option ->
                        val colors=MaterialTheme.colorScheme
                        Card(Modifier.weight(1f).padding(vertical=4.dp).clickable { onStyle(option) },
                            colors=CardDefaults.cardColors(containerColor=if(option==style) colors.secondaryContainer else colors.surfaceContainer)) {
                            Box(Modifier.fillMaxWidth().height(78.dp).padding(10.dp),contentAlignment=Alignment.Center) {
                                Canvas(Modifier.size(70.dp,56.dp)) {
                                    val ink=colors.onSurface
                                    val c=ink.copy(alpha=.24f)
                                    when(option) {
                                        PlayerStyle.SATURN -> drawRoundRect(c,Offset(size.width*.23f,0f),Size(size.width*.54f,size.height*.8f),CornerRadius(size.width*.24f))
                                        PlayerStyle.CD -> { drawCircle(c,size.height*.43f); drawCircle(colors.surface,size.height*.08f) }
                                        PlayerStyle.TURNTABLE -> {
                                            drawRoundRect(c,cornerRadius=CornerRadius(7.dp.toPx()))
                                            drawCircle(ink.copy(alpha=.6f),size.height*.38f)
                                            drawCircle(c,size.height*.16f)
                                            drawLine(ink,Offset(size.width*.9f,size.height*.12f),Offset(size.width*.66f,size.height*.64f),3.dp.toPx())
                                        }
                                        PlayerStyle.VINYL -> {
                                            drawCircle(ink.copy(alpha=.7f),size.height*.38f,Offset(size.width*.65f,size.height*.46f))
                                            drawRoundRect(c,Offset(size.width*.04f,0f),Size(size.height*.82f,size.height*.82f),CornerRadius(4.dp.toPx()))
                                        }
                                        else -> drawRoundRect(c,Offset(size.width*.18f,0f),Size(size.height*.83f,size.height*.83f),CornerRadius(if(option==PlayerStyle.MATERIAL) 13.dp.toPx() else 3.dp.toPx()))
                                    }
                                    drawLine(ink,Offset(size.width*.25f,size.height*.95f),Offset(size.width*.75f,size.height*.95f),2.dp.toPx(),StrokeCap.Round)
                                }
                            }
                            Text(option.label,Modifier.padding(horizontal=10.dp,vertical=6.dp),maxLines=1,fontSize=12.sp)
                        }
                    }
                }
            }
        }
    },confirmButton={ TextButton(close) { Text(tr(R.string.ui_close_3)) } })
}

@Composable
internal fun LinearSeek(p:Player,item:MediaItem,modifier:Modifier=Modifier,wavy:Boolean=false,times:Boolean=true,miniTime:Boolean=false) {
    var position by remember(item) { mutableLongStateOf(p.currentPosition) }
    var duration by remember(item) { mutableLongStateOf(p.duration) }
    var seekable by remember(item) { mutableStateOf(false) }
    var moving by remember(item) { mutableStateOf(false) }
    LaunchedEffect(p,item) {
        while(isActive) {
            duration=p.duration.takeIf { it>0 } ?: item.mediaMetadata.durationMs ?: 0L
            position=p.currentPosition
            seekable=p.isCurrentMediaItemSeekable && p.duration>0
            moving=p.isPlaying
            delay(if(moving) 200 else 500)
        }
    }
    var preview by remember(item) { mutableStateOf<Float?>(null) }
    val raw=if(duration>0) (position.toFloat()/duration).coerceIn(0f,1f) else 0f
    val progress by animateFloatAsState(preview ?: raw,tween(if(preview==null) 190 else 0),label="progress")
    val phase=remember { mutableFloatStateOf(0f) }
    val animations=remember { android.animation.ValueAnimator.areAnimatorsEnabled() }
    LaunchedEffect(wavy,moving,animations) {
        if(wavy && moving && animations) {
            var last=withFrameNanos { it }
            while(isActive) withFrameNanos { now ->
                phase.floatValue=(phase.floatValue+(now-last).coerceAtMost(50_000_000)/1e9f*3f)%(2*PI.toFloat())
                last=now
            }
        }
    }
    val ink=MaterialTheme.colorScheme.primary
    Column(modifier) {
        if(miniTime) Text(clock(preview?.let { (duration*it).toLong() } ?: position)+" / "+clock(duration),
            fontSize=10.sp,lineHeight=12.sp,modifier=Modifier.padding(start=72.dp))
        Canvas(Modifier.fillMaxWidth().height(if(times) 40.dp else 14.dp).semantics {
            progressBarRangeInfo=ProgressBarRangeInfo(progress,0f..1f)
            if(seekable) setProgress { p.seekTo((it.coerceIn(0f,1f)*duration).toLong()); true }
        }.pointerInput(item,seekable,duration) {
            if(!seekable) return@pointerInput
            awaitEachGesture {
                val down=awaitFirstDown(); down.consume()
                fun point(x:Float)=((x-8.dp.toPx())/(size.width-16.dp.toPx()).coerceAtLeast(1f)).coerceIn(0f,1f)
                preview=point(down.position.x)
                try {
                    while(true) {
                        val change=awaitPointerEvent().changes.firstOrNull { it.id==down.id } ?: break
                        if(change.isConsumed) break
                        preview=point(change.position.x); change.consume()
                        if(!change.pressed) {
                            position=(duration*(preview ?: 0f)).toLong()
                            p.seekTo(position); break
                        }
                    }
                } finally { preview=null }
            }
        }) {
            val pad=8.dp.toPx()
            val width=(size.width-pad*2).coerceAtLeast(1f)
            val end=pad+width*progress
            val y=size.height/2
            drawLine(ink.copy(alpha=.22f),Offset(pad,y),Offset(pad+width,y),3.dp.toPx(),StrokeCap.Round)
            if(wavy) {
                val wave=Path().apply {
                    moveTo(pad,y)
                    var x=pad
                    while(x<end) {
                        val envelope=minOf(1f,(x-pad)/12.dp.toPx(),(end-x)/12.dp.toPx()).coerceAtLeast(0f)
                        lineTo(x,y+sin((x-pad)/7.dp.toPx()+phase.floatValue)*4.dp.toPx()*envelope)
                        x+=2.dp.toPx()
                    }
                    lineTo(end,y)
                }
                drawPath(wave,ink,style=Stroke(3.dp.toPx(),cap=StrokeCap.Round))
            } else drawLine(ink,Offset(pad,y),Offset(end,y),3.dp.toPx(),StrokeCap.Round)
            drawCircle(ink,if(times) 6.dp.toPx() else 3.dp.toPx(),Offset(end,y))
        }
        if(times) Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
            Text(clock(preview?.let { (duration*it).toLong() } ?: position))
            Text(clock(duration))
        }
    }
}

@Composable
internal fun AlternativePlayer(style:PlayerStyle,p:Player,item:MediaItem,playing:Boolean,queue:Boolean,
    revision:Int,skip:(Boolean)->Unit,expand:(Boolean)->Unit,toggleQueue:()->Unit,
    panel:String,show:(String)->Unit,local:MusicViewModel,remote:StreamViewModel,modifier:Modifier) {
    val base=MaterialTheme.colorScheme
    val ctx=LocalContext.current
    val palette by produceState<Color?>(null,item.artSource,style) {
        value=null
        if(style!=PlayerStyle.CLASSIC) {
            val bmp=artwork.load(ctx.applicationContext,item.artSource,160)
            value=withContext(Dispatchers.Default) {
                bmp?.let {
                    var r=0L; var g=0L; var b=0L; var count=0
                    for(y in 0 until it.height step maxOf(1,it.height/10)) for(x in 0 until it.width step maxOf(1,it.width/10)) {
                        val pixel=it.getPixel(x,y)
                        if(android.graphics.Color.alpha(pixel)>128) {
                            r+=android.graphics.Color.red(pixel); g+=android.graphics.Color.green(pixel); b+=android.graphics.Color.blue(pixel); count++
                        }
                    }
                    if(count==0) null else Color((r/count).toInt(),(g/count).toInt(),(b/count).toInt())
                }
            }
        }
    }
    val dark=base.background.luminance()<.5f
    val bg=palette?.let { lerp(base.background,it,if(dark) .22f else .16f) } ?: base.background
    val accent=palette?.let { lerp(base.primary,it,.34f) } ?: base.primary
    val localState by local.ui.collectAsStateWithLifecycle()
    val streamState by remote.ui.collectAsStateWithLifecycle()
    val liked=if(item.mediaId.startsWith("stream:")) streamState.library?.favorites?.any { it.id==item.mediaId }==true
        else localState.library.albums.any { it.id=="xx-favorites" && item.mediaId in it.trackUris }
    MaterialTheme(colorScheme=base.copy(background=bg,primary=accent,surface=bg)) {
        Column(modifier.background(bg).padding(horizontal=20.dp),horizontalAlignment=Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                Symbol(tr(R.string.ui_minimize_36),"down") { expand(false) }
                Text(style.label,style=MaterialTheme.typography.titleSmall)
                Box {
                    Symbol(tr(R.string.ui_menu_35),"menu") { show("menu") }
                    PlayerMenu(p,item,local,remote,panel,show)
                }
            }
            // Keep the visual composition alive across menu and queue state; never recreate the player.
            if(queue) QueueList(p,p.currentMediaItemIndex,revision,Modifier.weight(1f).fillMaxWidth()) { show("save") }
            else BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center) {
                val edge=minOf(maxWidth,maxHeight,420.dp)
                RecordArtwork(style,item,p,Modifier.size(edge))
            }
            Row(Modifier.fillMaxWidth().padding(top=8.dp),verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(item.titleText,fontSize=25.sp,fontWeight=FontWeight.Bold,maxLines=2,overflow=TextOverflow.Ellipsis)
                    Text(item.subtitle,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
                IconButton({ favorite(item,local,remote,false) }) {
                    Text(if(liked) "♥" else "♡",fontSize=28.sp)
                }
            }
            LinearSeek(p,item,Modifier.fillMaxWidth(),style==PlayerStyle.MATERIAL || style==PlayerStyle.VINYL)
            Row(Modifier.fillMaxWidth().padding(vertical=9.dp),verticalAlignment=Alignment.CenterVertically,
                horizontalArrangement=Arrangement.SpaceBetween) {
                Symbol(tr(R.string.ui_shuffle_41),"shuffle",Modifier.background(if(p.shuffleModeEnabled) base.secondaryContainer else Color.Transparent,CircleShape)) { p.shuffleModeEnabled=!p.shuffleModeEnabled }
                SeekTrackButton(p,false) { skip(false) }
                Play(p,playing,if(style==PlayerStyle.MATERIAL) 76.dp else 66.dp,true,expressive=style==PlayerStyle.MATERIAL)
                SeekTrackButton(p,true) { skip(true) }
                IconButton({ p.repeatMode=(p.repeatMode+1)%3 }) {
                    Text(if(p.repeatMode==Player.REPEAT_MODE_ONE) "↻¹" else "↻",fontSize=25.sp,
                        modifier=Modifier.background(if(p.repeatMode!=Player.REPEAT_MODE_OFF) base.secondaryContainer else Color.Transparent,CircleShape))
                }
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                TextButton({ show("eq") }) { Text("EQ") }
                TextButton({
                    val shown=if(android.os.Build.VERSION.SDK_INT>=34)
                        runCatching { android.media.MediaRouter2.getInstance(ctx).showSystemOutputSwitcher() }.getOrDefault(false)
                    else false
                    if(!shown) runCatching { ctx.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
                }) { Text(tr(R.string.ui_audio_devices_136)) }
                Symbol(tr(R.string.ui_queue_42),"queue",action=toggleQueue)
            }
        }
    }
}

@Composable
private fun RecordArtwork(style:PlayerStyle,item:MediaItem,p:Player,modifier:Modifier) {
    val rotation=remember { mutableFloatStateOf(0f) }
    var active by remember { mutableStateOf(p.isPlaying) }
    var progress by remember(item) { mutableFloatStateOf(0f) }
    val rotates=style==PlayerStyle.CD || style==PlayerStyle.TURNTABLE || style==PlayerStyle.VINYL
    LaunchedEffect(p,item) {
        while(isActive) {
            active=p.isPlaying
            progress=if(p.duration>0) (p.currentPosition.toFloat()/p.duration).coerceIn(0f,1f) else 0f
            delay(200)
        }
    }
    val speed by animateFloatAsState(if(active && rotates) 33f else 0f,tween(350),label="record speed")
    val animations=remember { android.animation.ValueAnimator.areAnimatorsEnabled() }
    val spin=animations && (active || speed>.05f)
    LaunchedEffect(rotates,spin) {
        if(!rotates || !spin) return@LaunchedEffect
        var last=withFrameNanos { it }
        while(isActive) withFrameNanos { now ->
            rotation.floatValue=(rotation.floatValue+(now-last).coerceAtMost(50_000_000)/1e9f*speed)%360
            last=now
        }
    }
    val background=MaterialTheme.colorScheme.background
    Box(modifier,contentAlignment=Alignment.Center) {
        when(style) {
            PlayerStyle.CD -> Box(Modifier.fillMaxSize(.88f).shadow(10.dp,CircleShape).clip(CircleShape)
                .graphicsLayer { rotationZ=rotation.floatValue }.background(Color(0xffa6aeb8))) {
                Picture(item.artSource,960)
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(Brush.sweepGradient(listOf(Color.White.copy(alpha=.48f),Color.Transparent,
                        Color.White.copy(alpha=.28f),Color.Transparent,Color.White.copy(alpha=.48f))))
                    drawCircle(Color.White.copy(alpha=.55f),size.width*.15f,style=Stroke(2.dp.toPx()))
                    drawCircle(background,size.width*.065f)
                }
            }
            PlayerStyle.TURNTABLE -> Box(Modifier.fillMaxSize(.95f).shadow(9.dp,RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(listOf(Color(0xff96999a),Color(0xff494e50))),RoundedCornerShape(22.dp))) {
                Box(Modifier.align(Alignment.CenterStart).padding(12.dp).fillMaxWidth(.83f).aspectRatio(1f)) {
                    VinylRecord(item,rotation,Modifier.fillMaxSize())
                }
                Canvas(Modifier.fillMaxSize()) {
                    val pivot=Offset(size.width*.87f,size.height*.13f)
                    val tip=Offset(size.width*(.78f-.28f*progress),size.height*(.77f-.23f*progress))
                    drawCircle(Color(0xff303336),size.width*.052f,pivot)
                    drawCircle(Color(0xffb7b9ba),size.width*.032f,pivot)
                    drawLine(Color.Black.copy(alpha=.5f),pivot+Offset(3f,4f),tip+Offset(3f,4f),8.dp.toPx(),StrokeCap.Round)
                    drawLine(Color(0xffc7c9cb),pivot,tip,5.dp.toPx(),StrokeCap.Round)
                    drawCircle(Color(0xff202020),6.dp.toPx(),tip)
                }
            }
            PlayerStyle.VINYL -> {
                VinylRecord(item,rotation,Modifier.align(Alignment.CenterEnd).fillMaxWidth(.78f).aspectRatio(1f))
                Box(Modifier.align(Alignment.CenterStart).fillMaxWidth(.79f).aspectRatio(1f)
                    .shadow(12.dp,RoundedCornerShape(4.dp)).clip(RoundedCornerShape(4.dp)).background(Color(0xff242424))) {
                    Picture(item.artSource,960)
                }
            }
            else -> Box(Modifier.fillMaxSize(.94f).shadow(10.dp,RoundedCornerShape(if(style==PlayerStyle.MATERIAL) 32.dp else 8.dp))
                .clip(RoundedCornerShape(if(style==PlayerStyle.MATERIAL) 32.dp else 8.dp)).background(Color(0xff242424))) {
                Picture(item.artSource,960)
            }
        }
    }
}

@Composable
private fun VinylRecord(item:MediaItem,rotation:State<Float>,modifier:Modifier) {
    Box(modifier.shadow(7.dp,CircleShape).clip(CircleShape).background(Color(0xff151515))
        .graphicsLayer { rotationZ=rotation.value },contentAlignment=Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Brush.sweepGradient(listOf(Color(0xff101010),Color(0xff414141),Color(0xff111111),Color(0xff333333),Color(0xff101010))))
            for(i in 16..47) drawCircle(Color.White.copy(alpha=if(i%3==0) .13f else .05f),size.width*i/100f,style=Stroke(1f))
        }
        Box(Modifier.fillMaxSize(.37f).clip(CircleShape).background(Color(0xff242424))) { Picture(item.artSource,320) }
        Canvas(Modifier.fillMaxSize(.025f)) { drawCircle(Color.Black) }
    }
}
