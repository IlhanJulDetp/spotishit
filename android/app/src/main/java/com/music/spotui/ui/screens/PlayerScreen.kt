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

package com.music.spotui.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.navigation.NavController
import com.music.spotui.cache.BackgroundBudget
import com.music.spotui.di.ArtworkBackfill
import com.music.spotui.di.SongPlayer
import com.music.spotui.di.SpotifyWebPlayer
import com.music.spotui.dj.DjPlayerViews
import com.music.spotui.library.ServerLibrary
import com.music.spotui.lyrics.SpicyLyrics
import com.music.spotui.meaning.MeaningSheet
import com.music.spotui.meaning.SongMeanings
import com.music.spotui.nerd.NerdStatsPanel
import com.music.spotui.nerd.NerdStatsState
import com.music.spotui.orpheon.OrpheonTracks
import com.music.spotui.play.LikeBus
import com.music.spotui.podcast.EpisodePages
import com.music.spotui.podcast.PodcastExtras
import com.music.spotui.podcast.npv.EpisodeNow
import com.music.spotui.podcast.watch.EpisodeWatching
import com.music.spotui.quality.PlayingQuality
import com.music.spotui.stream.NowArtwork
import com.music.spotui.stream.NowLayout
import com.music.spotui.stream.PlaybackOfflineSignal
import com.music.spotui.stream.PlaybackStart
import com.music.spotui.ui.components.LocalSheetCover
import com.music.spotui.ui.components.SaveSheet
import com.music.spotui.ui.components.buttonNavigationPadding
import com.music.spotui.ui.components.rememberSettledFlingBehavior
import com.music.spotui.ui.extensions.OrpheonPlayerButtons
import com.music.spotui.ui.extensions.OrpheonTrackInfoBlocks
import com.music.spotui.ui.navigation.SongPages
import com.music.spotui.ui.navigation.audiobookRoute
import com.music.spotui.ui.navigation.localArtistRoute
import com.music.spotui.ui.nowplaying.COVER_SHARE
import com.music.spotui.ui.nowplaying.CanvasPlace
import com.music.spotui.ui.nowplaying.NowPlayingPane
import com.music.spotui.ui.nowplaying.PageBehind
import com.music.spotui.ui.nowplaying.PlayerCardsWidth
import com.music.spotui.ui.nowplaying.WideControls
import com.music.spotui.ui.nowplaying.WideCoverSize
import com.music.spotui.ui.nowplaying.aboveGestureHandle
import com.music.spotui.ui.nowplaying.offGestureHandle
import com.music.spotui.ui.nowplaying.rememberLyricsOpen
import com.music.spotui.ui.nowplaying.roomForGestureHandle
import com.music.spotui.ui.podcast.EpisodeCards
import com.music.spotui.ui.podcast.EpisodeOnCards
import com.music.spotui.ui.podcast.EpisodePills
import com.music.spotui.ui.podcast.EpisodeVideoStage
import com.music.spotui.ui.podcast.WatchedPage
import com.music.spotui.ui.viewmodel.PlayerViewModel
import com.music.spotui.ui.window.drawnToFit
import com.music.spotui.ui.window.windowLayout
import com.music.spotui.update.LocalNoticePill
import com.music.spotui.update.NoticePill
import com.music.spotui.vibes.CustomizeMode
import com.music.spotui.vibes.ModeButtons
import com.music.spotui.vibes.PageStyles
import com.music.spotui.vibes.Part
import com.music.spotui.vibes.Vibes
import com.music.spotui.vibes.customizePart
import com.music.spotui.vibes.partColour
import com.music.spotui.vibes.rememberStageFling
import com.music.spotui.vibes.roomUnderDecor
import com.music.spotui.video.MusicVideoMode
import kotlinx.coroutines.launch

/** Screens shorter than this (in dp) use the compact Now Playing layout with larger artwork. */
private const val COMPACT_PLAYER_HEIGHT_DP = 700

