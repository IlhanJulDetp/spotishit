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
 * The picture of a tile in two tones of its colour follows Revera (https://github.com/caruno-git/Revera),
 * GPL-3.0, ui/immersive/screens/ImmersiveSearchBrowse.kt.
 */
package com.music.spotui.ui.immersive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.music.spotui.stream.LookUi
import com.music.spotui.ui.components.LeanArtwork
import com.music.spotui.ui.screens.AnimatedPressable
import kotlin.math.roundToInt

/** As wide as its column and about two thirds as high, but never too low for two lines of a name. */
private fun Modifier.tileShape() = layout { tile, limits ->
    val height = (limits.maxWidth / 1.62f).roundToInt().coerceAtLeast(104.dp.roundToPx())
    val placed = tile.measure(Constraints.fixed(limits.maxWidth, height))
    layout(placed.width, placed.height) { placed.place(0, 0) }
}

/** A category in Search: its [cover] in two tones of its [color], or the [icon] of a tile without one, and its [name] below. */
@OptIn(ExperimentalGlideComposeApi::class)
@Composable
internal fun CategoryTile(name: String, color: Color, cover: String, icon: Int?, modifier: Modifier, onClick: () -> Unit) {
    val deep = lerp(color, Color.Black, 0.45f)
    AnimatedPressable(onClick, name, LookUi.round(14f), modifier) {
        Box(Modifier.tileShape().background(Brush.linearGradient(listOf(lerp(color, Color.White, 0.12f), deep)))) {
            if (cover.isNotBlank()) GlideImage(
                model = cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = remember(color) { twoTones(lerp(color, Color.Black, 0.72f), lerp(color, Color.White, 0.42f)) },
                requestBuilderTransform = LeanArtwork.transform,
                modifier = Modifier.fillMaxSize(),
            )
            if (icon != null) Icon(
                painterResource(icon),
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.align(Alignment.TopEnd).padding(14.dp).size(44.dp).rotate(-10f),
            )
            // The name stands on a darker ground, whatever the picture shows there.
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to deep.copy(alpha = 0.92f))))
            Text(
                name,
                modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 14.dp, vertical = 11.dp),
                color = Color.White, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Draws a picture in the tones from [dark] to [light], by how bright each part of it is. */
private fun twoTones(dark: Color, light: Color): ColorFilter {
    fun row(from: Float, to: Float) = (to - from).let { floatArrayOf(it * 0.299f, it * 0.587f, it * 0.114f, 0f, from * 255f) }
    return ColorFilter.colorMatrix(ColorMatrix(row(dark.red, light.red) + row(dark.green, light.green) + row(dark.blue, light.blue) + floatArrayOf(0f, 0f, 0f, 1f, 0f)))
}
