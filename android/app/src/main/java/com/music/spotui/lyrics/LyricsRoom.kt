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

package com.music.spotui.lyrics

/**
 * Lyrics that are shown inside Now Playing reach below its controls, which may leave. [covered] is the height of
 * the lyrics, from their lower edge and in pixels, that lies below the controls now, and is read while drawing;
 * [coveredNext] is what it will be once the controls have arrived or left.
 */
class LyricsRoom(private val now: () -> Float, private val next: () -> Float) {
    fun covered(): Float = now()

    fun coveredNext(): Float = next()
}
