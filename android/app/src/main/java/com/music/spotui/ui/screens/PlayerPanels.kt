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
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp as between
import com.music.spotui.lyrics.LyricsRoom
import com.music.spotui.lyrics.SpicyLyrics
import com.music.spotui.lyrics.studio.StudioPrefs
import com.music.spotui.stream.Lang
import com.music.spotui.ui.components.PartialAndroidView
import com.music.spotui.vibes.CustomizeMode
import com.music.spotui.vibes.PageStyles
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

// The lyrics and the queue inside Now Playing, and controls that leave them and a Canvas alone. The behaviour
// follows the immersive players of BitChord and Revera (see NOTICE.md).

/** What is open inside Now Playing, between the title and the controls. */
internal enum class PlayerPanel { NONE, LYRICS, QUEUE }

/** How long nothing is touched before the controls leave. */
private const val REST_AFTER_MS = 5_000L
private const val OPEN_MS = 420
private const val REST_MS = 460

/** The widest lines and rows of a panel. */
private val PANEL_WIDTH = 560.dp

/** The small cover beside the title, into which the large one goes. */
private val THUMB = 56.dp

private val THUMB_CORNER = 6.dp

/** The distance of the title row from the sides of the page, and of a row of the queue from those of its sheet. */
private val TITLE_SIDE = 25.dp
private val QUEUE_SIDE = 16.dp
private val TITLE_ROOM = 16.dp

/**
 * The parts of Now Playing that move: while a panel is open, the large cover goes into the title row and the row
 * moves up below the top line; while the controls rest, they are gone, and over a Canvas only the title is left.
 * Places are in pixels of the page.
 */
@Stable
internal class PlayerPanels(private val chosen: MutableState<PlayerPanel>, val list: LazyListState) {
    val open: PlayerPanel get() = chosen.value
    val isOpen: Boolean get() = open != PlayerPanel.NONE

    /** The panel that is open, or was the last one; it is still seen while it closes. */
    var last by mutableStateOf(chosen.value)
        private set

    /** Whether the controls have left, or are about to. */
    var resting by mutableStateOf(false)
    var pressed by mutableStateOf(false)
        private set

    /** Counts the touches, each of which begins the wait anew. */
    var touches by mutableIntStateOf(0)
        private set

    /** From 0, with the page as usual, to 1 with a panel open. */
    lateinit var opened: State<Float>

    /** From 0, with the controls in their place, to 1 without them. */
    lateinit var away: State<Float>

    /** Whether the controls leave after a moment without a touch. */
    lateinit var mayRest: State<Boolean>

    /** The cover stands beside the controls. A panel then takes only the place of the cover, and nothing moves. */
    var beside = false
    var rightToLeft = false

    /** What the buttons of the system take at the lower edge. */
    var bottomRoom = 0

    /** What is free below the title while it stands alone. */
    var titleRoom = 0

    private var page: LayoutCoordinates? = null
    private var pageHeight by mutableIntStateOf(0)
    private var bar by mutableStateOf(Rect.Zero)
    private var title by mutableStateOf(Rect.Zero)
    private var cover by mutableStateOf(Rect.Zero)

    /** The list is where the page begins. */
    val atTop: Boolean by derivedStateOf { list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset < TOP_SLACK_PX }

    /** From 0 to 1 while the controls leave a Canvas; lyrics keep the title row and its buttons. */
    val alone: Float get() = away.value * (1f - opened.value)

    fun toggle(panel: PlayerPanel) = show(if (open == panel) PlayerPanel.NONE else panel)

    fun close() = show(PlayerPanel.NONE)

    private fun show(panel: PlayerPanel) {
        if (panel != PlayerPanel.NONE) last = panel
        chosen.value = panel
        resting = false
    }

    // What is where

    fun page() = Modifier.onGloballyPositioned {
        page = it
        pageHeight = it.size.height
    }

    private fun placed(at: LayoutCoordinates): Rect =
        page?.takeIf { it.isAttached && at.isAttached }?.localBoundingBoxOf(at, clipBounds = false) ?: Rect.Zero

    /** How far the title is from its place. */
    private fun titleShift(): Float {
        if (beside || title.isEmpty) return 0f
        val down = pageHeight - bottomRoom - titleRoom - title.bottom
        // The controls are almost gone when the title begins to go down to their place, and come back after it.
        val sunk = ((alone - 0.25f) / 0.75f).coerceAtLeast(0f)
        return (bar.bottom - title.top) * opened.value + down.coerceAtLeast(0f) * sunk
    }

    fun topLine(): Modifier = Modifier.onGloballyPositioned { bar = placed(it) }.seenBy { 1f - alone }

    /** The lines between the cover and the title. */
    fun aboveTitle(): Modifier = Modifier.seenBy { if (beside) 1f else (1f - opened.value) * (1f - alone) }

