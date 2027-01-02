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

import android.app.Application
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.ExoPlayer
import com.music.spotui.cache.PlaybackCache
import com.music.spotui.data.entity.SongsModel
import com.music.spotui.data.preferences.StreamQuality
import com.music.spotui.data.preferences.currentStreamingQuality
import com.music.spotui.plugin.api.v1.MatchResult
import com.music.spotui.plugin.api.v1.StreamResult
import com.music.spotui.plugin.api.v1.TrackDescriptor
import com.music.spotui.plugin.host.PluginHost
import com.music.spotui.plugin.host.PluginHostError
import com.music.spotui.plugin.host.PluginHostResult
import com.music.spotui.plugin.host.registry.BuiltInProvider
import com.music.spotui.plugin.host.registry.ProviderCapability
import com.music.spotui.plugins.SpotishitPlugins
import com.music.spotui.stream.PluginRoutes
import java.io.File
import java.lang.reflect.Proxy
import java.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

/**
 * Checks that a song of which the phone holds a whole copy starts from that copy, and goes on from it
 * when the stream that plays stops, whichever source stored it.
 */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class StoredCopyTest {
    private val app: Application = RuntimeEnvironment.getApplication()
    private val asked = ArrayList<String>()
    private val id = "4Do4JWdvKWwIAuR0e931Zb"
    private val query = "spotify:track:$id"
    private val song = SongsModel(7, "Song", "Album", "Artist", "", query, id, durationMs = 200_000)
    private val scope = CoroutineScope(Dispatchers.Default)
    private val streams = ExtensionStreams(scope, songOf = { song }, isCurrentRequest = { _, _ -> true })
    private val tier by lazy { PluginRoutes.playbackTier(app) }
    private lateinit var cache: SimpleCache
    private lateinit var host: PluginHost

    /** What the player that plays the song was told, and how far its stream has come. */
    private var startedAt = -1L
    private var position = 0L
    private var buffered = 0L
    private var state = Player.STATE_READY
    private val player = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(ExoPlayer::class.java)) { self, method, args ->
        when (method.name) {
            "getCurrentPosition" -> position
            "getBufferedPosition" -> buffered
            "getDuration" -> song.durationMs.toLong()
            "getPlaybackParameters" -> PlaybackParameters.DEFAULT
            "getPlaybackState" -> state
            "getPlayWhenReady" -> true
            "isPlaying" -> state == Player.STATE_READY
            "getCurrentMediaItem" -> MediaItem.fromUri("https://example.invalid/song.flac")
            "getApplicationLooper" -> Looper.getMainLooper()
            "setMediaSource" -> { if (args.size == 2) startedAt = args[1] as Long; null }
            "hashCode" -> System.identityHashCode(self)
            "equals" -> self === args[0]
            "toString" -> "player"
            else -> when (method.returnType) {
                Boolean::class.javaPrimitiveType -> false
                Int::class.javaPrimitiveType -> 0
                Long::class.javaPrimitiveType -> 0L
                Float::class.javaPrimitiveType -> 1f
                else -> null
            }
        }
    } as ExoPlayer

    private fun source(id: String) = object : BuiltInProvider {
        override val providerId = id
        override val displayName = id
        override val capabilities = setOf(ProviderCapability.MATCH, ProviderCapability.STREAM)
        override suspend fun matchTrack(track: TrackDescriptor): PluginHostResult<MatchResult> {
            asked += id
            return PluginHostResult.Failure(PluginHostError.Cancelled("test"))
        }
        override suspend fun resolveStream(track: TrackDescriptor, previousMatch: MatchResult?): PluginHostResult<StreamResult> =
            PluginHostResult.Failure(PluginHostError.Cancelled("test"))
    }

    @Before
    fun setUp() {
        cache = SimpleCache(File(app.cacheDir, "stored-${System.nanoTime()}"), NoOpCacheEvictor(), StandaloneDatabaseProvider(app))
        ReflectionHelpers.setField(PlaybackCache, "facade", cache)
        ReflectionHelpers.setField(PlaybackCache, "appContext", app)
        host = PluginHost(app, builtInProviders = listOf(source(BROKEN), source(OTHER), source("direct"), source(LAST)))
        host.orderingStore.setProviderOrder(ProviderCapability.STREAM, listOf(BROKEN, OTHER, "direct", LAST))
        ReflectionHelpers.setField(SpotishitPlugins, "started", host)
    }

    @After
    fun tearDown() {
        ReflectionHelpers.callInstanceMethod<Any?>(SongPlayer, "setActiveCacheKey", ReflectionHelpers.ClassParameter.from(String::class.java, null))
        for (name in listOf("supplyWatch", "player", "pluginStreamQuery", "appCtx")) field(name).set(null, null)
        SongPlayer.currentRequest = ""
        ReflectionHelpers.setField(PlaybackCache, "facade", null)
        ReflectionHelpers.setField(PlaybackCache, "appContext", null)
        ReflectionHelpers.setField(SpotishitPlugins, "started", null)
        scope.cancel()
        host.close()
        cache.release()
    }

    private fun key(source: String) =
        PlaybackCache.extensionKey(source, tier, query, PlaybackCache.externalAssetKey(source, tier, id))

    /** Stores the first [held] of the [whole] bytes that [source] has of the song. */
    private fun store(source: String, held: Int = WHOLE, whole: Int = WHOLE, container: String = "flac") {
        val key = key(source)
        PlaybackCache.recordStreamMetadata(app, key, whole.toLong(), "audio/flac", "FLAC", container, false)
        val hole = cache.startReadWrite(key, 0, held.toLong())
        val file = cache.startFile(key, 0, held.toLong()).apply { writeBytes(ByteArray(held)) }
        cache.commitFile(file, held.toLong())
        cache.releaseHoleSpan(hole)
    }

    private fun startsFrom(tier: String = this.tier, excluded: Set<String> = emptySet()) =
        runBlocking { streams.storedCopyAsGood(app, query, song, tier, excluded) }?.providerId

    @Test
    fun aWholeCopyOfALaterSourceStartsTheSong() {
        store(BROKEN, held = WHOLE / 2)
        assertNull("a part needs the connection", startsFrom())
        store(OTHER)
        assertEquals(OTHER, startsFrom())
        assertNull("its source is switched off", startsFrom(excluded = setOf(OTHER)))
        assertEquals("nobody was asked for the song", emptyList<String>(), asked)
    }

    @Test
    fun aCopyOfASourceAfterDirectDoesNotReplaceDirect() {
        store(LAST)
        assertNull(startsFrom())
        assertEquals("without Direct it is next", LAST, startsFrom(excluded = setOf("direct")))
    }

    @Test
    fun aCopyOfLessQualityDoesNotReplaceTheStream() {
        storePoorCopy()
        assertTrue("the test asks for more than the copy has", currentStreamingQuality(app) != StreamQuality.LOW)
        assertNull(startsFrom())
    }

    private fun field(name: String) = SongPlayer::class.java.getDeclaredField(name).apply { isAccessible = true }

    /** [BROKEN] plays the song, and has sent the first [loadedMs] of it. */
    private fun play(atMs: Long, loadedMs: Long) {
        position = atMs
        buffered = loadedMs
        SongPlayer.registerSongs(listOf(song))
        field("appCtx").set(null, app)
        field("player").set(null, player)
        SongPlayer.currentRequest = query
        field("pluginStreamQuery").set(null, query)
        field("pluginStreamToken").setLong(null, field("currentRequestToken").getLong(null))
        @Suppress("UNCHECKED_CAST")
        (field("pluginServingProvider").get(null) as MutableMap<String, String>)[query] = BROKEN
        @Suppress("UNCHECKED_CAST")
        (field("pluginFailedProviders").get(null) as MutableMap<String, Any>).remove(query)
        field("activePluginCacheKey").set(null, key(BROKEN))
        field("awaitingStart").setBoolean(null, false)
        @Suppress("UNCHECKED_CAST")
        (field("nativeIdentityByPlayer").get(null) as MutableMap<ExoPlayer, SongPlayer.NativePlaybackIdentity>)[player] =
            SongPlayer.NativePlaybackIdentity(1L, query, song.id)
    }

    private fun listener() = Class.forName("com.music.spotui.di.SongPlayer\$NativeEndListener").getDeclaredConstructor(ExoPlayer::class.java)
        .apply { isAccessible = true }.newInstance(player) as Player.Listener

    /** The listener jumps to [toMs], of which nothing is loaded yet, and the player waits for the stream. */
    private fun jump(toMs: Long): Player.Listener {
        play(atMs = toMs, loadedMs = toMs)
        state = Player.STATE_BUFFERING
        return listener().also { it.onPlaybackStateChanged(state) }
    }

    /** The player waits for [ms], while the stream brings [arriving] times as much audio as would be heard. */
    private fun wait(ms: Int, arriving: Int = 0) = repeat(ms / 100) {
        if (startedAt >= 0L) return
        buffered += 100L * arriving
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
        // The copy is looked for on another thread.
        Thread.sleep(20)
    }

    /** The listener chose [source] for this song. */
    private fun choose(source: String) =
        app.getSharedPreferences("spotishit_tune", 0).edit().putString("pin:" + id, source).putString("pin:" + query, source).commit()

    private fun leftOut() = (field("pluginFailedProviders").get(null) as Map<*, *>)[query] != null

    /** A copy of about 16 kbit/s, which is less than any quality asks for. */
    private fun storePoorCopy() = store(OTHER, held = 400_000, whole = 400_000, container = "m4a")

    private fun watch() = ReflectionHelpers.callInstanceMethod<Any?>(
        SongPlayer, "watchSupply", ReflectionHelpers.ClassParameter.from(ExoPlayer::class.java, player),
    )

    /** Plays for [seconds], while the stream brings [arriving] times as much audio as is heard. */
    private fun hear(seconds: Int, arriving: Int = 0) = repeat(seconds * 10) {
        if (startedAt >= 0L) return
        position += 100L
        buffered += 100L * arriving
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
        // The copy is looked for on another thread.
        if (buffered - position <= 5_000L) Thread.sleep(20)
    }

    @Test
    fun theSongGoesOnFromTheWholeCopyBeforeItFallsSilent() {
        store(BROKEN, held = WHOLE / 2)
        store(OTHER)
        play(atMs = 50_000L, loadedMs = 67_000L)
        watch()
        hear(seconds = 17)
        assertEquals("it goes on where it was", position, startedAt)
        assertTrue("${buffered - position} ms of audio was left", buffered - position in 1L..5_000L)
        assertEquals(OTHER, SongPlayer.servingProviderId(query))
    }

    @Test
    fun aCopyOfLessQualityWaitsForTheLastMoment() {
        storePoorCopy()
        play(atMs = 50_000L, loadedMs = 67_000L)
        watch()
        hear(seconds = 17)
        assertEquals("it goes on where it was", position, startedAt)
        assertTrue("${buffered - position} ms of audio was left", buffered - position in 1L..2_000L)
        assertTrue("the source that stopped is left out", leftOut())
    }

    /** A jump to a part that is not loaded yet: the stream is fine, and needs a moment. */
    @Test
    fun aJumpInAHealthyStreamStaysWithIt() {
        storePoorCopy()
        val listener = jump(toMs = 120_000L)
        wait(ms = 2_500)
        wait(ms = 4_000, arriving = 1)
        state = Player.STATE_READY
        listener.onPlaybackStateChanged(state)
        wait(ms = 5_000, arriving = 1)
        assertEquals("the copy of less quality is not used", -1L, startedAt)
        assertEquals(BROKEN, SongPlayer.servingProviderId(query))
        assertFalse("its source stays in use", leftOut())
    }

    @Test
    fun aJumpGoesOnSoonFromACopyThatIsAsGood() {
        store(OTHER)
        jump(toMs = 120_000L)
        wait(ms = 1_000)
        assertEquals(120_000L, startedAt)
        assertEquals(OTHER, SongPlayer.servingProviderId(query))
        assertFalse("the source of the stream did not fail", leftOut())
    }

    @Test
    fun aJumpInASongWithAChosenSourceWaitsForThatSource() {
        store(OTHER)
        choose(BROKEN)
        jump(toMs = 120_000L)
        wait(ms = 2_500)
        assertEquals(-1L, startedAt)
        wait(ms = 2_000)
        assertEquals("the chosen source is stuck", 120_000L, startedAt)
    }

    @Test
    fun aStreamThatIsStuckAfterAJumpGivesWayToAnyCopy() {
        storePoorCopy()
        jump(toMs = 120_000L)
        wait(ms = 4_500)
        assertEquals(120_000L, startedAt)
        assertEquals(OTHER, SongPlayer.servingProviderId(query))
        assertTrue(leftOut())
    }

    @Test
    fun aStreamThatKeepsComingIsLeftAlone() {
        store(OTHER)
        play(atMs = 50_000L, loadedMs = 53_000L)
        watch()
        hear(seconds = 20, arriving = 1)
        assertEquals(-1L, startedAt)
        assertEquals(BROKEN, SongPlayer.servingProviderId(query))
    }

    @Test
    fun aStreamThatBreaksGoesOnFromTheWholeCopyWithoutAskingItsSourceAgain() {
        store(BROKEN, held = WHOLE / 2)
        store(OTHER)
        play(atMs = 67_152L, loadedMs = 67_152L)
        state = Player.STATE_IDLE
        listener().onPlayerError(PlaybackException("lost", null, PlaybackException.ERROR_CODE_IO_UNSPECIFIED))
        repeat(50) {
            if (startedAt >= 0L) return@repeat
            Thread.sleep(20)
            shadowOf(Looper.getMainLooper()).idle()
        }
        assertEquals(67_152L, startedAt)
        assertEquals(OTHER, SongPlayer.servingProviderId(query))
        assertEquals(emptyList<String>(), asked)
    }

    private companion object {
        const val BROKEN = "test.broken"
        const val OTHER = "test.other"
        const val LAST = "test.last"

        /** 200 s of lossless audio of about 1000 kbit/s. */
        const val WHOLE = 25_000_000
    }
}
