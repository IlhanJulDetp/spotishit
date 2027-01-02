/*
 * Spotishit - an open music player framework.
 * Copyright (C) 2026 Spotishit contributors. Portions are derived from the
 * upstream projects listed in NOTICE.md, whose authors retain their copyright.
 *
 * This file is part of Spotishit and is distributed under the terms of the
 * GNU Affero General Public License version 3. See LICENSE and NOTICE.md in
 * the project root. Spotishit is not affiliated with, endorsed by, or
 * sponsored by any music streaming service.
 *
 * The layout of the head and of the top songs follows Revera
 * (https://github.com/caruno-git/Revera), GPL-3.0, ui/immersive/screens/ImmersiveArtistScreen.kt.
 */
package com.music.spotui.ui.immersive

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.music.spotui.R
import com.music.spotui.data.entity.AlbumsModel
import com.music.spotui.data.entity.SongsModel
import com.music.spotui.library.FollowedArtists
import com.music.spotui.stream.Lang
import com.music.spotui.stream.LookUi
import com.music.spotui.ui.artist.ArtistGlyphs
import com.music.spotui.ui.artist.BarHeight
import com.music.spotui.ui.artist.CoverPicture
import com.music.spotui.ui.artist.HeaderPlaces
import com.music.spotui.ui.artist.releaseLine
import com.music.spotui.ui.artist.rememberFollowing
import com.music.spotui.ui.components.GlassBackdrop
import com.music.spotui.ui.components.LeanArtwork
import com.music.spotui.ui.components.glassArea
import com.music.spotui.ui.components.rememberGlassArea
import com.music.spotui.ui.screens.AnimatedPressable
import com.music.spotui.ui.screens.pageBackground
import com.music.spotui.ui.theme.ZiroTextPrimary
import com.music.spotui.ui.theme.ZiroTextSecondary
import com.music.spotui.ui.window.acrossPage
import com.music.spotui.ui.window.pagePadding
import com.music.spotui.ui.window.pictureAlignment
import com.music.spotui.ui.window.toWindowEdge

/** The artist's [photo] from edge to edge, which fades into the page and scrolls away with it. */
@OptIn(ExperimentalGlideComposeApi::class)
@Composable
internal fun ImmersiveArtistPhoto(photo: String, color: Color, places: HeaderPlaces, modifier: Modifier) {
    val page = pageBackground()
    val height = with(LocalDensity.current) { places.photo.toDp() }
    Box(
        modifier.fillMaxWidth().height(height).clipToBounds().graphicsLayer {
            val gone = places.scroll >= places.photo
            alpha = if (gone) 0f else 1f
            translationY = if (gone) 0f else -places.scroll
        }.background(if (photo.isBlank()) color else page),
    ) {
        if (photo.isNotBlank()) {
            GlideImage(
                model = photo,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = pictureAlignment().let { if (it == Alignment.Center) Alignment.TopCenter else it },
                requestBuilderTransform = LeanArtwork.transform,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(
            Modifier.fillMaxSize().drawBehind {
                drawRect(
                    Brush.verticalGradient(
                        0f to page.copy(alpha = if (page.luminance() > 0.4f) 0f else 0.35f), 0.22f to page.copy(alpha = 0f),
                        0.5f to page.copy(alpha = 0f), 0.82f to page.copy(alpha = 0.72f), 1f to page,
                    ),
                )
            },
        )
    }
}

/**
 * The buttons of an artist: Play in the middle with Shuffle and Follow beside it. [first] stands at the
 * start, where the page has something to show there. [allow] takes the place of Follow for a blocked artist.
 */
@Composable
internal fun ImmersiveArtistButtons(
    id: String,
    name: String,
    playing: Boolean,
    shuffled: Boolean,
    onPlay: (() -> Unit)?,
    onShuffle: () -> Unit,
    allow: (() -> Unit)?,
    first: @Composable () -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = Gutter).padding(top = 14.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            first()
            Spacer(Modifier.weight(1f))
            if (onPlay != null) {
                RoundAction(painterResource(R.drawable.ic_player_shuffle), Lang.t(if (shuffled) "Disable shuffle" else "Enable shuffle"), SideButton, filled = false, on = shuffled, onClick = onShuffle)
            }
        }
        if (onPlay != null) {
            RoundAction(
                painterResource(if (playing) R.drawable.ic_playing else R.drawable.play_svgrepo_com),
                Lang.t(if (playing) "Pause" else "Play"), 70.dp, filled = true, Modifier.padding(horizontal = 18.dp), onClick = onPlay,
            )
        }
        Box(Modifier.weight(1f)) {
            if (id.isNotBlank()) {
                if (allow != null) RoundAction(rememberVectorPainter(ArtistGlyphs.Blocked), Lang.t("Allow to play this artist"), SideButton, filled = false, onClick = allow)
                else FollowAction(id, name)
            }
        }
    }
}