/** How much room the window gives Now Playing. */
@Immutable
internal data class PlayerRoom(
    val wide: Boolean,
    /**
     * Short screens (for example 480x800 phones) give the artwork the height that the fixed
     * controls block would otherwise leave empty: the controls take only the height they need
     * and the artwork keeps less padding. Taller screens keep the original layout.
     */
    val compact: Boolean,
    /** The cover stands beside the controls, as in a window too low to have it above them. */
    val sideBySide: Boolean,
) {
    /** The largest cover, with the space around it. */
    val cover: Dp get() = if (wide) WideCoverSize else 385.dp
    val coverPadding: Dp get() = if (compact) 4.dp else 20.dp
}

/**
 * The room on a page. A wide window has the two sides too, if Now Playing has the [whole] window and the layout
 * opens the lyrics and the queue in the place of the cover. A video keeps the width of the window.
 */
@Composable
private fun playerRoom(whole: Boolean, video: Boolean): PlayerRoom {
    val window = windowLayout()
    val sides = window.wide && window.widthDp > window.heightDp && whole && !video && PageStyles.current.panels
    return PlayerRoom(window.wide, LocalConfiguration.current.screenHeightDp < COMPACT_PLAYER_HEIGHT_DP, window.lowLandscape || sides)
}

/** The lines the listener can switch on and off in the menu of Now Playing or in Settings > Appearance > Now Playing layout. */
private class PlayerLines {
    /** The lyrics under the cover, off until they are switched on. */
    val lyrics: Boolean get() = PageStyles.lyricLine

    /** The coloured line under the artist that names the source and audio quality, on until it is hidden. */
    var source by mutableStateOf(NowLayout.showsSource())
}

