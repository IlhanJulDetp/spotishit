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
import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.music.spotui.R
import com.music.spotui.data.entity.SongsModel
import com.music.spotui.share.ShareSheet
import com.music.spotui.share.ShareTarget
import com.music.spotui.stream.Lang
import com.music.spotui.stream.NowLayout
import com.music.spotui.ui.components.MenuGlyphs
import com.music.spotui.ui.components.accentOnDark
import com.music.spotui.ui.theme.ZiroAccent
import com.music.spotui.vibes.PageStyles
import com.music.spotui.vibes.vibePress

/** The current audio output route name for the Connect indicator (BT name if
 *  connected, else Headphones / This device). Uses AudioDeviceInfo.productName
 *  which needs no Bluetooth permission. */
internal fun currentAudioRoute(context: Context): String {
    return try {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
        val outs = am.getDevices(android.media.AudioManager.GET_DEVICES_OUTPUTS)
        val bt = outs.firstOrNull {
            it.type == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO
        }
        if (bt != null) return bt.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Bluetooth"
        val wired = outs.firstOrNull {
            it.type == android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == android.media.AudioDeviceInfo.TYPE_USB_HEADSET
        }
        Lang.t(if (wired != null) "Headphones" else "This device")
    } catch (e: Exception) {
        Lang.t("This device")
    }
}

/** The bottom line of Now Playing: the output device, the song meaning, Share and the queue. */
@Composable
internal fun PlayerConnectRow(
    navController: NavController,
    context: Context,
    currentTrack: SongsModel?,
    modifier: Modifier = Modifier,
    /** Opens the lyrics, for the line of symbols; null where the song has none. */
    onLyrics: (() -> Unit)? = null,
    onQueue: () -> Unit = QueueSheetState::open,
    /** What is open inside Now Playing, whose button is marked. */
    panel: PlayerPanel = PlayerPanel.NONE,
    /** Shuffle and repeat, when they are in this line. */
    shuffle: (@Composable () -> Unit)? = null,
    repeat: (@Composable () -> Unit)? = null,
) {
    // The layout option takes away the device and Share. The queue has no other button here, so it stays.
    val withoutShare = NowLayout.hideShare()
    // A paired TV that is the output is named here, as a Connect device is in the official app.
    val tvOutput by com.music.spotui.tvsync.TvCast.activeName.collectAsState()
    val roomStatus = com.music.spotui.room.rememberRoomBarStatus()
    val localRoute = remember(currentTrack?.id) { currentAudioRoute(context) }
    val routeName = roomStatus ?: tvOutput?.let { Lang.format("Playing on {}", it) } ?: localRoute
    fun openDevices() {
        if (roomStatus != null) com.music.spotui.room.RoomUi.show(context) else com.music.spotui.connect.ConnectSheet.show()
    }
    val meaning = currentTrack?.takeIf { !com.music.spotui.stream.NowLayout.hideMeaning() && com.music.spotui.meaning.SongMeanings.canExplain(it) }
    if (PageStyles.current.iconRow) {
        Row(modifier.fillMaxWidth().padding(horizontal = 20.dp), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
            // Both have a dot below their symbol, which would otherwise stand higher than the others.
            shuffle?.let { Box(Modifier.offset(y = 3.5.dp)) { it() } }
            if (onLyrics != null) RowSymbol(MenuGlyphs.Lyrics, "Lyrics", on = panel == PlayerPanel.LYRICS, onClick = onLyrics)
            if (!withoutShare) {
                // Another output than this phone is named to a screen reader and has the accent colour.
                val elsewhere = roomStatus != null || tvOutput != null
                val tint = if (elsewhere) accentOnDark(ZiroAccent) else Color.White
                if (roomStatus != null) RowSymbol(MenuGlyphs.Jam, "Listen together", tint, onClick = ::openDevices)
                else RowSymbol(painterResource(R.drawable.ic_devices), routeName, tint, onClick = ::openDevices)
            }
            if (meaning != null) RowSymbol(com.music.spotui.meaning.MeaningIcon, "Song meaning") { openMeaning(meaning) }
            RowSymbol(MenuGlyphs.Queue, "Queue", on = panel == PlayerPanel.QUEUE, onClick = onQueue)
            repeat?.let { Box(Modifier.offset(y = 3.5.dp)) { it() } }
        }
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 25.dp, vertical = 4.dp),
    ) {
        // Device / Spotify Connect indicator in the accent colour. Tapping it opens the
        // device picker, or the active Jam sheet while listening together.
        if (withoutShare) Spacer(Modifier) else Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f, fill = false).padding(end = 12.dp).clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { openDevices() },
        ) {
            if (roomStatus != null) {
                Icon(
                    imageVector = MenuGlyphs.Jam,
                    tint = accentOnDark(ZiroAccent),
                    modifier = Modifier.size(18.dp),
                    contentDescription = Lang.t("Listen together"),
                )
            } else {
                Icon(
                    painter = painterResource(id = R.drawable.ic_devices),
                    tint = accentOnDark(ZiroAccent),
                    modifier = Modifier.size(18.dp),
                    contentDescription = "Device",
                )
            }
            Text(
                text = routeName,
                color = accentOnDark(ZiroAccent),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(start = 6.dp)
                    .widthIn(max = 170.dp),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Song meaning from Genius (the light bulb); hidden in Settings > Now Playing layout.
            if (shuffle != null) {
                shuffle()
                Spacer(modifier = Modifier.width(22.dp))
            }
            if (repeat != null) {
                repeat()
                Spacer(modifier = Modifier.width(22.dp))
            }
            // Lyrics inside Now Playing have no card below it that opens them.
            if (onLyrics != null && PageStyles.current.panels) {
                Icon(
                    imageVector = MenuGlyphs.Lyrics,
                    tint = if (panel == PlayerPanel.LYRICS) accentOnDark(ZiroAccent) else Color.White,
                    modifier = Modifier
                        .size(22.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onLyrics,
                        ),
                    contentDescription = "Lyrics",
                )
                Spacer(modifier = Modifier.width(28.dp))
            }
            if (meaning != null) {
                Icon(
                    imageVector = com.music.spotui.meaning.MeaningIcon,
                    tint = Color.White,
                    modifier = Modifier
                        .size(22.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { openMeaning(meaning) },
                    contentDescription = "Song meaning",
                )
                Spacer(modifier = Modifier.width(28.dp))
            }
            if (!withoutShare) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_share),
                    tint = Color.White,
                    modifier = Modifier
                        .size(20.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            val track = currentTrack ?: return@clickable
                            val episodeId = com.music.spotui.podcast.npv.EpisodeNow.episodeId(track.url)
                            val episodeLink = episodeId?.let { com.music.spotui.podcast.EpisodePages.link(it) }
                            if (episodeLink != null) {
                                ShareSheet.openItem(ShareTarget.KIND_EPISODE, track.title, track.singer, track.coverUri, episodeLink)
                            } else {
                                val trackLink = track.spotifyTrackId?.takeIf { it.isNotBlank() }
                                    ?.let { "https://open.spotify.com/track/$it" }
                                ShareSheet.openSong(
                                    song = track,
                                    link = trackLink,
                                    plainText = "${track.title} ${track.singer}".trim(),
                                )
                            }
                        },
                    contentDescription = "Share",
                )
                Spacer(modifier = Modifier.width(28.dp))
            }
            Icon(
                imageVector = MenuGlyphs.Queue,
                tint = if (panel == PlayerPanel.QUEUE) accentOnDark(ZiroAccent) else Color.White,
                modifier = Modifier
                    .size(21.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onQueue,
                    ),
                contentDescription = "Queue",
            )
        }
    }
}

