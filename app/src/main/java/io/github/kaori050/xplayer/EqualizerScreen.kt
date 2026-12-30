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
import io.github.kaori050.xplayer.ThemedSwitch as Switch
import io.github.kaori050.xplayer.ThemedChip as FilterChip
import io.github.kaori050.xplayer.ThemedDialog as AlertDialog
import io.github.kaori050.xplayer.ThemedTextButton as TextButton
import io.github.kaori050.xplayer.ThemedSlider as Slider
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

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import org.json.JSONObject

private fun hz(n:Double)=if(n>=1000 && n%1000==0.0) "${n.toInt()/1000}k" else n.toInt().toString()
private fun Band.pass()=mode==Mode.HighPass || mode==Mode.LowPass

@Composable
fun EqualizerScreen(close:()->Unit,openAppearance:()->Unit={}) {
    val tokens=designTokens
    val hardware=tokens.equalizer==EqualizerStyle.DIGITAL || tokens.equalizer==EqualizerStyle.ANALOG
    val bus=AudioBus
    val tone by bus.tone.collectAsStateWithLifecycle()
    val currentTone by rememberUpdatedState(tone)
    val on by bus.enabled.collectAsStateWithLifecycle()
    val rate by bus.rate.collectAsStateWithLifecycle()
    val channels by bus.channels.collectAsStateWithLifecycle()
    val compare by bus.compare.collectAsStateWithLifecycle()
    val custom by bus.custom.collectAsStateWithLifecycle()
    val device by bus.profile.collectAsStateWithLifecycle()
    val auto by bus.auto.collectAsStateWithLifecycle()
    val haptic=LocalHapticFeedback.current
    val scope=rememberCoroutineScope()
    val resolver=LocalContext.current.contentResolver
    var selected by rememberSaveable { mutableIntStateOf(4) }
    var advanced by rememberSaveable { mutableStateOf(false) }
    var param by rememberSaveable { mutableStateOf(false) }
    var action by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var editing by rememberSaveable { mutableStateOf("") }
    var problem by remember { mutableStateOf("") }
    var menu by remember { mutableStateOf(false) }
    val chosen=custom[editing]
    val band=tone.bands[selected]
    val curve=remember(tone,rate) { Curve(tone,rate) }
    DisposableEffect(Unit) { onDispose { bus.bypass(false) } }
    fun buzz()=haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    fun update(i:Int,b:Band) {
        val current=currentTone
        if(b.gain==0.0 && current.bands[i].gain!=0.0) buzz()
        selected=i
        if(b!=current.bands[i]) bus.set(current.copy(bands=current.bands.toMutableList().apply { set(i,b) }))
    }
    fun gain(i:Int,value:Double) {
        val b=currentTone.bands[i]
        if(!b.pass()) update(i,b.copy(gain=round(value.coerceIn(-12.0,12.0)*2)/2))
    }
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if(uri!=null) scope.launch {
            val data=tone.json().toString(2)
            problem=withContext(Dispatchers.IO) {
                runCatching { checkNotNull(resolver.openOutputStream(uri,"wt")).bufferedWriter().use { it.write(data) } }
                    .fold({ tr(R.string.ui_export_complete_88) },{ tr(R.string.ui_cannot_write_file_89) })
            }
        }
    }
    val importFile=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri!=null) scope.launch {
            val value=withContext(Dispatchers.IO) {
                runCatching {
                    val raw=checkNotNull(resolver.openInputStream(uri)).bufferedReader().use { reader ->
                        val buffer=CharArray(32768)
                        var count=0
                        while(count<buffer.size) {
                            val n=reader.read(buffer,count,buffer.size-count)
                            if(n<0) break
                            count+=n
                        }
                        require(count<buffer.size)
                        String(buffer,0,count)
                    }
                    Tone.read(JSONObject(raw))
                }.getOrNull()
            }
            if(value==null) problem=tr(R.string.ui_invalid_preset_file_90)
            else { bus.set(value); editing=""; name=""; action=tr(R.string.ui_save_45); problem="" }
        }
    }
    val animated=tone.bands.map { animateFloatAsState(it.gain.toFloat(),tween(tokens.motion.duration),label="band") }
    val display=remember(tone,animated.map { it.value },rate) {
        Curve(tone.copy(bands=tone.bands.mapIndexed { i,b -> b.copy(gain=animated[i].value.toDouble().coerceIn(-12.0,12.0)) }),rate)
    }
    Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background) {
        Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal=tokens.spacing.edge,vertical=10.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Symbol(tr(R.string.ui_close_equalizer_82),"down",action=close)
                Text(tr(R.string.ui_equalizer_47),Modifier.weight(1f),style=MaterialTheme.typography.headlineSmall)
                ThemedIconButton(openAppearance,Modifier.semantics { contentDescription=tr(R.string.ui_appearance_113) }) { Text("◐",style=MaterialTheme.typography.titleLarge) }
                Switch(on,{ bus.set(tone,it) })
            }
            Row(verticalAlignment=Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    TextButton({ menu=true }) {
                        Text((if(editing.isNotBlank()) editing+if(chosen==tone) "" else " *"
                            else presets.entries.find { it.value==tone }?.key ?: tr(R.string.ui_custom_83))+"  ▾",maxLines=1)
                    }
                    DropdownMenu(menu,{ menu=false },Modifier.heightIn(max=340.dp)) {
                        (custom+presets).forEach { (key,value) ->
                            DropdownMenuItem({ Text(key) },{
                                editing=if(key in custom) key else ""
                                bus.set(value)
                                buzz()
                                menu=false
                            })
                        }
                    }
                }
                TextButton({ bus.bypass(!compare) },enabled=on) { Text(if(compare) tr(R.string.ui_a_no_eq_84) else "B · EQ") }
                TextButton({ bus.set(Tone()); editing="" }) { Text(tr(R.string.ui_reset_85)) }
            }
            Text("${localLabel(device)}   ·   ${rate/1000.0} kHz   ·   %.1f dB".format(curve.trim),
                style=MaterialTheme.typography.labelMedium.copy(fontFamily=tokens.numericFont),color=MaterialTheme.colorScheme.onSurfaceVariant)
            Graph(display,selected,{ selected=it },::gain)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                tone.bands.forEachIndexed { i,b ->
                    val enabled=b.hz<rate*.499 && !b.pass()
                    val color=MaterialTheme.colorScheme.primary
                    val value=animated[i].value
                    Column(Modifier.width(if(hardware) 48.dp else 44.dp).padding(horizontal=2.dp).clip(tokens.shapes.small)
                        .background(if(i==selected) tokens.colors.secondaryContainer else if(hardware) tokens.colors.surface else Color.Transparent)
                        .then(if(hardware) Modifier.border(1.dp,tokens.colors.outlineVariant,tokens.shapes.small) else Modifier),
                        horizontalAlignment=Alignment.CenterHorizontally) {
                        Text(if(enabled) "%.1f".format(b.gain) else "—",style=MaterialTheme.typography.labelSmall.copy(fontFamily=tokens.numericFont))
                        Canvas(Modifier.size(44.dp,158.dp).alpha(if(enabled) 1f else .42f).semantics {
                            contentDescription=hz(b.hz)+" Hz"
                            if(enabled) {
                                progressBarRangeInfo=ProgressBarRangeInfo(b.gain.toFloat(),-12f..12f,47)
                                setProgress { gain(i,it.toDouble()); true }
                            }
                        }.pointerInput(i,enabled) {
                            detectTapGestures(onDoubleTap={ if(enabled) gain(i,0.0) },onTap={ selected=i })
                        }.pointerInput(i,enabled) {
                            if(enabled) detectVerticalDragGestures { change,_ ->
                                change.consume()
                                gain(i,12.0-24*(change.position.y-10.dp.toPx())/(size.height-20.dp.toPx()))
                            }
                        }) {
                            val pad=10.dp.toPx()
                            val y=center.y-value/12*(center.y-pad)
                            drawLine(color.copy(alpha=.15f),Offset(center.x,pad),Offset(center.x,size.height-pad),3.dp.toPx(),StrokeCap.Round)
                            drawLine(color,center,Offset(center.x,y),3.dp.toPx(),StrokeCap.Round)
                            when(tokens.equalizer) {
                                EqualizerStyle.ANALOG,EqualizerStyle.DIGITAL -> {
                                    for(tick in -12..12 step 3) {
                                        val ty=center.y-tick/12f*(center.y-pad)
                                        drawLine(color.copy(alpha=.35f),Offset(3.dp.toPx(),ty),Offset(if(tick%6==0) 10.dp.toPx() else 6.dp.toPx(),ty),1.dp.toPx())
                                    }
                                    val knob=Size(21.dp.toPx(),if(tokens.equalizer==EqualizerStyle.ANALOG) 15.dp.toPx() else 10.dp.toPx())
                                    drawRoundRect(tokens.colors.surfaceContainerHighest,Offset(center.x-knob.width/2,y-knob.height/2),knob,CornerRadius(2.dp.toPx()))
                                    drawRoundRect(color,Offset(center.x-knob.width/2,y-knob.height/2),knob,CornerRadius(2.dp.toPx()),style=Stroke(1.dp.toPx()))
                                    drawLine(color,Offset(center.x-knob.width*.36f,y),Offset(center.x+knob.width*.36f,y),2.dp.toPx())
                                }
                                EqualizerStyle.EXPRESSIVE -> drawRoundRect(color,Offset(center.x-8.dp.toPx(),y-11.dp.toPx()),Size(16.dp.toPx(),22.dp.toPx()),CornerRadius(8.dp.toPx()))
                                else -> drawCircle(color,7.dp.toPx(),Offset(center.x,y))
                            }
                        }
                        Text(hz(b.hz),style=MaterialTheme.typography.labelSmall.copy(fontFamily=tokens.numericFont),modifier=Modifier.clickable { selected=i }.padding(vertical=5.dp))
                    }
                }
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                TextButton({ gain(selected,band.gain-.5) },enabled=!band.pass() && band.hz<rate*.499) { Text("−0.5") }
                Text("${hz(band.hz)} Hz · "+when {
                    band.hz>=rate*.499 -> tr(R.string.ui_unavailable_109)
                    band.pass()->band.mode.name
                    else->"%.1f dB".format(band.gain)
                },fontSize=13.sp)
                TextButton({ gain(selected,band.gain+.5) },enabled=!band.pass() && band.hz<rate*.499) { Text("+0.5") }
            }
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                TextButton({ name=""; action=tr(R.string.ui_save_45) }) { Text(tr(R.string.ui_save_45)) }
                TextButton({ importFile.launch(arrayOf("application/json","text/plain","application/octet-stream")) }) { Text(tr(R.string.ui_import_86)) }
                TextButton({ export.launch("Saturn-Preset.json") }) { Text(tr(R.string.ui_export_87)) }
            }
            if(problem.isNotBlank()) Text(problem)
            if(chosen!=null) Row(Modifier.horizontalScroll(rememberScrollState())) {
                TextButton({ bus.save(custom+(editing to tone)) }) { Text(tr(R.string.ui_refresh_12)) }
                TextButton({ name=editing; action=tr(R.string.ui_rename_91) }) { Text(tr(R.string.ui_rename_91)) }
                TextButton({ name="$editing 2"; action=tr(R.string.ui_duplicate_92) }) { Text(tr(R.string.ui_duplicate_92)) }
                TextButton({ action=tr(R.string.ui_delete_93) }) { Text(tr(R.string.ui_delete_93)) }
            }
            TextButton({ advanced=!advanced }) { Text(if(advanced) tr(R.string.ui_advanced_settings_96) else tr(R.string.ui_advanced_settings_95)) }
            if(advanced) {
                Toggle(tr(R.string.ui_profiles_by_device_type_97),auto,bus::automatic)
                Adjust(tr(R.string.ui_preamp_db_98),tone.pre,-12.0,12.0,.5) { bus.set(tone.copy(pre=it)) }
                Adjust(tr(R.string.ui_bass_db_99),tone.bass,0.0,9.0,.5) { bus.set(tone.copy(bass=it)) }
                if(channels==2) {
                Toggle(tr(R.string.ui_mono_100),tone.mono) { bus.set(tone.copy(mono=it)) }
                if(!tone.mono) Adjust(tr(R.string.ui_stereo_width_101),tone.width,0.0,2.0,.05) { bus.set(tone.copy(width=it)) }
                Adjust(tr(R.string.ui_balance_l_r_102),tone.balance,-1.0,1.0,.05) { bus.set(tone.copy(balance=it)) }
                } else Text(tr(R.string.ui_balance_and_width_require_stereo_103),fontSize=12.sp)
                Toggle(tr(R.string.ui_loudness_104),tone.loud) { bus.set(tone.copy(loud=it)) }
                Toggle(tr(R.string.ui_automatic_headroom_105),tone.safe) { bus.set(tone.copy(safe=it)) }
                Text(tr(R.string.ui_peak_limiter_is_always_active_during_processing_106),fontSize=12.sp)
                TextButton({ param=!param }) { Text(tr(R.string.parametric_band,selected+1)) }
                if(param) {
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        Mode.entries.forEach { mode ->
                            FilterChip(band.mode==mode,{ update(selected,band.copy(mode=mode)) },{ Text(mode.name) })
                        }
                    }
                    Text(tr(R.string.frequency_label,band.hz.roundToInt()))
                    Slider(log10(band.hz/20).toFloat(),{
                        update(selected,band.copy(hz=(20*10.0.pow(it.toDouble())).roundToInt().coerceIn(20,20000).toDouble()))
                    },valueRange=0f..3f)
                    Adjust("Q",band.q,.3,8.0,.05) { update(selected,band.copy(q=it)) }
                    if(!band.pass()) Adjust(tr(R.string.ui_gain_db_107),band.gain,-12.0,12.0,.5) { gain(selected,it) }
                    TextButton({ update(selected,Band(centers[selected].toDouble())) }) { Text(tr(R.string.ui_reset_band_108)) }
                }
            }
        }
    }
    if(action.isNotEmpty()) AlertDialog({ action="" },title={ Text(action) },text={
        if(action==tr(R.string.ui_delete_93)) Text(editing) else OutlinedTextField(name,{ name=it.take(48) },singleLine=true,label={ Text(tr(R.string.ui_preset_name_94)) })
    },confirmButton={
        val key=name.trim()
        TextButton({
            if(action==tr(R.string.ui_delete_93)) { bus.save(custom-editing); editing="" }
            else {
                val rename=action==tr(R.string.ui_rename_91)
                val copy=if(rename || action==tr(R.string.ui_duplicate_92)) chosen ?: tone else tone
                bus.save((if(rename) custom-editing else custom)+(key to copy))
                editing=key
            }
            action=""
        },enabled=action==tr(R.string.ui_delete_93) || (key.isNotEmpty() && key !in presets && key !in custom)) { Text(action) }
    },dismissButton={ TextButton({ action="" }) { Text(tr(R.string.ui_cancel_20)) } })
}

