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

import com.music.spotui.downloads.DownloadSources
import com.music.spotui.plugin.host.PluginHostError
import com.music.spotui.stream.Lang
import com.music.spotui.stream.SourceError

/**
 * What the sources asked for one song said about it, so that the message about a song that does not
 * play gives the reason. Another song, or a new start of the same one, begins anew. Main thread.
 */
internal class FailureReasons {
    private var query = ""
    private val said = LinkedHashMap<String, SourceError>()

    /** A new start of the song of [query]. */
    fun begin(query: String) {
        this.query = query
        said.clear()
    }

    /** The source [providerId] did not play the song of [query]; what it said that tells more stays. */
    fun note(query: String, providerId: String, error: SourceError) {
        if (query != this.query) begin(query)
        val before = said[providerId]
        if (before == null || error.weight >= before.weight) said[providerId] = error
    }

    /** No source played the song of [query], as [error] tells of each that was asked. */
    fun note(query: String, error: PluginHostError) {
        when (error) {
            is PluginHostError.AllProvidersFailed ->
                error.attempts.forEach { note(query, it.providerId, SourceError.of(it.error, it.providerId)) }
            is PluginHostError.PinnedUnavailable -> note(query, error.pluginId, SourceError.of(error, error.pluginId))
            else -> note(query, "", SourceError.of(error, ""))
        }
    }

    /**
     * Why the song of [query] does not play, in the app's language, or null when no source said
     * anything: the reason of the source that came closest to playing it, the first in the order among
     * equals. Sources that do not have the song are not named one by one.
     */
    fun text(query: String): String? {
        if (query != this.query) return null
        val (providerId, error) = said.entries.maxByOrNull { it.value.weight } ?: return null
        if (error.weight == SourceError.LACKS) return Lang.t("No source has this track")
        return if (providerId.isEmpty()) error.words else error.notice(DownloadSources.nameOf(providerId))
    }
}
