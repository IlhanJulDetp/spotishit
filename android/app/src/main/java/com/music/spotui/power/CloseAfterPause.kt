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
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/**
 * Calls [close] when music has been paused for [AFTER_MS] in an app that the listener swiped away
 * while it played.
 *
 * The media library gives the foreground state up ten minutes after a pause, but its timer rests
 * while the phone sleeps. Android then lists the app as active for as long as the phone lies still,
 * which can be hours. An alarm also counts that time. One with a listener needs no permission.
 *
 * Used on the main thread only.
 */
class CloseAfterPause(context: Context, private val close: () -> Unit) {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val alarm = AlarmManager.OnAlarmListener { close() }
    private var swipedAway = false

    /** The listener swiped the app away while music played, or while a song loaded that may never play. */
    fun swipedAway() {
        swipedAway = true
        playbackChanged(false)
    }

    /** Called when playback starts or stops. */
    fun playbackChanged(playing: Boolean) {
        if (!swipedAway) return
        alarms.cancel(alarm)
        if (playing) return
        val at = SystemClock.elapsedRealtime() + AFTER_MS
        alarms.setExact(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, TAG, alarm, Handler(Looper.getMainLooper()))
    }

    /** Ends the wait, when the service ends. */
    fun stop() = alarms.cancel(alarm)

    companion object {
        private const val TAG = "SpotishitCloseAfterPause"

        /** Shortly before the library's own ten minutes: without the foreground state the alarm may not arrive. */
        internal const val AFTER_MS = 9L * 60L * 1000L + 30_000L
    }
}
