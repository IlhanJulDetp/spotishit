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

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import com.metrolist.spotify.Spotify
import com.metrolist.spotify.SpotifyHooks
import com.music.spotui.MyApplication
import com.music.spotui.data.api.Api
import com.music.spotui.data.api.ArtistPageCache
import com.music.spotui.data.api.BrowseTileImages
import com.music.spotui.data.api.SpotifyTokenProvider
import com.music.spotui.data.entity.AccountModel
import com.music.spotui.data.entity.AlbumsModel
import com.music.spotui.data.entity.ArtistEvent
import com.music.spotui.data.entity.ArtistOverviewModel
import com.music.spotui.data.entity.ArtistPlaylist
import com.music.spotui.data.entity.ArtistTrackUi
import com.music.spotui.data.entity.ArtistsModel
import com.music.spotui.data.entity.HomeFeedModel
import com.music.spotui.data.entity.HomeItem
import com.music.spotui.data.entity.HomeSection
import com.music.spotui.data.entity.LibraryEntry
import com.music.spotui.data.entity.SearchResults
import com.music.spotui.data.entity.SongsModel
import com.music.spotui.di.CurrentSongState
import com.music.spotui.home.HomeModules
import com.music.spotui.stream.LookUi
import com.music.spotui.stream.Looks
import com.music.spotui.stream.SoundFx
import com.music.spotui.stream.ThemeStore
import com.music.spotui.ui.PhoneWindow
import com.music.spotui.ui.ShownPage
import com.music.spotui.ui.artist.ArtistScreen
import com.music.spotui.ui.faults
import com.music.spotui.ui.navigation.MainBottomNavigation
import com.music.spotui.ui.open
import com.music.spotui.ui.repository.AppRepository
import com.music.spotui.ui.screens.HomeFeedContent
import com.music.spotui.ui.screens.LibraryAccountButton
import com.music.spotui.ui.screens.LocalSearchScreen
import com.music.spotui.ui.screens.PlaylistPage
import com.music.spotui.ui.screens.PlaylistRows
import com.music.spotui.ui.screens.PlaylistSort
import com.music.spotui.ui.screens.PlaylistSortField
import com.music.spotui.ui.screens.PlaylistSongMenus
import com.music.spotui.ui.screens.ShownPlaylist
import com.music.spotui.ui.screens.SumUpAlbumScreen
import com.music.spotui.ui.screens.SumUpSearchScreen
import com.music.spotui.ui.theme.AppBackground
import com.music.spotui.ui.viewmodel.AlbumViewModel
import com.music.spotui.ui.viewmodel.ArtistViewModel
import com.music.spotui.ui.viewmodel.HomeViewModel
import com.music.spotui.ui.viewmodel.PlayerViewModel
import com.music.spotui.ui.viewmodel.PlaylistViewModel
import com.music.spotui.ui.viewmodel.SearchViewModel
import com.music.spotui.vibes.AppStructure
import com.music.spotui.vibes.Design
import com.music.spotui.vibes.ListCover
import com.music.spotui.vibes.PageStyle
import com.music.spotui.vibes.PageStyles
import com.music.spotui.vibes.TitleSize
import com.music.spotui.vibes.VibeSettings
import com.music.spotui.vibes.Vibes
import java.io.File
import java.io.IOException
import kotlinx.serialization.json.JsonObject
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
import org.robolectric.annotation.GraphicsMode