@Composable
private fun Toggle(label:String,checked:Boolean,set:(Boolean)->Unit) {
    Row(verticalAlignment=Alignment.CenterVertically) {
        Text(label,Modifier.weight(1f))
        Switch(checked,set)
    }
}

@Composable
private fun Adjust(label:String,n:Double,low:Double,high:Double,step:Double,set:(Double)->Unit) {
    Text("$label   %.2f".format(n))
    Slider(n.toFloat(),{ set((round(it/step)*step).coerceIn(low,high)) },valueRange=low.toFloat()..high.toFloat())
}

@Composable
private fun Graph(curve:Curve,selected:Int,select:(Int)->Unit,gain:(Int,Double)->Unit) {
    val tokens=designTokens
    val ink=MaterialTheme.colorScheme.primary
    val surface=MaterialTheme.colorScheme.surface
    val bands=curve.tone.bands
    val hz=bands.map { it.hz }
    val points=remember(curve) { List(181) { i ->
        val frequency=20*10.0.pow(i/60.0)
        if(frequency>=curve.rate*.5) null else curve.db(frequency).coerceIn(-15.0,15.0).toFloat()
    } }
    fun x(freq:Double)=log10(freq/20).toFloat()/3
    fun nearest(f:Float)=hz.indices.minBy { abs(f-x(hz[it])) }
    Canvas(Modifier.fillMaxWidth().height(186.dp).clip(tokens.shapes.medium).background(surface)
        .then(if(tokens.border) Modifier.border(1.dp,tokens.colors.outline,tokens.shapes.medium) else Modifier)
        .padding(horizontal=10.dp,vertical=12.dp)
        .pointerInput(hz) {
            detectTapGestures(onTap={ select(nearest(it.x/size.width)) },onDoubleTap={ gain(nearest(it.x/size.width),0.0) })
        }.pointerInput(hz,curve.rate) {
            var i=0
            detectDragGestures(onDragStart={ i=nearest(it.x/size.width); select(i) }) { change,_ ->
                change.consume()
                if(hz[i]<curve.rate*.499) gain(i,15.0-30*change.position.y/size.height)
            }
        }) {
        for(db in -12..12 step 6) {
            val y=center.y-db*size.height/30
            drawLine(ink.copy(alpha=if(db==0) .28f else .1f),Offset(0f,y),Offset(size.width,y))
        }
        if(tokens.equalizer==EqualizerStyle.DIGITAL || tokens.equalizer==EqualizerStyle.ANALOG) {
            for(freq in listOf(20.0,50.0,100.0,200.0,500.0,1000.0,2000.0,5000.0,10000.0,20000.0)) {
                val px=x(freq)*size.width
                drawLine(ink.copy(alpha=.13f),Offset(px,0f),Offset(px,size.height))
            }
        }
        val path=Path()
        points.forEachIndexed { i,db ->
            if(db!=null) {
                val y=center.y-db*size.height/30
                if(i==0) path.moveTo(0f,y) else path.lineTo(i*size.width/180,y)
            }
        }
        drawPath(path,ink,style=Stroke(2.dp.toPx()))
        bands.forEachIndexed { i,b ->
            if(b.hz<curve.rate*.499) {
                val point=Offset(x(b.hz)*size.width,center.y-(if(b.pass()) curve.db(b.hz).coerceIn(-15.0,15.0) else b.gain).toFloat()*size.height/30)
                drawCircle(ink,if(i==selected) 7.dp.toPx() else 5.dp.toPx(),point)
                if(i!=selected) drawCircle(surface,3.dp.toPx(),point)
            }
        }
    }
}
