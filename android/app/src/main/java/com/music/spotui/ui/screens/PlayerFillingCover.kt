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

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.music.spotui.podcast.npv.Transcript
import com.music.spotui.stream.Controls
import com.music.spotui.ui.components.ResilientArtworkImage
import com.music.spotui.ui.podcast.EpisodeCaptions
import com.music.spotui.ui.viewmodel.PlayerViewModel
import com.music.spotui.vibes.Art
import com.music.spotui.vibes.PageStyle
import com.music.spotui.vibes.Part
import com.music.spotui.vibes.VibeSettings
import com.music.spotui.vibes.artMotion
import com.music.spotui.vibes.customizePart
import com.music.spotui.video.MusicVideoMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt

// The cover of Now Playing from edge to edge, which fades into the page below it. The layout
// follows the immersive players of BitChord and Revera (see NOTICE.md).

/**
 * Whether the cover fills the top of a page with this [room]. A record is always round, and a [window]
 * that is wider than high would show only a strip of the cover, except in a narrow [column] beside another page.
 */
internal fun coverFills(style: PageStyle, vibe: VibeSettings, room: PlayerRoom, window: Configuration, column: Boolean = false): Boolean =
    style.coverFills && vibe.art != Art.VINYL && !room.sideBySide && (column || !room.wide || window.screenWidthDp <= window.screenHeightDp)

/** What lies over a cover that fills the top of the page, in pixels: the top line, and the controls it reaches behind. */
internal class CoverRoom {
    var top by mutableIntStateOf(0)
    var bottom by mutableIntStateOf(0)
}

/**
 * The page with a cover that fills its top: as high as the list's window, or higher when the [controls] need it.
 * The [cover] begins at the upper edge, behind the [topBar], and reaches behind [reach] percent of the controls.
 */
@Composable
internal fun LazyItemScope.PageOverCover(
    room: CoverRoom,
    reach: Int,
    topBar: @Composable () -> Unit,
    cover: @Composable () -> Unit,
    controls: @Composable () -> Unit,
) {
    Layout({
        Spacer(Modifier.fillParentMaxHeight())
        cover()
        topBar()
        controls()
    }) { (window, picture, bar, below), constraints ->
        val least = window.measure(constraints).height
        val free = constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
        val barPlaced = bar.measure(free)
        val belowPlaced = below.measure(free)
        val seen = maxOf(least - belowPlaced.height, barPlaced.height)
        room.top = barPlaced.height
        room.bottom = (belowPlaced.height * reach / 100f).roundToInt()
        val picturePlaced = picture.measure(Constraints.fixed(constraints.maxWidth, seen + room.bottom))
        layout(constraints.maxWidth, seen + belowPlaced.height) {
            picturePlaced.place(0, 0)
            barPlaced.place((constraints.maxWidth - barPlaced.width) / 2, 0)
            belowPlaced.place((constraints.maxWidth - belowPlaced.width) / 2, seen)
        }
    }
}

/** The covers of the queue from edge to edge. A swipe changes the song as on the card, see [PlayerArtwork]. */
@Composable
internal fun FillingArtwork(
    player: PlayerViewModel,
    song: PlayerSong,
    covers: PlayerCovers,
    room: CoverRoom,
    fade: Int,
    alpha: State<Float>,
    art: Art,
    picture: MusicVideoMode.Active?,
    captions: Transcript?,
    modifier: Modifier,
) {
    Box(modifier.fillMaxSize().customizePart(Part.COVER)) {
        // A video has its own shape and is not faded.
        val faded = if (picture == null) Modifier.fadingCover(room, fade, alpha) else Modifier
        if (song.queue.isEmpty()) {
            if (picture == null) FillingCover(song.cover, Modifier.then(faded))
        } else {
            HorizontalPager(
                state = covers.pages,
                beyondViewportPageCount = 1,
                modifier = Controls.artwork(Modifier.fillMaxSize()).then(faded),
            ) { page ->
                val current = page == song.page
                val url = song.queue.getOrNull(page)?.coverUri?.ifBlank { song.cover } ?: song.cover
                when {
                    picture == null -> FillingCover(url, if (current) Modifier.artMotion(covers.motion, art, fills = true) else Modifier)
                    current -> ClearOf(room) { MusicVideoStage(picture, Modifier) }
                }
            }
        }
        if (captions != null) ClearOf(room) { EpisodeCaptions(captions, player.currentSongPlayingState.value, Modifier.fillMaxSize()) }
    }
}

@Composable
private fun FillingCover(url: String, modifier: Modifier) =
    ResilientArtworkImage(url = url, modifier = Modifier.fillMaxSize().then(modifier), highRes = true, compact = false, contentDescription = "")

/** Puts [content] in the part of the cover that nothing lies over. */
@Composable
private fun ClearOf(room: CoverRoom, content: @Composable BoxScope.() -> Unit) = Box(
    Modifier.fillMaxSize().layout { measurable, constraints ->
        val height = (constraints.maxHeight - room.top - room.bottom).coerceAtLeast(0)
        val placed = measurable.measure(Constraints.fixed(constraints.maxWidth, height))
        layout(constraints.maxWidth, constraints.maxHeight) { placed.place(0, room.top) }
    },
    contentAlignment = androidx.compose.ui.Alignment.Center,
    content = content,
)

/** How dark the cover is behind the top line and behind the controls, whose symbols and words are white. */
private const val TOP_SHADE = 0.4f
private const val CONTROLS_SHADE = 0.6f

/** Lets the lower [fade] percent of the cover run out into the page, and shades it where white words lie over it. */
private fun Modifier.fadingCover(room: CoverRoom, fade: Int, shown: State<Float>): Modifier =
    graphicsLayer {
        alpha = shown.value
        // A Canvas takes the place of a cover that comes nearer as it fades.
        scaleX = 1f + 0.1f * (1f - shown.value)
        scaleY = scaleX
        compositingStrategy = CompositingStrategy.Offscreen
    }.drawWithCache {
        val top = Brush.verticalGradient(
            listOf(Color.Black.copy(alpha = TOP_SHADE), Color.Transparent),
            endY = room.top + 48.dp.toPx(),
        )
        val edge = (size.height - room.bottom).coerceAtLeast(0f)
        // The further the cover reaches behind the controls, the less the fade alone keeps their words readable.
        val dark = (CONTROLS_SHADE * 2f * room.bottom / size.height.coerceAtLeast(1f)).coerceAtMost(CONTROLS_SHADE)
        val controls = Brush.verticalGradient(
            listOf(Color.Transparent, Color.Black.copy(alpha = dark)),
            startY = edge - size.height * 0.16f,
            endY = edge + size.height * 0.04f,
        )
        val mask = Brush.verticalGradient(*fadeStops(fade))
        onDrawWithContent {
            drawContent()
            drawRect(top)
            if (dark > 0f) drawRect(controls)
            drawRect(mask, blendMode = BlendMode.DstIn)
        }
    }

/** The opacity of the cover from its top to its bottom: full down to where the [fade] percent begin, then softly to nothing. */
internal fun fadeStops(fade: Int): Array<Pair<Float, Color>> {
    val start = 1f - fade / 100f
    return Array(FADE_STEPS + 1) { step ->
        val along = step / FADE_STEPS.toFloat()
        (start + (1f - start) * along) to Color.Black.copy(alpha = (0.5f + 0.5f * cos(PI.toFloat() * along)).coerceIn(0f, 1f))
    }
}

/** Steps of the soft curve; a straight fade shows where it begins and ends. */
private const val FADE_STEPS = 8