    /** How much of the small cover in the title row is seen: nothing until the large one has come to it. */
    fun smallCover(): Float = if (opened.value < 1f) late(opened.value) else 1f

    private fun late(on: Float): Float = ((on - 0.84f) / 0.16f).coerceIn(0f, 1f)

    fun title(): Modifier = Modifier.onGloballyPositioned { title = placed(it) }.graphicsLayer { translationY = titleShift() }

    fun controls(): Modifier = Modifier.seenBy(SLIDE) { (1f - away.value / 0.45f).coerceAtLeast(0f) }

    /** The large cover, which shrinks into the title row and is then replaced by the small one there. */
    fun cover(): Modifier = Modifier.onGloballyPositioned { cover = placed(it) }.layout { measurable, constraints ->
        val picture = measurable.measure(constraints)
        layout(picture.width, picture.height) {
            if (opened.value < 1f) picture.placeWithLayer(0, 0) {
                val on = opened.value
                if (on <= 0f) return@placeWithLayer
                alpha = 1f - if (beside) on else late(on)
                val scale = between(1f, if (beside) 0.94f else THUMB.toPx() / picture.width.coerceAtLeast(1), on)
                // Its corners become those of the small cover.
                shape = RoundedCornerShape(THUMB_CORNER.toPx() * on / scale)
                clip = !beside
                scaleX = scale
                scaleY = scale
                if (beside || title.isEmpty) return@placeWithLayer
                val inset = (TITLE_SIDE + THUMB / 2).toPx()
                val small = Offset(if (rightToLeft) title.right - inset else title.left + inset, bar.bottom + title.height / 2)
                val way = lerp(Offset.Zero, small - cover.center, on)
                translationX = way.x
                translationY = way.y
            }
        }
    }

    /** Where a [panel] is, in a page of this size. Lyrics reach to its lower edge, below the controls. */
    fun room(panel: PlayerPanel, width: Int, height: Int): Rect = when {
        // Beside the controls, the cover can reach below the status bar; lines and rows do not.
        beside -> cover.copy(top = cover.top.coerceAtLeast(bar.top).coerceAtMost(cover.bottom))
        title.isEmpty -> Rect(0f, bar.bottom, width.toFloat(), bar.bottom)
        else -> Rect(title.left, bar.bottom + title.height, title.right, if (panel == PlayerPanel.LYRICS) height.toFloat() else title.bottom)
    }

    private fun covered(away: Float): Float =
        if (beside || title.isEmpty) 0f else between(pageHeight - title.bottom, bottomRoom.toFloat(), away)

    /** What of the lyrics lies below the controls. */
    val lyrics = LyricsRoom({ covered(away.value) }, { covered(if (resting) 1f else 0f) })

    // Touches

    /** Notices every touch of the page, which brings the controls back. */
    fun touched(): Modifier = Modifier.pointerInput(this) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            // A tap for the controls does not press what stands in their place.
            val kept = resting && (!isOpen || down.position.y >= title.bottom)
            touches++
            resting = false
            pressed = true
            try {
                var still = true
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: continue
                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) still = false
                    if (kept && still && change.changedToUp()) change.consume()
                } while (event.changes.any { it.pressed })
            } finally {
                pressed = false
            }
        }
    }

    /** A tap on the free part of a Canvas sends the controls away at once, if they may rest. */
    fun tappedAway(): Modifier = Modifier.pointerInput(this) {
        detectTapGestures { at -> if (!isOpen && at.y < title.top && mayRest.value) resting = true }
    }

    /** Keeps the page from scrolling to its cards while a panel is open. It still follows a finger that pulls it down. */
    val keepsPlace = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
            if (isOpen && available.y < 0f) available else Offset.Zero

        override suspend fun onPreFling(available: Velocity): Velocity = if (isOpen && available.y < 0f) available else Velocity.Zero
    }

    private companion object {
        const val TOP_SLACK_PX = 8
        val SLIDE = 36.dp
    }
}

/**
 * Draws the content as far as [share] says, from 1 to 0, [slide] lower the less of it is seen. At 0 it is not
 * there for a touch or a screen reader either, while its room stays.
 */
private fun Modifier.seenBy(slide: Dp = 0.dp, share: () -> Float): Modifier = layout { measurable, constraints ->
    val content = measurable.measure(constraints)
    layout(content.width, content.height) {
        if (share() > 0f) content.placeWithLayer(0, 0) {
            alpha = share()
            translationY = (1f - share()) * slide.toPx()
        }
    }
}

/**
 * The [PlayerPanels] of a page that is [beside] its cover or not. The controls rest over a Canvas while [canvas],
 * and over lyrics while the listener lets them hide, as long as the page is [lively]: a song plays and nothing
 * else waits for the listener.
 */
