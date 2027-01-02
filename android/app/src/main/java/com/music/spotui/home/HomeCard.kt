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

package com.music.spotui.home

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.spotui.stream.LookUi
import com.music.spotui.ui.immersive.Gutter
import com.music.spotui.ui.immersive.ShelfHeading
import com.music.spotui.ui.immersive.immersive
import com.music.spotui.ui.screens.AnimatedPressable
import com.music.spotui.ui.theme.ZiroTextPrimary
import com.music.spotui.ui.window.widePageWidth
import com.music.spotui.vibes.CardSize
import com.music.spotui.vibes.PageStyles

/** The size of the cards in the sideways rows of Home: [width] includes a margin of 6 dp at each side. */
data class HomeCard(val width: Dp) {
    val cover: Dp get() = width - 12.dp

    /** Whether the cover needs the larger picture. */
    val large: Boolean get() = width >= CardSize.LARGE.width

    /** The sizes of the title and of the lines below it. */
    val title: Float get() = if (immersive) 15f else 13f
    val line: Float get() = if (immersive) 13f else 11f
    val lineHeight: Float get() = if (immersive) 17f else 16f
}

/** The gap between the edges of Home and what it shows. */
internal val homeEdge: Dp get() = if (immersive) Gutter else 16.dp

/** The title of a sideways row on Home. */
@Composable
internal fun HomeShelfTitle(title: String) {
    if (immersive) ShelfHeading(title, Modifier.padding(top = 16.dp)) else Text(
        text = title,
        color = ZiroTextPrimary,
        fontSize = 21.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(16.dp, 20.dp, 16.dp, 4.dp),
    )
}

/** What a card of a sideways row on Home is tapped on: [content] in the width of the card, called [label]. */
@Composable
internal fun HomeCardBody(label: String, circle: Boolean, onClick: () -> Unit, onMenu: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val side = if (circle) Alignment.CenterHorizontally else Alignment.Start
    val width = homeCard().width
    if (immersive) {
        AnimatedPressable(onClick, label, LookUi.round(10f), Modifier.width(width), onLongClick = onMenu) {
            Column(Modifier.fillMaxWidth().padding(6.dp), horizontalAlignment = side, content = content)
        }
    } else Column(
        horizontalAlignment = side,
        modifier = Modifier
            .width(width)
            .padding(6.dp)
            .combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onLongClick = onMenu, onClick = onClick),
        content = content,
    )
}

/** The width of a page from which its cards are larger: the usual cover then has 200 dp. */
private val WidePage = 600.dp
private val LargerBy = 62.dp

/** The card size chosen in Customize, larger on a wide page. */
@Composable
fun homeCard(): HomeCard {
    val chosen = PageStyles.current.homeCards.width
    return HomeCard(if (widePageWidth() >= WidePage) chosen + LargerBy else chosen)
}
