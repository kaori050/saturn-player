package io.github.kaori050.xplayer.audio

import kotlin.math.*
import org.json.JSONArray
import org.json.JSONObject

val centers = listOf(31,62,125,250,500,1000,2000,4000,8000,16000)
enum class Mode { Peak, LowShelf, HighShelf, HighPass, LowPass }

data class Band(val hz: Double, val gain: Double = 0.0, val q: Double = 1.4, val mode: Mode = Mode.Peak) {
    init { require(hz in 20.0..20000.0 && gain in -12.0..12.0 && q in 0.3..8.0) }

    // RBJ cookbook coefficients normalized by a0. Bypass bands above Nyquist.
    fun filter(rate: Int): Filter {
        if (hz >= rate * .499) return Filter()
        val w = 2 * PI * hz / rate
        val c = cos(w)
        val a = 10.0.pow(gain / 40)
        val alpha = sin(w) / (2*q)
        val s = 2 * sqrt(a) * alpha
        val u = a + 1
        val v = a - 1
        fun norm(b0: Double,b1: Double,b2: Double,a0: Double,a1: Double,a2: Double) =
            Filter(b0/a0,b1/a0,b2/a0,a1/a0,a2/a0)
        return when(mode) {
            Mode.Peak -> norm(1+alpha*a,-2*c,1-alpha*a,1+alpha/a,-2*c,1-alpha/a)
            Mode.LowPass -> norm((1-c)/2,1-c,(1-c)/2,1+alpha,-2*c,1-alpha)
            Mode.HighPass -> norm((1+c)/2,-1-c,(1+c)/2,1+alpha,-2*c,1-alpha)
            Mode.LowShelf -> norm(a*(u-v*c+s),2*a*(v-u*c),a*(u-v*c-s),u+v*c+s,-2*(v+u*c),u+v*c-s)
            Mode.HighShelf -> norm(a*(u+v*c+s),-2*a*(v+u*c),a*(u+v*c-s),u-v*c+s,2*(v-u*c),u-v*c-s)
        }
    }
}

data class Filter(val b0:Double=1.0,val b1:Double=0.0,val b2:Double=0.0,val a1:Double=0.0,val a2:Double=0.0) {
    fun db(w: Double): Double {
        fun power(x:Double,y:Double,z:Double):Double {
            val r = x + y*cos(w) + z*cos(2*w)
            val i = y*sin(w) + z*sin(2*w)
            return max(1e-30,r*r+i*i)
        }
        return 10*log10(power(b0,b1,b2)/power(1.0,a1,a2))
    }
}

data class Tone(
    val bands: List<Band> = centers.map { Band(it.toDouble()) },
    val pre: Double = 0.0, val bass: Double = 0.0, val width: Double = 1.0,
    val balance: Double = 0.0, val mono: Boolean = false,
    val loud: Boolean = false, val safe: Boolean = true
) {
    init { require(bands.size==10 && pre in -12.0..12.0 && bass in 0.0..9.0 &&
        width in 0.0..2.0 && balance in -1.0..1.0) }
    fun json() = JSONObject().put("version",1).put("bands",JSONArray(bands.map {
        JSONArray(listOf(it.hz,it.gain,it.q,it.mode.name))
    })).put("pre",pre).put("bass",bass).put("width",width).put("balance",balance)
        .put("mono",mono).put("loud",loud).put("safe",safe)

    companion object {
        fun read(o:JSONObject):Tone {
            require(o.getInt("version")==1)
            val arr=o.getJSONArray("bands")
            require(arr.length()==10)
            return Tone(List(10) {
                val b=arr.getJSONArray(it)
                Band(b.getDouble(0),b.getDouble(1),b.getDouble(2),Mode.valueOf(b.getString(3)))
            },o.getDouble("pre"),o.getDouble("bass"),o.getDouble("width"),o.getDouble("balance"),
                o.getBoolean("mono"),o.getBoolean("loud"),o.getBoolean("safe"))
        }
    }
}

class Curve(val tone:Tone, val rate:Int) {
    val filters = buildList {
        addAll(tone.bands)
        add(Band(105.0,tone.bass,.707,Mode.LowShelf))
        if (tone.loud) {
            add(Band(160.0,3.0,.707,Mode.LowShelf))
            add(Band(6500.0,1.5,.707,Mode.HighShelf))
        }
    }.map { it.filter(rate) }.filter { it.b0!=1.0 || it.b1!=it.a1 || it.b2!=it.a2 }.toTypedArray()
    fun db(hz:Double) = filters.sumOf { it.db(2*PI*hz/rate) }
    private val peak = if (!tone.safe) 0.0 else (0..256).maxOf {
        db(10.0*(rate/20.0).pow(it/256.0))
    }.coerceAtLeast(0.0)
    val trim = if (tone.safe) max(0.0,peak+tone.pre+20*log10(if(tone.mono) 1.0 else max(1.0,tone.width))) else 0.0
    val level = 10.0.pow((tone.pre-trim)/20)
}

val presets = linkedMapOf<String,Tone>().apply {
    fun preset(name:String,vararg gain:Int) {
        put(name,Tone(centers.mapIndexed { i,f -> Band(f.toDouble(),gain[i].toDouble()) }))
    }
    preset("Flat",0,0,0,0,0,0,0,0,0,0)
    preset("Bass Boost",4,5,3,1,0,0,0,0,0,0)
    preset("Deep Bass",6,4,1,0,-1,0,0,0,0,0)
    preset("Treble Boost",0,0,0,0,0,0,1,2,4,3)
    preset("Vocal Boost",-3,-2,-1,0,1,2,3,2,0,-1)
    preset("Rock",2,3,2,-1,-2,0,2,3,2,1)
    preset("Metal",2,3,1,-2,-1,1,3,2,1,0)
    preset("Classical",1,1,0,0,0,0,0,1,2,2)
    preset("Jazz",1,2,2,0,-1,1,1,0,2,1)
    preset("Pop",0,2,1,-1,0,2,3,1,2,1)
    preset("Hip-Hop",4,4,2,0,-1,0,2,1,2,0)
    preset("Rap",3,3,1,-1,0,2,3,2,0,0)
    preset("Electronic",3,3,1,-1,-1,0,1,2,3,3)
    preset("EDM",4,4,2,-1,-2,-1,1,2,3,2)
    preset("Techno",3,5,2,-1,-2,0,0,1,2,1)
    preset("House",2,4,3,0,-1,0,1,1,2,2)
    preset("Phonk",5,4,2,0,-1,1,2,0,-2,-3)
    preset("Lo-Fi",0,2,2,1,0,0,-1,-2,-4,-6)
    preset("Acoustic",-1,0,1,1,0,1,2,2,1,1)
    preset("R&B",3,3,2,0,0,1,2,0,1,2)
    preset("Ambient",2,1,0,0,-1,-1,0,1,2,3)
    preset("Night Mode",-5,-4,-2,0,1,2,1,0,-2,-3)
    preset("Podcast",-6,-4,-2,-1,1,2,3,1,-1,-3)
    preset("Gaming",-3,-2,-1,0,1,1,3,3,1,0)
    preset("Synthwave",3,3,1,0,-1,-1,1,2,2,3)
}
