/*
 * Spotishit - an open music player framework.
 * Copyright (C) 2026 Spotishit contributors. Portions are derived from the
 * upstream projects listed in NOTICE.md, whose authors retain their copyright.
 *
 * This file is part of Spotishit and is distributed under the terms of the
 * GNU Affero General Public License version 3. See LICENSE and NOTICE.md in
 * the project root. Spotishit is not affiliated with, endorsed by, or
 * sponsored by any music streaming service.
 */

package com.music.spotui.vibes

import android.content.Context
import android.content.res.Configuration
import com.music.spotui.ui.screens.PlayerRoom
import com.music.spotui.ui.screens.coverFills
import com.music.spotui.ui.screens.fadeStops
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The ready-made looks of Now Playing and the cover that fills the page. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlayerLookTest {
    private val context: Context = RuntimeEnvironment.getApplication()

    @Before
    fun load() {
        Vibes.load(context)
        Vibes.edit(context) { VibeSettings() }
        PageStyles.save(context, PageStyle())
    }

    @Test
    fun everyLookIsKeptAsItIs() {
        for (look in PlayerLook.ALL) assertEquals(look.name, look.page, PageStyle.decode(look.page.encode()))
        val own = PageStyle(coverFills = true, coverFade = 20, coverReach = 70, saveShape = SaveShape.HEART, modes = ModeButtons.OFF, volume = true)
        assertEquals(own, PageStyle.decode(own.encode()))
    }

    @Test
    fun aChosenLookIsInUseAndLeavesTheOtherPagesAlone() {
        PageStyles.save(context, PageStyle(columns = 4, titleFont = "figtree"))
        for (look in PlayerLook.ALL) {
            look.apply(context)
            assertEquals(listOf(look.name), PlayerLook.ALL.filter { it.inUse() }.map { it.name })
            assertEquals(4, PageStyles.saved.columns)
            assertEquals("figtree", PageStyles.saved.titleFont)
        }
    }

    @Test
    fun aRecordStaysOnItsCardUntilALookThatFillsThePage() {
        Vibes.edit(context) { it.copy(art = Art.VINYL) }
        PlayerLook.ALL.first().apply(context)
        assertEquals(Art.VINYL, Vibes.saved.art)
        PlayerLook.IMMERSIVE.apply(context)
        assertEquals(Art.STILL, Vibes.saved.art)
    }

    @Test
    fun theCoverFillsPagesThatAreHigherThanWide() {
        fun fills(width: Int, height: Int, wide: Boolean = false, sideBySide: Boolean = false, column: Boolean = false, style: PageStyle = PlayerLook.IMMERSIVE.page, art: Art = Art.STILL) = Configuration().run {
            screenWidthDp = width
            screenHeightDp = height
            coverFills(style, VibeSettings(art = art), PlayerRoom(wide, compact = false, sideBySide), this, column)
        }
        assertTrue(fills(411, 890))
        assertTrue(fills(700, 840, wide = true))
        assertFalse(fills(890, 411, sideBySide = true))
        assertFalse(fills(1280, 800, wide = true))
        assertTrue(fills(1280, 800, wide = true, column = true))
        assertFalse(fills(411, 890, style = PageStyle()))
        assertFalse(fills(411, 890, art = Art.VINYL))
    }

    @Test
    fun theFadeGoesFromFullToNothing() {
        for (fade in listOf(10, 45, 100)) {
            val stops = fadeStops(fade)
            assertEquals(1f - fade / 100f, stops.first().first, 0.001f)
            assertEquals(1f, stops.first().second.alpha, 0.01f)
            assertEquals(1f, stops.last().first, 0.001f)
            assertEquals(0f, stops.last().second.alpha, 0.01f)
            assertTrue(stops.toList().zipWithNext().all { (a, b) -> a.first < b.first && a.second.alpha > b.second.alpha })
        }
    }
}
