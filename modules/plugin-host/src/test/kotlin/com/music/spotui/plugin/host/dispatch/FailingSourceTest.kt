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
package com.music.spotui.plugin.host.dispatch

import com.music.spotui.plugin.host.dispatch.SourceTimings.Outcome
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Verifies when a source counts as one that keeps failing, and when as one that works. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FailingSourceTest {
    private var now = 1_800_000_000_000L
    private val timings = SourceTimings(null) { now }

    /** [count] songs, four hours apart, that [broken] ends with [outcome] and, with [others], another source plays. */
    private fun songs(count: Int, outcome: Outcome, others: Boolean = true) = repeat(count) {
        now += 4L * 60 * 60 * 1000
        timings.record("broken", true, outcome, 900)
        if (others) timings.record("fine", true, Outcome.SERVED, 700)
    }

    @Test
    fun aSourceThatFailsForDaysWhileOthersPlayKeepsFailing() {
        songs(SourceTimings.BROKEN_FAILURES, Outcome.FAILED)
        assertTrue(timings.keepsFailing("broken"))
        assertFalse(timings.keepsFailing("fine"))
        assertTrue(timings.worksNow("fine"))
        assertFalse(timings.worksNow("broken"))
    }

    @Test
    fun aLostConnectionIsNotTheSourcesFault() {
        songs(SourceTimings.BROKEN_FAILURES, Outcome.FAILED, others = false)
        assertFalse(timings.keepsFailing("broken"))
    }

    @Test
    fun oneSongMissingSongsOrAShortOutageAreNoReasonToRemoveIt() {
        songs(SourceTimings.BROKEN_FAILURES, Outcome.MISSING)
        assertFalse(timings.keepsFailing("broken"))
        repeat(SourceTimings.BROKEN_FAILURES) { timings.record("outage", true, Outcome.FAILED, 900) }
        assertFalse(timings.keepsFailing("outage"))
        songs(SourceTimings.BROKEN_FAILURES, Outcome.FAILED)
        timings.record("broken", false, Outcome.SERVED, 900)
        assertFalse(timings.keepsFailing("broken"))
    }

    @Test
    fun anUpdateStartsAnew() {
        songs(SourceTimings.BROKEN_FAILURES, Outcome.FAILED)
        timings.forgetRefusals("broken")
        assertFalse(timings.keepsFailing("broken"))
    }
}
