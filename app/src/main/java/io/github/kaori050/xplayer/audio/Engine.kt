package io.github.kaori050.xplayer.audio

import java.nio.ByteBuffer
import kotlin.math.*

// Each channel has independent transposed direct form II delay lines.
internal class Bank(val curve: Curve?, channels:Int) {
    private val filters=curve?.filters ?: emptyArray()
    private val z=DoubleArray(channels*filters.size*2)
    fun sample(input:Double,ch:Int):Double {
        var x=input
        var i=ch*filters.size*2
        for (f in filters) {
            val y=f.b0*x+z[i]
            z[i]=f.b1*x-f.a1*y+z[i+1]
            z[i+1]=f.b2*x-f.a2*y
            x=y
            i+=2
        }
        return x*(curve?.level ?: 1.0)
    }
    fun frame(values:DoubleArray) {
        val tone=curve?.tone ?: return
        for (i in values.indices) values[i]=sample(values[i],i)
        if(values.size==2) {
            val mid=(values[0]+values[1])*.5
            val side=if(tone.mono) 0.0 else (values[0]-values[1])*.5*tone.width
            values[0]=(mid+side)*min(1.0,1-tone.balance)
            values[1]=(mid-side)*min(1.0,1+tone.balance)
        }
    }
}

// Crossfade stable filter banks over 30 ms instead of moving poles through unstable regions.
class Engine(val rate:Int, val channels:Int) {
    private var active=Bank(null,channels)
    private var previous:Bank?=null
    private val current=DoubleArray(channels)
    private val old=DoubleArray(channels)
    private val frames=max(1,rate*30/1000)
    private var left=0
    private var gain=1.0
    private val release=1-exp(-1.0/(rate*.09))

    fun process(input:ByteBuffer,out:ByteBuffer,target:Curve?,floating:Boolean) {
        if (!input.hasRemaining()) return
        if(previous==null && target!==active.curve) {
            previous=active
            active=Bank(target,channels)
            left=frames
        }
        if(previous==null && active.curve==null) {
            out.put(input)
            return
        }
        while(input.hasRemaining()) {
            for(i in current.indices) current[i]=if(floating) input.float.toDouble() else input.short/32768.0
            val before=previous
            if(before!=null) current.copyInto(old)
            active.frame(current)
            if(before!=null) {
                before.frame(old)
                val t=left.toDouble()/frames
                for(i in current.indices) current[i]+=(old[i]-current[i])*t
                if(--left==0) previous=null
            }
            var peak=0.0
            for(x in current) peak=max(peak,abs(x))
            gain=min(gain+(1-gain)*release,.9999/max(.0001,peak))
            for(x in current) {
                val y=(x*gain).coerceIn(-1.0,1.0)
                if(floating) out.putFloat(y.toFloat())
                else out.putShort((y*32768).roundToInt().coerceIn(-32768,32767).toShort())
            }
            if(previous==null && active.curve==null) {
                gain=1.0
                out.put(input)
                return
            }
        }
    }
}
