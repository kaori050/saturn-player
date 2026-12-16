package io.github.kaori050.xplayer.audio

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.flow.MutableStateFlow
import java.nio.ByteBuffer
import org.json.JSONObject

// Activity and service live in the same process. Only immutable snapshots cross threads.
object AudioBus {
    val rate=MutableStateFlow(48000)
    val channels=MutableStateFlow(0)
    val profile=MutableStateFlow("Общий")
    val tone=MutableStateFlow(Tone())
    val enabled=MutableStateFlow(false)
    val compare=MutableStateFlow(false)
    val custom=MutableStateFlow<Map<String,Tone>>(emptyMap())
    private lateinit var prefs:android.content.SharedPreferences
    private var automatic=false
    val auto=MutableStateFlow(false)
    private var device="Динамик"
    @Volatile private var output: Tone?=null
    fun current()=output

    fun init(context:Context) {
        if(::prefs.isInitialized) return
        prefs=context.applicationContext.getSharedPreferences("audio-v2",Context.MODE_PRIVATE)
        val data=runCatching { JSONObject(prefs.getString("custom","{}")!!) }.getOrDefault(JSONObject())
        custom.value=data.keys().asSequence().mapNotNull { name ->
            runCatching { name to Tone.read(data.getJSONObject(name)) }.getOrNull()
        }.toMap()
        automatic=prefs.getBoolean("auto",false)
        auto.value=automatic
        restore()
    }
    fun route(name:String) {
        if(device==name) return
        device=name
        if(automatic) restore()
    }
    fun automatic(value:Boolean) {
        automatic=value
        auto.value=value
        prefs.edit().putBoolean("auto",value).apply()
        restore()
    }
    private fun restore() {
        val key=if(automatic) device else "Общий"
        profile.value=key
        compare.value=false
        tone.value=runCatching { Tone.read(JSONObject(prefs.getString(key,"")!!)) }.getOrDefault(Tone())
        enabled.value=prefs.getBoolean("on:$key",false)
        publish()
    }
    private fun publish() {
        output=if(enabled.value && !compare.value) tone.value else null
    }
    fun bypass(value:Boolean) {
        compare.value=value
        publish()
    }
    fun set(value:Tone,on:Boolean=true) {
        tone.value=value
        enabled.value=on
        compare.value=false
        publish()
        val key=profile.value
        prefs.edit().putString(key,value.json().toString()).putBoolean("on:$key",on).apply()
    }
    fun save(items:Map<String,Tone>) {
        custom.value=items
        prefs.edit().putString("custom",JSONObject(items.mapValues { it.value.json() }).toString()).apply()
    }
}

@UnstableApi
class ToneProcessor:BaseAudioProcessor() {
    private var engine:Engine?=null
    private var last:Tone?=null
    private var curve:Curve?=null
    override fun onConfigure(inputAudioFormat:AudioFormat):AudioFormat =
        if(inputAudioFormat.encoding==C.ENCODING_PCM_16BIT || inputAudioFormat.encoding==C.ENCODING_PCM_FLOAT)
            inputAudioFormat else AudioFormat.NOT_SET
    override fun onFlush(streamMetadata:androidx.media3.common.audio.AudioProcessor.StreamMetadata) {
        last=null
        curve=null
        engine=if(inputAudioFormat.sampleRate>0 && inputAudioFormat.channelCount>0)
            Engine(inputAudioFormat.sampleRate,inputAudioFormat.channelCount) else null
    }
    override fun queueInput(inputBuffer:ByteBuffer) {
        // Media3 polls the pipeline with the same EMPTY_BUFFER used by BaseAudioProcessor.
        if (!inputBuffer.hasRemaining()) return
        val dsp=checkNotNull(engine)
        if(AudioBus.rate.value!=dsp.rate) AudioBus.rate.value=dsp.rate
        if(AudioBus.channels.value!=dsp.channels) AudioBus.channels.value=dsp.channels
        val next=AudioBus.current()
        if(last!==next) {
            curve=next?.let { Curve(it,dsp.rate) }
            last=next
        }
        val out=replaceOutputBuffer(inputBuffer.remaining())
        dsp.process(inputBuffer,out,curve,inputAudioFormat.encoding==C.ENCODING_PCM_FLOAT)
        out.flip()
    }
}
