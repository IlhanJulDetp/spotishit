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
package com.music.spotui.ui.immersive

import androidx.compose.ui.graphics.vector.ImageVector
import com.music.spotui.ui.components.MenuGlyphs
import com.music.spotui.ui.drive.DriveMenuGlyph

/** What the list at the top of Your Library can lead to, in its standard order. Those not [usual] are off until they are switched on. */
internal enum class LibraryPlace(val title: String, val icon: ImageVector?, val usual: Boolean = true) {
    PLAYLISTS("Playlists", MenuGlyphs.Queue),
    ARTISTS("Artists", MenuGlyphs.Artist),
    ALBUMS("Albums", MenuGlyphs.Album),
    SONGS("Songs", MenuGlyphs.Notes),
    LIKED("Liked Songs", MenuGlyphs.Heart),
    DOWNLOADED("Downloaded", MenuGlyphs.Download),
    PODCASTS("Podcasts", MenuGlyphs.Microphone),
    LOCAL("Local", MenuGlyphs.Tablet),
    FOLDERS("Folders", MenuGlyphs.Folder, usual = false),
    SERVERS("Servers", null),
    DRIVE("Google Drive", DriveMenuGlyph, usual = false),
    CACHED("Cached", MenuGlyphs.Timer, usual = false),
    HISTORY("Listening history", MenuGlyphs.AlarmClock, usual = false),
}

/** A place in the list and whether it is [shown]. */
internal data class LibraryRow(val place: LibraryPlace, val shown: Boolean)

/** The list at the top of Your Library as it is stored: the names in their order, those that are off with a minus before them. */
internal object LibraryList {
    /** Every place in the order of [stored]. One that it does not name comes after those that stand before it in the standard order. */
    fun read(stored: String): List<LibraryRow> {
        val rows = stored.split(',').mapNotNull { part ->
            val name = part.trim().removePrefix("-")
            LibraryPlace.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }?.let { LibraryRow(it, !part.trim().startsWith("-")) }
        }.distinctBy { it.place }.toMutableList()
        LibraryPlace.entries.forEachIndexed { index, place ->
            if (rows.any { it.place == place }) return@forEachIndexed
            val before = LibraryPlace.entries.getOrNull(index - 1)
            rows.add(rows.indexOfFirst { it.place == before } + 1, LibraryRow(place, place.usual))
        }
        return rows
    }

    fun write(rows: List<LibraryRow>): String = rows.joinToString(",") { (if (it.shown) "" else "-") + it.place.name.lowercase() }

    /** Shows [place] or takes it off the list. */
    fun switch(stored: String, place: LibraryPlace): String = write(read(stored).map { if (it.place == place) it.copy(shown = !it.shown) else it })

    /** Moves [place] by [steps] among the places that are [available]; the others keep their neighbours. */
    fun move(stored: String, place: LibraryPlace, steps: Int, available: Set<LibraryPlace>): String {
        val rows = read(stored).toMutableList()
        val seen = rows.filter { it.place in available }
        val from = seen.indexOfFirst { it.place == place }
        val target = seen.getOrNull(from + steps)
        if (from < 0 || target == null || steps == 0) return stored
        val row = seen[from]
        rows.remove(row)
        rows.add(rows.indexOf(target) + if (steps > 0) 1 else 0, row)
        return write(rows)
    }
}
