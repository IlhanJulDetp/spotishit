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
 * The shapes and sizes follow Myspoti (https://github.com/kota-zo/myspoti) and Revera
 * (https://github.com/caruno-git/Revera), GPL-3.0, ui/immersive/components.
 */
package com.music.spotui.ui.immersive

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.spotui.playlistedit.onAccent
import com.music.spotui.stream.LookUi
import com.music.spotui.ui.components.GlassArea
import com.music.spotui.ui.components.glassPane
import com.music.spotui.ui.components.glassTint
import com.music.spotui.ui.screens.AnimatedPressable
import com.music.spotui.ui.theme.ZiroAccent
import com.music.spotui.ui.theme.ZiroRed
import com.music.spotui.ui.theme.ZiroSurfaceRaised
import com.music.spotui.ui.theme.ZiroTextPrimary
import com.music.spotui.ui.theme.ZiroTextSecondary
import com.music.spotui.vibes.PageStyles

/** The size of a round button, and of what a finger needs of any other. */
internal val RoundButton = 44.dp

private val WideButtonHeight = 50.dp

/** The fill of buttons and tiles that lie on a page. */
internal val quietFill: Color get() = ZiroTextPrimary.copy(alpha = 0.09f)

/** A wide button with a mark and a word in the accent colour, or [on], filled with it. [end] stands at its end. */
@Composable
internal fun WideButton(
    icon: Painter,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    on: Boolean = false,
    label: String = text,
    onLongClick: (() -> Unit)? = null,
    end: (@Composable () -> Unit)? = null,
) {
    val shape = LookUi.round(13f)
    val ink = if (on) onAccent() else ZiroAccent
    Box(modifier.height(WideButtonHeight)) {
        AnimatedPressable(onClick, label, shape, Modifier.fillMaxSize(), onLongClick = onLongClick) {
            Row(
                Modifier.fillMaxSize().background(if (on) ZiroRed else quietFill).padding(start = 10.dp, end = if (end == null) 10.dp else 36.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(7.dp))
                with(LocalDensity.current) {
                    Text(
                        text,
                        color = ink,
                        // The button keeps its height with large text.
                        fontSize = minOf(16.sp.toPx(), 19.dp.toPx()).toSp(),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
        }
        if (end != null) Box(Modifier.align(Alignment.CenterEnd)) { end() }
    }
}

/** A round button that floats over a page, on glass where [glass] shows what lies below it. */
@Composable
internal fun GlassButton(
    icon: Painter,
    label: String,
    glass: GlassArea?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    mark: Dp = 22.dp,
    tint: Color = ZiroTextPrimary,
) {
    AnimatedPressable(onClick, label, CircleShape, modifier.size(RoundButton)) {
        Box(Modifier.fillMaxSize().onGlass(glass, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(mark))
        }
    }
}

/** A pane of [glass] in [shape], or a plain fill without it. */
@Composable
internal fun Modifier.onGlass(glass: GlassArea?, shape: RoundedCornerShape): Modifier =
    if (glass == null) background(ZiroSurfaceRaised.copy(alpha = 0.92f), shape)
    else glassPane(glass, shape, elevation = 0.dp) { glassTint() }

/** A round place for a control that draws its own mark, such as the progress of a download. */
@Composable
internal fun RoundPlace(content: @Composable () -> Unit) {
    Box(Modifier.size(RoundButton).background(quietFill, CircleShape), contentAlignment = Alignment.Center) { content() }
}

/** A mark at the end of a wide button that takes touches of its own. */
@Composable
internal fun GhostButton(icon: Painter, label: String, on: Boolean, onClick: () -> Unit) {
    AnimatedPressable(onClick, label, CircleShape, Modifier.size(40.dp, WideButtonHeight)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = (if (on) onAccent() else ZiroAccent).copy(alpha = 0.75f), modifier = Modifier.size(20.dp))
        }
    }
}

/** One of a few [names] in a row of equal parts, whose mark slides to the chosen one. */
@Composable
internal fun Segments(names: List<String>, chosen: Int, onChoose: (Int) -> Unit, modifier: Modifier = Modifier) {
    val shape = LookUi.round(11f)
    val at by animateFloatAsState(chosen.toFloat(), spring(dampingRatio = 0.86f, stiffness = 600f), label = "segment")
    val fill = ZiroTextPrimary.copy(alpha = 0.16f)
    Row(
        modifier.fillMaxWidth().wrapContentWidth().widthIn(max = 560.dp).fillMaxWidth().heightIn(min = RoundButton).height(IntrinsicSize.Min).clip(shape).background(quietFill).drawBehind {
            val part = size.width / names.size
            val gap = 2.5.dp.toPx()
            val place = if (layoutDirection == LayoutDirection.Rtl) names.size - 1 - at else at
            drawRoundRect(fill, Offset(place * part + gap, gap), Size(part - gap * 2, size.height - gap * 2), CornerRadius(8.5.dp.toPx()))
        }.selectableGroup(),
    ) {
        names.forEachIndexed { index, name ->
            Box(
                Modifier.weight(1f).fillMaxHeight().selectable(index == chosen, interactionSource = null, indication = null, role = Role.Tab) { onChoose(index) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    name,
                    color = if (index == chosen) ZiroTextPrimary else ZiroTextSecondary,
                    fontSize = 14.sp,
                    fontWeight = if (index == chosen) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
            }
        }
    }
}

/** The title of a shelf. With [onOpen] it is the way to all of it and has an arrow behind it. */
@Composable
internal fun ShelfHeading(title: String, modifier: Modifier = Modifier, inset: Boolean = true, onOpen: (() -> Unit)? = null) {
    val words: @Composable () -> Unit = {
        Row(Modifier.heightIn(min = RoundButton), verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                modifier = Modifier.weight(1f, fill = false).semantics { heading() },
                color = ZiroTextPrimary,
                fontSize = SectionTitle * PageStyles.current.pageTitles.scale.coerceAtMost(1.25f),
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.2).sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (onOpen != null) Icon(rememberVectorPainter(Icons.AutoMirrored.Filled.KeyboardArrowRight), contentDescription = null, tint = ZiroTextSecondary, modifier = Modifier.size(24.dp))
        }
    }
    Box(modifier.fillMaxWidth().padding(horizontal = if (inset) Gutter else 0.dp)) {
        if (onOpen == null) words() else AnimatedPressable(onOpen, title, LookUi.round(8f)) { words() }
    }
}

/** A round button on a page, [filled] with the accent for the main action, or [on] while what it does is so. */
@Composable
internal fun RoundAction(
    icon: Painter,
    label: String,
    size: Dp,
    filled: Boolean,
    modifier: Modifier = Modifier,
    on: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    AnimatedPressable(onClick, label, CircleShape, modifier.size(size), onLongClick = onLongClick) {
        Box(Modifier.fillMaxSize().background(if (filled) ZiroRed else quietFill), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = if (filled) onAccent() else if (on) ZiroAccent else ZiroTextPrimary, modifier = Modifier.size(size * 0.4f))
        }
    }
}