/** The pages and the bars of the Immersive structure in windows of every kind: each control is there, whole and large enough to touch. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class)
class ImmersivePagesTest {
    private val app: Application = RuntimeEnvironment.getApplication()
    private val state = CurrentSongState()
    private val song = SongsModel(
        id = 7, title = "A title that is much longer than the row has room for", album = "Album",
        singer = "An artist with a long name, Another artist", coverUri = "", url = "spotify:track:1", durationMs = 200_000,
    )

    private val tokens = SpotifyTokenProvider.tokenSource
    private val hooks = Spotify.hooks

    /** The categories of Search that the app keeps, which a page shows without asking for them. */
    private val categories = BrowseTileImages::class.java.getDeclaredField("saved").apply { isAccessible = true }.get(BrowseTileImages) as MutableMap<String, Any>

    @Before
    fun prepare() {
        // The pages show what the tests give them and ask nobody for more.
        SpotifyTokenProvider.tokenSource = { _, _ -> Result.failure(IOException("no network in this test")) }
        Spotify.hooks = object : SpotifyHooks {
            override suspend fun catalogQuery(operationName: String, variables: JsonObject, uncached: suspend () -> JsonObject): JsonObject = throw IOException("no network in this test")
        }
        val shell = MyApplication()
        ContextWrapper::class.java.getDeclaredField("mBase").apply { isAccessible = true }.set(shell, app as Context)
        MyApplication::class.java.getDeclaredField("instance").apply { isAccessible = true }.set(null, shell)
        SoundFx::class.java.getDeclaredField("app").apply { isAccessible = true }.set(null, app)
        state.updateQueue(listOf(song, song.copy(id = 8)), null)
        state.updateSongState("", song.title, song.singer, false, song.id, 0, "A playlist")
        Design.ALL.first { it.pages.structure == AppStructure.IMMERSIVE }.apply(app)
        BarsFold.set(false)
    }

    @After
    fun reset() {
        PageStyles.save(app, PageStyle())
        Vibes.edit(app) { VibeSettings() }
        Looks.prefs(app).edit().clear().commit()
        ThemeStore.prefs(app).edit().clear().commit()
        ThemeStore.init(app)
        LookUi.init(app)
        BarsFold.set(false)
        RuntimeEnvironment.setFontScale(1f)
        SpotifyTokenProvider.tokenSource = tokens
        Spotify.hooks = hooks
        categories.clear()
    }

    /** [page] with the view models it asks for. */
    private fun content(page: @Composable (ComponentActivity) -> Unit): @Composable (ComponentActivity) -> Unit = { activity ->
        val owner = remember {
            object : ViewModelStoreOwner { override val viewModelStore = ViewModelStore() }.also {
                val models = ViewModelProvider(it, models(activity))
                listOf(PlayerViewModel::class.java, AlbumViewModel::class.java, PlaylistViewModel::class.java, ArtistViewModel::class.java, HomeViewModel::class.java, SearchViewModel::class.java).forEach { kind -> models[kind] }
            }
        }
        CompositionLocalProvider(LocalViewModelStoreOwner provides owner) { Box(Modifier.fillMaxSize().background(AppBackground)) { page(activity) } }
    }

    private fun models(context: Context) = object : ViewModelProvider.Factory {
        private val repository = AppRepository(Api(context))

        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = when (modelClass) {
            AlbumViewModel::class.java -> AlbumViewModel(repository, state)
            PlaylistViewModel::class.java -> PlaylistViewModel(repository, state)
            ArtistViewModel::class.java -> ArtistViewModel(repository, state)
            HomeViewModel::class.java -> HomeViewModel(repository)
            SearchViewModel::class.java -> SearchViewModel(repository, state)
            else -> PlayerViewModel(state, repository)
        } as T
    }

    /** Writes the page into the folder that SPOTISHIT_PICTURES names, to look at it. */
    private fun ShownPage.keep(name: String) {
        val folder = System.getenv("SPOTISHIT_PICTURES")?.let(::File) ?: return
        folder.mkdirs()
        File(folder, "$name.png").outputStream().use { picture().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Gives the covers of a page time to be read. */
    private fun ShownPage.load() = repeat(25) {
        Thread.sleep(20)
        pass(20)
    }

    private val bars = content {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            MainBottomNavigation(rememberNavController(), remember { mutableStateOf(true) }, remember { mutableStateOf(true) })
        }
    }

    /** A cover of two [colours] that lies in a file, so that the page shows a picture. */
    private fun cover(name: String, vararg colours: Int): String = File(app.cacheDir, "$name.png").apply {
        val picture = Bitmap.createBitmap(600, 600, Bitmap.Config.ARGB_8888)
        val paint = Paint().apply { shader = LinearGradient(0f, 0f, 420f, 600f, colours, null, Shader.TileMode.CLAMP) }
        Canvas(picture).apply {
            drawRect(0f, 0f, 600f, 600f, paint)
            drawCircle(400f, 250f, 130f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66FFFFFF })
        }
        outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }.let { "file:///" + it.invariantSeparatorsPath.trimStart('/') }

    private val titles = listOf("Lighthouse", "A Song With a Title That Is Too Long for One Row", "Salt", "North of Here", "Slow Train", "Paper Lanterns", "Undertow", "The Last Ferry", "Glass", "Home Again")
    private fun songs(pictures: List<String>, singer: (Int) -> String = { "Mira Solen" }) = titles.mapIndexed { i, title ->
        SongsModel(100 + i, title, "Harbour", singer(i), pictures[i % pictures.size], "spotify:track:immersive$i", "immersive$i", durationMs = 200_000, explicit = i == 2)
    }

    private val album: @Composable (ComponentActivity) -> Unit = content { activity ->
        val art = remember { cover("harbour", 0xFF0E5C6B.toInt(), 0xFFE9A15B.toInt(), 0xFF7A2E4D.toInt()) }
        val rows = remember { songs(listOf(art)) { if (it == 3) "Mira Solen, Aurora Lane" else "Mira Solen" } }
        SumUpAlbumScreen(remember { NavController(activity) }, viewModel(), listOf(AlbumsModel(1, "Mira Solen", art, "Harbour", "2024-05-17", type = "album", spotifyId = "harbour")), rows, "Harbour", activity)
    }

    private val playlist: @Composable (ComponentActivity) -> Unit = content { activity ->
        val art = remember { cover("evening", 0xFF27306E.toInt(), 0xFFB85C9E.toInt()) }
        val rows = remember { songs(listOf(art, cover("one", 0xFF2E7D4F.toInt(), 0xFFD9E26B.toInt()), cover("two", 0xFFB23A3A.toInt(), 0xFF2B1B3D.toInt()))) { listOf("Aurora Lane", "Kite & Co", "Harbour Lights")[it % 3] } }
        val shown = remember {
            ShownPlaylist(
                "immersivetest", AlbumsModel(1, "Mira", art, "Evening Drive", "Songs for the way home, when the lights are on and the road is empty.", trackCount = rows.size, descriptionHtml = "Songs for the way home, when the lights are on and the road is empty."),
                "", ownerKnown = true, PlaylistRows(rows, rows, emptySet(), hasAdditions = false, whole = true, everyRow = true),
            )
        }
        PlaylistPage(remember { NavController(activity) }, viewModel(), viewModel(), shown, PlaylistSort(PlaylistSortField.CUSTOM), false, remember { PlaylistSongMenus() }, onSort = {})
    }

    private val artist: @Composable (ComponentActivity) -> Unit = content { activity ->
        remember {
            val photo = cover("artist", 0xFFE0B089.toInt(), 0xFF6C4A7E.toInt(), 0xFF1D2A44.toInt())
            val art = listOf(photo, cover("one", 0xFF2E7D4F.toInt(), 0xFFD9E26B.toInt()), cover("two", 0xFFB23A3A.toInt(), 0xFF2B1B3D.toInt()))
            val releases = listOf("Harbour" to "album", "Salt" to "single", "North of Here" to "ep", "First Light" to "album", "Undertow" to "single").mapIndexed { i, (name, type) ->
                AlbumsModel(i, "Mira Solen", art[i % 3], name, "${2026 - i}-05-17", type = type, spotifyId = "release$i")
            }
            ArtistPageCache.put(
                ArtistOverviewModel(
                    id = "immersiveartist", name = "Mira Solen", verified = true, avatarImage = photo, monthlyListeners = 2_480_112, biography = "She wrote her first songs on a ferry between two islands.",
                    topTracks = songs(art).mapIndexed { i, song -> ArtistTrackUi(song, playcount = 9_000_000L / (i + 1)) },
                    popularReleases = releases, discography = releases, leadingReleases = releases, latestReleaseId = "release0",
                    ownPlaylists = listOf(ArtistPlaylist("own", "On the Ferry", art[1], owner = "Mira Solen")),
                    relatedArtists = listOf("Aurora Lane", "Kite & Co", "Harbour Lights").mapIndexed { i, name -> ArtistsModel(name, art[i], "related$i") },
                    events = (1..3).map { ArtistEvent("e$it", "Evening $it", "2099-04-0${it}T19:00+02:00", "Oslo", "Hall $it") }, eventCount = 3,
                ),
            )
        }
        ArtistScreen(remember { NavController(activity) }, "Mira Solen", "immersiveartist")
    }

    /** The front of the library with [places] and a grid of covers; what was opened is added to [opened]. */
    private fun library(opened: MutableList<String> = ArrayList()): @Composable (ComponentActivity) -> Unit = content {
        val art = remember { listOf(cover("one", 0xFF2E7D4F.toInt(), 0xFFD9E26B.toInt()), cover("two", 0xFFB23A3A.toInt(), 0xFF2B1B3D.toInt()), cover("evening", 0xFF27306E.toInt(), 0xFFB85C9E.toInt())) }
        ImmersiveLibrary(LibraryPlace.entries.associateWith { { opened += it.name } }, { opened += "search" }, { opened += "create" }, { LibraryAccountButton(AccountModel()) {} }) {
            item(key = "title", span = { GridItemSpan(maxLineSpan) }) { ShelfHeading("Recently added", inset = false) { opened += "all" } }
            items(titles) { title -> CoverTile(art[title.length % 3].toUri(), title, "Mira Solen") { opened += title } }
        }
    }

    private val home: @Composable (ComponentActivity) -> Unit = content { activity ->
        val feed = remember {
            HomeModules.init(app)
            HomeModules.save(app, HomeModules.DEFAULT.copy(hidden = setOf(HomeModules.Module.NOW_PLAYING, HomeModules.Module.NEW_RELEASES, HomeModules.Module.EXTENSIONS, HomeModules.Module.ORPHEON)))
            val art = listOf(cover("harbour", 0xFF0E5C6B.toInt(), 0xFFE9A15B.toInt(), 0xFF7A2E4D.toInt()), cover("one", 0xFF2E7D4F.toInt(), 0xFFD9E26B.toInt()), cover("evening", 0xFF27306E.toInt(), 0xFFB85C9E.toInt()), cover("two", 0xFFB23A3A.toInt(), 0xFF2B1B3D.toInt()))
            fun cards(from: Int, line: String) = titles.drop(from).mapIndexed { i, title -> HomeItem.Playlist(title, art[(i + from) % 4], line, "home$from$i") }
            HomeFeedModel("", listOf(
                HomeSection("", listOf(HomeItem.LikedSongs) + cards(1, "").take(7)),
                HomeSection("Made For You", cards(0, "Aurora Lane, Kite & Co, Harbour Lights and more"), recommended = true),
                HomeSection("Recently played", cards(3, "Mira Solen")),
                HomeSection("Artists you like", listOf("Mira Solen", "Aurora Lane", "Kite & Co").mapIndexed { i, name -> HomeItem.Artist(name, art[i], "homeartist$i") }),
            ))
        }
        HomeFeedContent(remember { NavController(activity) }, feed) {}
    }

    private val search: @Composable (ComponentActivity) -> Unit = content { activity ->
        remember {
            val art = listOf(cover("harbour", 0xFF0E5C6B.toInt(), 0xFFE9A15B.toInt(), 0xFF7A2E4D.toInt()), cover("one", 0xFF2E7D4F.toInt(), 0xFFD9E26B.toInt()))
            val kept = Class.forName(BrowseTileImages::class.java.name + "\$Saved").declaredConstructors.first { it.parameterCount == 3 }.apply { isAccessible = true }
            BrowseTileImages.queries.forEachIndexed { i, query -> categories[query] = kept.newInstance(System.currentTimeMillis(), listOf(LibraryEntry("category$i", "Playlist", "Playlist", art[i % 2], isPlaylist = true)), art[i % 2]) }
        }
        SumUpSearchScreen(remember { NavController(activity) }, SearchResults(), viewModel())
    }

    private val localSearch: @Composable (ComponentActivity) -> Unit = content { activity -> LocalSearchScreen(remember { NavController(activity) }, radio = true) }

    /** Scrolls [page] down step by step in [window] and returns what is wrong with its controls, of which [wanted] must have been there. */
    private fun faultsWhileScrolling(window: PhoneWindow, page: @Composable (ComponentActivity) -> Unit, wanted: List<String>, steps: Int = 8): List<String> = window.open(page) {
        val seen = HashSet<String>()
        val wrong = LinkedHashSet<String>()
        repeat(steps) {
            val found = controls()
            found.mapTo(seen) { it.name }
            seen += texts()
            // What the window's edge cuts comes with the next step, and what lies below the bar is drawn under it.
            wrong += window.faults(found.filterNot { it.cut }, emptyList()).filterNot { "under a system bar" in it || "lie over each other" in it }
            scroll(window.height * 0.4f)
        }
        wrong.map { "$window: $it" } + wanted.filter { name -> seen.none { name in it } }.map { "$window: $it is missing" }
    }

    private val pageWindows = listOf(
        PhoneWindow(411, 890), PhoneWindow(360, 640, 1.3f, buttons = 48), PhoneWindow(320, 560, 2f, buttons = 48), PhoneWindow(411, 890, rightToLeft = true),
        PhoneWindow(820, 400, cutout = 40), PhoneWindow(700, 840), PhoneWindow(1180, 820), PhoneWindow(411, 400),
    )

    @Test
    fun theButtonsOfAnAlbumAreThereInEveryWindow() {
        val wanted = listOf("Back", "More options", "Play", "Shuffle", "Spotify shuffle options", "Sort", "Select", "Lighthouse", "Home Again")
        val wrong = pageWindows.flatMap { faultsWhileScrolling(it, album, wanted) }
        PageStyles.save(app, PageStyles.current.copy(wideButtons = false, listCover = ListCover.FULL))
        val round = pageWindows.flatMap { faultsWhileScrolling(it, album, wanted) }
        assertEquals("", (wrong + round.map { "round, full cover, $it" }).joinToString("\n"))
    }

    @Test
    fun theButtonsOfAPlaylistAreThereInEveryWindow() {
        val wanted = listOf("Back", "More options", "Play", "Shuffle", "Spotify shuffle options", "Lighthouse", "Home Again")
        assertEquals("", pageWindows.flatMap { faultsWhileScrolling(it, playlist, wanted) }.joinToString("\n"))
    }

    @Test
    fun theButtonsOfAnArtistAreThereInEveryWindow() {
        val wanted = listOf("Back", "More options", "Play", "Follow Mira Solen", "Music", "Events", "Top songs", "Popular releases")
        assertEquals("", pageWindows.flatMap { faultsWhileScrolling(it, artist, wanted, steps = 12) }.joinToString("\n"))
    }

    @Test
    fun theButtonsOfHomeAreThereInEveryWindow() {
        val wanted = listOf("Music", "Made For You", "Recently played", "Lighthouse", "Liked Songs", "Customize Home")
        assertEquals("", pageWindows.flatMap { faultsWhileScrolling(it, home, wanted, steps = 12) }.joinToString("\n"))
        // The account stands beside the title, and in the row of the filters once the title is gone.
        PhoneWindow(411, 890).open(home) {
            val account = { controls().filter { it.name == "Switch account" || it.name == "•" || it.name == "Profile and controls" } }
            assertEquals(controls().joinToString { it.name }, 1, account().size)
            scroll(600f)
            assertEquals(1, account().size)
        }
    }

    @Test
    fun theButtonsOfSearchAreThereInEveryWindow() {
        val wanted = listOf("Scan a Spotify Code", "Browse all", "Previews")
        val own = listOf("Scan a Spotify Code", "Local", "Podcasts", "Live radio")
        assertEquals("", pageWindows.flatMap { faultsWhileScrolling(it, search, wanted) + faultsWhileScrolling(it, localSearch, own, steps = 3) }.joinToString("\n"))
    }

    @Test
    fun theLibraryOpensItsPlacesAndKeepsTheirOrder() {
        val opened = ArrayList<String>()
        PhoneWindow(411, 1400).open(library(opened)) {
            assertFalse("not switched on", shows("Folders") || "Folders" in texts())
            press("Albums")
            press("Recently added")
            assertEquals(listOf("ALBUMS", "all"), opened)
            press("Edit")
            press("Folders")
            press("Podcasts")
            press("Done")
            assertEquals(listOf("ALBUMS", "all"), opened)
            assertTrue("Folders" in texts() && "Podcasts" !in texts())
        }
        PhoneWindow(411, 1400).open(library()) { assertTrue("kept", "Folders" in texts() && "Podcasts" !in texts()) }
    }

    @Test
    fun theLibraryHoldsItsButtonsInEveryWindow() {
        val wanted = listOf("Search your library", "Create a playlist", "Playlists", "Liked Songs", "Downloaded", "Recently added")
        val front = pageWindows.flatMap { faultsWhileScrolling(it, library(), wanted + "Edit") }
        val edited = pageWindows.flatMap { window ->
            window.open(library()) {
                press("Edit")
                window.faults(controls().filterNot { it.cut }, listOf("Done")).filterNot { "under a system bar" in it }.map { "edited, $window: $it" }
            }
        }
        assertEquals("", (front + edited).joinToString("\n"))
    }

    @Test
    fun theStoredListHasEveryPlaceOnce() {
        val all = LibraryPlace.entries
        assertEquals(all, LibraryList.read("").map { it.place })
        assertEquals(all.filter { it.usual }, LibraryList.read("").filter { it.shown }.map { it.place })
        val odd = LibraryList.read("albums,-playlists, albums,gone,")
        assertEquals(all.toSet(), odd.map { it.place }.toSet())
        assertEquals(all.size, odd.size)
        assertEquals(listOf(LibraryRow(LibraryPlace.ALBUMS, true), LibraryRow(LibraryPlace.SONGS, true)), odd.take(2))
        assertEquals(odd, LibraryList.read(LibraryList.write(odd)))
        // A place that this phone does not have is passed over, and the last one stays where it is.
        val here = all.toSet() - LibraryPlace.SONGS
        val moved = LibraryList.read(LibraryList.move("", LibraryPlace.ALBUMS, 1, here)).map { it.place }
        assertEquals(listOf(LibraryPlace.PLAYLISTS, LibraryPlace.ARTISTS, LibraryPlace.SONGS, LibraryPlace.LIKED, LibraryPlace.ALBUMS), moved.take(5))
        assertEquals("", LibraryList.move("", all.last(), 1, here))
        assertFalse(LibraryList.read(LibraryList.switch("", LibraryPlace.ALBUMS)).first { it.place == LibraryPlace.ALBUMS }.shown)
    }

    @Test
    fun theChoicesOfTheStructureAreStored() {
        val style = PageStyle(structure = AppStructure.IMMERSIVE, pageTitles = TitleSize.HUGE, listCover = ListCover.FULL, wideButtons = false, rowLines = false, foldBars = false, libraryEntries = "albums,-artists")
        assertEquals(style, PageStyle.decode(style.encode()))
        assertEquals(PageStyle(), PageStyle.decode(PageStyle().encode()))
    }

    @Test
    fun theBarsHoldTheirButtonsInEveryWindow() {
        val windows = listOf(
            PhoneWindow(411, 890), PhoneWindow(360, 640, 1.3f, buttons = 48), PhoneWindow(300, 520, 2f, buttons = 48),
            PhoneWindow(411, 890, rightToLeft = true), PhoneWindow(700, 840), PhoneWindow(1180, 820),
        )
        val wrong = windows.flatMap { window ->
            window.open(bars) {
                val wanted = listOf("Home", "Search", "Library", "Play") + if (window.width >= 380) listOf("Next") else emptyList()
                window.faults(controls(), wanted).map { "$window: $it" }
            }
        }
        assertEquals("", wrong.joinToString("\n"))
    }

    @Test
    fun foldedBarsAreOneLineWithTheSongBetweenTheTabAndSearch() {
        val window = PhoneWindow(411, 890)
        window.open(bars) {
            val before = controls()
            BarsFold.set(true)
            settle()
            val after = controls()
            assertEquals(emptyList<String>(), window.faults(after, listOf("Home", "Search", "Play")))
            assertFalse("only the open tab is left", after.any { it.name == "Library" || it.name == "Next" })
            val (home, search) = listOf("Home", "Search").map { name -> after.first { it.name == name }.whole }
            val play = after.first { it.name == "Play" }.whole
            assertEquals("one line", home.center.y, play.center.y, 3f)
            assertTrue("$home, $play, $search", home.right < play.left && play.right < search.left)
            press("Home")
            assertFalse("a tap brings the tabs back", BarsFold.folded)
            assertEquals(before.map { it.name }, controls().map { it.name })
        }
    }

    @Test
    fun aPageFoldsTheBarsOnlyWhenItIsScrolledAWay() {
        fun scroll(vararg moved: Float): Boolean {
            BarsFold.set(false)
            moved.forEach { BarsFold.follow(it, 0f, 30f) }
            return BarsFold.folded
        }
        assertFalse("a little", scroll(-20f))
        assertTrue("on and on", scroll(-20f, -20f))
        assertFalse("down and up again", scroll(-20f, 5f, -20f))
        assertFalse("back up", scroll(-40f, 15f, 20f))
        assertTrue("up a little", scroll(-40f, 15f))
        BarsFold.follow(0f, 4f, 30f)
        assertFalse("the top is pulled", BarsFold.folded)
    }

    @Test
    fun pictures() {
        if (System.getenv("SPOTISHIT_PICTURES") == null) return
        val phone = PhoneWindow(392, 850, fine = true)
        val windows = listOf("phone" to phone, "side" to PhoneWindow(850, 392, fine = true), "fold" to PhoneWindow(700, 820, fine = true),
            "rtl" to PhoneWindow(392, 850, rightToLeft = true, fine = true), "small" to PhoneWindow(320, 640, text = 1.5f, fine = true))
        val pages = listOf("album" to album, "playlist" to playlist, "artist" to artist, "library" to library(), "home" to home, "search" to search, "search-local" to localSearch)
        for ((name, page) in pages) {
            for ((kind, window) in windows) window.open(page) {
                load()
                keep("$name-$kind")
                if (window == phone) for (step in 1..2) {
                    scroll(420f)
                    keep("$name-$kind-$step")
                }
            }
        }
        PageStyles.save(app, PageStyles.current.copy(wideButtons = false, listCover = ListCover.FULL))
        phone.open(album) { load(); keep("album-full") }
        PageStyles.save(app, PageStyles.current.copy(wideButtons = true, listCover = ListCover.CARD))
        ThemeStore.apply(app, "Light", Design.ALL.first { it.palette.startsWith("FFFFFF") }.palette)
        for ((name, page) in pages + ("bars" to bars)) phone.open(page) { load(); keep("$name-light") }
        ThemeStore.apply(app, "Immersive", Design.ALL.first { it.pages.structure == AppStructure.IMMERSIVE }.palette)
        for ((name, window) in listOf("phone" to phone, "fold" to PhoneWindow(700, 820, fine = true))) window.open(bars) {
            keep("bars-$name")
            if (window.width < 600) {
                BarsFold.set(true)
                settle()
                keep("bars-$name-folded")
            }
        }
    }
}