/** Now Playing: the page of the song that plays, over the whole window or [inPane] beside another page. */
@Composable
internal fun PlayerScreen(navController: NavController, canvas: CanvasPreload, inPane: Boolean = false) {
    val player: PlayerViewModel = hiltViewModel()
    val context = LocalContext.current
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val resumed = lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    val song = rememberPlayerSong(player)
    val isLiked = remember(song.id) { mutableStateOf(LikeBus.expect(context, song.id.toString())) }.also { LikeBus.bind(it) }
    // Whether full-screen lyrics are open is part of the saved state, so the screen can be released
    // while the app is hidden and comes back with the lyrics open. The lyrics follow the playback
    // position and hold no other state of their own.
    val lyricsOpen = rememberLyricsOpen(inPane)
    val seekRowShown = remember { mutableStateOf(false) }
    val playback = remember { PlayerPlayback(player) }
    val progress = remember(song.id) { SongProgress() }
    val coverColour = rememberCoverColour(player, song.cover)
    LaunchedEffect(song.episodeId) {
        if (song.episodeId != null) {
            EpisodeNow.show(context, song.episodeId)
            EpisodeWatching.look(context, song.episodeId)
        }
    }
    // Read again whenever Now Playing comes back to the front, and set at once by the menu.
    val lines = remember(resumed) { PlayerLines() }
    var showMenu by remember { mutableStateOf(false) }
    if (showMenu) PlayerOptionsSheet(
        navController = navController,
        playerViewModel = player,
        context = context,
        isLiked = isLiked,
        lyricLineShown = lines.lyrics,
        sourceLineShown = lines.source,
        onSourceLineChanged = { lines.source = it },
        onUncover = { if (inPane) NowPlayingPane.uncover() else navController.navigateUp() },
        onDismiss = { showMenu = false },
    )
    // The music video of the playing song while video mode is on (see MusicVideoMode), switched
    // from the Now Playing menu, or the video of the episode.
    val video = MusicVideoMode.active?.takeIf { it.belongsTo(song.trackId, song.episodeId) }
    // The picture shows while the video's sound starts, plays and blends back to the song.
    val videoOn = showsVideoFor(video, song.trackId, playback.request, song.episodeId)
    val watched = video?.takeIf { videoOn && it.episode != null }
    val column = inPane && !NowPlayingPane.fillsWindow
    val room = playerRoom(whole = !column, video = videoOn)
    val look = remember { LastLook() }
    val afterCanvas = remember(song.id) { look.canvas }
    val covers = rememberPlayerCovers(player, song, isLiked, afterCanvas)
    // Prewarm only the single next track in the queue and preload 640 px artwork for current and next.
    LaunchedEffect(song.id, song.cover, song.queue) {
        val next = if (song.row >= 0) song.queue.getOrNull(song.row + 1) else null
        NowArtwork.preload(context, song.cover, next?.coverUri)
        if (song.row >= 0) PlaybackStart.next(context, song.queue, song.id)
    }
    FollowPlayback(player, song.id, playback, progress)
    FillMissingCover(song)
    val lowEndDevice = remember { BackgroundBudget.lowEndDevice(context) }
    var readAlong by remember { mutableStateOf(PodcastExtras.showCaptions(context)) }
    val transcript = song.episode?.transcript?.takeIf { it.spoken.isNotEmpty() }
    val captions = transcript.takeIf { readAlong && watched == null }
    val songPlays = player.currentSongPlayingState.value
    val style = PageStyles.current
    val stageShows = remember { mutableStateOf(false) }
    val panels = rememberPlayerPanels(
        beside = room.sideBySide,
        bottomRoom = WindowInsets.tappableElement.getBottom(LocalDensity.current),
        lively = songPlays && resumed && !showMenu && !lyricsOpen.value,
        canvas = { stageShows.value },
    )
    // Lyrics that are asked for from elsewhere open where this layout has them.
    LaunchedEffect(lyricsOpen.value, style.panels) {
        if (lyricsOpen.value && style.panels) {
            lyricsOpen.value = false
            if (panels.open != PlayerPanel.LYRICS) panels.toggle(PlayerPanel.LYRICS)
        }
    }
    LaunchedEffect(song.spoken) { if (song.spoken && panels.open == PlayerPanel.LYRICS) panels.close() }
    DisposableEffect(panels, resumed && style.panels) {
        val open = { if (panels.open != PlayerPanel.QUEUE) panels.toggle(PlayerPanel.QUEUE) }
        if (resumed && style.panels) QueueSheetState.inPlayer = open
        onDispose { if (QueueSheetState.inPlayer === open) QueueSheetState.inPlayer = null }
    }
    val openLyrics = { if (style.panels) panels.toggle(PlayerPanel.LYRICS) else lyricsOpen.value = true }
    val canvasCovered = remember(panels) { derivedStateOf { lyricsOpen.value || panels.isOpen } }
    val onCards = remember(song.id, song.cover, songPlays) { EpisodeOnCards(song.id, song.cover, songPlays, { coverColour.value }, Color.White.copy(alpha = 0.1f)) }
    val stage = rememberCanvasStage(
        canvas, song.id, videoOn, captioned = captions != null, canvasCovered, resumed, lowEndDevice, look, afterCanvas,
    )
    SideEffect { stageShows.value = stage.showing }
    val ground = rememberPlayerGround(coverColour)
    // An episode that is watched has its video at the top.
    val filling = remember { CoverRoom() }.takeIf { watched == null && coverFills(style, Vibes.current, room, LocalConfiguration.current, column) }
    val leave = { if (inPane) NowPlayingPane.close() else navController.navigateUp() }
    val pull = rememberPlayerPull(
        enabled = !CustomizeMode.open,
        opening = if (inPane) NowPlayingPane.openings else 0,
        below = remember(inPane, navController) { if (inPane) PageBelow.Present else PageBehind.of(navController) },
        close = leave,
    )
    Box(Modifier.fillMaxSize().pulledBy(pull).then(panels.page()).then(panels.touched()).then(panels.tappedAway()).customizePart(Part.BACKDROP).then(ground.still)) {
        val canvasPlace = when {
            room.sideBySide -> CanvasPlace.BESIDE_CONTROLS
            room.wide -> CanvasPlace.MIDDLE
            else -> CanvasPlace.WHOLE_PAGE
        }
        PlayerLayers(stage, ground, song.cover, canvasPlace, inPane, lowEndDevice, alone = resumed && !videoOn, panels)
        // An episode that is watched has a dark page, so that nothing competes with its picture.
        if (watched != null) Box(Modifier.fillMaxSize().background(WatchedPage))
        // The bottom row (device, share, queue) stays above the navigation buttons when the phone
        // uses three-button navigation. With gesture navigation the tappable inset is zero, so the
        // layout keeps reaching the bottom edge under the gesture handle.
        Box(Modifier.fillMaxSize().besideSystemBars(top = filling == null)) {
            PlayerList(
                room, pull, panels, lyricsOpen, watched = watched != null, filling,
                topBar = { compact -> Box(Modifier.customizePart(Part.PLAYER_LAYOUT).then(panels.topLine())) {
                    if (style.handle) PlayerHandle({ if (inPane) leave() else pull.leave() }, resizable = inPane, topRoom = roomUnderDecor()) else PlayerTopBar(
                        navController,
                        onClose = { if (inPane) leave() else pull.leave() },
                        onUncover = { if (inPane) NowPlayingPane.uncover() else leave() },
                        resizable = inPane,
                        onMenuClick = { showMenu = true },
                        contextName = player.currentSongAlbum.value,
                        track = song.track,
                        compact = compact,
                        topRoom = roomUnderDecor(),
                        podcastShow = song.episode?.show,
                        podcast = song.episodeId != null,
                        audiobook = song.book,
                    )
                } },
                artwork = { place ->
                    val seen = !canvasCovered.value && lifecycle.isAtLeast(Lifecycle.State.STARTED) && !CustomizeMode.open
                    if (watched != null) Box(place.then(panels.cover()), contentAlignment = Alignment.Center) {
                        EpisodeVideoStage(watched, song.cover, transcript, songPlays, if (room.wide) Modifier.widthIn(max = WideCoverSize * 1.5f) else Modifier)
                    } else PlayerArtwork(
                        player, song, covers, coverColour, room, stage.cover, stage.coverAlpha,
                        picture = video.takeIf { videoOn && seen }, captions, place.then(panels.cover()), filling,
                    )
                },
                controls = {
                    val moving = style.panels || style.canvasAlone
                    Together(panels.aboveTitle().takeIf { moving }) {
                        song.episode?.let { episode ->
                            EpisodePills(
                                episode, onCards, navController,
                                readAlong = readAlong.takeIf { transcript != null && watched == null },
                                onReadAlong = {
                                    readAlong = it
                                    PodcastExtras.setShowCaptions(context, it)
                                },
                                watched = (watched != null).takeIf { watched != null || EpisodeWatching.offers(episode.episodeId) },
                                onWatch = { if (it) EpisodeWatching.watch(context, playback.request) else EpisodeWatching.hear(context, playback.request) },
                            )
                        }
                        DjPlayerViews()
                        if (!song.spoken) {
                            // The lyrics strip follows the song's timeline, which a video with another timeline does not share.
                            val songTimeline = !videoOn || video?.sameTimeline != false
                            NowLyricStrip(
                                trackId = song.trackId,
                                title = song.title,
                                artist = song.singer,
                                album = song.album,
                                durationMs = song.durationMs,
                                playing = player.currentSongPlayingState.value,
                                enabled = lines.lyrics && songTimeline,
                                active = !canvasCovered.value,
                                position = { activePositionMs() },
                                colour = coverColour,
                                onOpen = openLyrics,
                            )
                        }
                    }
                    ControlsBlock(room, close = watched != null) {
                        Box(panels.title()) {
                            SongTitle(
                                player, navController, song, isLiked, progress, lines.source && watched == null, coverColour,
                                smallCover = stage.look || watched != null || (panels.isOpen && !room.sideBySide),
                                thumb = { if (stage.look || watched != null) 1f else panels.smallCover() },
                                buttons = { 1f - panels.alone },
                                onMenu = { showMenu = true }.takeIf { style.handle },
                            )
                        }
                        Together(panels.controls().takeIf { moving }) {
                            SongSeekBar(song, playback, progress, below = watched != null, sourceShown = lines.source, onShown = { seekRowShown.value = it })
                            if (!room.compact) Spacer(Modifier.padding(5.dp))
                            SongButtons(player, song, isLiked, playback, progress, coverColour, room.compact || watched != null)
                            if (style.volume) PlayerVolumeRow()
                        }
                    }
                    // Spotify-style bottom row: current audio device (Connect) on the left,
                    // share + queue on the right.
                    val below = style.modes == ModeButtons.BELOW && !song.spoken
                    val buttonTint = partColour(style.buttonColour) { coverColour.value }
                    PlayerConnectRow(
                        onLyrics = openLyrics.takeIf { !song.spoken },
                        onQueue = { if (style.panels) panels.toggle(PlayerPanel.QUEUE) else QueueSheetState.open() },
                        panel = panels.open,
                        shuffle = if (!below) null else ({ ShuffleButton(player, SpotifyWebPlayer.canUseSpotifyShuffle, playback.shuffleMode, player.shuffleState.value, buttonTint) }),
                        repeat = if (!below) null else ({ RepeatButton(player, player.trackRepeat.value, buttonTint) }),
                        navController = navController,
                        context = context,
                        currentTrack = song.track,
                        modifier = (if (moving) panels.controls() else Modifier)
                            .then(if (room.wide || room.sideBySide || room.compact || watched != null) Modifier else Modifier.offGestureHandle()),
                    )
                },
                cards = { PlayerCards(navController, song, onCards, coverColour, onLyrics = openLyrics.takeIf { !style.panels }) },
            )
        }
        PlayerPanelPage(panels, song)
        if (lyricsOpen.value) FullScreenLyrics(song, coverColour, onClose = { lyricsOpen.value = false })
        Box(Modifier.fillMaxSize().besideSystemBars()) {
            PlayerNoticeOnTop(Modifier.align(Alignment.TopCenter)) { lyricsOpen.value || panels.resting || !seekRowShown.value }
            if (NerdStatsState.visible) NerdStatsPanel { NerdStatsState.visible = false }
        }
        SongMeanings.request?.let { request -> MeaningSheet(request) { SongMeanings.close() } }
        // Close overlay sheets owned by Now Playing when leaving this screen.
        DisposableEffect(Unit) {
            onDispose {
                SongMeanings.close()
                NerdStatsState.visible = false
            }
        }
    }
}

