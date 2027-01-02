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

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.music.spotui.cast.SpeakerCast
import com.music.spotui.stream.Lang
import com.music.spotui.tvsync.TvCast
import com.music.spotui.ui.components.MenuGlyphs
import com.music.spotui.ui.components.redrawnAlone
import kotlin.math.roundToInt

// The volume slider of Now Playing. It is off until the listener switches it on in Customize.

/** The level of the media volume of this phone, from 0 to 1, as the keys and the system's own slider change it. */
private class PhoneVolume(private val audio: AudioManager) {
    private val highest = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    var level by mutableFloatStateOf(read())

    private fun read(): Float = audio.getStreamVolume(AudioManager.STREAM_MUSIC) / highest.toFloat()

    /** Follows a change from outside. The level under the finger lies between two steps of the phone and stays there. */
    fun follow() {
        val now = read()
        if ((level * highest).roundToInt() != (now * highest).roundToInt()) level = now
    }

    fun set(to: Float) {
        level = to
        // Do Not Disturb may refuse a change of the volume.
        runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, (to * highest).roundToInt(), 0) }.onFailure { level = read() }
    }
}

/** The volume of what plays: this phone's, or that of the Cast speaker in use. Other devices keep their own. */
@Composable
internal fun PlayerVolumeRow(modifier: Modifier = Modifier) {
    val output by TvCast.activeName.collectAsState()
    val speaker by SpeakerCast.activeName.collectAsState()
    if (speaker != null) {
        val level = SpeakerCast.volume.collectAsState()
        VolumeSlider({ level.value }, SpeakerCast::setVolume, modifier)
        return
    }
    if (output != null) return
    val context = LocalContext.current
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    if (audio.isVolumeFixed) return
    val volume = remember { PhoneVolume(audio) }
    DisposableEffect(volume) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) = volume.follow()
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(VOLUME_CHANGED), ContextCompat.RECEIVER_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    VolumeSlider({ volume.level }, volume::set, modifier)
}

/** What the system sends when a volume changes; it has no public constant. */
private const val VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"

/** A thick line between two speakers. A drag begins anywhere on it and moves the level from where it is. */
@Composable
private fun VolumeSlider(level: () -> Float, onLevel: (Float) -> Unit, modifier: Modifier) {
    val label = Lang.t("Volume")
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Row(modifier.fillMaxWidth().padding(horizontal = 26.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(MenuGlyphs.SpeakerLow, null, Modifier.size(17.dp), tint = Color.White.copy(alpha = 0.7f))
        Canvas(
            Modifier
                .weight(1f)
                .padding(horizontal = 10.dp)
                .height(40.dp)
                .redrawnAlone()
                .semantics {
                    contentDescription = label
                    progressBarRangeInfo = ProgressBarRangeInfo(level(), 0f..1f)
                    setProgress { onLevel(it.coerceIn(0f, 1f)); true }
                }
                .pointerInput(rtl) {
                    awaitEachGesture {
                        // A tap does not jump to a loud place: only the way of the finger counts.
                        val down = awaitFirstDown()
                        down.consume()
                        val from = level()
                        drag(down.id) { change ->
                            change.consume()
                            val way = (change.position.x - down.position.x) / size.width * if (rtl) -1f else 1f
                            onLevel((from + way).coerceIn(0f, 1f))
                        }
                    }
                },
        ) {
            val thick = 7.dp.toPx()
            val from = thick / 2
            val to = size.width - thick / 2
            val y = center.y
            val share = level().coerceIn(0f, 1f)
            val at = if (rtl) to - (to - from) * share else from + (to - from) * share
            drawLine(Color.White.copy(alpha = 0.28f), Offset(from, y), Offset(to, y), thick, StrokeCap.Round)
            if (share > 0f) drawLine(Color.White.copy(alpha = 0.85f), Offset(if (rtl) to else from, y), Offset(at, y), thick, StrokeCap.Round)
        }
        Icon(MenuGlyphs.SpeakerHigh, null, Modifier.size(17.dp), tint = Color.White.copy(alpha = 0.7f))
    }
}
