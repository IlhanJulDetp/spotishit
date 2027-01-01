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

package com.music.spotui.di

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** When a song that waits for audio is given up, and when its slow stream is waited for. */
class BufferGrowthTest {
    @Test
    fun onlyAudioThatArrivesCountsAsGrowth() {
        val growth = BufferGrowth(1_000L)
        assertEquals("the audio that was there is a starting point", 500L, growth.sinceGrowth(1_500L, 90_000L))
        assertEquals("another stream starts at its own end", 1_000L, growth.sinceGrowth(2_000L, 0L))
        assertEquals(0L, growth.sinceGrowth(2_500L, 300L))
        assertEquals(700L, growth.sinceGrowth(3_200L, 300L))
    }

    @Test
    fun aRebufferFailsWithoutNewAudioAndAtTheLatestAfterAMinute() {
        assertFalse(BufferGrowth.rebufferFailed(11_900L, 11_900L))
        assertTrue(BufferGrowth.rebufferFailed(12_000L, 12_000L))
        assertFalse(BufferGrowth.rebufferFailed(12_000L, 6_900L))
        assertFalse(BufferGrowth.rebufferFailed(40_000L, 500L))
        assertTrue(BufferGrowth.rebufferFailed(60_000L, 500L))
    }

    @Test
    fun aPlayingSongRunsDryOnlyWithLittleAudioLeftAndNothingNew() {
        assertFalse("enough is left", BufferGrowth.runsDry(5_001L, 20_000L))
        assertFalse("more arrives", BufferGrowth.runsDry(1_000L, 2_999L))
        assertTrue(BufferGrowth.runsDry(5_000L, 3_000L))
    }

    @Test
    fun aPlayingSongIsLookedAtMoreOftenWhenLittleAudioIsLeft() {
        assertEquals("a full buffer is left alone", 10_000L, BufferGrowth.nextLookMs(50_000L))
        assertEquals("the next look comes before the audio is low", 4_000L, BufferGrowth.nextLookMs(12_000L))
        assertEquals(500L, BufferGrowth.nextLookMs(2_000L))
    }

    @Test
    fun aStartWhoseAudioArrivesIsNotReplacedByAnotherSource() {
        assertTrue(PlaybackTransitionGuard.shouldFallBackEarly(8_000L, false, false))
        assertFalse(PlaybackTransitionGuard.shouldFallBackEarly(8_000L, false, false, arriving = true))
    }
}
