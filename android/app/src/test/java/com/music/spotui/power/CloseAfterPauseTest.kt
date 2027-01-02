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

package com.music.spotui.power

import android.app.AlarmManager
import android.app.Application
import android.os.Looper
import android.os.SystemClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import java.time.Duration

/** The app that was swiped away while music played closes some time after a pause, and not before. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class CloseAfterPauseTest {
    private val app = RuntimeEnvironment.getApplication()
    private val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
    private var closed = 0
    private val wait = CloseAfterPause(app) { closed++ }

    @Before
    fun alarmsGoOffByThemselves() = ShadowAlarmManager.setAutoSchedule(true)

    private fun pass(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

    @Test
    fun onlyAnAppThatWasSwipedAwayWaits() {
        wait.playbackChanged(true)
        wait.playbackChanged(false)
        assertTrue(alarms.scheduledAlarms.isEmpty())
    }

    @Test
    fun theWaitBeginsWithEachPauseAndEndsWithMusic() {
        wait.swipedAway()
        wait.playbackChanged(true)
        assertTrue(alarms.scheduledAlarms.isEmpty())

        wait.playbackChanged(false)
        val alarm = alarms.scheduledAlarms.single()
        assertEquals(AlarmManager.ELAPSED_REALTIME_WAKEUP, alarm.getType())
        assertEquals(SystemClock.elapsedRealtime() + CloseAfterPause.AFTER_MS, alarm.triggerAtMs)

        pass(CloseAfterPause.AFTER_MS / 2)
        wait.playbackChanged(true)
        pass(CloseAfterPause.AFTER_MS)
        assertEquals(0, closed)

        wait.playbackChanged(false)
        pass(CloseAfterPause.AFTER_MS)
        assertEquals(1, closed)
    }

    @Test
    fun aSongThatNeverStartsDoesNotKeepTheApp() {
        wait.swipedAway()
        pass(CloseAfterPause.AFTER_MS)
        assertEquals(1, closed)
    }

    @Test
    fun theWaitEndsWithTheService() {
        wait.swipedAway()
        wait.stop()
        assertTrue(alarms.scheduledAlarms.isEmpty())
    }
}
