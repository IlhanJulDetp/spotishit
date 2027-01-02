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

import com.music.spotui.lossless.LosslessVerdict.Kind
import com.music.spotui.plugin.api.PluginContract
import com.music.spotui.plugin.host.registry.ProviderDefaults
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Verifies that an extension counts as lossless after three different verified songs, and only then. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VerifiedQualityTest {
    private val id = "com.example.source"
    private fun key(song: String) = "extension|$id|lossless|spotify:track:$song|v1"

    @Before
    fun start() {
        VerifiedQuality.clearForTest()
        VerifiedQuality.install(RuntimeEnvironment.getApplication())
    }

    @After
    fun forget() = VerifiedQuality.clearForTest()

    @Test
    fun threeDifferentSongsAreNeeded() {
        repeat(5) { VerifiedQuality.note(key("a"), Kind.VERIFIED) }
        VerifiedQuality.note("track|$id|lossless|spotify:track:a|44100|2", Kind.VERIFIED)
        VerifiedQuality.note(key("b"), Kind.VERIFIED)
        VerifiedQuality.note(key("c"), Kind.LOSSY_SOURCE)
        assertFalse(ProviderDefaults.listedLossless(id))
        VerifiedQuality.note(key("d"), Kind.HIRES_VERIFIED)
        assertTrue(ProviderDefaults.listedLossless(id))
        assertFalse(ProviderDefaults.returnsAtmos(id, declared = false))
    }

    @Test
    fun whatWasVerifiedOutlivesARestartAndIsReportedWithoutTheSongs() {
        for (song in listOf("a", "b", "c")) VerifiedQuality.noteAtmos(key(song))
        VerifiedQuality.install(RuntimeEnvironment.getApplication())
        assertTrue(ProviderDefaults.returnsAtmos(id, declared = false))
        val body = ExtensionCharts.inventoryBody("ab".repeat(16), "test", listOf(id, "other"))
        assertEquals(id, JSONObject(body).getJSONObject("proven").getJSONArray("atmos").getString(0))
        assertEquals(0, JSONObject(body).getJSONObject("proven").getJSONArray("lossless").length())
        assertFalse(body.contains("spotify:track"))
    }

    @Test
    fun theChartsTellWhatOtherPhonesVerified() {
        val phones = ExtensionCharts.parsePhones("""{"extensions":[{"id":"$id","installs":9,"lossless":4,"atmos":0},{"id":"old","installs":2}]}""")
        assertEquals(mapOf(PluginContract.Quality.LOSSLESS + "|" + id to 4L), phones)
    }

    @Test
    fun otherKeysNameNoSource() {
        assertEquals(null, VerifiedQuality.sourceOf("saved:/music/a.flac"))
        assertEquals(null, VerifiedQuality.sourceOf("md5|abc|12"))
    }
}
