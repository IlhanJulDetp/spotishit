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
 * The bars that fold while a page scrolls follow Myspoti (https://github.com/kota-zo/myspoti) and
 * Revera (https://github.com/caruno-git/Revera), ui/immersive/shell/ImmersiveChrome.kt, which follow
 * BitChord (https://github.com/kushagrasinghx/BitChord), ui/components/floatingtabbar/FloatingTabBar.kt.
 * All three are published under GPL-3.0.
 */
package com.music.spotui.ui.immersive

import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.music.spotui.stream.LookUi
import com.music.spotui.stream.Looks
import com.music.spotui.ui.navigation.MiniFrame
import com.music.spotui.ui.navigation.NoRipple
import com.music.spotui.ui.navigation.Routes
import com.music.spotui.ui.navigation.SongBar
import com.music.spotui.ui.navigation.SongBarState
import com.music.spotui.ui.navigation.chooseTab
import com.music.spotui.ui.theme.ZiroTextPrimary
import com.music.spotui.ui.theme.ZiroTextSecondary
import com.music.spotui.vibes.PageStyles
import com.music.spotui.vibes.Part
import com.music.spotui.vibes.customizePart
import com.music.spotui.vibes.tabBounce
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sign

/** How far a page has to move one way before the bars fold or come back. */
private val FoldAfter = 32.dp

/** The gap between the mini player, the tabs and Search. */
private val BarGap = 8.dp

/** The widest the bars of an upright window get, which then stand in the middle. */
private val BarsMaxWidth = 520.dp

/** The least gap between the bars and the edges of the window. */
private const val LEAST_SIDE = 12f
private const val LEAST_LIFT = 6f

/** Whether the tabs and the mini player share one line, which a page scrolled down asks for. */
internal object BarsFold {
    var folded by mutableStateOf(false)
        private set
    private var travel = 0f

    fun set(on: Boolean) {
        travel = 0f
        folded = on
    }

    /** Follows a page that has moved by [moved] pixels, and [over] pixels were left for it to move. */
    fun follow(moved: Float, over: Float, distance: Float) {
        if (moved != 0f) {
            if (travel != 0f && sign(travel) != sign(moved)) travel = 0f
            travel += moved
            if (travel <= -distance) set(true) else if (travel >= distance) set(false)
        } else if (over > 0f && folded) {
            // The top of the page is pulled down.
            set(false)
        }
    }
}

/**
 * Lets the pages inside fold the bars of the Immersive structure as they scroll. Nothing of their scrolling
 * is taken. With a screen reader the tabs stay where they are.
 */
@Composable
internal fun Modifier.foldsBars(): Modifier {
    if (!immersive || !PageStyles.current.foldBars) return this
    val reader = LocalContext.current.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
    val distance = with(LocalDensity.current) { FoldAfter.toPx() }
    val connection = remember(distance, reader) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (reader?.isTouchExplorationEnabled != true) BarsFold.follow(consumed.y, available.y, distance)
                return Offset.Zero
            }
        }
    }
    return nestedScroll(connection)
}

/**
 * The bars of an upright window: the tabs as a capsule with a round Search beside it and the mini player
 * or the Catchup bar above both. Folded, the capsule is a circle with the open tab, and the song
 * stands between it and Search.
 */
@Composable
internal fun ImmersiveBars(navController: NavHostController, tabs: List<Routes>, current: String?, song: SongBarState) {
    val page = navController.currentBackStackEntryAsState().value?.id
    // Another page begins at its top, with everything in sight.
    LaunchedEffect(page) { BarsFold.set(false) }
    val folded = BarsFold.folded && song.shown && PageStyles.current.foldBars
    val fold = remember { Animatable(if (folded) 1f else 0f) }
    LaunchedEffect(folded) {
        val to = if (folded) 1f else 0f
        if (LookUi.navMarkJumps()) fold.snapTo(to)
        else fold.animateTo(to, spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow))
    }
    val lift = max(LookUi.navLift(), LEAST_LIFT).dp
    val height = LookUi.navHeight(56f).dp - LookUi.navLift().dp
    val line = LookUi.miniHeight(56f).dp
    Box(Modifier.fillMaxWidth().padding(bottom = lift), contentAlignment = Alignment.BottomCenter) {
        TabPieces(navController, tabs, current, folded, { fold.value }, height, line) {
            SongBar(navController, song, MiniFrame(0f, 0f, line.value, line = folded))
        }
    }
}

