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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.music.spotui.R
import com.music.spotui.di.SongPlayer
import com.music.spotui.local.LocalLibraryStore
import com.music.spotui.local.LocalPermissionCard
import com.music.spotui.smart.SmartPlaylist
import com.music.spotui.stream.Lang
import com.music.spotui.ui.components.themedBackground
import com.music.spotui.ui.immersive.CoverTile
import com.music.spotui.ui.immersive.ImmersiveLibrary
import com.music.spotui.ui.immersive.ImmersiveLibraryTop
import com.music.spotui.ui.immersive.LibraryPlace
import com.music.spotui.ui.immersive.RoundAction
import com.music.spotui.ui.immersive.RoundButton
import com.music.spotui.ui.immersive.ShelfHeading
import com.music.spotui.ui.immersive.immersive
import com.music.spotui.ui.navigation.Routes
import com.music.spotui.ui.navigation.localAlbumRoute
import com.music.spotui.ui.smart.SmartFlow
import com.music.spotui.ui.smart.entry
import com.music.spotui.ui.smart.rememberSmartPlaylists
import com.music.spotui.ui.theme.AppBackground
import com.music.spotui.ui.theme.ZiroTextPrimary
import com.music.spotui.ui.window.insidePage
import com.music.spotui.vibes.LibraryTitle
import com.music.spotui.vibes.PageStyles
import com.music.spotui.vibes.Part
import com.music.spotui.vibes.customizePart

/** What the music on this phone is narrowed to. */
internal enum class LocalLibraryTab(val label: String) {
    ALL("All"),
    RECENTLY_ADDED("Recently added"),
    SONGS("Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    FOLDERS("Folders"),
}

/** The library while only the music on this phone is used. */
@Composable
internal fun LocalLibraryScreen(navController: NavController) {
    val context = LocalContext.current
    var searchActive by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var tabName by rememberSaveable { mutableStateOf(LocalLibraryTab.ALL.name) }
    val activeTab = LocalLibraryTab.entries.firstOrNull { it.name == tabName } ?: LocalLibraryTab.ALL

    val smart = rememberSmartPlaylists()
    val front = immersive && activeTab == LocalLibraryTab.ALL && !searchActive
    BackHandler(enabled = immersive && !front && !searchActive) { tabName = LocalLibraryTab.ALL.name }
    Box(
        Modifier.fillMaxSize().themedBackground(AppBackground),
    ) {
        LibraryAmbientBackdrop(SongPlayer.currentState()?.coverUri?.value?.takeIf { it.isNotBlank() })
        if (front) {
            LocalLibraryFront(navController, smart, onSearch = { searchActive = true }, onTab = { tabName = it.name })
            return@Box
        }
        Column(Modifier.fillMaxSize().customizePart(Part.LIBRARY_BACKDROP).statusBarsPadding()) {
            Column(Modifier.customizePart(Part.LIBRARY_TOP)) {
            if (immersive && !searchActive) {
                ImmersiveLibraryTop(Lang.t(activeTab.label), { tabName = LocalLibraryTab.ALL.name }, { searchActive = true }) { SmartFlow.chooseWithoutAccount(context) }
                return@Column
            }
            AnimatedContent(
                targetState = searchActive,
                modifier = Modifier.fillMaxWidth().height(82.dp).padding(horizontal = 16.dp),
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(130)) },
                label = "local-library-header",
            ) { expanded ->
                if (expanded) {
                    LibrarySearchBarRow(
                        searchActive = searchActive,
                        query = query,
                        onQueryChange = { query = it },
                        onCloseSearch = {
                            searchActive = false
                            query = ""
                        },
                        closeLabel = Lang.t("Close library search"),
                        placeholderText = Lang.t("Search your library"),
                        backIconSize = 30.dp,
                        fieldHeight = 58.dp,
                        placeholderSize = 17.sp,
                        leadingIconSize = 26.dp,
                        clearIconSize = 27.dp,
                    )
                } else {
                    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        val titleStyle = PageStyles.current.libraryTitle
                        val colour = libraryHeaderColour()
                        LibraryTitleText(
                            titleStyle,
                            Lang.t("Your Library"),
                            Modifier.weight(1f).padding(end = 8.dp),
                            if (titleStyle == LibraryTitle.LARGE) 36.sp else libraryTitleSize(titleStyle) * 1.2f,
                            plain = colour,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LibraryIconButton(label = Lang.t("Search"), onClick = { searchActive = true }) {
                                Icon(painterResource(R.drawable.ic_search_big), contentDescription = null, modifier = Modifier.size(29.dp), tint = colour)
                            }
                            LibraryIconButton(label = "Create a playlist", onClick = { SmartFlow.chooseWithoutAccount(context) }) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(30.dp), tint = colour)
                            }
                            LibraryIconButton(label = Lang.t("Settings"), onClick = { navController.navigate(Routes.Settings.route) }) {
                                Icon(painterResource(R.drawable.ic_settings), contentDescription = null, modifier = Modifier.size(26.dp), tint = colour)
                            }
                        }
                    }
                }
            }
            AnimatedVisibility(
                visible = !searchActive,
                enter = fadeIn(tween(220)) + expandVertically(tween(300)),
                exit = fadeOut(tween(120)) + shrinkVertically(tween(220)),
            ) {
                LocalFilterRow(
                    activeTab = activeTab,
                    onSelectTab = { tabName = it.name },
                    modifier = Modifier.insidePage(),
                    onServers = { navController.navigate(Routes.Servers.route) },
                )
            }
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.TopStart) {
                LocalLibrarySection(navController, query = query, tab = activeTab, onSelectTab = { tabName = it.name }, smart = smart)
            }
        }
    }
}

