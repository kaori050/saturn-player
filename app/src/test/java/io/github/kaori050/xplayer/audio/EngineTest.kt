package io.github.kaori050.xplayer.audio

import org.junit.Test
import org.junit.Assert.*
import kotlin.math.*
import java.nio.*
import org.json.JSONObject

class EngineTest {
    @Test fun responseMatchesSignals() {
        for(rate in listOf(16000,44100,48000,96000)) for(mode in Mode.entries) {
            val band=Band(1000.0,6.0,.707,mode)
            val curve=Curve(Tone(bands=Tone().bands.mapIndexed { i,b -> if(i==5) band else b },safe=false),rate)
            for(hz in listOf(125.0,1000.0,4000.0)) {
                val bank=Bank(curve,1)
                var power=0.0
                for(i in 0 until rate) {
                    val y=bank.sample(sin(2*PI*i*hz/rate),0)
                    if(i>=rate/2) power+=y*y
                }
                val measured=10*log10(4*power/rate)
                assertEquals(curve.db(hz),measured,.01)
                if(hz==1000.0) assertEquals(when(mode) {
                    Mode.Peak->6.0
                    Mode.HighShelf,Mode.LowShelf->3.0
                    else-> -3.012
                },measured,.02)
            }
        }
    }
    @Test fun presetsAndStress() {
        assertEquals(25,presets.values.toSet().size)
        for(tone in presets.values) assertEquals(tone,Tone.read(JSONObject(tone.json().toString())))
        val dsp=Engine(44100,2)
        val input=ByteBuffer.allocate(4096*8).order(ByteOrder.nativeOrder())
        val output=ByteBuffer.allocate(input.capacity()).order(ByteOrder.nativeOrder())
        for(tone in presets.values+Mode.entries.map { mode ->
            Tone(bands=centers.map { Band(it.toDouble(),12.0,8.0,mode) },pre=12.0,width=2.0,safe=false)
        }) {
            input.clear()
            output.clear()
            repeat(4096) { input.putFloat(sin(it*.14).toFloat()).putFloat(cos(it*.01).toFloat()) }
            input.flip()
            dsp.process(input,output,Curve(tone,44100),true)
            output.flip()
            while(output.hasRemaining()) assertTrue(abs(output.float)<=1f)
        }
    }
    @Test fun pcmBypassAndStereo() {
        val a=ByteBuffer.allocate(16000).order(ByteOrder.nativeOrder())
        val b=ByteBuffer.allocate(a.capacity()).order(ByteOrder.nativeOrder())
        repeat(4000) { a.putShort(12000).putShort(-12000) }
        a.flip()
        val dsp=Engine(48000,2)
        dsp.process(a,b,null,false)
        assertArrayEquals(a.array(),b.array())
        a.rewind()
        b.clear()
        dsp.process(a,b,Curve(Tone(mono=true),48000),false)
        assertEquals(0,b.getShort(b.capacity()-2).toInt())
    }
    @Test fun rejectsBadData() {
        assertThrows(IllegalArgumentException::class.java) { Band(20.0,Double.NaN) }
        assertThrows(IllegalArgumentException::class.java) { Band(20.0,q=0.0) }
    }
}
