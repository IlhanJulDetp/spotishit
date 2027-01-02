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

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.music.spotui.stream.Lang
import com.music.spotui.ui.immersive.LibraryList
import com.music.spotui.ui.immersive.LibraryPlace

/*
 * How the pages of the app are built up, in the Customize editor: the two structures as small pictures, and the
 * choices that belong to the Immersive one.
 */

private fun Editor.choose(change: (PageStyle) -> PageStyle) = change { PageStyles.edit(context, change) }

/** The structure of the app, the size of its titles and whether the bars shrink, for the panels of Home and Your Library. */
@Composable
internal fun StructureChoices(editor: Editor, palette: IntArray) {
    val s = PageStyles.current
    Section(editor, "Structure")
    ChoiceRow(AppStructure.entries, initial = s.structure.ordinal) { structure ->
        ChoiceTile(
            Lang.t(structure.title), structure == s.structure, onClick = { editor.choose { it.copy(structure = structure) } },
            width = 92.dp, height = 138.dp, corner = 14.dp, fill = Color(palette[0]),
        ) { Canvas(Modifier.fillMaxSize()) { if (structure == AppStructure.IMMERSIVE) drawImmersive(palette) else drawClassic(palette) } }
    }
    if (s.structure != AppStructure.IMMERSIVE) return
    Section(editor, "Titles")
    Words(TitleSize.entries.map { it.label }, s.pageTitles.ordinal) { i -> editor.choose { it.copy(pageTitles = TitleSize.entries[i]) } }
    Spacer(Modifier.height(14.dp))
    KitGroup { SwitchRow(Lang.t("Shrink bars while scrolling"), null, s.foldBars) { on -> editor.choose { it.copy(foldBars = on) } } }
}

/** What the pages of albums and playlists look like, and what the list of Your Library holds, in the Immersive structure. */
@Composable
internal fun ImmersiveChoices(editor: Editor, palette: IntArray) {
    val s = PageStyles.current
    Section(editor, "Albums and playlists")
    ChoiceRow(ListCover.entries, initial = s.listCover.ordinal) { cover ->
        ChoiceTile(
            Lang.t(cover.label), cover == s.listCover, onClick = { editor.choose { it.copy(listCover = cover) } },
            width = 82.dp, height = 122.dp, corner = 14.dp, fill = Color(palette[0]),
        ) { Canvas(Modifier.fillMaxSize()) { drawListPage(cover, s, palette) } }
    }
    Section(editor, "Buttons")
    Words(listOf("Wide", "Round"), if (s.wideButtons) 0 else 1) { i -> editor.choose { it.copy(wideButtons = i == 0) } }
    Spacer(Modifier.height(14.dp))
    KitGroup { SwitchRow(Lang.t("Lines between rows"), null, s.rowLines) { on -> editor.choose { it.copy(rowLines = on) } } }
    // Their order is changed on the page itself, which has room for it.
    Section(editor, "Your Library")
    KitGroup {
        LibraryList.read(s.libraryEntries).forEachIndexed { index, row ->
            if (index > 0) RowDivider()
            val name = if (row.place == LibraryPlace.DRIVE) Lang.name(row.place.title) else Lang.t(row.place.title)
            SwitchRow(name, null, row.shown) { editor.choose { it.copy(libraryEntries = LibraryList.switch(it.libraryEntries, row.place)) } }
        }
    }
}

@Composable
private fun Words(names: List<String>, chosen: Int, onPick: (Int) -> Unit) = Box(Modifier.padding(horizontal = 16.dp)) {
    Segmented(names.map { Lang.t(it) }, chosen, onPick, Modifier.fillMaxWidth(), track = Kit.Raised)
}

// ---------------------------------------------------------------------------------------------
// Drawings
// ---------------------------------------------------------------------------------------------

private fun DrawScope.bar(color: Color, x: Float, y: Float, width: Float, height: Float) = drawRoundRect(color, Offset(x, y), Size(width, height), CornerRadius(height / 2))

