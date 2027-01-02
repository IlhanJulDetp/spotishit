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
 * The arrangement follows Myspoti (https://github.com/kota-zo/myspoti) and Revera
 * (https://github.com/caruno-git/Revera), ui/immersive/screens/ImmersiveContextScreen.kt and
 * components/ImmersiveTopBar.kt, both published under GPL-3.0.
 */
package com.music.spotui.ui.immersive

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.spotui.R
import com.music.spotui.di.CoverPaletteColors
import com.music.spotui.di.SpotifyShuffleMode
import com.music.spotui.stream.Lang
import com.music.spotui.stream.LookUi
import com.music.spotui.ui.components.ShuffleModeChoices
import com.music.spotui.ui.components.glassArea
import com.music.spotui.ui.components.glassBackdrop
import com.music.spotui.ui.components.label
import com.music.spotui.ui.components.rememberGlassArea
import com.music.spotui.ui.screens.BAR_ROW
import com.music.spotui.ui.screens.PlaylistAmbience
import com.music.spotui.ui.screens.PlaylistCollapse
import com.music.spotui.ui.screens.PlaylistMetaLine
import com.music.spotui.ui.screens.PlaylistReach
import com.music.spotui.ui.screens.collapseAnchor
import com.music.spotui.ui.screens.collapsePlayAnchor
import com.music.spotui.ui.screens.collapsingCover
import com.music.spotui.ui.screens.collapsingTitle
import com.music.spotui.ui.screens.pageBackground
import com.music.spotui.ui.theme.ZiroAccent
import com.music.spotui.ui.theme.ZiroTextPrimary
import com.music.spotui.ui.window.insidePage
import com.music.spotui.ui.window.pageSide
import com.music.spotui.ui.window.pictureAcross
import com.music.spotui.ui.window.toWindowEdge
import com.music.spotui.ui.window.windowLayout
import com.music.spotui.vibes.ListCover
import com.music.spotui.vibes.PageStyles
import kotlin.math.roundToInt

/** The share of the page's width that a cover has as a card, and the widest it gets. */
private const val CARD_SHARE = 0.66f
private val CardMax = 280.dp

/** What stays free at both sides of the card: the round buttons of the top bar stand there. */
private val BesideCard = 64.dp

/** The width of a cover as a card. */
private fun Modifier.cardWidth() = layout { cover, limits ->
    val width = minOf((limits.maxWidth * CARD_SHARE).roundToInt(), limits.maxWidth - BesideCard.roundToPx() * 2, CardMax.roundToPx())
    val placed = cover.measure(Constraints.fixedWidth(width.coerceAtLeast(0)))
    layout(placed.width, placed.height) { placed.place(0, 0) }
}

/** The cover beside the text, in a low or a wide window. */
private val CoverBeside = 220.dp
private val CoverBesideLow = 168.dp

/** The widest the pair of Play and Shuffle gets. */
private val ButtonsMax = 440.dp

/** Whether the head of a list stands in the middle of the page, as it does in an upright window. */
@Composable
internal fun centresList(): Boolean = !windowLayout().lowLandscape && pageSide() == 0.dp

/** Lets the glass of the top bar show this list. */
internal fun Modifier.behindGlass(collapse: PlaylistCollapse): Modifier = collapse.glass?.let { glassBackdrop(it) } ?: this

/**
 * The head of an album, a playlist or another list: its [cover], the title, [credit], such as the artist, in the
 * accent colour, a line of [facts] and the [controls]. Without a cover it begins with a large title. In a low
 * or wide window the cover stands beside the text.
 */
@Composable
internal fun ImmersiveListHead(
    title: String,
    collapse: PlaylistCollapse,
    palette: CoverPaletteColors,
    cover: (@Composable (Modifier) -> Unit)?,
    credit: String = "",
    onCredit: () -> Unit = {},
    reach: PlaylistReach = PlaylistReach.NONE,
    facts: String? = "",
    onFacts: (() -> Unit)? = null,
    details: (@Composable () -> Unit)? = null,
    controls: @Composable () -> Unit,
) {
    val low = windowLayout().lowLandscape
    val beside = cover != null && !centresList()
    val align = if (cover == null || beside) Alignment.Start else Alignment.CenterHorizontally
    val words: @Composable (Modifier) -> Unit = { modifier ->
        HeadWords(title, credit, onCredit, align, modifier, lead = cover == null, collapse)
    }
    val rest: @Composable () -> Unit = {
        val line = if (onFacts == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onFacts)
        PlaylistMetaLine(reach, facts, Modifier.padding(horizontal = Gutter).padding(top = 5.dp).then(line))
        if (details != null) Box(Modifier.padding(horizontal = Gutter).padding(top = 14.dp)) { details() }
        Spacer(Modifier.height(16.dp))
        controls()
    }
    Box(Modifier.fillMaxWidth()) {
        // A cover from edge to edge fades into the page itself.
        val full = cover != null && !beside && PageStyles.current.listCover == ListCover.FULL
        if (!full) PlaylistAmbience(palette = palette, alpha = if (cover == null) 0.7f else 1f)
        when {
            cover == null -> Column(Modifier.fillMaxWidth().insidePage(toEdge = true).statusBarsPadding().padding(top = BAR_ROW)) {
                words(Modifier)
                rest()
            }
            beside -> Row(
                Modifier.fillMaxWidth().insidePage(toEdge = true).statusBarsPadding().padding(top = BAR_ROW, start = Gutter, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                cover(Modifier.size(if (low) CoverBesideLow else CoverBeside).collapsingCover(collapse).asCard())
                Column(Modifier.weight(1f)) {
                    words(Modifier)
                    rest()
                }
            }
            full -> Column(Modifier.fillMaxWidth(), horizontalAlignment = align) {
                Box(Modifier.pictureAcross(1f).collapsingCover(collapse), contentAlignment = Alignment.BottomCenter) {
                    cover(Modifier.fillMaxSize())
                    Spacer(
                        Modifier.fillMaxSize().drawBehind {
                            val page = pageBackground()
                            drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.28f), 0.2f to Color.Transparent, 0.45f to page.copy(alpha = 0f), 0.98f to page))
                        },
                    )
                    HeadWords(title, credit, onCredit, align, Modifier, lead = false, collapse, fades = false)
                }
                rest()
            }
            else -> Column(Modifier.fillMaxWidth().statusBarsPadding(), horizontalAlignment = align) {
                Spacer(Modifier.height(18.dp))
                cover(Modifier.cardWidth().aspectRatio(1f).collapsingCover(collapse).asCard())
                Spacer(Modifier.height(18.dp))
                words(Modifier)
                rest()
            }
        }
    }
}

