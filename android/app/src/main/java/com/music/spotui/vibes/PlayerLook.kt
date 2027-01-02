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

package com.music.spotui.vibes

import android.content.Context
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.music.spotui.stream.SeekStudio

/**
 * A ready-made Now Playing: its layout, its play button and its seek bar. Choosing one changes nothing
 * else of the app, and every part of it can be changed afterwards.
 */
internal class PlayerLook(
    val name: String,
    val button: ButtonStyle,
    private val seek: String,
    /** The choices for Now Playing. Those for the other pages are not used. */
    val page: PageStyle,
) {
    private val seekIndex: Int get() = (0 until SeekStudio.presetCount()).first { SeekStudio.presetName(it) == seek }

    /** [pages] with the layout of this look. Fonts and colours of the title, the lyrics and the buttons stay. */
    fun on(pages: PageStyle): PageStyle = pages.copy(
        playerBackdrop = page.playerBackdrop,
        playerCover = page.playerCover,
        coverSize = page.coverSize,
        coverShadow = page.coverShadow,
        titleCentred = page.titleCentred,
        titleSize = page.titleSize,
        coverFills = page.coverFills,
        coverFade = page.coverFade,
        coverReach = page.coverReach,
        handle = page.handle,
        roundButtons = page.roundButtons,
        saveShape = page.saveShape,
        doubleArrows = page.doubleArrows,
        largeButtons = page.largeButtons,
        modes = page.modes,
        volume = page.volume,
        qualityBelow = page.qualityBelow,
        timeLeft = page.timeLeft,
        iconRow = page.iconRow,
        panels = page.panels,
        canvasAlone = page.canvasAlone,
    )

    fun apply(context: Context) {
        // A record is always round, so a cover that fills the page cannot be one.
        Vibes.edit(context) { it.copy(button = button, art = if (page.coverFills && it.art == Art.VINYL) Art.STILL else it.art) }
        SeekStudio.applyPreset(context, seekIndex)
        PageStyles.edit(context, ::on)
    }

    /** True while Now Playing looks like this. */
    fun inUse(): Boolean = PageStyles.saved == on(PageStyles.saved) && Vibes.saved.button == button && SeekStudio.presetInUse() == seekIndex

    companion object {
        /** The cover from edge to edge, fading into its own colours, over large plain controls. */
        val IMMERSIVE = PlayerLook(
            "Immersive", ButtonStyle.MINIMAL, "Bold",
            PageStyle(
                playerBackdrop = PlayerBackdrop.BLUR,
                titleSize = TitleSize.LARGE,
                coverFills = true,
                handle = true,
                roundButtons = true,
                saveShape = SaveShape.STAR,
                doubleArrows = true,
                largeButtons = true,
                modes = ModeButtons.BELOW,
                volume = true,
                qualityBelow = true,
                timeLeft = true,
                iconRow = true,
                panels = true,
                canvasAlone = true,
            ),
        )

        val ALL = listOf(
            PlayerLook("Classic", ButtonStyle.CLASSIC, "Fine line", PageStyle()),
            IMMERSIVE,
            PlayerLook(
                "Poster", ButtonStyle.GLASS, "Minimal",
                PageStyle(playerBackdrop = PlayerBackdrop.BLUR, titleSize = TitleSize.HUGE, coverFills = true, coverFade = 80, coverReach = 100),
            ),
            PlayerLook(
                "Minimal", ButtonStyle.MINIMAL, "Minimal",
                PageStyle(
                    playerBackdrop = PlayerBackdrop.PLAIN, coverSize = CoverSize.LARGE, titleCentred = true, handle = true,
                    largeButtons = true, modes = ModeButtons.OFF, iconRow = true,
                ),
            ),
        )
    }
}

/** A small picture of Now Playing with the layout of [page]. [song] is the colour of the cover. */
internal fun DrawScope.drawPlayerLook(page: PageStyle, button: ButtonStyle, song: Color, accent: Color, background: Color) {
    val w = size.width
    val h = size.height
    val light = com.music.spotui.ui.components.songLight(song)
    if (page.playerBackdrop == PlayerBackdrop.BLUR) drawRect(Brush.verticalGradient(listOf(lerp(song, Color.Black, 0.25f), lerp(song, Color.Black, 0.6f))))
    else drawPlayerBackdrop(if (page.playerBackdrop == PlayerBackdrop.LIVING) PlayerBackdrop.GRADIENT else page.playerBackdrop, song, accent, background)
    val left = w * 0.14f
    val right = w * 0.86f
    if (page.coverFills) {
        val bottom = h * (0.56f + 0.44f * page.coverReach / 100f)
        drawRect(Brush.verticalGradient((1f - page.coverFade / 100f) to light, 1f to Color.Transparent, endY = bottom), size = Size(w, bottom))
    } else {
        val side = w * 0.72f * page.coverSize.scale.coerceAtMost(1.1f)
        drawRoundRect(light, Offset((w - side) / 2, h * 0.34f - side / 2), Size(side, side), CornerRadius(3.dp.toPx()))
    }
    if (page.handle) drawLine(Color.White.copy(alpha = 0.7f), Offset(w * 0.42f, h * 0.05f), Offset(w * 0.58f, h * 0.05f), 2.dp.toPx(), StrokeCap.Round)
    val title = w * 0.34f
    val from = if (page.titleCentred) (w - title) / 2 else left
    drawLine(Color.White, Offset(from, h * 0.62f), Offset(from + title, h * 0.62f), (2.5f * page.titleSize.scale).dp.toPx(), StrokeCap.Round)
    val bar = if (page.largeButtons && page.coverFills) 3.5f else 1.5f
    drawLine(Color.White.copy(alpha = 0.35f), Offset(left, h * 0.71f), Offset(right, h * 0.71f), bar.dp.toPx(), StrokeCap.Round)
    drawLine(Color.White, Offset(left, h * 0.71f), Offset(w * 0.42f, h * 0.71f), bar.dp.toPx(), StrokeCap.Round)
    val play = if (page.largeButtons) 5.5.dp.toPx() else 5.dp.toPx()
    val y = h * 0.83f
    if (button == ButtonStyle.MINIMAL) {
        for (side in listOf(-0.45f, 0.45f)) drawLine(Color.White, Offset(w / 2 + play * side, y - play * 0.8f), Offset(w / 2 + play * side, y + play * 0.8f), play * 0.5f, StrokeCap.Round)
    } else {
        drawCircle(Color.White.copy(alpha = if (button == ButtonStyle.GLASS) 0.45f else 1f), play, Offset(w / 2, y))
    }
    for (x in listOf(0.28f, 0.72f)) drawCircle(Color.White.copy(alpha = 0.85f), play * 0.4f, Offset(w * x, y))
    if (page.iconRow) for (x in listOf(0.25f, 0.5f, 0.75f)) drawCircle(Color.White.copy(alpha = 0.6f), 1.3.dp.toPx(), Offset(w * x, h * 0.94f))
}
