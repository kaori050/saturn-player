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
import io.github.kaori050.xplayer.ThemedDialog as AlertDialog
import io.github.kaori050.xplayer.ThemedTextButton as TextButton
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

import androidx.compose.ui.unit.lerp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private fun Modifier.swipes(expanded:Boolean,open:(Boolean)->Unit,skip:(Boolean)->Unit)=
    pointerInput(expanded,skip) {
        var offset=Offset.Zero
        detectDragGestures(onDragStart={ offset=Offset.Zero },onDragEnd={
            val threshold=42.dp.toPx()
            if(abs(offset.x)>abs(offset.y)) {
                if(abs(offset.x)>threshold) skip(offset.x<0)
            } else if(abs(offset.y)>threshold && (offset.y>0)==expanded) open(!expanded)
        }) { change,delta -> change.consume(); offset+=delta }
    }

@Composable
fun PlayerOverlay(p:Player,local:MusicViewModel,remote:StreamViewModel,error:String?,openEq:()->Unit,style:PlayerStyle,openAppearance:()->Unit={},miniBottomPadding:Dp=0.dp,presence:(Boolean)->Unit) {
    var revision by remember(p) { mutableIntStateOf(0) }
    DisposableEffect(p) {
        val listener=object:Player.Listener {
            override fun onEvents(player:Player,events:Player.Events) { revision++ }
        }
        p.addListener(listener)
        onDispose { p.removeListener(listener) }
    }
    val item=remember(revision,p) { p.currentMediaItem }
    var full by rememberSaveable { mutableStateOf(false) }
    var queue by rememberSaveable { mutableStateOf(false) }
    var panel by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(item==null) {
        presence(item!=null)
        if(item==null) { full=false; queue=false; panel="" }
    }
    if(item==null) return
    val playing=p.playWhenReady && p.playbackState!=Player.STATE_ENDED
    val shuffle=p.shuffleModeEnabled
    val index=p.currentMediaItemIndex
    val haptic=LocalHapticFeedback.current
    val skip:(Boolean)->Unit=remember(p,haptic) { { next ->
        if(next && p.hasNextMediaItem()) p.seekToNextMediaItem()
        else if(!next) p.seekToPrevious()
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    } }
    val expand:(Boolean)->Unit={ full=it; if(!it) queue=false }
    BackHandler(full) { when {
        panel.isNotEmpty()->panel=""
        queue->queue=false
        else->expand(false)
    } }
    if(style!=PlayerStyle.SATURN) {
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
            if(full) AlternativePlayer(style,p,item,playing,queue,revision,skip,expand,{ queue=!queue },
                panel,{ if(it=="eq") { panel=""; openEq() } else if(it=="appearance") { panel=""; openAppearance() } else panel=it },local,remote,
                Modifier.fillMaxSize().safeDrawingPadding().swipes(true,expand,skip))
            else {
                val bottomModifier=if(miniBottomPadding>0.dp) Modifier.padding(bottom=miniBottomPadding) else Modifier.navigationBarsPadding()
                ThemedMiniPlayer(p,item,playing,p.isPlaying,skip,{ expand(true) },
                    { favorite(item,local,remote,true); haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                    Modifier.align(Alignment.BottomCenter).then(bottomModifier).swipes(false,expand,skip))
            }
        }
        return
    }
    val fraction by animateFloatAsState(if(full) 1f else 0f,spring(.91f,390f),label="expand")
    val queueSize by animateFloatAsState(if(queue) 1f else 0f,spring(.92f,340f),label="queue")
    val f=fraction.coerceIn(0f,1f)
    val q=queueSize.coerceIn(0f,1f)
    val palette=MaterialTheme.colorScheme
    val density=LocalDensity.current
    val bottom=with(density){ WindowInsets.safeDrawing.getBottom(this).toDp() }
    val top=with(density){ WindowInsets.safeDrawing.getTop(this).toDp() }

    val entrance=remember { Animatable(0f) }
    LaunchedEffect(Unit) { entrance.animateTo(1f,spring(.9f,420f)) }
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        val height=maxHeight-bottom
        val width=maxWidth
        val small=height<560.dp
        val fullWidth=minOf(width*.69f,height*.54f,390.dp)
        val fullHeight=lerp(minOf(height*.68f,height-162.dp),maxOf(fullWidth*.56f,height*.42f),q)
        val shell=RoundedCornerShape(22.dp*(1-f))
        val y=lerp(height-84.dp,0.dp,f)
        val x=14.dp*(1-f)
        val w=width-x*2
        Box(Modifier.offset { IntOffset(x.roundToPx(),(y+100.dp*(1-entrance.value)).roundToPx()) }.size(w,lerp(76.dp,maxHeight,f))
            .shadow(10.dp*(1-f),shell).clip(shell)
            .background(androidx.compose.ui.graphics.lerp(palette.surface,palette.background,f))
            .swipes(full,expand,skip).then(if(!full) Modifier.clickable { expand(true) }
                else Modifier.pointerInput(Unit) { detectTapGestures {} })) {
            if(f<.6f) {
                val showNext=true
                Box(Modifier.fillMaxWidth().height(76.dp).alpha(1-f/.6f)) {
                    Crossfade(item,Modifier.padding(start=72.dp,top=8.dp,end=138.dp),label="title") {
                        Column {
                            Text(it.titleText,fontSize=14.sp,lineHeight=19.sp,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                            Text(it.subtitle,fontSize=12.sp,lineHeight=17.sp,color=palette.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                        }
                    }
                    Progress(p,item,true,Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(27.dp))
                    SeekTrackButton(p,false,Modifier.align(Alignment.TopEnd).padding(end=92.dp),40.dp) { skip(false) }
                    SeekTrackButton(p,true,Modifier.align(Alignment.TopEnd),40.dp) { skip(true) }
                }
            }
            val artWidth=lerp(52.dp,fullWidth,f)
            val artHeight=lerp(52.dp,fullHeight,f)
            Cover(item,f,Modifier.offset(lerp(10.dp,(w-artWidth)/2,f),12.dp*(1-f)).size(artWidth,artHeight)
                .pointerInput(item,full) {
                    detectTapGestures(onDoubleTap={
                        favorite(item,local,remote,true)
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }) { if(!full) expand(true) }
                })
            val base=height-if(small) 84.dp else maxOf(98.dp,height*.14f)
            if(f>.55f) {
                val alpha=((f-.55f)/.45f).coerceIn(0f,1f)
                Row(Modifier.fillMaxWidth().padding(top=top).alpha(alpha),horizontalArrangement=Arrangement.SpaceBetween) {
                    Box {
                        Symbol(tr(R.string.ui_menu_35),"menu") { panel="menu" }
                        PlayerMenu(p,item,local,remote,panel) {
                            if(it=="eq") { panel=""; openEq() } else if(it=="appearance") { panel=""; openAppearance() } else panel=it
                        }
                    }
                    Symbol(tr(R.string.ui_minimize_36),"down") { expand(false) }
                }
                if(q<.95f) {
                    val arcWidth=fullWidth+if(small) 72.dp else 90.dp
                    Progress(p,item,false,Modifier.align(Alignment.TopCenter)
                        .offset(y=artHeight-fullWidth/2-24.dp).width(arcWidth).alpha(alpha*(1-q)))
                }
                if(q>.5f) {
                    QueueList(p,index,revision,Modifier.offset(y=artHeight+6.dp).height(maxOf(1.dp,base-artHeight-6.dp))
                        .alpha(alpha*(2*q-1))) { panel="save" }
                }
                if(error!=null) Text(error,Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal=16.dp),
                    fontSize=11.sp,maxLines=2)
                if(f>.98f) Box(Modifier.offset(y=base).alpha(alpha)) {
                    Transport(p,playing,shuffle,q,skip) { queue=!queue }
                }
            }
            if(f<=.98f) {
                val d=lerp(48.dp,72.dp,f)
                Play(p,playing,d,f>.35f,Modifier.offset(lerp(w-86.dp,(w-d)/2,f),
                    lerp(0.dp,base+3.dp,f)))
            }
        }
    }
}

