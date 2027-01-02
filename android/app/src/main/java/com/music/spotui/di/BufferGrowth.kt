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

/**
 * Notices whether audio still arrives for a player that waits for it, so that a slow connection
 * is not taken for a broken one. Used on one thread.
 */
internal class BufferGrowth(startedAt: Long) {
    private var end = -1L
    private var grewAt = startedAt

    /** Takes [bufferedMs], the end of the buffered audio, and returns how long ago it last moved forward. */
    fun sinceGrowth(now: Long, bufferedMs: Long): Long {
        // The first value, and a smaller one after another stream was opened, are starting points.
        if (end in 0 until bufferedMs) grewAt = now
        end = bufferedMs.coerceAtLeast(0L)
        return now - grewAt
    }

    companion object {
        /** A start is given more time while its last audio arrived within this time. */
        const val ARRIVING_MS = 2_000L
        private const val REBUFFER_LIMIT_MS = 12_000L
        private const val REBUFFER_SILENCE_MS = 7_000L
        private const val REBUFFER_MOST_MS = 60_000L

        /** With less audio left than this, no new audio for [DRY_MS] means that the song is about to stop. */
        private const val LOW_MS = 5_000L
        private const val DRY_MS = 3_000L

        /** With less audio left than this, a copy that is not as good is better than silence. */
        private const val LAST_MS = 2_000L
        private const val SHORTEST_LOOK_MS = 500L
        private const val LONGEST_LOOK_MS = 10_000L

        /**
         * How long a playing song with [aheadMs] of audio left can go without a look at its stream.
         * The looks are close together from [DRY_MS] before the audio can be low.
         */
        fun nextLookMs(aheadMs: Long): Long =
            (aheadMs - LOW_MS - DRY_MS).coerceIn(SHORTEST_LOOK_MS, LONGEST_LOOK_MS)

        /** Whether a playing song with [aheadMs] of audio left, the last of which arrived [sinceGrowthMs] ago, is about to stop. */
        fun runsDry(aheadMs: Long, sinceGrowthMs: Long): Boolean = aheadMs <= LOW_MS && isStuck(sinceGrowthMs)

        /** Whether that song has so little audio left that it cannot wait for its stream any longer. */
        fun isLastMoment(aheadMs: Long): Boolean = aheadMs <= LAST_MS

        /** Whether a stream whose last audio arrived [sinceGrowthMs] ago has stopped, rather than being slow or just asked for another part. */
        fun isStuck(sinceGrowthMs: Long): Boolean = sinceGrowthMs >= DRY_MS

        /** Whether a song that ran out of audio [elapsedMs] ago has failed, when the last audio arrived [sinceGrowthMs] ago. */
        fun rebufferFailed(elapsedMs: Long, sinceGrowthMs: Long): Boolean =
            elapsedMs >= REBUFFER_MOST_MS || elapsedMs >= REBUFFER_LIMIT_MS && sinceGrowthMs >= REBUFFER_SILENCE_MS
    }
}
