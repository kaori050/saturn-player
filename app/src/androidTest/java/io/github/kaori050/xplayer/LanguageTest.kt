package io.github.kaori050.xplayer

import android.content.res.Configuration
import androidx.test.platform.app.InstrumentationRegistry
import java.util.Locale
import org.junit.Test

class LanguageTest {
    @Test fun nineLanguageResources() {
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val expected=mapOf("en" to "My music","fr" to "Ma musique","de" to "Meine Musik",
            "zh-CN" to "我的音乐","es" to "Mi música","uk" to "Моя музика","ja" to "マイミュージック",
            "it" to "La mia musica","ru" to "Моя музыка")
        expected.forEach { (tag,label) ->
            val locale=ctx.createConfigurationContext(Configuration(ctx.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) })
            check(locale.getString(R.string.ui_my_music_0)==label)
            check(locale.getString(R.string.ui_about_143).isNotBlank())
            for(id in listOf(R.string.theme_gallery,R.string.theme_saturn_description,R.string.theme_classic_description,
                R.string.theme_material_description,R.string.theme_cd_description,R.string.theme_turntable_description,R.string.theme_vinyl_description)) {
                val localized=locale.getString(id)
                check(localized.isNotBlank())
                if(tag!="en") {
                    val english=ctx.createConfigurationContext(Configuration(ctx.resources.configuration).apply { setLocale(Locale.ENGLISH) })
                    check(localized!=english.getString(id))
                }
            }
        }
    }
}