/** The front of the library on this phone in the Immersive structure, with the albums that were added last as covers. */
@Composable
private fun LocalLibraryFront(navController: NavController, smart: List<SmartPlaylist>, onSearch: () -> Unit, onTab: (LocalLibraryTab) -> Unit) {
    val context = LocalContext.current
    val snapshot by LocalLibraryStore.snapshot.collectAsState()
    LaunchedEffect(context) { LocalLibraryStore.ensureStarted(context) }
    val recent = remember(snapshot) {
        val albums = snapshot.albums.associateBy { it.id }
        snapshot.recentlyAdded.mapNotNull { albums[it.albumId] }.distinctBy { it.id }
    }
    val places = buildMap<LibraryPlace, () -> Unit> {
        if (snapshot.hasPermission) {
            put(LibraryPlace.SONGS) { onTab(LocalLibraryTab.SONGS) }
            put(LibraryPlace.ALBUMS) { onTab(LocalLibraryTab.ALBUMS) }
            put(LibraryPlace.ARTISTS) { onTab(LocalLibraryTab.ARTISTS) }
            put(LibraryPlace.FOLDERS) { onTab(LocalLibraryTab.FOLDERS) }
        }
        put(LibraryPlace.SERVERS) { navController.navigate(Routes.Servers.route) }
        put(LibraryPlace.HISTORY) { navController.navigate(Routes.History.route) }
    }
    Box(Modifier.fillMaxSize().customizePart(Part.LIBRARY_BACKDROP).statusBarsPadding()) {
        ImmersiveLibrary(
            places = places,
            onSearch = onSearch,
            onCreate = { SmartFlow.chooseWithoutAccount(context) },
            end = { RoundAction(painterResource(R.drawable.ic_settings), Lang.t("Settings"), RoundButton, filled = false) { navController.navigate(Routes.Settings.route) } },
        ) { columns ->
            if (!snapshot.hasPermission) item(key = "permission", span = { GridItemSpan(maxLineSpan) }) { LocalPermissionCard() }
            if (smart.isNotEmpty()) {
                item(key = "smart", span = { GridItemSpan(maxLineSpan) }) { ShelfHeading(Lang.t("Smart playlists"), inset = false) }
                items(smart, key = { "smart " + it.id }, contentType = { "cover" }) { list ->
                    val item = remember(list) { LibraryUiItem.Entry(list.entry()) }
                    LibraryGridCard(item, onClick = { openLibraryItem(item, navController) }, columns = columns.coerceAtMost(3))
                }
            }
            if (recent.isNotEmpty()) {
                item(key = "recent", span = { GridItemSpan(maxLineSpan) }) { ShelfHeading(Lang.t("Recently added"), inset = false) { onTab(LocalLibraryTab.RECENTLY_ADDED) } }
                items(recent, key = { "album " + it.id }, contentType = { "cover" }) { album ->
                    CoverTile(album.artUri, album.name, album.artist) { navController.navigate(localAlbumRoute(album.id, album.name)) }
                }
            }
        }
    }
}
