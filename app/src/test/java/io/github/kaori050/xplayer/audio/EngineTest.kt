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
    @Test fun bypassIsRestoredAfterFadeAndLowRateSkipsUnavailableBands() {
        val tone=Tone(bands=centers.map { Band(it.toDouble(),6.0) })
        val curve=Curve(tone,16000)
        assertEquals(8,curve.filters.size)
        val engine=Engine(16000,1)
        val src=ByteBuffer.allocate(4096).order(ByteOrder.nativeOrder())
        val dst=ByteBuffer.allocate(4096).order(ByteOrder.nativeOrder())
        repeat(2048) { src.putShort(if(it%2==0) Short.MIN_VALUE else Short.MAX_VALUE) }
        for (next in listOf(curve,null,null)) {
            src.rewind()
            dst.clear()
            engine.process(src,dst,next,false)
            assertFalse(src.hasRemaining())
        }
        assertArrayEquals(src.array(),dst.array())
    }

    @Test fun filtersRemainStableAtParameterLimits() {
        for(mode in Mode.entries) for(rate in listOf(8000,44100,192000)) {
            for(freq in listOf(20.0,rate*.498,20000.0).filter { it<=20000 }) {
                for(q in listOf(.3,8.0)) for(boost in listOf(-12.0,12.0)) {
                    val f=Band(freq,boost,q,mode).filter(rate)
                    // Jury stability criterion for the normalized second-order denominator.
                    assertTrue(abs(f.a2)<1 && 1+f.a1+f.a2>0 && 1-f.a1+f.a2>0)
                }
            }
        }
    }

    @Test fun sharedEmptyBufferIsANoOp() {
        val empty=ByteBuffer.allocateDirect(0)
        val engine=Engine(16000,1)
        engine.process(empty,empty,null,false)
        engine.process(empty,empty,Curve(Tone(),16000),false)
        assertEquals(0,empty.position())
    }

    @Test fun rejectsBadData() {
        assertThrows(IllegalArgumentException::class.java) { Band(20.0,Double.NaN) }
        assertThrows(IllegalArgumentException::class.java) { Band(20.0,q=0.0) }
    }
}