/** Home with filters, pinned playlists and rows of covers, above bars along the bottom edge. */
private fun DrawScope.drawClassic(p: IntArray) {
    val w = size.width
    val left = w * 0.1f
    val inner = w * 0.8f
    val raised = Color(p[2])
    drawCircle(Color(p[8]), w * 0.06f, Offset(left + w * 0.06f, w * 0.17f))
    for (i in 0..2) bar(if (i == 0) Color(p[6]) else raised, left + w * (0.17f + i * 0.22f), w * 0.115f, w * 0.19f, w * 0.11f)
    for (row in 0..2) for (side in 0..1) drawRoundRect(raised, Offset(left + side * inner * 0.52f, w * (0.31f + row * 0.15f)), Size(inner * 0.48f, w * 0.115f), CornerRadius(w * 0.015f))
    bar(Color(p[4]).copy(alpha = 0.8f), left, w * 0.81f, inner * 0.4f, w * 0.045f)
    for (i in 0..2) drawRoundRect(Color(p[if (i == 1) 8 else 6]), Offset(left + i * w * 0.32f, w * 0.9f), Size(w * 0.28f, w * 0.28f), CornerRadius(w * 0.025f))
    val tabs = size.height - w * 0.17f
    drawRect(Color(p[0]), Offset(0f, tabs - w * 0.16f), Size(w, size.height - tabs + w * 0.16f))
    drawRoundRect(raised, Offset(w * 0.04f, tabs - w * 0.14f), Size(w * 0.92f, w * 0.13f), CornerRadius(w * 0.025f))
    for (i in 0..2) drawCircle(Color(p[if (i == 0) 4 else 5]), w * 0.03f, Offset(w * (0.22f + i * 0.28f), tabs + w * 0.085f))
}

/** Home with a large title and large cards, above bars that float over it. */
private fun DrawScope.drawImmersive(p: IntArray) {
    val w = size.width
    val left = w * 0.1f
    val text = Color(p[4])
    bar(text, left, w * 0.13f, w * 0.42f, w * 0.085f)
    drawCircle(Color(p[8]), w * 0.06f, Offset(w * 0.84f, w * 0.17f))
    for (i in 0..1) {
        val x = left + i * w * 0.62f
        drawRoundRect(Color(p[if (i == 0) 6 else 8]), Offset(x, w * 0.33f), Size(w * 0.56f, w * 0.56f), CornerRadius(w * 0.05f))
        drawRoundRect(Color.Black.copy(alpha = 0.35f), Offset(x, w * 0.75f), Size(w * 0.56f, w * 0.14f), CornerRadius(w * 0.05f))
    }
    bar(text.copy(alpha = 0.8f), left, w * 0.99f, w * 0.34f, w * 0.05f)
    for (i in 0..2) drawRoundRect(Color(p[if (i == 1) 6 else 8]), Offset(left + i * w * 0.4f, w * 1.09f), Size(w * 0.36f, w * 0.36f), CornerRadius(w * 0.04f))
    val glass = androidx.compose.ui.graphics.lerp(Color(p[2]), text, 0.16f)
    val y = size.height - w * 0.22f
    bar(glass, w * 0.06f, y - w * 0.17f, w * 0.88f, w * 0.145f)
    bar(glass, w * 0.06f, y, w * 0.7f, w * 0.16f)
    drawCircle(glass, w * 0.08f, Offset(w * 0.86f, y + w * 0.08f))
    for (i in 0..1) drawCircle(Color(p[if (i == 0) 6 else 5]), w * 0.03f, Offset(w * (0.24f + i * 0.34f), y + w * 0.08f))
}

/** The top of an album with [cover] and the buttons of [s]. */
private fun DrawScope.drawListPage(cover: ListCover, s: PageStyle, p: IntArray) {
    val w = size.width
    val main = Color(p[6])
    if (cover == ListCover.FULL) drawRect(Brush.verticalGradient(0.5f to main, 1f to Color.Transparent, endY = w * 0.9f), size = Size(w, w * 0.9f))
    else drawRoundRect(main, Offset(w * 0.24f, w * 0.18f), Size(w * 0.52f, w * 0.52f), CornerRadius(w * 0.05f))
    bar(Color(p[4]), w * 0.32f, w * 0.79f, w * 0.36f, w * 0.055f)
    val fill = Color(p[2])
    if (s.wideButtons) for (i in 0..1) drawRoundRect(fill, Offset(w * (0.1f + i * 0.42f), w * 0.92f), Size(w * 0.38f, w * 0.12f), CornerRadius(w * 0.04f))
    else {
        drawCircle(Color(p[4]), w * 0.085f, Offset(w * 0.5f, w * 0.98f))
        for (x in listOf(0.28f, 0.72f)) drawCircle(fill, w * 0.06f, Offset(w * x, w * 0.98f))
    }
    for (i in 0..1) {
        bar(Color(p[5]).copy(alpha = 0.6f), w * 0.1f, w * (1.17f + i * 0.14f), w * (0.5f - i * 0.12f), w * 0.04f)
        if (s.rowLines) drawRect(Color(p[5]).copy(alpha = 0.3f), Offset(w * 0.1f, w * (1.255f + i * 0.14f)), Size(w * 0.9f, 1f))
    }
}
