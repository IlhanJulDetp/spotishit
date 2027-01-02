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

package com.music.spotui.stream

import android.app.Application
import androidx.media3.common.PlaybackException
import com.music.spotui.cache.DeferredStreamDataSource
import com.music.spotui.plugin.api.PluginContract.ErrorCode
import com.music.spotui.plugin.api.v1.PluginError
import com.music.spotui.plugin.host.PluginHostError
import com.music.spotui.plugin.host.ProviderAttemptError
import java.io.IOException
import java.net.SocketTimeoutException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What a listener reads about a source that did not play the song they chose it for. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SourceErrorTest {
    private fun error(code: Int, message: String, forListeners: String? = null) =
        SourceError.of(PluginHostError.PluginReported("x", PluginError(code = code, message = message, userMessage = forListeners)), "x")

    @Test
    fun theKindOfErrorIsNamed() {
        assertEquals("Stash: Doesn't have this track", error(ErrorCode.ERROR_NOT_FOUND, "Not in the catalogue", "Stash doesn't have this track").notice("Stash"))
        assertEquals("Rate limited", error(ErrorCode.ERROR_RATE_LIMITED, "").words)
        assertEquals("Rate limited", error(ErrorCode.ERROR_NOT_FOUND, "search answered 429 Too Many Requests").words)
        assertEquals("Sign in needed", error(ErrorCode.ERROR_AUTH_REQUIRED, "HTTP 401").words)
        assertEquals("Browser check needed", error(ErrorCode.ERROR_AUTH_REQUIRED, "Monochrome needs a quick browser check").words)
        assertEquals("Not in this quality", error(ErrorCode.ERROR_QUALITY_UNAVAILABLE, "only AAC").words)
        assertEquals("Could not be reached", error(ErrorCode.ERROR_NETWORK, "Unable to resolve host").words)
        assertEquals("Timed out", error(ErrorCode.ERROR_NETWORK, "Read timed out").words)
        assertEquals("Timed out", SourceError.of(PluginHostError.Timeout("x", "resolveStream", 8_000L), "x").words)
        // The row has the source's name above it already.
        val cyan = PluginHostError.PluginReported(
            "org.cyan", PluginError(code = ErrorCode.ERROR_NETWORK, message = "Cyan: Stream request failed with HTTP 405: "),
        )
        assertEquals("Server error 405 · Stream request failed with HTTP 405", SourceError.of(cyan, "org.cyan").line)
        val waiting = PluginHostError.PluginReported(
            "org.mono", PluginError(code = ErrorCode.ERROR_AUTH_REQUIRED, message = "Mono is waiting for its browser check"),
        )
        assertEquals("Browser check needed", SourceError.of(waiting, "org.mono").line)
        assertEquals("Extension stopped", SourceError.of(PluginHostError.RemoteDead("x"), "x").words)
        assertEquals("Region locked", error(ErrorCode.ERROR_UNKNOWN, "Region locked").words)
        assertEquals("No reason given", error(ErrorCode.ERROR_UNKNOWN, "").words)
    }

    @Test
    fun aServersStatusIsKept() {
        val page = error(ErrorCode.ERROR_NOT_FOUND, "Cyan: Search failed with HTTP 404: <!doctype html><html lang=\"en\"><head>")
        assertEquals("Server error 404", page.words)
        assertEquals("Server error 404 · Cyan: Search failed with HTTP 404", page.line)
        assertEquals("Server error 500", error(ErrorCode.ERROR_UNKNOWN, "ARCOD answered HTTP 500").words)
        assertEquals("Region 404", error(ErrorCode.ERROR_UNKNOWN, "Region 404").words)
    }

    @Test
    fun theRowAlsoHasTheSourcesOwnWords() {
        assertEquals("Doesn't have this track · Not in Tidal's catalogue", error(ErrorCode.ERROR_NOT_FOUND, "Not in Tidal's catalogue", "Stash doesn't have this track").line)
        assertEquals("said twice", "Doesn't have this track", error(ErrorCode.ERROR_NOT_FOUND, "Stash doesn't have this track").line)
        val address = error(ErrorCode.ERROR_NETWORK, "Failed to connect to https://api.example.org/v1/search?token=abc").line
        assertEquals("Could not be reached · Failed to connect to https://api.example.org", address)
        assertTrue(error(ErrorCode.ERROR_UNKNOWN, "x".repeat(500)).line.length < 200)
    }

    @Test
    fun theAnswerOfTheChosenSourceCounts() {
        val all = PluginHostError.AllProvidersFailed(
            "stream",
            listOf(
                ProviderAttemptError("a", PluginHostError.Timeout("a", "resolveStream", 1L)),
                ProviderAttemptError("x", PluginHostError.PluginReported("x", PluginError(code = ErrorCode.ERROR_RATE_LIMITED, message = ""))),
            ),
        )
        assertEquals("Rate limited", SourceError.of(all, "x").words)
        assertEquals("Rate limited", SourceError.of(PluginHostError.PinnedUnavailable("x", "X", "X is busy", all), "x").words)
    }

    @Test
    fun aStreamThatDidNotPlayIsToldApart() {
        assertEquals("The stream ended early", SourceError.ofStream(null).words)
        assertEquals("Could not be reached", SourceError.ofStream(IOException(SocketTimeoutException())).words)
        assertEquals("The file didn't play", SourceError.ofStream(IllegalStateException("no decoder")).words)
        fun code(code: Int, cause: Throwable? = null) = SourceError.ofStream(PlaybackException("Source error", cause, code)).words
        assertEquals("The file is damaged", code(PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED))
        assertEquals("This phone can't decode it", code(PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED))
        assertEquals("The sound output failed", code(PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED))
        assertEquals("The license was refused", code(PlaybackException.ERROR_CODE_DRM_LICENSE_ACQUISITION_FAILED))
        val gone = DeferredStreamDataSource.SourceUnavailableException("No stream available for Song")
        assertEquals("No longer has this track", code(PlaybackException.ERROR_CODE_IO_UNSPECIFIED, gone))
    }

    @Test
    fun directGivesTheReasonItRecorded() {
        fun words(reason: String) = SourceError.ofDirect("track=t1 phase=Firefox fallback: $reason stage=license elapsedMs=503").words
        assertEquals("The license was refused", words("license rejected: HTTP 403"))
        assertEquals("Rate limited", words("license rejected: HTTP 429"))
        assertEquals("Server error 503", words("catalogue answered HTTP 503"))
        assertEquals("Could not be reached", words("SocketTimeoutException: timeout"))
    }
}