/**
 * Backfill missing artwork when the current track arrived without a cover URL (for example,
 * history-seeded DJ tracks), retrying automatically if connectivity recovers.
 */
@Composable
private fun FillMissingCover(song: PlayerSong) {
    val context = LocalContext.current
    val connection = PlaybackOfflineSignal.currentVersion()
    LaunchedEffect(song.id, song.cover, connection) {
        if (song.cover.isNotBlank() || song.title.isBlank()) return@LaunchedEffect
        val state = SongPlayer.currentState() ?: return@LaunchedEffect
        ArtworkBackfill.resolveIfMissing(
            context = context,
            state = state,
            songId = song.id,
            spotifyTrackId = ArtworkBackfill.extractSpotifyTrackId(song.track),
            title = song.title,
            singer = song.singer,
        )
    }
}

/**
 * The scrolling page: the [topBar], the [artwork] and the [controls] fill the window, and the
 * [cards] follow below. On a short landscape screen, and in a wide window with panels, the artwork stands
 * beside the other two.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayerList(
    room: PlayerRoom,
    pull: PlayerPull,
    panels: PlayerPanels,
    lyricsOpen: State<Boolean>,
    watched: Boolean,
    /** Set for a cover that fills the top of the page. */
    filling: CoverRoom?,
    topBar: @Composable (compact: Boolean) -> Unit,
    artwork: @Composable (Modifier) -> Unit,
    controls: @Composable ColumnScope.() -> Unit,
    cards: @Composable () -> Unit,
) {
    // A Now Playing card that opens near the bottom of the screen asks the list to scroll so
    // that what opened is visible (NowLayout.revealOnNextLayout).
    val state = panels.list
    val scope = rememberCoroutineScope()
    DisposableEffect(state) {
        val reveal = java.util.function.IntConsumer { px -> scope.launch { state.animateScrollBy(px.toFloat()) } }
        NowLayout.setRevealer(reveal)
        onDispose { NowLayout.clearRevealer(reveal) }
    }
    LazyColumn(
        state = state,
        // Full-screen lyrics are drawn over this list and hide all of it, so it is not drawn
        // while they are open. It stays composed, which keeps its scroll position and the
        // inline lyrics card, and it is drawn again in the frame in which the lyrics close.
        modifier = Modifier.fillMaxSize().pullsDown(pull).nestedScroll(panels.keepsPlace).drawWithContent { if (!lyricsOpen.value) drawContent() },
        horizontalAlignment = Alignment.CenterHorizontally,
        // The fling ends when the list looks still, so the next tap (for example on the
        // lyrics card's full-screen button) reaches the card instead of stopping the list.
        flingBehavior = rememberStageFling(rememberSettledFlingBehavior()),
    ) {
        item {
            if (room.sideBySide) {
                Row(Modifier.fillParentMaxHeight().fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val top = maxOf(8.dp, roomUnderDecor())
                    artwork(Modifier.weight(COVER_SHARE).fillMaxHeight().padding(start = 12.dp, top = top, bottom = 8.dp).roomForGestureHandle())
                    BoxWithConstraints(Modifier.weight(1f - COVER_SHARE).fillMaxHeight().roomForGestureHandle()) {
                        val viewport = maxHeight
                        Column(
                            verticalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).drawnToFit(viewport).heightIn(min = viewport),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            topBar(true)
                            if (room.wide) {
                                // With height to spare, the controls keep together in the middle.
                                WideControls(controls)
                                Spacer(Modifier)
                            } else controls()
                        }
                    }
                }
            } else if (watched && !room.wide) {
                // The video of an episode begins right below the title, and the first card already shows below the
                // controls, as in the official app.
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.padding(vertical = 8.dp)) { topBar(true) }
                    artwork(Modifier.fillMaxWidth())
                    controls()
                }
            } else if (filling != null) {
                PageOverCover(
                    filling, PageStyles.current.coverReach,
                    topBar = { Box(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)) { topBar(room.compact) } },
                    cover = { artwork(Modifier) },
                ) {
                    Column(Modifier.fillMaxWidth().then(if (room.wide) Modifier.aboveGestureHandle() else Modifier), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (room.wide) WideControls(controls) else controls()
                    }
                }
            } else {
                WindowHighPage {
                    Column(
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth().then(if (room.wide) Modifier.aboveGestureHandle() else Modifier),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        topBar(room.compact)
                        artwork(Modifier.weight(1f).fillMaxWidth())
                        if (room.wide) WideControls(controls) else controls()
                    }
                }
            }
        }
        item {
            Column(Modifier.widthIn(max = if (room.wide) PlayerCardsWidth else Dp.Unspecified)) { cards() }
        }
    }
}