@Composable
internal fun QueueList(p:Player,index:Int,revision:Int,modifier:Modifier,save:()->Unit) {
    val items=remember(p,revision) { List(p.mediaItemCount) { p.getMediaItemAt(it) } }
    val list=rememberLazyListState(index.coerceAtLeast(0))
    val height=with(LocalDensity.current) { 52.dp.toPx() }
    var from by remember { mutableIntStateOf(-1) }
    var distance by remember { mutableFloatStateOf(0f) }
    var confirm by remember { mutableStateOf(false) }
    val target=if(items.isEmpty()) 0 else (from+(distance/height).roundToInt()).coerceIn(items.indices)
    LaunchedEffect(index) { if(index in items.indices) list.scrollToItem(index) }
    Column(modifier.padding(horizontal=16.dp)) {
        LazyColumn(Modifier.weight(1f),state=list) {
            itemsIndexed(items) { i,song ->
                val active=i==index
                Row(Modifier.fillMaxWidth().height(52.dp)
                    .background(if((from>=0 && i==target) || active) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,designTokens.shapes.medium),
                    verticalAlignment=Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).pointerInput(items) {
                        detectDragGestures(onDragStart={ from=i; distance=0f },
                            onDragCancel={ from=-1 },onDragEnd={
                                if(from in items.indices) p.moveMediaItem(from,(from+(distance/height).roundToInt()).coerceIn(items.indices))
                                from=-1
                            }) { change,d -> change.consume(); distance+=d.y }
                    },contentAlignment=Alignment.Center) {
                        Text("≡",color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=20.sp)
                    }
                    Row(Modifier.weight(1f).fillMaxHeight().clickable { p.seekToDefaultPosition(i); p.prepare(); p.play() },
                        verticalAlignment=Alignment.CenterVertically) {
                        Thumbnail(song.artSource, 32.dp)
                        Text(song.titleText,Modifier.weight(1f),fontSize=14.sp,maxLines=1,overflow=TextOverflow.Ellipsis,
                            fontWeight=if(active) FontWeight.Bold else FontWeight.Normal)
                        Text(clock(song.mediaMetadata.durationMs ?: -1),fontSize=12.sp)
                    }
                    Symbol(tr(R.string.ui_remove_46),"remove") { p.removeMediaItem(i) }
                }
            }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
            TextButton(save) { Text(tr(R.string.ui_save_45)) }
            TextButton({ confirm=true }) { Text(tr(R.string.ui_clear_44)) }
        }
    }
    if(confirm) AlertDialog({ confirm=false },title={ Text(tr(R.string.ui_clear_queue_43)) },
        confirmButton={ TextButton({ p.clearMediaItems(); confirm=false }) { Text(tr(R.string.ui_clear_44)) } },
        dismissButton={ TextButton({ confirm=false }) { Text(tr(R.string.ui_cancel_20)) } })
}