@Composable
internal fun rememberPlayerPanels(beside: Boolean, bottomRoom: Int, lively: Boolean, canvas: () -> Boolean): PlayerPanels {
    val context = LocalContext.current
    val chosen = rememberSaveable { mutableStateOf(PlayerPanel.NONE) }
    val list = rememberLazyListState()
    val panels = remember(list) { PlayerPanels(chosen, list) }
    panels.opened = animateFloatAsState(if (panels.isOpen) 1f else 0f, tween(OPEN_MS, easing = FastOutSlowInEasing), label = "Panel")
    panels.away = animateFloatAsState(if (panels.resting) 1f else 0f, tween(REST_MS, easing = FastOutSlowInEasing), label = "Controls")
    val rightToLeft = LocalLayoutDirection.current == LayoutDirection.Rtl
    val titleRoom = with(LocalDensity.current) { TITLE_ROOM.roundToPx() }
    SideEffect {
        panels.beside = beside
        panels.rightToLeft = rightToLeft
        panels.bottomRoom = bottomRoom
        panels.titleRoom = titleRoom
    }
    val style = PageStyles.current
    // The layout without panels, and the editor, which shows the page itself.
    val none = !style.panels || CustomizeMode.open
    LaunchedEffect(none) { if (none && panels.isOpen) panels.close() }
    LaunchedEffect(panels.isOpen) { if (panels.isOpen && !panels.atTop) list.animateScrollToItem(0) }
    val lyricsHide = remember(panels.open) { SpicyLyrics.studioStyle(context) && StudioPrefs.controlsHide(context) }
    val mayRest = !beside && lively && !CustomizeMode.open && when (panels.open) {
        PlayerPanel.LYRICS -> lyricsHide
        PlayerPanel.QUEUE -> false
        PlayerPanel.NONE -> style.canvasAlone && canvas() && panels.atTop
    }
    panels.mayRest = rememberUpdatedState(mayRest)
    LaunchedEffect(panels, mayRest, panels.pressed, panels.touches) {
        if (!mayRest) panels.resting = false
        // A screen reader finds the controls where they are.
        if (!mayRest || panels.pressed || readsScreen(context)) return@LaunchedEffect
        delay(REST_AFTER_MS)
        panels.resting = true
    }
    return panels
}

private fun readsScreen(context: Context): Boolean =
    context.getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled == true

/** The open panel of [panels], over the page of [song]. */
@Composable
internal fun PlayerPanelPage(panels: PlayerPanels, song: PlayerSong) {
    val seen by remember(panels) { derivedStateOf { panels.opened.value > 0f } }
    if (!panels.isOpen && !seen) return
    BackHandler(panels.isOpen) { panels.close() }
    // The lines and rows appear once the title has passed them.
    val seenLate = Modifier.fillMaxSize().graphicsLayer {
        alpha = ((panels.opened.value - 0.7f) / 0.3f).coerceIn(0f, 1f)
        translationY = (1f - panels.opened.value) * 48.dp.toPx()
    }
    Crossfade(panels.last, seenLate, tween(220), label = "Panel") { panel ->
        when (panel) {
            PlayerPanel.LYRICS -> PanelBox(
                panels, panel, "Lyrics",
                // What is cut off lets a touch through to the controls.
                Modifier.graphicsLayer { clip = true; shape = Without(panels.lyrics.covered()) },
            ) {
                PartialAndroidView(
                    factory = SpicyHook.lines(panels.lyrics, song.title, song.singer, song.album),
                    modifier = Modifier.fillMaxSize(),
                    update = SpicyHook.bind(song.title, song.singer, song.album) {},
                )
            }
            PlayerPanel.QUEUE -> PanelBox(panels, panel, "Queue", Modifier.padding(horizontal = TITLE_SIDE - QUEUE_SIDE)) { QueueInPlayer() }
            PlayerPanel.NONE -> Unit
        }
    }
}

/** The content without its lowest [bottom] pixels. */
private data class Without(val bottom: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) =
        Outline.Rectangle(Rect(0f, 0f, size.width, (size.height - bottom).coerceAtLeast(0f)))
}

/** Puts [content] where [panel] is. Its touches do not reach the page below. */
@Composable
private fun PanelBox(panels: PlayerPanels, panel: PlayerPanel, name: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val title = Lang.t(name)
    Box(
        Modifier.layout { measurable, constraints ->
            val room = panels.room(panel, constraints.maxWidth, constraints.maxHeight)
            val width = room.width.roundToInt().coerceIn(0, PANEL_WIDTH.roundToPx())
            val placed = measurable.measure(Constraints.fixed(width, room.height.roundToInt().coerceAtLeast(0)))
            layout(constraints.maxWidth, constraints.maxHeight) { placed.place((room.center.x - width / 2f).roundToInt(), room.top.roundToInt()) }
        }.then(modifier).semantics { paneTitle = title }.pointerInput(Unit) {},
    ) { content() }
}