/** The tabs of a wide window, beside which the mini player stands. They never fold. */
@Composable
internal fun ImmersiveTabs(navController: NavHostController, tabs: List<Routes>, current: String?, modifier: Modifier) {
    val lift = LookUi.navLift().dp
    val height = LookUi.barsHeight(56f).dp
    Box(modifier.padding(bottom = lift)) {
        TabPieces(navController, tabs, current, folded = false, fold = { 0f }, height = height, line = height, side = 0.dp, maxWidth = Dp.Infinity, song = null)
    }
}

/**
 * Places the capsule, its tabs, Search and the song. [fold] goes from 0, the tabs [height] high with the
 * song above them, to 1, all of it in one line that is [line] high.
 */
@Composable
private fun TabPieces(
    navController: NavHostController,
    tabs: List<Routes>,
    current: String?,
    folded: Boolean,
    fold: () -> Float,
    height: Dp,
    line: Dp,
    side: Dp = max(LookUi.navSide(18f), LEAST_SIDE).dp,
    maxWidth: Dp = BarsMaxWidth,
    song: (@Composable () -> Unit)?,
) {
    val search = tabs.firstOrNull { it == Routes.Search && tabs.size > 1 }
    val others = tabs.filter { it != search }
    // While a page of Search is open, the folded capsule shows the first tab.
    val lead = others.indexOfFirst { it.route == current }.takeIf { it >= 0 } ?: 0
    val open = others.indexOfFirst { it.route == current }
    val at by animateFloatAsState(
        open.coerceAtLeast(0).toFloat(),
        if (LookUi.navMarkJumps()) snap() else spring(dampingRatio = 0.78f, stiffness = 520f),
        label = "open tab",
    )
    Layout(
        contents = listOf<@Composable () -> Unit>(
            { Spacer(LookUi.tabsCapsule(Modifier)) },
            { TabMark(Modifier.graphicsLayer { alpha = if (open < 0) 0f else (1f - fold() * 2f).coerceAtLeast(0f) }) },
            {
                others.forEachIndexed { index, tab ->
                    Tab(tab, selected = index == open, leads = index == lead, folded = folded, fold = fold) {
                        if (folded) BarsFold.set(false) else chooseTab(navController, tab.route)
                    }
                }
            },
            { if (search != null) SearchTab(search, selected = search.route == current) { chooseTab(navController, search.route) } },
            { if (song != null) Box { song() } },
        ),
        modifier = Modifier.customizePart(Part.TABS),
    ) { (capsuleSlot, markSlot, tabSlot, searchSlot, songSlot), constraints ->
        val p = fold()
        val width = minOf(constraints.maxWidth, if (maxWidth == Dp.Infinity) constraints.maxWidth else maxWidth.roundToPx())
        val edge = side.roundToPx()
        val gap = BarGap.roundToPx()
        val bar = lerp(height.toPx(), line.toPx(), p).roundToInt()
        val room = width - edge * 2
        val searchRoom = if (searchSlot.isEmpty()) 0 else bar + gap
        val whole = (room - searchRoom).coerceAtLeast(bar)
        val capsuleWidth = lerp(whole.toFloat(), bar.toFloat(), p).roundToInt()
        val capsule = capsuleSlot.first().measure(Constraints.fixed(capsuleWidth, bar))
        val cell = whole / tabSlot.size.coerceAtLeast(1)
        val inset = MarkInset.roundToPx()
        val mark = markSlot.first().measure(Constraints.fixed((cell - inset * 2).coerceAtLeast(0), (bar - inset * 2).coerceAtLeast(0)))
        val shown = tabSlot.mapIndexed { index, tab ->
            tab.measure(Constraints.fixed(if (index == lead) lerp(cell.toFloat(), bar.toFloat(), p).roundToInt() else cell, bar))
        }
        val find = searchSlot.firstOrNull()?.measure(Constraints.fixed(bar, bar))
        val inline = bar + gap
        val songWidth = lerp(room.toFloat(), (room - inline - searchRoom).toFloat(), p).roundToInt().coerceAtLeast(0)
        val bars = songSlot.firstOrNull()?.measure(Constraints(minWidth = songWidth, maxWidth = songWidth))
        val above = bars?.height?.takeIf { it > 0 }?.let { it + gap } ?: 0
        val total = height.roundToPx() + above
        layout(width, total) {
            val top = total - bar
            capsule.placeRelative(edge, top)
            mark.placeRelative(edge + (at * cell).roundToInt() + inset, top + inset)
            shown.forEachIndexed { index, tab ->
                // The open tab slides into the circle, and the others go the same way while they fade.
                tab.placeRelative(edge + lerp(index * cell.toFloat(), (index - lead) * cell.toFloat(), p).roundToInt(), top)
            }
            find?.placeRelative(width - edge - bar, top)
            bars?.placeRelative(edge + lerp(0f, inline.toFloat(), p).roundToInt(), lerp(0f, (total - bars.height).toFloat(), p).roundToInt())
        }
    }
}

