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
 * The large title with the account beside it and the grid of covers follow Revera
 * (https://github.com/caruno-git/Revera) and BitChord (https://github.com/kushagrasinghx/BitChord), both GPL-3.0.
 */
package com.music.spotui.ui.immersive

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.bumptech.glide.integration.compose.placeholder
import com.music.spotui.R
import com.music.spotui.playlistedit.onAccent
import com.music.spotui.stream.Lang
import com.music.spotui.stream.LookUi
import com.music.spotui.ui.components.ArtworkSkeleton
import com.music.spotui.ui.components.LeanArtwork
import com.music.spotui.ui.components.artworkSkeleton
import com.music.spotui.ui.extensions.DragHandle
import com.music.spotui.ui.navigation.bottomChromeInset
import com.music.spotui.ui.screens.AnimatedPressable
import com.music.spotui.ui.theme.ZiroAccent
import com.music.spotui.ui.theme.ZiroRed
import com.music.spotui.ui.theme.ZiroTextPrimary
import com.music.spotui.ui.theme.ZiroTextSecondary
import com.music.spotui.ui.window.pagePadding
import com.music.spotui.vibes.PageStyles
import com.music.spotui.vibes.Part
import com.music.spotui.vibes.customizePart
import kotlin.math.abs

/** The widest the list of places gets. */
private val PlacesMax = 560.dp

/**
 * The front of Your Library: its title, the list of [places] with what each of them opens, and the grid of
 * [covers] below. [end] is the account or the settings at the end of the top row.
 */
@Composable
internal fun ImmersiveLibrary(
    places: Map<LibraryPlace, () -> Unit>,
    onSearch: () -> Unit,
    onCreate: () -> Unit,
    end: @Composable () -> Unit,
    covers: LazyGridScope.(columns: Int) -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = editing) { editing = false }
    val columns = coverColumns()
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        state = rememberLazyGridState(),
        modifier = Modifier.fillMaxSize().customizePart(Part.LIBRARY_LAYOUT),
        contentPadding = pagePadding(bottom = bottomChromeInset(), side = Gutter),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "places", span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                    RoundAction(painterResource(R.drawable.ic_search_big), Lang.t("Search your library"), RoundButton, filled = false, onClick = onSearch)
                    RoundAction(rememberVectorPainter(Icons.Default.Add), Lang.t("Create a playlist"), RoundButton, filled = false, onClick = onCreate)
                    end()
                }
                Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    PageTitle(Lang.t("Your Library"), Modifier.weight(1f).customizePart(Part.LIBRARY_TOP))
                    WordButton(Lang.t(if (editing) "Done" else "Edit")) { editing = !editing }
                }
                Places(places, editing, beside = if (columns > 2 && !editing) 2 else 1)
            }
        }
        covers(columns)
    }
}

