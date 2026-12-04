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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import com.example.data.local.GeneratedAudioEntity
import com.example.data.local.UserSettings
import com.example.domain.AiOperationMode
import com.example.domain.BibleBook
import com.example.domain.CinematicMood
import com.example.domain.NarrationStyle
import com.example.domain.NarratorProfile
import com.example.ui.components.BookChapterPickerSheet
import com.example.ui.components.CinematicSectionHeader
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.LoraScriptureFamily
import com.example.viewmodel.GendevBibleViewModel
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
    generatedAudioList: List<GeneratedAudioEntity>,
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
    onGenerateAudio: () -> Unit,
    onGenerateBookBatchAudio: (BibleBook) -> Unit,
    onPlayAudio: (GeneratedAudioEntity) -> Unit,
    onDeleteAudio: (GeneratedAudioEntity) -> Unit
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

    val isBusy = studioState is StudioGenerationState.DirectingWithAi ||
        studioState is StudioGenerationState.Synthesizing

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
                    contentDescription = "Banner AI Audio Studio",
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
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = "GOOGLE AI & OFFLINE AUDIO STUDIO",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = "Studio Produksi Narasi",
                        style = MaterialTheme.typography.headlineLarge
                    )
                    Text(
                        text = "Suara film Gemini AI penuh penghayatan dengan ejaan 'Allah' yang jernih, musik pengiring sinematik V2 & cadangan TTS offline.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Mode Switcher: Google AI vs Local AI
        item {
            Column(
                modifier = centeredStudioModifier,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                                    text = mode.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (settings.aiMode == AiOperationMode.GOOGLE_AI && isOnline) Icons.Default.AutoAwesome else Icons.Default.Memory,
                            contentDescription = null,
                            tint = if (settings.aiMode == AiOperationMode.GOOGLE_AI && isOnline) EmeraldOnline else MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (settings.aiMode == AiOperationMode.GOOGLE_AI && isOnline) {
                                "Mesin Suara Aktif: Suara Film Gemini AI (gemini-3.8-flash-tts) + Pelafalan 'Allah' Indonesia Jernih • Cadangan TTS Offline Siap"
                            } else if (settings.aiMode == AiOperationMode.GOOGLE_AI) {
                                "Sedang Offline — otomatis beralih ke Cadangan TTS Lokal Indonesia agar tetap bisa membuat audio."
                            } else {
                                "Mode AI Lokal Aktif — menyintesis suara menggunakan mesin TTS offline di perangkat."
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (settings.aiMode == AiOperationMode.GOOGLE_AI && isOnline) EmeraldOnline else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Transparent Local AI Diagnostics Card when Local Mode selected
                if (settings.aiMode == AiOperationMode.LOCAL_AI && localDiagnostics != null) {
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
                                    text = "Diagnostik Perangkat & TTS Lokal Indonesia",
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            Text(
                                text = localDiagnostics.statusSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "RAM: ${localDiagnostics.totalRamMb} MB • Ruang Kosong: ${localDiagnostics.availableStorageMb} MB • Suara id-ID: ${localDiagnostics.indonesianVoiceCount} • Kompatibilitas Model Neural Eksternal (Piper/ONNX): ${if (localDiagnostics.localNeuralModelCompatible) "Memenuhi Syarat" else "RAM/Storage Terbatas"}",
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
                        Column {
                            Text("Target Pasal Produksi", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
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
                                    text = "Pratinjau Teks Asli (Tidak Pernah Diubah oleh AI):",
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
                CinematicSectionHeader(title = "Pilih Narator Bahasa Indonesia")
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

        // Narration Style, Sliders & Music Category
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
                    Text("Gaya Narasi, Tempo, Intonasi & Jeda", style = MaterialTheme.typography.titleMedium)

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

                    Text("Jeda Antarayat: ${studioPauseMs} ms", style = MaterialTheme.typography.bodySmall)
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

                    Text("Musik Latar Sinematik", style = MaterialTheme.typography.titleSmall)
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
                            text = "Arahan Sutradara Gemini AI (Terpisah dari Teks Alkitab)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(directionSheet.emotionalArc, style = MaterialTheme.typography.bodySmall)
                        if (directionSheet.pronunciationNotes.isNotEmpty()) {
                            Text(
                                text = "Pelafalan Nama Alkitab: " + directionSheet.pronunciationNotes.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (directionSheet.audioRiskWarnings.isNotEmpty()) {
                            Text(
                                text = "Catatan Ritme Audio: " + directionSheet.audioRiskWarnings.joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
            }
        }

        // Action Buttons (Gemini Direction, Voice Preview, Generate & Save WAV)
        item {
            Column(
                modifier = centeredStudioModifier,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (settings.aiMode == AiOperationMode.GOOGLE_AI) {
                    OutlinedButton(
                        onClick = onRequestGeminiDirection,
                        enabled = !isBusy && isOnline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("studio_gemini_direction_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (isOnline) "Minta Arahan Gaya & Musik dari Gemini AI"
                            else "Arahan Gemini Memerlukan Koneksi Internet"
                        )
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
                    onClick = onGenerateAudio,
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("studio_generate_audio_button")
                ) {
                    Icon(Icons.Default.Mic, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Generate & Simpan Pasal Ini (${studioBook.abbr} $studioChapter)",
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = { onGenerateBookBatchAudio(studioBook) },
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("studio_generate_book_batch_button")
                ) {
                    Icon(Icons.Default.GraphicEq, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Unduh Audio Seluruh Kitab ${studioBook.name} (${studioBook.chapters} Pasal)")
                }

                // Live Generation State Card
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

                    is StudioGenerationState.Synthesizing -> {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(studioState.progress.phaseLabel, style = MaterialTheme.typography.titleSmall)
                                LinearProgressIndicator(
                                    progress = { studioState.progress.fraction },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }

                    is StudioGenerationState.Success -> {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Audio Tersimpan: ${studioState.audio.bookName} ${studioState.audio.chapter}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = EmeraldOnline
                                    )
                                    Text(
                                        text = "${GendevBibleViewModel.formatDuration(studioState.audio.durationMs)} • ${GendevBibleViewModel.formatFileSize(studioState.audio.fileSizeBytes)}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Button(
                                    onClick = { onPlayAudio(studioState.audio) },
                                    modifier = Modifier.testTag("studio_play_generated_button")
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                                    Text("Putar")
                                }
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

                    StudioGenerationState.Idle -> Unit
                }
            }
        }

        // Generated Audio History
        item {
            CinematicSectionHeader(
                title = "Riwayat Audio Studio",
                subtitle = "${generatedAudioList.size} pasal siap diputar offline",
                modifier = centeredStudioModifier
            )
        }

        if (generatedAudioList.isEmpty()) {
            item {
                Card(
                    modifier = centeredStudioModifier,
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = "Belum ada riwayat audio. Pilih kitab/pasal di atas lalu tekan Generate untuk mulai membuat koleksi audiobook Alkitab Anda.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(generatedAudioList, key = { it.id }) { item ->
                Card(
                    modifier = centeredStudioModifier,
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${item.bookName} Pasal ${item.chapter} (${item.translation.uppercase()})",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${item.narratorName} • ${item.narrationStyle} • ${item.musicMood}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${GendevBibleViewModel.formatDuration(item.durationMs)} • ${GendevBibleViewModel.formatFileSize(item.fileSizeBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldOnline
                            )
                        }
                        IconButton(
                            onClick = { onPlayAudio(item) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = "Putar audio",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                        IconButton(
                            onClick = { onDeleteAudio(item) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Hapus audio",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}