/** Puts [content] into a column of its own, which moves as [modifier] says, or leaves it where it is without one. */
@Composable
private fun ColumnScope.Together(modifier: Modifier?, content: @Composable ColumnScope.() -> Unit) {
    if (modifier == null) content() else Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, content = content)
}

/** The title, the seek bar and the buttons under each other, [close] together below a video. */
@Composable
private fun ControlsBlock(room: PlayerRoom, close: Boolean, content: @Composable ColumnScope.() -> Unit) {
    Column(
        verticalArrangement = if (room.compact || close) Arrangement.spacedBy(2.dp) else Arrangement.SpaceBetween,
        modifier = if (room.compact || close) {
            Modifier.padding(0.dp, 0.dp, 0.dp, 6.dp)
        } else {
            // With a larger text size the block grows and the artwork gives way; at a
            // fixed height the row of buttons, measured last, was pressed flat.
            Modifier.heightIn(min = 300.dp).padding(0.dp, 0.dp, 0.dp, if (room.wide) 28.dp else 50.dp)
        },
        content = content,
    )
}

/** The title and the artist of [song], with what plays it and the save button. */
@Composable
private fun SongTitle(
    player: PlayerViewModel,
    navController: NavController,
    song: PlayerSong,
    isLiked: MutableState<Boolean>,
    progress: SongProgress,
    sourceShown: Boolean,
    colour: State<Color>,
    smallCover: Boolean,
    /** How much of the small cover and of the buttons beside the title is seen. */
    thumb: () -> Float,
    buttons: () -> Float,
    onMenu: (() -> Unit)?,
) {
    PlayerInfo(
        song.title, song.singer, song.id, LocalContext.current, isLiked,
        colour = colour,
        source = progress.source,
        sourceShown = sourceShown,
        quality = progress.quality,
        playing = player.currentSongPlayingState.value,
        // An episode's title opens its page and the line under it the show's; a song's opens its album.
        onTitleClick = if (song.episodeId != null) {
            { song.track?.let { EpisodePages.open(navController, it) } }
        } else if (song.chapter) {
            null
        } else {
            {
                val album = SongPages.album(song.track?.url, song.track?.album.orEmpty(), song.singer, song.trackId)
                if (album != null) navController.navigate(album)
                else if (LikeBus.usable(song.trackId)) player.goToAlbum(song.trackId) { route -> navController.navigate(route) }
            }
        },
        onArtistClick = {
            // A chapter's author line opens the book page; a song's opens the artist.
            if (SongPages.isPhoneFile(song.track?.url)) {
                navController.navigate(localArtistRoute(song.singer))
            } else if (song.episodeId != null) {
                player.goToShow(song.episodeId) { route -> navController.navigate(route) }
            } else if (song.book != null) {
                navController.navigate(audiobookRoute(song.book.id, song.book.title, song.book.author, song.book.cover))
            } else if (!song.chapter && !ServerLibrary.isServer(song.track?.url)) {
                player.goToArtist(song.trackId, song.singer) { route -> navController.navigate(route) }
            }
        },
        spotifyTrackId = song.trackId,
        explicit = song.episodeId != null && song.track?.explicit == true,
        saveSong = song.track?.takeIf { it.id == song.id } ?: song.queue.firstOrNull { it.id == song.id },
        savable = SaveSheet.canSave(song.track?.url),
        episodeId = song.episodeId,
        // While a Canvas video replaces the artwork, a small cover beside the title
        // keeps the release visible, as in the official app.
        coverUrl = song.cover,
        showCoverThumb = smallCover,
        thumb = thumb,
        buttons = buttons,
        onMenu = onMenu,
    )
}

