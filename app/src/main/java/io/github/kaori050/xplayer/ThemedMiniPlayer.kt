package io.github.kaori050.xplayer

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import kotlinx.coroutines.isActive

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ThemedMiniPlayer(p:Player,item:MediaItem,playing:Boolean,actualPlaying:Boolean,skip:(Boolean)->Unit,expand:()->Unit,onFavorite:()->Unit,modifier:Modifier=Modifier) {
    val t=designTokens
    val rotation=remember { mutableFloatStateOf(0f) }
    val rotates=t.miniPlayer==MiniPlayerStyle.DISC || t.miniPlayer==MiniPlayerStyle.ANALOG
    val animations=remember { android.animation.ValueAnimator.areAnimatorsEnabled() }
    // Read actual playback state, not playWhenReady: buffering and pause stop the animation.
    val spinning=rotates && animations && actualPlaying && LocalPlaybackMotionVisible.current
    LaunchedEffect(spinning,item.mediaId) {
        if(spinning) {
            var last=withFrameNanos { it }
            while(isActive) withFrameNanos { now ->
                rotation.floatValue=(rotation.floatValue+(now-last).coerceAtMost(50_000_000)/1e9f*30f)%360f
                last=now
            }
        }
    }
    Column(modifier.fillMaxWidth().padding(horizontal=if(t.style==PlayerStyle.CLASSIC) 4.dp else 12.dp,vertical=5.dp)
        .shadow(t.elevation,t.shapes.large).clip(t.shapes.large)
        .background(t.colors.surfaceContainerHigh)
        .then(if(t.border) Modifier.border(1.dp,t.colors.outline,t.shapes.large) else Modifier)
        .padding(horizontal=8.dp,vertical=5.dp)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Row(Modifier.weight(1f).combinedClickable(onClick=expand,onDoubleClick=onFavorite).heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically) {
                ThemedArtwork(item.artSource,Modifier.size(if(t.style==PlayerStyle.CLASSIC) 36.dp else 46.dp),
                    rotation=if(rotates) rotation else null)
                Column(Modifier.weight(1f).padding(start=8.dp)) {
                    SaturnText(item.titleText,maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.titleSmall)
                    SaturnText(item.subtitle,maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodySmall,color=t.colors.onSurfaceVariant)
                }
            }
            SeekTrackButton(p,false,diameter=48.dp) { skip(false) }
            Play(p,playing,48.dp,true,expressive=t.style==PlayerStyle.MATERIAL)
            SeekTrackButton(p,true,diameter=48.dp) { skip(true) }
        }
        LinearSeek(p,item,Modifier.fillMaxWidth(),wavy=t.motion.wave,times=false,miniTime=true)
    }
}