private fun openMeaning(track: SongsModel) = com.music.spotui.meaning.SongMeanings.open(
    track.title,
    track.singer,
    track.spotifyTrackId.orEmpty(),
    track.album.orEmpty(),
    track.durationMs.toLong(),
)

@Composable
private fun RowSymbol(glyph: ImageVector, label: String, tint: Color = Color.White, on: Boolean = false, onClick: () -> Unit) =
    RowSymbol(rememberVectorPainter(glyph), label, tint, on, onClick)

/** One button of the line of symbols. While what it opens is [on] the page, it is filled. */
@Composable
private fun RowSymbol(glyph: Painter, label: String, tint: Color = Color.White, on: Boolean = false, onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    val fill by animateFloatAsState(if (on) 1f else 0f, tween(180), label = "Symbol")
    Box(
        Modifier
            .vibePress(press)
            .size(48.dp)
            .drawBehind {
                val side = 36.dp.toPx()
                if (fill > 0f) drawRoundRect(Color.White.copy(alpha = 0.92f * fill), center - Offset(side / 2, side / 2), Size(side, side), CornerRadius(11.dp.toPx()))
            }
            .semantics { selected = on }
            .clickable(interactionSource = press, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(glyph, Lang.t(label), Modifier.size(22.dp), tint = lerp(tint, Color(0xFF1C1C1E), fill)) }
}
