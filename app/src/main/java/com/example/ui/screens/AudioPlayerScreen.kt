package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AudioPlayerState
import com.example.audio.SleepTimerMode
import com.example.data.local.BibleVerseEntity
import com.example.domain.CinematicMood
import com.example.domain.RepeatMode
import com.example.ui.components.AnimatedWaveformIndicator
import com.example.ui.components.SleepTimerBottomSheet
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.LoraScriptureFamily
import com.example.viewmodel.GendevBibleViewModel

@Composable
fun AudioPlayerScreen(
    playerState: AudioPlayerState,
    verses: List<BibleVerseEntity>,
    onBack: () -> Unit,
    onQuickPlaySample: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekToVerse: (Int) -> Unit,
    onPreviousVerse: () -> Unit,
    onNextVerse: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleAutoAdvance: (Boolean) -> Unit,
    onSetNarratorVolume: (Float) -> Unit,
    onSetMusicVolume: (Float) -> Unit,
    onSetMusicMuted: (Boolean) -> Unit,
    onSetAutoDucking: (Boolean) -> Unit,
    onSetMood: (CinematicMood) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetSleepTimerMinutes: (Int) -> Unit,
    onSetSleepTimerEndOfChapter: () -> Unit,
    onExtendSleepTimer: () -> Unit,
    onCancelSleepTimer: () -> Unit,
    onSetSleepTimerCloseApp: (Boolean) -> Unit,
    onOpenStudio: () -> Unit
) {
    var showSleepTimerSheet by remember { mutableStateOf(false) }

    if (showSleepTimerSheet) {
        SleepTimerBottomSheet(
            playerState = playerState,
            onDismiss = { showSleepTimerSheet = false },
            onSelectMinutes = onSetSleepTimerMinutes,
            onSelectEndOfChapter = onSetSleepTimerEndOfChapter,
            onExtendFiveMinutes = onExtendSleepTimer,
            onCancelTimer = onCancelSleepTimer,
            onToggleCloseAppOnEnd = onSetSleepTimerCloseApp
        )
    }

    val activeVerseEntity = verses.firstOrNull {
        it.type == "content" && it.verseNumber == playerState.activeVerseNumber
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .testTag("audio_player_screen"),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Header Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("player_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "CINEMATIC AUDIO PLAYER",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = if (playerState.isLoaded) {
                            "${playerState.bookName} ${playerState.chapter} • ${playerState.translation.uppercase()}"
                        } else {
                            "Siap Putar TTS Instan"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                IconButton(
                    onClick = onOpenStudio,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("player_open_studio_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = "Setelan Suara dan Musik",
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        if (!playerState.isLoaded) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LibraryMusic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = "Pemutar Audio Full Offline",
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Tidak perlu unduh file audio. Tekan tombol di bawah untuk langsung mendengarkan TTS Lokal Indonesia disertai musik pengiring sinematik yang tertanam di APK.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onQuickPlaySample,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("player_empty_quick_play")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Putar Sekarang (TTS + Musik)", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            // Active Spoken Verse Stage Card + Waveform
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPillBadge(
                                label = "Ayat ${playerState.activeVerseNumber}",
                                icon = Icons.Default.GraphicEq,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.secondary
                            )
                            StatusPillBadge(
                                label = if (playerState.isMusicDuckingActive && !playerState.musicMuted) {
                                    "Auto-Ducking Aktif"
                                } else {
                                    "Musik: ${playerState.mood.title}"
                                },
                                icon = Icons.Default.MusicNote,
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                contentColor = if (playerState.isMusicDuckingActive) EmeraldOnline else MaterialTheme.colorScheme.primary
                            )
                        }

                        AnimatedWaveformIndicator(
                            isPlaying = playerState.isPlaying,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                        )

                        Text(
                            text = activeVerseEntity?.content
                                ?: "Memutar ${playerState.bookName} Pasal ${playerState.chapter} ayat ${playerState.activeVerseNumber}...",
                            fontFamily = LoraScriptureFamily,
                            fontSize = 19.sp,
                            lineHeight = 30.sp,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )

                        Text(
                            text = "${playerState.narratorName} • TTS Lokal & Musik Tertanam 100% Offline",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Seek Timeline + Verse Jump Strip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Slider(
                        value = playerState.progressFraction,
                        onValueChange = { frac ->
                            onSeekTo((frac * playerState.durationMs).toLong())
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.secondary,
                            activeTrackColor = MaterialTheme.colorScheme.secondary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("player_seek_slider")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = GendevBibleViewModel.formatDuration(playerState.positionMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = GendevBibleViewModel.formatDuration(playerState.durationMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Main Transport Controls
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onCycleRepeat,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("player_repeat_button")
                    ) {
                        Icon(
                            imageVector = if (playerState.repeatMode == RepeatMode.VERSE) {
                                Icons.Default.RepeatOne
                            } else {
                                Icons.Default.Repeat
                            },
                            contentDescription = "Mode ulang: ${playerState.repeatMode.label}",
                            tint = if (playerState.repeatMode != RepeatMode.OFF) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    IconButton(
                        onClick = onPreviousVerse,
                        modifier = Modifier
                            .size(54.dp)
                            .testTag("player_prev_verse_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipPrevious,
                            contentDescription = "Ayat sebelumnya",
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    Surface(
                        onClick = onTogglePlayPause,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .size(72.dp)
                            .testTag("player_play_pause_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (playerState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (playerState.isPlaying) "Jeda" else "Putar",
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onNextVerse,
                        modifier = Modifier
                            .size(54.dp)
                            .testTag("player_next_verse_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = "Ayat berikutnya",
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    Surface(
                        onClick = {
                            val speeds = listOf(0.75f, 0.9f, 1.0f, 1.15f, 1.25f, 1.5f)
                            val idx = speeds.indexOfFirst { kotlin.math.abs(it - playerState.playbackSpeed) < 0.05f }
                            val nextSpeed = speeds[(idx + 1) % speeds.size]
                            onSetSpeed(nextSpeed)
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("player_speed_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(
                                text = "${playerState.playbackSpeed}x",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            // Background Sleep Timer Bar
            item {
                val timerLabel = when (playerState.sleepTimerMode) {
                    SleepTimerMode.COUNTDOWN ->
                        "Timer Tidur: ${GendevBibleViewModel.formatDuration(playerState.sleepTimerRemainingMs)}" +
                            if (playerState.sleepTimerCloseAppOnEnd) " • Tutup Apk" else ""
                    SleepTimerMode.END_OF_CHAPTER ->
                        "Timer Tidur: Akhir Pasal" + if (playerState.sleepTimerCloseAppOnEnd) " • Tutup Apk" else ""
                    SleepTimerMode.OFF -> "Timer Tidur & Matikan Aplikasi Otomatis"
                }
                Surface(
                    onClick = { showSleepTimerSheet = true },
                    shape = RoundedCornerShape(16.dp),
                    color = if (playerState.isSleepTimerActive) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    border = BorderStroke(
                        1.dp,
                        if (playerState.isSleepTimerActive) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("player_sleep_timer_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bedtime,
                                contentDescription = "Timer tidur",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = timerLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = if (playerState.isSleepTimerActive) "Atur" else "Aktifkan",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            // Quick Verse Jump Chips
            if (playerState.timestamps.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Navigasi Langsung per Ayat (${playerState.repeatMode.label})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(playerState.timestamps, key = { it.verseNumber }) { ts ->
                                val active = ts.verseNumber == playerState.activeVerseNumber
                                FilterChip(
                                    selected = active,
                                    onClick = { onSeekToVerse(ts.verseNumber) },
                                    label = { Text("Ayat ${ts.verseNumber}") },
                                    modifier = Modifier.testTag("player_jump_verse_${ts.verseNumber}")
                                )
                            }
                        }
                    }
                }
            }

            // Independent Audio Mixer (Narrator + Cinematic Music + Ducking)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Mixer Narator & Musik Latar",
                            style = MaterialTheme.typography.titleMedium
                        )

                        // Narrator volume
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Volume Narator (${(playerState.narratorVolume * 100).toInt()}%)",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Slider(
                            value = playerState.narratorVolume,
                            onValueChange = onSetNarratorVolume,
                            modifier = Modifier.testTag("player_narrator_volume_slider")
                        )

                        // Music volume
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (playerState.musicMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.Default.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (playerState.musicMuted) "Musik Latar Dimatikan"
                                else "Volume Musik Latar (${(playerState.musicVolume * 100).toInt()}%)",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = !playerState.musicMuted,
                                onCheckedChange = { enabled -> onSetMusicMuted(!enabled) },
                                modifier = Modifier.testTag("player_music_mute_switch")
                            )
                        }
                        if (!playerState.musicMuted) {
                            Slider(
                                value = playerState.musicVolume,
                                onValueChange = onSetMusicVolume,
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.secondary,
                                    activeTrackColor = MaterialTheme.colorScheme.secondary
                                ),
                                modifier = Modifier.testTag("player_music_volume_slider")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Audio Ducking Otomatis", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "Musik meredup halus saat narator berbicara dan naik saat jeda ayat",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = playerState.autoDucking,
                                onCheckedChange = onSetAutoDucking,
                                modifier = Modifier.testTag("player_auto_ducking_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Lanjut Otomatis ke Pasal Berikutnya", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "Memutar pasal berikutnya secara berkesinambungan jika audio tersedia",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = playerState.autoAdvanceChapter,
                                onCheckedChange = onToggleAutoAdvance,
                                modifier = Modifier.testTag("player_auto_advance_switch")
                            )
                        }
                    }
                }
            }

            // Cinematic Background Music Mood Selector
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Suasana Musik Sinematik (Skor Instrumental Bebas Royalti)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CinematicMood.entries) { mood ->
                            val selected = playerState.mood == mood
                            FilterChip(
                                selected = selected,
                                onClick = { onSetMood(mood) },
                                label = {
                                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                        Text(mood.title, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = mood.subtitle,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                },
                                modifier = Modifier.testTag("player_mood_${mood.id}")
                            )
                        }
                    }
                }
            }
        }
    }
}