/** The seek bar of [song] with its times and how its start gets on; [below] a video it has larger times, as in the official app. */
@Composable
private fun SongSeekBar(song: PlayerSong, playback: PlayerPlayback, progress: SongProgress, below: Boolean, sourceShown: Boolean, onShown: (Boolean) -> Unit) {
    val loading = playback.starting && progress.loadingLong.value
    PlayerPlaybackProgress(
        position = progress.position,
        duration = progress.duration,
        playbackLoading = loading,
        playbackRebuffering = playback.rebuffering && loading,
        chapters = song.episode?.chapters.orEmpty(),
        textSize = if (below) 13.sp else 11.sp,
        gap = if (below) 2.dp else 14.dp,
        between = if (!sourceShown || below || !PageStyles.current.qualityBelow) null else ({ PlayingQuality(song.id, progress.source, progress.quality, named = false) }),
        onShown = onShown,
        onSeekFraction = { playback.seek(progress, it) },
    )
}

/** Play and pause with the buttons beside it. */
@Composable
private fun SongButtons(
    player: PlayerViewModel,
    song: PlayerSong,
    isLiked: MutableState<Boolean>,
    playback: PlayerPlayback,
    progress: SongProgress,
    colour: State<Color>,
    compact: Boolean,
) {
    val starting = playback.starting
    val loading = starting && progress.loadingLong.value
    PlayerFull(
        player.currentSongPlayingState.value,
        playback.spotifyPreparing && loading,
        playback.spotifyStarted,
        loading,
        SpotifyWebPlayer.canUseSpotifyShuffle,
        playback.shuffleMode,
        player, LocalContext.current, isLiked, player.shuffleState.value, player.trackRepeat.value, song.queue,
        compact = compact,
        coverColor = colour.value,
        episode = song.spoken,
        playbackStarting = starting,
    )
}