/** The gap between the capsule and the mark of the open tab. */
private val MarkInset = 4.dp

/** The mark of the open tab, as the look of the bar has it. */
@Composable
private fun TabMark(modifier: Modifier) {
    val kind = LookUi.navMark()
    val colour = Color(LookUi.navMarkColor().toULong())
    Spacer(
        modifier.drawBehind {
            when (kind) {
                Looks.CAPSULE -> drawRoundRect(colour, cornerRadius = CornerRadius(size.height / 2))
                Looks.DOT -> drawCircle(colour.copy(alpha = 1f), 2.dp.toPx(), Offset(size.width / 2, size.height - 2.dp.toPx()))
                Looks.LINE -> {
                    val line = Size(20.dp.toPx(), 2.5.dp.toPx())
                    drawRoundRect(colour.copy(alpha = 1f), Offset((size.width - line.width) / 2, size.height - line.height), line, CornerRadius(line.height))
                }
                Looks.GLOW -> {
                    val reach = size.height * 0.8f
                    drawCircle(Brush.radialGradient(listOf(colour.copy(alpha = 0.42f), colour.copy(alpha = 0f)), center, reach), reach, center)
                }
            }
        },
    )
}

@Composable
private fun tabColour(selected: Boolean): Color =
    if (selected) Color(LookUi.navOn(ZiroTextPrimary.value.toLong()).toULong())
    else Color(LookUi.navOff(ZiroTextSecondary.value.toLong()).toULong())

/** The height of a tab's name, which the icon moves by half of when the name goes. */
private val NameHeight = 14.dp

/** One tab of the capsule. Folded, only the one that [leads] is left, without its name; it then brings the tabs back. */
@Composable
private fun Tab(tab: Routes, selected: Boolean, leads: Boolean, folded: Boolean, fold: () -> Float, onClick: () -> Unit) {
    val tint = tabColour(selected)
    // A split bar leaves out the name of its last tab, which is never the first one.
    val named = LookUi.label(Routes.Home) && (selected || LookUi.labels(true))
    val gone = folded && !leads
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .then(if (gone) Modifier.clearAndSetSemantics {} else Modifier)
            .graphicsLayer { alpha = if (leads) 1f else (1f - fold() * 2.5f).coerceAtLeast(0f) }
            .selectable(selected, enabled = !gone, interactionSource = NoRipple, indication = null, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = tab.label },
    ) {
        Icon(
            painter = painterResource(if (selected) tab.openIcon else tab.icon),
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .graphicsLayer { translationY = if (named) NameHeight.toPx() / 2 * fold() else 0f }
                .size(24.dp)
                .tabBounce(selected),
        )
        if (named) with(LocalDensity.current) {
            Text(
                text = tab.label,
                modifier = Modifier
                    .height(NameHeight)
                    .padding(horizontal = 4.dp)
                    .clearAndSetSemantics {}
                    .graphicsLayer { alpha = (1f - fold() * 2.5f).coerceAtLeast(0f) },
                color = tint,
                // The bar keeps its height with large text.
                fontSize = minOf(11.sp.toPx(), 13.dp.toPx()).toSp(),
                lineHeight = NameHeight.toSp(),
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Search in a circle of its own. */
@Composable
private fun SearchTab(tab: Routes, selected: Boolean, onClick: () -> Unit) {
    val filled = selected && LookUi.navMark() == Looks.CAPSULE
    val mark = Color(LookUi.navMarkColor().toULong())
    Box(
        contentAlignment = Alignment.Center,
        modifier = LookUi.searchCapsule(Modifier)
            .selectable(selected, interactionSource = NoRipple, indication = null, role = Role.Tab, onClick = onClick),
    ) {
        if (filled) Spacer(Modifier.fillMaxSize().padding(MarkInset).clip(CircleShape).background(mark))
        Icon(
            painter = painterResource(if (selected) tab.openIcon else tab.icon),
            contentDescription = tab.label,
            tint = tabColour(selected),
            modifier = Modifier.size(24.dp).tabBounce(selected),
        )
    }
}
