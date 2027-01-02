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

import android.content.Context
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.spotui.data.entity.SongsModel
import com.music.spotui.podcast.YourEpisodes
import com.music.spotui.podcast.rememberEpisodeSaved
import com.music.spotui.quality.PlayingQuality
import com.music.spotui.stream.Lang
import com.music.spotui.ui.components.MenuGlyphs
import com.music.spotui.ui.components.accentOnDark
import com.music.spotui.ui.components.readWhole
import com.music.spotui.ui.components.redrawnAlone
import com.music.spotui.ui.components.scrollingText
import com.music.spotui.ui.podcast.ExplicitMark
import com.music.spotui.ui.theme.AppFonts
import com.music.spotui.ui.theme.AppPalette
import com.music.spotui.ui.theme.AppTitle
import com.music.spotui.ui.theme.ZiroRed
import com.music.spotui.vibes.CustomizeMode
import com.music.spotui.vibes.PageStyles
import com.music.spotui.vibes.Part
import com.music.spotui.vibes.TitleSize
import com.music.spotui.vibes.customizePart
import com.music.spotui.vibes.likeBurst
import com.music.spotui.vibes.partColour
import com.music.spotui.vibes.rememberLikeBurst
import com.music.spotui.vibes.vibePress
import kotlinx.coroutines.delay

/** How long a new song may take to name its source before the line that is kept free for it closes. */
private const val SOURCE_WAIT_MS = 10_000L

/** The height that one line of the badge's text takes with its distance to the artist. */
private val FIRST_LINE = 15.sp
private val LINE_GAP = 4.dp

/** The height of the last quality line in pixels; negative until the first one was shown. */
private var lastLinePx = -1

/**
 * The line under the artist with the quality and the source. While a song loads, its source is not
 * known yet; the line keeps its place then, so the title and the small cover beside it do not move
 * and change their size with every song.
 */
@Composable
private fun QualityLine(songId: Int, source: String, quality: String, shown: Boolean) {
    if (!shown) return
    if (source.isNotBlank()) {
        PlayingQuality(songId, source, quality, Modifier.onSizeChanged { lastLinePx = it.height }.padding(top = LINE_GAP))
        return
    }
    var waiting by remember(songId) { mutableStateOf(true) }
    LaunchedEffect(songId) {
        delay(SOURCE_WAIT_MS)
        // What plays has no source to name, and what follows is most likely of the same kind.
        lastLinePx = 0
        waiting = false
    }
    if (!waiting) return
    val height = with(LocalDensity.current) { if (lastLinePx < 0) FIRST_LINE.toDp() + LINE_GAP else lastLinePx.toDp() }
    Spacer(Modifier.height(height))
}