/** What follows below the controls: the lyrics and what extensions know of the song, or the cards of an episode. */
@Composable
private fun PlayerCards(navController: NavController, song: PlayerSong, onCards: EpisodeOnCards, colour: State<Color>, onLyrics: (() -> Unit)?) {
    if (song.episodeId != null) {
        song.episode?.let { EpisodeCards(it, onCards, navController) }
        return
    }
    val context = LocalContext.current
    // With lyrics inside Now Playing there is no card for them.
    if (onLyrics != null) InlineLyrics(
        title = song.title,
        artist = song.singer,
        album = song.album,
        accentColor = colour.value,
        onExpand = onLyrics,
    )
    // Buttons and details that Orpheon extensions add for the playing song.
    val track = remember(song.track?.url) { song.track?.let { OrpheonTracks.forSong(context, it) } }
    OrpheonPlayerButtons(track, Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
    Box(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) { OrpheonTrackInfoBlocks(track, navController) }
}

/** The lyrics of [song] over the whole page. */
@Composable
private fun FullScreenLyrics(song: PlayerSong, colour: State<Color>, onClose: () -> Unit) {
    LyricsScreen(title = song.title, artist = song.singer, album = song.album, accentColor = colour.value, onClose = onClose)
    // Back closes the full screen lyrics and returns to Now Playing, as their close button does.
    // Sheets opened over the lyrics register their own handlers later and close first.
    BackHandler { if (!SpicyLyrics.back()) onClose() }
}

/**
 * Keeps clear of the status bar, of a cutout at the side of a phone that lies on its side, and of the navigation
 * buttons of a phone that has them. The full-screen lyrics hide the status bar; its room stays, so Now Playing does
 * not move beneath them or when they close. Without [top] the page reaches behind the status bar, as a cover that fills it does.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Modifier.besideSystemBars(top: Boolean = true): Modifier =
    (if (top) windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility) else this)
        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
        .buttonNavigationPadding()

/**
 * Makes [page] as high as the list's window. In a window too low for its controls, such as a part of a split
 * screen, the page becomes higher instead, so the list scrolls to its last row; the artwork has no height left there.
 */
@Composable
private fun LazyItemScope.WindowHighPage(page: @Composable () -> Unit) {
    Layout({ Spacer(Modifier.fillParentMaxHeight()); page() }) { (window, controls), constraints ->
        val least = window.measure(constraints).height
        val placed = controls.measure(constraints.copy(minHeight = least, maxHeight = Constraints.Infinity))
        layout(placed.width, placed.height) { placed.place(0, 0) }
    }
}

/**
 * Draws the brief messages at the top while [away] says that the row between the times, their
 * usual place, is scrolled off or behind the full-screen lyrics.
 */
@Composable
private fun PlayerNoticeOnTop(modifier: Modifier, away: () -> Boolean) {
    val underSheet = LocalSheetCover.current?.open == true
    val spec = LocalNoticePill.current.briefSpec
    NoticePill(spec.takeIf { away() && !underSheet }, modifier.padding(horizontal = 16.dp, vertical = 6.dp), fromTop = true)
}
