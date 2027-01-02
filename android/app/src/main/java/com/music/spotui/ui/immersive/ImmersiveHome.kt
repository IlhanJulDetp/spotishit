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
 * The title with the account beside it and the larger cards at the top follow Revera
 * (https://github.com/caruno-git/Revera), GPL-3.0, ui/immersive/screens/ImmersiveHomeScreen.kt.
 */
package com.music.spotui.ui.immersive

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.music.spotui.home.homeCard
import com.music.spotui.stream.Lang
import com.music.spotui.stream.LookUi
import com.music.spotui.ui.components.CardText
import com.music.spotui.ui.components.tallestText
import com.music.spotui.ui.onboarding.pressScale
import com.music.spotui.ui.screens.AnimatedPressable

/** The top of Home: its [title] in [color], and at the [end] of it the account. */
@Composable
internal fun ImmersiveHomeTop(title: String, color: Color, end: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = Gutter, end = Gutter, top = 18.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PageTitle(title, Modifier.weight(1f), color)
        end()
    }
}

/** Lets a control that has no answer to a press of its own give way a little. */
internal fun Modifier.pressedInImmersive(source: MutableInteractionSource): Modifier = if (immersive) pressScale(source, 0.95f) else this

/** The sizes of a [LeadCard]; the next one shows at the edge of a phone. */
private val leadWidth: Dp @Composable get() = minOf(homeCard().cover * 1.6f, 300.dp)
private const val LINE = 13f
private const val LINE_HEIGHT = 17f

/** What every [LeadCard] of a row with [lines] keeps free for its line. */
@Composable
internal fun leadTextHeight(lines: List<String>): Dp = tallestText(lines, leadWidth - 28.dp) { listOf(CardText(it, LINE, LINE_HEIGHT)) }

/**
 * A card of the first row of Home: a large [picture] that runs on below itself, out of focus, where the [title] and
 * its [line] stand. The cover at [url] is read once more at a few pixels for that, which the screen smooths.
 */
@OptIn(ExperimentalGlideComposeApi::class)
@Composable
internal fun LeadCard(title: String, line: String, url: String, lineHeight: Dp, onMenu: (() -> Unit)?, onClick: () -> Unit, picture: @Composable (Modifier) -> Unit) {
    val width = leadWidth
    AnimatedPressable(onClick, "$title, $line", LookUi.round(14f), Modifier.padding(horizontal = 6.dp).width(width), onLongClick = onMenu) {
        Column(Modifier.fillMaxWidth().background(quietFill)) {
            picture(Modifier.size(width))
            Box(Modifier.fillMaxWidth()) {
                if (url.isNotBlank()) {
                    GlideImage(
                        model = url,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.BottomCenter,
                        requestBuilderTransform = { it.override(SOFT_PIXELS) },
                        modifier = Modifier.matchParentSize().graphicsLayer { scaleY = -1f },
                    )
                    Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.42f)))
                }
                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
                    val ink = if (url.isNotBlank()) Color.White else com.music.spotui.ui.theme.ZiroTextPrimary
                    Text(Lang.name(title), color = ink, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        line,
                        modifier = Modifier.padding(top = 2.dp).heightIn(min = lineHeight),
                        color = ink.copy(alpha = 0.78f), fontSize = LINE.sp, lineHeight = LINE_HEIGHT.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private const val SOFT_PIXELS = 12
