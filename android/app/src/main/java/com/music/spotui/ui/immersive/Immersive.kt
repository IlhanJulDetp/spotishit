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
 * The sizes follow the immersive pages of Myspoti (https://github.com/kota-zo/myspoti) and Revera
 * (https://github.com/caruno-git/Revera), GPL-3.0, ui/immersive/ImmersiveTheme.kt.
 */
package com.music.spotui.ui.immersive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.spotui.ui.theme.ZiroTextPrimary
import com.music.spotui.ui.window.columnsOnPage
import com.music.spotui.ui.window.widePageWidth
import com.music.spotui.ui.window.windowLayout
import com.music.spotui.vibes.AppStructure
import com.music.spotui.vibes.PageStyles

/** Whether the pages are built up the second way, which the listener chooses in Customize. */
internal val immersive: Boolean get() = PageStyles.current.structure == AppStructure.IMMERSIVE

/** The gap between the edges of the window and what a page shows. */
internal val Gutter = 20.dp

/** The columns of covers and tiles: two on an upright phone, and more on a wide page or a phone on its side. */
@Composable
internal fun coverColumns(atMost: Int = Int.MAX_VALUE): Int {
    val window = windowLayout()
    return if (window.lowLandscape && widePageWidth() <= 0.dp) (window.widthDp / 200).coerceIn(2, 4) else columnsOnPage(2, atMost)
}

/** Whether the top of the open page has the colour of the page, so the signs of the status bar have to be seen on it. */
internal object PlainTop {
    private var holder by mutableStateOf<Any?>(null)
    val shown get() = holder != null

    /** Says for as long as this is shown whether the bar at the top of a page is [plain]. */
    @Composable
    fun Follow(plain: Boolean) {
        val bar = remember { Any() }
        DisposableEffect(plain) {
            if (plain) holder = bar
            onDispose { if (holder === bar) holder = null }
        }
    }
}

/** The size of the title at the top of a page. */
internal val largeTitle: TextUnit get() = 32.sp * PageStyles.current.pageTitles.scale

internal val SectionTitle = 21.sp

/** The line between two rows and the edge of what stands out from the page. */
internal val hairline: Color get() = ZiroTextPrimary.copy(alpha = 0.11f)

/** Draws the line below a row, from [start] to the end of the page. */
internal fun Modifier.lineBelow(start: Dp, shown: Boolean = true): Modifier = if (!shown) this else drawBehind {
    val from = start.toPx()
    val height = 0.5.dp.toPx().coerceAtLeast(1f)
    val left = if (layoutDirection == LayoutDirection.Rtl) 0f else from
    drawRect(hairline, Offset(left, size.height - height), Size(size.width - from, height))
}
