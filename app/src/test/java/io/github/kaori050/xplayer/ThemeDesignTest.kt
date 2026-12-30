package io.github.kaori050.xplayer

import androidx.compose.ui.graphics.Color
import org.junit.Test
import org.junit.Assert.*

class ThemeDesignTest {
    @Test fun sixGlobalStylesHaveDistinctPalettesAndShapes() {
        for(dark in listOf(false,true)) {
            val tokens=PlayerStyle.entries.map { design(it,dark) }
            assertEquals(6,tokens.map { it.colors.background }.toSet().size)
            assertEquals(6,tokens.map { it.shapes.medium }.toSet().size)
            assertEquals(6,tokens.map { it.miniPlayer }.toSet().size)
            assertEquals(6,tokens.map { it.nowPlaying }.toSet().size)
            assertEquals(0,design(PlayerStyle.CLASSIC,dark).motion.duration)
        }
    }

    @Test fun textAndControlContrastForLightDarkAndExtremeArtwork() {
        for(style in PlayerStyle.entries) for(dark in listOf(false,true))
            for(art in listOf(null,Color.White,Color.Black,Color.Red,Color.Green,Color.Blue)) {
                val c=design(style,dark,art).colors
                for((fg,bg) in listOf(c.onBackground to c.background,c.onSurface to c.surface,
                    c.onSurfaceVariant to c.surfaceContainerHighest,c.onPrimary to c.primary,
                    c.onSecondaryContainer to c.secondaryContainer,c.onPrimaryContainer to c.primaryContainer)) {
                    assertTrue("$style dark=$dark art=$art fg=$fg bg=$bg",contrast(fg,bg)>=4.5f)
                }
                if(dark) assertEquals(Color.White,c.onSurface)
            }
    }

    @Test fun onlyArtworkAdaptiveStylesChangeTheirPalette() {
        PlayerStyle.entries.forEach { style ->
            val initial=design(style,false).colors.background
            val colorful=design(style,false,Color.Red).colors.background
            assertEquals(artworkAdaptive(style),initial!=colorful)
        }
    }
}