private val SideButton = 48.dp

@Composable
private fun FollowAction(id: String, name: String) {
    val context = LocalContext.current
    val following by rememberFollowing(id)
    RoundAction(
        rememberVectorPainter(if (following) Icons.Filled.Check else Icons.Filled.Add),
        Lang.format(if (following) "Unfollow {}" else "Follow {}", name), SideButton, filled = false, on = following,
    ) { FollowedArtists.set(context, id, name, !following) }
}

/** The bar over an artist's page: back and more on glass, and the name once the large one is gone. */
@Composable
internal fun ImmersiveArtistBar(name: String, backdrop: GlassBackdrop?, places: HeaderPlaces, onBack: () -> Unit, onMenu: (() -> Unit)?) {
    val glass = backdrop?.let { rememberGlassArea(it) }
    val status = with(LocalDensity.current) { places.bar.toDp() } - BarHeight
    val covers by remember(places) { derivedStateOf { places.height > 0 && places.scroll >= places.nameTop } }
    val shown: () -> Float = { if (places.height == 0) 0f else places.part(places.nameTop - places.bar * 0.6f, places.nameTop.toFloat()) }
    PlainTop.Follow(covers)
    Box(Modifier.fillMaxWidth()) {
        Spacer(
            Modifier
                .toWindowEdge()
                .fillMaxWidth()
                .height(status + BarHeight)
                // What passes below the bar is not opened through it.
                .then(if (covers) Modifier.pointerInput(Unit) { detectTapGestures { } } else Modifier)
                .drawBehind { drawRect(pageBackground(), alpha = shown()) },
        )
        Box(Modifier.fillMaxWidth().then(if (glass == null) Modifier else Modifier.glassArea(glass)).padding(top = status).height(BarHeight).padding(horizontal = 14.dp)) {
            Text(
                Lang.name(name),
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 54.dp).graphicsLayer { alpha = shown() },
                color = ZiroTextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            GlassButton(rememberVectorPainter(Icons.AutoMirrored.Filled.ArrowBack), Lang.t("Back"), glass, onBack, Modifier.align(Alignment.CenterStart))
            if (onMenu != null) GlassButton(painterResource(R.drawable.ic_dots), Lang.t("More options"), glass, onMenu, Modifier.align(Alignment.CenterEnd))
        }
    }
}

/** Songs in columns of four that scroll sideways and stop at a column. [row] draws the song at a place. */
@Composable
internal fun SongColumns(songs: List<SongsModel>, pageWidth: Dp, row: @Composable (Int) -> Unit) {
    val state = rememberLazyListState()
    val columns = remember(songs) { songs.indices.chunked(ROWS) }
    // A bit of the next column shows that there is more.
    val width = if (columns.size == 1) pageWidth else min(pageWidth * 0.88f, 400.dp)
    LazyRow(
        modifier = Modifier.acrossPage(),
        state = state,
        contentPadding = pagePadding(side = 0.dp),
        flingBehavior = rememberSnapFlingBehavior(state),
    ) {
        items(columns, key = { songs[it.first()].id }) { places ->
            Column(Modifier.width(width)) { places.forEach { row(it) } }
        }
    }
}

private const val ROWS = 4

/** The latest release of an artist with its cover, above their other music. */
@Composable
internal fun LatestRelease(release: AlbumsModel, onClick: () -> Unit) {
    AnimatedPressable(onClick, Lang.name(release.name), LookUi.round(12f), Modifier.fillMaxWidth().padding(horizontal = Gutter).padding(top = 26.dp)) {
        Row(Modifier.fillMaxWidth().background(quietFill).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            CoverPicture(release.coverUri, 84.dp)
            Column(Modifier.weight(1f).padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Latest release", color = ZiroTextSecondary, fontSize = 13.sp, maxLines = 1)
                Text(Lang.name(release.name), color = ZiroTextPrimary, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(Lang.name(releaseLine(release)), color = ZiroTextSecondary, fontSize = 13.sp, maxLines = 1)
            }
        }
    }
}
