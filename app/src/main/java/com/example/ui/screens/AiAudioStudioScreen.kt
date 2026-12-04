package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.NarrationDirectionSheet
import com.example.audio.LocalTtsDiagnostics
import com.example.data.local.BibleVerseEntity
import com.example.data.local.UserSettings
import com.example.domain.AiOperationMode
import com.example.domain.BibleBook
import com.example.domain.CinematicMood
import com.example.domain.NarrationStyle
import com.example.domain.NarratorProfile
import com.example.ui.components.BookChapterPickerSheet
import com.example.ui.components.CinematicSectionHeader
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.LoraScriptureFamily
import com.example.viewmodel.StudioGenerationState

@Composable
fun AiAudioStudioScreen(
    settings: UserSettings,
    isOnline: Boolean,
    studioBook: BibleBook,
    studioChapter: Int,
    previewVerses: List<BibleVerseEntity>,
    studioTempo: Float,
    studioPitch: Float,
    studioPauseMs: Long,
    studioMood: CinematicMood,
    studioState: StudioGenerationState,
    directionSheet: NarrationDirectionSheet?,
    localDiagnostics: LocalTtsDiagnostics?,
    onSelectChapter: (BibleBook, Int) -> Unit,
    onSelectAiMode: (AiOperationMode) -> Unit,
    onSelectNarrator: (NarratorProfile) -> Unit,
    onSelectStyle: (NarrationStyle) -> Unit,
    onSetTempo: (Float) -> Unit,
    onSetPitch: (Float) -> Unit,
    onSetPauseMs: (Long) -> Unit,
    onSetMood: (CinematicMood) -> Unit,
    onSetNarratorVolume: (Float) -> Unit,
    onPreviewVoice: () -> Unit,
    onStopPreview: () -> Unit,
    onRequestGeminiDirection: () -> Unit,
    onPlayNowInstant: () -> Unit
) {
    var showPicker by remember { mutableStateOf(false) }

    if (showPicker) {
        BookChapterPickerSheet(
            currentBook = studioBook,
            currentChapter = studioChapter,
            onDismiss = { showPicker = false },
            onSelect = { b, c -> onSelectChapter(b, c) }
        )
    }

    val isBusy = studioState is StudioGenerationState.DirectingWithAi

    val centeredStudioModifier = Modifier
        .widthIn(max = 720.dp)
        .fillMaxWidth()
        .padding(horizontal = 20.dp)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("ai_audio_studio_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Studio Hero Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_studio_orchestra_1796354688554),
                    contentDescription = "Banner Studio Suara dan Musik",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.25f),
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                                    MaterialTheme.colorScheme.background
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "TTS LOKAL & MUSIK TERTANAM OFFLINE",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = "Studio Suara & Musik",
                        style = MaterialTheme.typography.headlineLarge
                    )
                    Text(
                        text = "Atur narator TTS lokal Bahasa Indonesia & pilih 6 musik pengiring sinematik yang tertanam 100% offline di APK — putar seketika tanpa unduh.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Instant Zero-Download Status Banner + Mode Switcher
        item {
            Column(
                modifier = centeredStudioModifier,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    ),
                    border = BorderStroke(1.dp, EmeraldOnline.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = EmeraldOnline,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "100% Offline Tanpa Download Audio",
                                style = MaterialTheme.typography.titleSmall,
                                color = EmeraldOnline,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Suara TTS Lokal (id-ID) + 6 musik latar sinematik sudah tertanam di dalam APK dan siap diputar instan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AiOperationMode.entries.forEach { mode ->
                        val selected = settings.aiMode == mode
                        Card(
                            onClick = { onSelectAiMode(mode) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("studio_mode_${mode.id}"),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = mode.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (mode == AiOperationMode.LOCAL_AI)
                                        "Suara TTS lokal + 6 musik latar tertanam 100% offline."
                                    else
                                        "Saran suasana Gemini AI + suara TTS lokal instan.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (localDiagnostics != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.Memory,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = "Status Mesin Suara TTS Lokal Indonesia",
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            Text(
                                text = localDiagnostics.statusSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Suara id-ID: ${localDiagnostics.indonesianVoiceCount} • Offline Siap: ${if (localDiagnostics.offlineIndonesianVoiceAvailable) "Ya" else "Default Sistem"} • Musik Tertanam: 6 Tema Film",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // Target Chapter Selection + Verbatim Preview
        item {
            Card(
                modifier = centeredStudioModifier,
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Pasal yang Diputar",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = "${studioBook.name} Pasal $studioChapter (${settings.translation.uppercase()})",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                        OutlinedButton(
                            onClick = { showPicker = true },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("studio_select_chapter_button")
                        ) {
                            Text("Ganti")
                            Icon(Icons.Default.ExpandMore, contentDescription = null)
                        }
                    }

                    val previewSample = previewVerses.filter { it.type == "content" }.take(2)
                    if (previewSample.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Pratinjau Teks Asli (Dibacakan Langsung oleh TTS Lokal):",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldOnline
                                )
                                previewSample.forEach { v ->
                                    Text(
                                        text = "${v.verseNumber}. ${v.content}",
                                        fontFamily = LoraScriptureFamily,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Narrator Selection (Male Daniel & Female Ruth)
        item {
            Column(
                modifier = centeredStudioModifier,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CinematicSectionHeader(
                    title = "Setelan Suara Narator",
                    subtitle = "Perubahan langsung diterapkan saat pemutaran berjalan"
                )
                NarratorProfile.entries.forEach { narrator ->
                    val selected = settings.narrator == narrator
                    Card(
                        onClick = { onSelectNarrator(narrator) },
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_narrator_${narrator.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.RecordVoiceOver,
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(narrator.displayName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = narrator.roleLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = narrator.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Narator dipilih",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Narration Style, Sliders & Embedded Music Selector
        item {
            Card(
                modifier = centeredStudioModifier,
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Gaya Baca, Tempo, Intonasi & Musik Latar", style = MaterialTheme.typography.titleMedium)

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(NarrationStyle.entries) { style ->
                            FilterChip(
                                selected = settings.narrationStyle == style,
                                onClick = { onSelectStyle(style) },
                                label = { Text(style.label) },
                                modifier = Modifier.testTag("studio_style_${style.id}")
                            )
                        }
                    }

                    Text("Tempo Bicara: ${String.format("%.2fx", studioTempo)}", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = studioTempo,
                        onValueChange = onSetTempo,
                        valueRange = 0.65f..1.30f,
                        modifier = Modifier.testTag("studio_tempo_slider")
                    )

                    Text("Intonasi / Nada Suara: ${String.format("%.2f", studioPitch)}", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = studioPitch,
                        onValueChange = onSetPitch,
                        valueRange = 0.72f..1.25f,
                        modifier = Modifier.testTag("studio_pitch_slider")
                    )

                    Text("Jeda Antarayat (Musik Mengalun): ${studioPauseMs} ms", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = studioPauseMs.toFloat(),
                        onValueChange = { onSetPauseMs(it.toLong()) },
                        valueRange = 300f..1800f,
                        modifier = Modifier.testTag("studio_pause_slider")
                    )

                    Text("Volume Narator: ${(settings.narratorVolume * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = settings.narratorVolume,
                        onValueChange = onSetNarratorVolume,
                        valueRange = 0.2f..1.0f,
                        modifier = Modifier.testTag("studio_volume_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Musik Latar Sinematik (Tertanam APK)", style = MaterialTheme.typography.titleSmall)
                        StatusPillBadge(
                            label = "Offline Siap",
                            icon = Icons.Default.MusicNote,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.secondary
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CinematicMood.entries) { mood ->
                            FilterChip(
                                selected = studioMood == mood,
                                onClick = { onSetMood(mood) },
                                label = { Text(mood.title) },
                                modifier = Modifier.testTag("studio_mood_${mood.id}")
                            )
                        }
                    }
                }
            }
        }

        // Gemini Direction Result Card (if generated)
        if (directionSheet != null) {
            item {
                Card(
                    modifier = centeredStudioModifier,
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Arahan Gaya & Musik Gemini AI",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(directionSheet.emotionalArc, style = MaterialTheme.typography.bodySmall)
                        if (directionSheet.pronunciationNotes.isNotEmpty()) {
                            Text(
                                text = "Catatan Pelafalan: " + directionSheet.pronunciationNotes.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Action Buttons (Preview, Optional Gemini Direction, Instant Play)
        item {
            Column(
                modifier = centeredStudioModifier,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (settings.aiMode == AiOperationMode.GOOGLE_AI && isOnline) {
                    OutlinedButton(
                        onClick = onRequestGeminiDirection,
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("studio_gemini_direction_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Sesuaikan Gaya & Musik Otomatis (Gemini AI)")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onPreviewVoice,
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("studio_preview_voice_button")
                    ) {
                        Icon(Icons.Default.GraphicEq, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Pratinjau Suara")
                    }
                    OutlinedButton(
                        onClick = onStopPreview,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("studio_stop_preview_button")
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = "Hentikan pratinjau")
                    }
                }

                Button(
                    onClick = onPlayNowInstant,
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("studio_play_instant_button")
                ) {
                    Icon(Icons.Default.Headphones, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Putar ${studioBook.abbr} $studioChapter Sekarang (TTS + Musik Instan)",
                        fontWeight = FontWeight.Bold
                    )
                }

                when (studioState) {
                    is StudioGenerationState.DirectingWithAi -> {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(studioState.message, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    is StudioGenerationState.Error -> {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                            Text(
                                text = studioState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }

                    else -> Unit
                }
            }
        }
    }
}