private fun Modifier.asCard(): Modifier {
    val shape = LookUi.round(10f)
    return shadow(16.dp, shape, clip = false).clip(shape)
}

@Composable
private fun HeadWords(
    title: String,
    credit: String,
    onCredit: () -> Unit,
    align: Alignment.Horizontal,
    modifier: Modifier,
    lead: Boolean,
    collapse: PlaylistCollapse,
    fades: Boolean = true,
) {
    val text = if (align == Alignment.Start) TextAlign.Start else TextAlign.Center
    Column(modifier.fillMaxWidth().padding(horizontal = Gutter), horizontalAlignment = align) {
        val size = if (lead) largeTitle else 23.sp * PageStyles.current.pageTitles.scale
        Text(
            Lang.name(title),
            modifier = if (fades) Modifier.collapsingTitle(collapse, lead) else Modifier.collapseAnchor(collapse) { titleCenter = it.center.y },
            color = ZiroTextPrimary,
            fontSize = size,
            lineHeight = size * 1.18f,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.3).sp,
            textAlign = text,
        )
        if (credit.isNotBlank()) {
            Text(
                Lang.name(credit),
                modifier = Modifier
                    .clip(LookUi.round(8f))
                    .clickable(role = Role.Button, onClick = onCredit)
                    .heightIn(min = 32.dp)
                    .wrapContentHeight()
                    .padding(horizontal = if (text == TextAlign.Center) 8.dp else 0.dp),
                color = ZiroAccent,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                textAlign = text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Play and Shuffle as two equal buttons, or round ones as Customize has it, and the [others] in a row of
 * round places below. Shuffle plays the list in a random order; its other ways are behind the arrow and a long press.
 */
@Composable
internal fun ImmersiveControls(
    playing: Boolean,
    shuffleMode: SpotifyShuffleMode,
    onShuffleModeChange: (SpotifyShuffleMode) -> Unit,
    showAlbumShuffle: Boolean,
    onPlay: () -> Unit,
    collapse: PlaylistCollapse?,
    modifier: Modifier = Modifier,
    others: (@Composable RowScope.() -> Unit)?,
) {
    var choosing by remember { mutableStateOf(false) }
    val shuffled = shuffleMode.isEnabled()
    val playIcon = painterResource(if (playing) R.drawable.ic_playing else R.drawable.play_svgrepo_com)
    val playText = Lang.t(if (playing) "Pause" else "Play")
    val shuffleIcon = painterResource(if (shuffleMode == SpotifyShuffleMode.SMART_SHUFFLE) R.drawable.ic_player_smart_shuffle else R.drawable.ic_player_shuffle)
    val shuffleText = Lang.t((if (shuffled) shuffleMode else SpotifyShuffleMode.SHUFFLE).label)
    val shuffle: () -> Unit = {
        if (playing) {
            onShuffleModeChange(if (shuffled) SpotifyShuffleMode.OFF else SpotifyShuffleMode.SHUFFLE)
        } else {
            if (!shuffled) onShuffleModeChange(SpotifyShuffleMode.SHUFFLE)
            onPlay()
        }
    }
    val choices: @Composable () -> Unit = {
        ShuffleModeChoices(shuffleMode, { onShuffleModeChange(it) }, choosing, showAlbumShuffle) { choosing = false }
    }
    Column(modifier.fillMaxWidth(), horizontalAlignment = if (centresList()) Alignment.CenterHorizontally else Alignment.Start) {
        if (PageStyles.current.wideButtons) {
            Row(
                Modifier.widthIn(max = ButtonsMax).fillMaxWidth().padding(horizontal = Gutter),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                WideButton(playIcon, playText, onPlay, Modifier.weight(1f).collapsePlayAnchor(collapse))
                WideButton(
                    shuffleIcon, shuffleText, shuffle, Modifier.weight(1f), on = shuffled, onLongClick = { choosing = true },
                    end = {
                        GhostButton(rememberVectorPainter(Icons.Filled.KeyboardArrowDown), Lang.t("Spotify shuffle options"), on = shuffled) { choosing = true }
                        choices()
                    },
                )
            }
        } else {
            Row(Modifier.padding(horizontal = Gutter), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundAction(shuffleIcon, shuffleText, 52.dp, filled = false, on = shuffled, onLongClick = { choosing = true }, onClick = shuffle)
                RoundAction(playIcon, playText, 66.dp, filled = true, modifier = Modifier.collapsePlayAnchor(collapse), onClick = onPlay)
                Box {
                    RoundAction(rememberVectorPainter(Icons.Filled.KeyboardArrowDown), Lang.t("Spotify shuffle options"), 52.dp, filled = false) { choosing = true }
                    choices()
                }
            }
        }
        if (others != null) {
            Row(
                Modifier.padding(horizontal = Gutter).padding(top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = others,
            )
        }
    }
}

/** The bar over a list: back, more and, once the head has gone, Play and the title. */
@Composable
internal fun ImmersiveTopBar(
    collapse: PlaylistCollapse,
    title: String,
    playing: Boolean,
    barBottom: Dp,
    onBack: () -> Unit,
    onPlay: (() -> Unit)?,
    onMore: (() -> Unit)?,
) {
    val glass = collapse.glass?.let { rememberGlassArea(it) }
    val solid by remember(collapse) { derivedStateOf { collapse.backdrop() > 0.5f } }
    val playShown by remember(collapse) { derivedStateOf { collapse.playY() != null } }
    PlainTop.Follow(solid)
    Box(Modifier.fillMaxWidth()) {
        Spacer(
            Modifier
                .toWindowEdge()
                .fillMaxWidth()
                .height(barBottom)
                // The rows that pass below the bar are not opened through it.
                .then(if (solid) Modifier.pointerInput(Unit) { detectTapGestures { } } else Modifier)
                .drawBehind { drawRect(pageBackground(), alpha = collapse.backdrop()) },
        )
        Box(Modifier.fillMaxWidth().then(if (glass == null) Modifier else Modifier.glassArea(glass)).statusBarsPadding().height(BAR_ROW).padding(horizontal = 14.dp)) {
            Text(
                Lang.name(title),
                modifier = Modifier
                    .fillMaxSize()
                    .wrapContentHeight()
                    .padding(start = 54.dp, end = if (onPlay != null && onMore != null) 104.dp else 54.dp)
                    .graphicsLayer { alpha = collapse.titleAlpha() },
                color = ZiroTextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            GlassButton(rememberVectorPainter(Icons.AutoMirrored.Filled.ArrowBack), Lang.t("Back"), glass, onBack, Modifier.align(Alignment.CenterStart))
            Row(Modifier.align(Alignment.CenterEnd), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onPlay != null) AnimatedVisibility(playShown, enter = fadeIn() + scaleIn(initialScale = 0.7f), exit = fadeOut() + scaleOut(targetScale = 0.7f)) {
                    GlassButton(
                        painterResource(if (playing) R.drawable.ic_playing else R.drawable.play_svgrepo_com),
                        Lang.t(if (playing) "Pause" else "Play"), glass, onPlay, mark = 18.dp, tint = ZiroAccent,
                    )
                }
                if (onMore != null) GlassButton(painterResource(R.drawable.ic_dots), Lang.t("More options"), glass, onMore)
            }
        }
    }
}
