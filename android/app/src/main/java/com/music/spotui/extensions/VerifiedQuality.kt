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
package com.music.spotui.extensions

import android.content.Context
import android.content.SharedPreferences
import com.music.spotui.lossless.LosslessVerdict
import com.music.spotui.plugin.api.PluginContract
import com.music.spotui.plugin.host.registry.ProviderDefaults
import java.util.concurrent.ConcurrentHashMap

/**
 * Which extensions really return lossless, high-resolution or Dolby Atmos audio.
 *
 * What an extension says about itself is not checked by anyone, so the app counts the songs whose
 * audio it measured ([com.music.spotui.lossless.LosslessCheck]) or, for Dolby Atmos, whose stream
 * carries it. An extension counts once [NEEDED] different songs were verified on this phone, or on
 * [PHONES_NEEDED] phones that take part in Top charts ([ExtensionCharts]). The songs are kept on the
 * phone only; the charts are told the id of the extension and nothing about the songs.
 */
object VerifiedQuality {
    /** Different songs that have to be verified. */
    const val NEEDED = 3

    /** Phones on which an extension has to be verified before it counts on all others. */
    const val PHONES_NEEDED = 3L

    private const val PREFS = "spotishit_verified_quality"
    private const val HIRES = PluginContract.Quality.HIRES
    private const val LOSSLESS = PluginContract.Quality.LOSSLESS
    private const val ATMOS = PluginContract.Quality.ATMOS

    /** The verified songs by "quality|extension", at most [NEEDED] of each. */
    private val songs = ConcurrentHashMap<String, Set<String>>()
    @Volatile private var prefs: SharedPreferences? = null

    /** Reads what was verified earlier and tells the plugin host about it. */
    fun install(context: Context) {
        val app = context.applicationContext
        val stored = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        for ((key, value) in stored.all) (value as? Set<*>)?.let { songs[key] = it.filterIsInstance<String>().toSet() }
        prefs = stored
        ProviderDefaults.verified = { id, tier -> isVerified(id, tier) || ExtensionCharts.phones(app, id, tier) >= PHONES_NEEDED }
    }

    /** True when [NEEDED] songs of [providerId] in [quality] were verified on this phone. */
    private fun isVerified(providerId: String, quality: String): Boolean =
        songs["$quality|$providerId"].orEmpty().size >= NEEDED

    /** The extensions of [ids] that this phone verified for [quality], for the charts. */
    fun verifiedOf(ids: Collection<String>, quality: String): List<String> = ids.filter { isVerified(it, quality) }

    /** Counts a song of the stream kept under [cacheKey] whose measured audio is [kind]. */
    fun note(cacheKey: String, kind: LosslessVerdict.Kind) {
        val (id, song) = sourceOf(cacheKey) ?: return
        note(id, song, kind)
    }

    /** Counts [song] of [providerId], whose measured audio is [kind]. */
    fun note(providerId: String, song: String, kind: LosslessVerdict.Kind) {
        when (kind) {
            LosslessVerdict.Kind.HIRES_VERIFIED -> { add(LOSSLESS, providerId, song); add(HIRES, providerId, song) }
            LosslessVerdict.Kind.VERIFIED -> add(LOSSLESS, providerId, song)
            else -> Unit
        }
    }

    /** Counts a song of the stream kept under [cacheKey] that plays in Dolby Atmos. */
    fun noteAtmos(cacheKey: String) {
        val (id, song) = sourceOf(cacheKey) ?: return
        add(ATMOS, id, song)
    }

    private fun add(quality: String, providerId: String, song: String) {
        if (providerId.isBlank() || song.isBlank() || providerId == ProviderDefaults.DIRECT_ID) return
        val key = "$quality|$providerId"
        synchronized(songs) {
            val known = songs[key].orEmpty()
            if (known.size >= NEEDED || song in known) return
            val next = known + song
            songs[key] = next
            prefs?.edit()?.putStringSet(key, next)?.apply()
        }
    }

    /** The extension and the song of a stream's cache key or of its track key, or null for other keys. */
    internal fun sourceOf(key: String): Pair<String, String>? {
        val parts = key.split('|', limit = 5)
        if (parts.size < 5 || parts[0] != "extension" && parts[0] != "track") return null
        return (parts[1] to parts[3]).takeIf { parts[1].isNotBlank() && parts[3].isNotBlank() }
    }

    /**
     * The highest quality of [listing] in the app's words, or null for an extension that has no
     * songs. Hi-Res and Dolby Atmos are named only when they were verified.
     */
    fun highest(listing: ExtensionListing): String? = when {
        ExtensionFeature.Play !in listing.features && ExtensionFeature.Download !in listing.features -> null
        ProviderDefaults.verified(listing.id, ATMOS) -> "Dolby Atmos"
        isVerified(listing.id, HIRES) -> "Hi-Res"
        listing.lossless -> "Lossless"
        else -> "High"
    }

    /** Forgets everything; for tests. */
    internal fun clearForTest() {
        songs.clear()
        prefs?.edit()?.clear()?.commit()
        prefs = null
        ProviderDefaults.verified = { _, _ -> false }
    }
}