/** The title at the top of a page. */
@Composable
internal fun PageTitle(text: String, modifier: Modifier = Modifier, color: Color = ZiroTextPrimary) {
    Text(
        text,
        modifier = modifier.semantics { heading() },
        color = color,
        fontSize = largeTitle,
        lineHeight = largeTitle * 1.15f,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

/** A button that is only a word, in the accent colour. */
@Composable
internal fun WordButton(text: String, onClick: () -> Unit) {
    AnimatedPressable(onClick, text, CircleShape) {
        Box(Modifier.heightIn(min = RoundButton).widthIn(min = RoundButton).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
            Text(text, color = ZiroAccent, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
}

/** The top of a list that another page led to: the way back, what can be done there and the [title]. */
@Composable
internal fun ImmersiveLibraryTop(title: String, onBack: () -> Unit, onSearch: (() -> Unit)? = null, onCreate: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Gutter)) {
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundAction(rememberVectorPainter(Icons.AutoMirrored.Filled.ArrowBack), Lang.t("Back"), RoundButton, filled = false, onClick = onBack)
            Spacer(Modifier.weight(1f))
            if (onSearch != null) RoundAction(painterResource(R.drawable.ic_search_big), Lang.t("Search your library"), RoundButton, filled = false, onClick = onSearch)
            if (onCreate != null) RoundAction(rememberVectorPainter(Icons.Default.Add), Lang.t("Create a playlist"), RoundButton, filled = false, onClick = onCreate)
        }
        PageTitle(title, Modifier.padding(top = 8.dp, bottom = 8.dp))
    }
}

/** The list of places. While it is changed every place has a tick and a handle with which it is moved. */
@Composable
private fun Places(places: Map<LibraryPlace, () -> Unit>, editing: Boolean, beside: Int) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val stored = PageStyles.current.libraryEntries
    val rows = remember(stored, places.keys, editing) { LibraryList.read(stored).filter { it.place in places && (editing || it.shown) } }
    var held by remember { mutableStateOf<LibraryPlace?>(null) }
    var shift by remember { mutableFloatStateOf(0f) }
    var height by remember { mutableIntStateOf(1) }
    fun move(place: LibraryPlace, steps: Int) =
        PageStyles.edit(context) { it.copy(libraryEntries = LibraryList.move(it.libraryEntries, place, steps, places.keys)) }
    val place: @Composable (Int, LibraryRow) -> Unit = { index, row ->
        val name = if (row.place == LibraryPlace.DRIVE) Lang.name(row.place.title) else Lang.t(row.place.title)
        val open by rememberUpdatedState(places.getValue(row.place))
        val face: @Composable () -> Unit = {
            PlaceRow(row, name, editing, last = index / beside == rows.lastIndex / beside) {
                if (!editing) return@PlaceRow
                val latest by rememberUpdatedState(index)
                val count by rememberUpdatedState(rows.size)
                Box(
                    Modifier.size(48.dp).semantics {
                        contentDescription = Lang.format("Drag to move {}", name)
                        customActions = buildList {
                            if (index > 0) add(CustomAccessibilityAction(Lang.t("Move earlier")) { move(row.place, -1); true })
                            if (index < rows.lastIndex) add(CustomAccessibilityAction(Lang.t("Move later")) { move(row.place, 1); true })
                        }
                    }.pointerInput(row.place) {
                        detectVerticalDragGestures(
                            onDragStart = {
                                held = row.place
                                shift = 0f
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDragEnd = { held = null },
                            onDragCancel = { held = null },
                        ) { change, by ->
                            change.consume()
                            shift += by
                            val step = if (shift > 0) 1 else -1
                            if (abs(shift) > height / 2f && latest + step in 0 until count) {
                                move(row.place, step)
                                shift -= step * height
                            }
                        }
                    },
                    contentAlignment = Alignment.Center,
                ) { DragHandle(if (held == row.place) ZiroAccent else ZiroTextSecondary, Modifier.size(20.dp)) }
            }
        }
        val lifted = held == row.place
        Box(
            Modifier.onSizeChanged { height = it.height }.zIndex(if (lifted) 1f else 0f).graphicsLayer { translationY = if (lifted) shift else 0f },
        ) {
            if (editing) Box(
                Modifier.toggleable(row.shown, role = Role.Checkbox) {
                    PageStyles.edit(context) { style -> style.copy(libraryEntries = LibraryList.switch(style.libraryEntries, row.place)) }
                },
            ) { face() } else AnimatedPressable({ open() }, name, LookUi.round(10f), Modifier.fillMaxWidth()) { face() }
        }
    }
    Column(if (beside == 1) Modifier.widthIn(max = PlacesMax).fillMaxWidth() else Modifier.fillMaxWidth()) {
        rows.withIndex().chunked(beside).forEach { line ->
            if (beside == 1) line.forEach { (index, row) -> key(row.place) { place(index, row) } }
            else Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                line.forEach { (index, row) -> Box(Modifier.weight(1f)) { place(index, row) } }
                repeat(beside - line.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

private val PlaceIcon = 26.dp

@Composable
private fun PlaceRow(row: LibraryRow, name: String, editing: Boolean, last: Boolean, end: @Composable () -> Unit) {
    val icon: Painter = row.place.icon?.let { rememberVectorPainter(it) } ?: painterResource(R.drawable.ic_server)
    val lead = if (editing) 38.dp else 0.dp
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp).lineBelow(lead + PlaceIcon + 16.dp, shown = PageStyles.current.rowLines && !last),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (editing) {
            Box(
                Modifier.size(22.dp).then(if (row.shown) Modifier.background(ZiroRed, CircleShape) else Modifier.ring()),
                contentAlignment = Alignment.Center,
            ) { if (row.shown) Icon(Icons.Default.Check, contentDescription = null, tint = onAccent(), modifier = Modifier.size(15.dp)) }
            Spacer(Modifier.width(16.dp))
        }
        Icon(icon, contentDescription = null, tint = ZiroAccent, modifier = Modifier.size(PlaceIcon))
        Text(
            name,
            modifier = Modifier.weight(1f).padding(start = 16.dp, end = 8.dp),
            color = ZiroTextPrimary,
            fontSize = 19.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!editing) Icon(
            rememberVectorPainter(Icons.AutoMirrored.Filled.KeyboardArrowRight),
            contentDescription = null, tint = ZiroTextSecondary.copy(alpha = 0.6f), modifier = Modifier.size(24.dp),
        )
        end()
    }
}

private fun Modifier.ring(): Modifier = drawBehind {
    drawCircle(hairline.copy(alpha = 0.4f), radius = size.minDimension / 2 - 1.dp.toPx(), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
}

/** A cover with up to two lines below it, for the grid of a library without an account. */
@OptIn(ExperimentalGlideComposeApi::class)
@Composable
internal fun CoverTile(picture: Uri?, title: String, line: String, onClick: () -> Unit) {
    AnimatedPressable(onClick, Lang.format("Open {}", title), LookUi.round(8f), Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth()) {
            GlideImage(
                model = picture,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                requestBuilderTransform = LeanArtwork.transform,
                loading = placeholder(artworkSkeleton()),
                failure = placeholder(ArtworkSkeleton.failed),
                modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(LookUi.round(8f)),
            )
            Spacer(Modifier.height(8.dp))
            Text(Lang.name(title), color = ZiroTextPrimary, fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(Lang.name(line), color = ZiroTextSecondary, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