/** A light disc behind a button of 40 dp, a little smaller than what answers a tap. */
private fun Modifier.behindRound(): Modifier = drawBehind { drawCircle(Color.White.copy(alpha = 0.16f), radius = 17.dp.toPx()) }

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun PlayerInfo(
    songTitle: String,
    songSinger: String,
    songId: Int,
    context: Context,
    isLiked: MutableState<Boolean>,
    /** The colour of the cover, for a title that takes it. */
    colour: State<Color>,
    source: String = "",
    /** Whether the line with the source and the quality is switched on; [source] is empty while it is not known. */
    sourceShown: Boolean = true,
    /** The quality text the source gave; used for the badge only until the player's format is known. */
    quality: String = "",
    onArtistClick: (() -> Unit)? = null,
    onTitleClick: (() -> Unit)? = null,
    spotifyTrackId: String = "",
    /** The song as the queue holds it, for the save button. */
    saveSong: com.music.spotui.data.entity.SongsModel? = null,
    savable: Boolean = true,
    /** The podcast episode that plays, which the button saves in "Your Episodes". */
    episodeId: String? = null,
    /** Whether the line below the title begins with the mark of explicit content. */
    explicit: Boolean = false,
    playing: Boolean = false,
    coverUrl: String = "",
    showCoverThumb: Boolean = false,
    /** How much of the small cover and of the buttons at the end is seen, from 0 to 1; read while drawing. */
    thumb: () -> Float = { 1f },
    buttons: () -> Float = { 1f },
    /** Opens the menu of the song, for a page whose top line has no button for it. */
    onMenu: (() -> Unit)? = null,
) {

    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(25.dp, 10.dp)
    ) {

        // The text block's measured height. The small cover takes exactly this height, so its top
        // lines up with the title and its bottom with the last line, as in the official layout.
        var textBlockPx by remember { androidx.compose.runtime.mutableIntStateOf(0) }
        val thumbSize = if (textBlockPx > 0) {
            with(androidx.compose.ui.platform.LocalDensity.current) { textBlockPx.toDp() }.coerceIn(44.dp, 64.dp)
        } else {
            48.dp
        }
        Row(
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            // The small cover shown while a Canvas plays, at the start of the title row.
            // It is decoded at its shown size and is not composed while the artwork is on screen.
            androidx.compose.animation.AnimatedVisibility(
                visible = showCoverThumb && coverUrl.isNotBlank(),
                enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220)) +
                    androidx.compose.animation.expandHorizontally(androidx.compose.animation.core.tween(220)),
                exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(160)) +
                    androidx.compose.animation.shrinkHorizontally(androidx.compose.animation.core.tween(200)),
            ) {
                com.music.spotui.ui.components.ResilientArtworkImage(
                    url = coverUrl,
                    modifier = Modifier
                        .padding(end = 14.dp)
                        .size(thumbSize)
                        .graphicsLayer { alpha = thumb() }
                        .clip(RoundedCornerShape(if (PageStyles.current.panels) 6.dp else 4.dp)),
                    highRes = false,
                    compact = true,
                    contentDescription = "",
                )
            }
            val pageStyle = PageStyles.current
            val ownFont = AppFonts.known(pageStyle.titleFont)
            val ownFamily = ownFont?.let(AppFonts::family)
            val fit = ownFont?.let(AppFonts::fitBeside) ?: 1f
            val textColour = partColour(pageStyle.titleColour) { colour.value }
            // Beside the small cover of a Canvas the title keeps its place at the start.
            val centred = pageStyle.titleCentred && !showCoverThumb
            Column(
                Modifier
                    .onSizeChanged { textBlockPx = it.height }
                    .customizePart(Part.TITLE)
                    // The save button takes room on one side only; the same room on the other centres the title on the screen.
                    .then(if (centred) Modifier.fillMaxWidth().padding(start = (if (savable || episodeId != null) 52.dp else 12.dp) + (if (onMenu != null) 44.dp else 0.dp)) else Modifier),
                horizontalAlignment = if (centred) Alignment.CenterHorizontally else Alignment.Start,
            ) {
                Text(
                    modifier = Modifier
                        .then(
                            if (onTitleClick != null) Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onTitleClick() } else Modifier,
                        )
                        .redrawnAlone(room = 8.dp)
                        .scrollingText(Lang.name(songTitle), rounds = if (playing) Int.MAX_VALUE else 0),
                    text = Lang.name(songTitle),
                    color = textColour,
                    fontSize = 19.sp * pageStyle.titleSize.scale * fit,
                    // Headings of the listener's own font are drawn in it; the standard title stays as it is.
                    fontFamily = ownFamily ?: if (AppFonts.choice.titles.isNotEmpty()) AppTitle else null,
                    fontWeight = if (pageStyle.titleSize == TitleSize.NORMAL) FontWeight.Medium else FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (explicit) {
                        ExplicitMark()
                        Spacer(Modifier.width(5.dp))
                    }
                    Text(
                        text = Lang.name(songSinger),
                        color = textColour.copy(alpha = 0.75f),
                        fontSize = 13.sp * fit,
                        fontFamily = ownFamily,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = (
                            if (onArtistClick != null) Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onArtistClick() } else Modifier
                        ).readWhole(songSinger, playing),
                    )
                }
                QualityLine(songId, source, quality, shown = sourceShown && !pageStyle.qualityBelow)
            }
        }

        val likeBurst = rememberLikeBurst(isLiked.value, songId)
        val likeDemo = CustomizeMode.likeDemo
        val firstLikeDemo = remember { likeDemo }
        LaunchedEffect(likeDemo) { if (likeDemo != firstLikeDemo) likeBurst.fire() }
        val saveView = androidx.compose.ui.platform.LocalView.current
        val style = PageStyles.current
        val markSize = if (style.roundButtons) 20.dp else 26.dp
        val round = Modifier.graphicsLayer { alpha = buttons() }.then(if (style.roundButtons) Modifier.behindRound() else Modifier)
        // Round buttons have the size that Android asks of a touch target beside another one.
        val touch = if (style.roundButtons) 44.dp else 40.dp
        if (episodeId != null) {
            if (saveSong != null) com.music.spotui.ui.components.EpisodeSaveButton(saveSong, size = markSize, touch = touch, on = accentOnDark(AppPalette), modifier = Modifier.customizePart(Part.LIKE).then(round), shape = style.saveShape)
        } else if (savable) com.music.spotui.ui.components.SaveButton(
            saved = com.music.spotui.playlistedit.rememberAdded(spotifyTrackId, isLiked.value),
            item = songId,
            size = markSize,
            touch = touch,
            on = accentOnDark(AppPalette),
            shape = style.saveShape,
            modifier = Modifier.customizePart(Part.LIKE).likeBurst(likeBurst, accentOnDark(AppPalette), ZiroRed).then(round),
        ) {
            val song = saveSong
                ?: com.music.spotui.data.entity.SongsModel(songId, songTitle, "", songSinger, coverUrl, "", spotifyTrackId)
            com.music.spotui.ui.components.SaveSheet.tap(context, saveView, song)
        }
        if (onMenu != null) {
            if (!style.roundButtons) Spacer(Modifier.width(4.dp))
            val press = remember { MutableInteractionSource() }
            androidx.compose.foundation.layout.Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .vibePress(press)
                    .size(touch)
                    .then(round)
                    .clickable(interactionSource = press, indication = null, role = Role.Button, onClick = onMenu),
            ) { Icon(MenuGlyphs.Dots, Lang.t("More options"), Modifier.size(22.dp), tint = Color.White) }
        }
    }

}
