package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BibleVerseEntity
import com.example.data.local.GeneratedAudioEntity
import com.example.data.local.SyncCheckpointEntity
import com.example.data.local.SyncedChapterEntity
import com.example.data.repository.SyncProgressState
import com.example.domain.BibleBook
import com.example.domain.BibleCatalog
import com.example.domain.Testament
import com.example.ui.components.BookChapterPickerSheet
import com.example.ui.components.CinematicSectionHeader
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.EmeraldOnline
import com.example.viewmodel.AudioBatchProgressState
import com.example.viewmodel.GendevBibleViewModel

@Composable
fun OfflineLibraryScreen(
    isOnline: Boolean,
    translation: String,
    smartOfflinePrefetch: Boolean,
    syncedChapters: List<SyncedChapterEntity>,
    generatedAudioList: List<GeneratedAudioEntity>,
    totalAudioBytes: Long,
    syncProgress: SyncProgressState,
    audioBatchProgress: AudioBatchProgressState,
    activeCheckpoint: SyncCheckpointEntity?,
    offlineSearchResults: List<BibleVerseEntity>,
    onToggleSmartPrefetch: (Boolean) -> Unit,
    onDownloadBookAudioBatch: (BibleBook) -> Unit,
    onStartAiCuratedPack: (String) -> Unit,
    onCancelAudioBatch: () -> Unit,
    onSearchOffline: (String) -> Unit,
    onDownloadBook: (BibleBook) -> Unit,
    onDownloadTestament: (Testament) -> Unit,
    onDownloadFullBible: () -> Unit,
    onResumeSync: () -> Unit,
    onPauseSync: () -> Unit,
    onPlayAudio: (GeneratedAudioEntity) -> Unit,
    onDeleteAudio: (GeneratedAudioEntity) -> Unit,
    onOpenSyncedChapter: (BibleBook, Int) -> Unit,
    onDeleteSyncedChapter: (SyncedChapterEntity) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Audio Offline, 1 = Teks SQLite
    var searchQuery by remember { mutableStateOf("") }
    var showBookDownloadPicker by remember { mutableStateOf(false) }
    var showBookAudioPicker by remember { mutableStateOf(false) }
    var audioToDelete by remember { mutableStateOf<GeneratedAudioEntity?>(null) }
    var chapterToDelete by remember { mutableStateOf<SyncedChapterEntity?>(null) }

    if (showBookDownloadPicker) {
        BookChapterPickerSheet(
            currentBook = BibleCatalog.books.first(),
            currentChapter = 1,
            onDismiss = { showBookDownloadPicker = false },
            onSelect = { book, _ -> onDownloadBook(book) }
        )
    }

    if (showBookAudioPicker) {
        BookChapterPickerSheet(
            currentBook = BibleCatalog.books.first(),
            currentChapter = 1,
            onDismiss = { showBookAudioPicker = false },
            onSelect = { book, _ -> onDownloadBookAudioBatch(book) }
        )
    }

    audioToDelete?.let { audio ->
        AlertDialog(
            onDismissRequest = { audioToDelete = null },
            title = { Text("Hapus Audio Offline?") },
            text = {
                Text(
                    "Audio ${audio.bookName} Pasal ${audio.chapter} (${GendevBibleViewModel.formatFileSize(audio.fileSizeBytes)}) akan dihapus permanen dari penyimpanan lokal."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteAudio(audio)
                        audioToDelete = null
                    }
                ) {
                    Text("Hapus", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { audioToDelete = null }) {
                    Text("Batal")
                }
            }
        )
    }

    chapterToDelete?.let { chapter ->
        AlertDialog(
            onDismissRequest = { chapterToDelete = null },
            title = { Text("Hapus Teks Pasal Offline?") },
            text = { Text("Teks ${chapter.bookName} Pasal ${chapter.chapter} akan dihapus dari SQLite lokal.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteSyncedChapter(chapter)
                        chapterToDelete = null
                    }
                ) {
                    Text("Hapus", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { chapterToDelete = null }) {
                    Text("Batal")
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("offline_library_screen"),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header & Storage Overview
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "PUSTAKA & SINKRONISASI OFFLINE",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "Koleksi Alkitab Lokal",
                    style = MaterialTheme.typography.headlineLarge
                )
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Text("Status Penyimpanan Lokal", style = MaterialTheme.typography.titleMedium)
                        }
                        StatusPillBadge(
                            label = if (isOnline) "Siap Sinkron" else "Mode Offline",
                            icon = Icons.Default.CloudDone,
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            contentColor = if (isOnline) EmeraldOnline else MaterialTheme.colorScheme.secondary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "${syncedChapters.size} / ${BibleCatalog.totalChapters}",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text("Pasal SQLite", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column {
                            Text(
                                text = "${generatedAudioList.size} Berkas",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text("Audio Offline", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column {
                            Text(
                                text = GendevBibleViewModel.formatFileSize(totalAudioBytes),
                                style = MaterialTheme.typography.titleLarge,
                                color = EmeraldOnline
                            )
                            Text("Ukuran Audio", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    LinearProgressIndicator(
                        progress = { (syncedChapters.size.toFloat() / BibleCatalog.totalChapters).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        // Batch Audio Download per Kitab + Smart AI Offline Packs
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text(
                            text = "Unduh Audio Offline per Kitab & Paket AI",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Text(
                        text = "Unduh audio seluruh pasal dalam 1 kitab (mis. Kitab Kejadian 1–50 atau Yohanes 1–21) tanpa harus mengunduh seluruh Alkitab ataupun klik satu per satu.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Smart Prefetch Pasal Berikutnya", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Otomatis menyiapkan audio pasal berikutnya di latar belakang agar dengar offline tidak terputus",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = smartOfflinePrefetch,
                            onCheckedChange = onToggleSmartPrefetch,
                            modifier = Modifier.testTag("library_smart_prefetch_switch")
                        )
                    }

                    if (audioBatchProgress.isRunning) {
                        Text(
                            text = "${audioBatchProgress.title}: ${audioBatchProgress.phaseLabel}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        LinearProgressIndicator(
                            progress = { audioBatchProgress.fraction },
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "Selesai ${audioBatchProgress.completedChapters}/${audioBatchProgress.totalChapters} pasal (dilewati: ${audioBatchProgress.skippedExisting})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = onCancelAudioBatch,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("library_pause_audio_batch_button")
                        ) {
                            Icon(Icons.Default.Pause, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Jeda Unduhan Audio Kitab")
                        }
                    } else {
                        Button(
                            onClick = { showBookAudioPicker = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("library_download_book_audio_button")
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Pilih 1 Kitab untuk Unduh Audio Offline", fontWeight = FontWeight.Bold)
                        }

                        Text(
                            text = "Paket Audio Cerdas Kurasi Gemini AI (Sekali Ketuk):",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        val aiTopics = listOf("Penciptaan & Iman", "Penghiburan & Damai", "Mujizat Yesus", "Doa Malam")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(aiTopics) { topic ->
                                AssistChip(
                                    onClick = { onStartAiCuratedPack(topic) },
                                    enabled = isOnline,
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                    },
                                    label = { Text(topic) },
                                    modifier = Modifier.testTag("library_ai_pack_$topic")
                                )
                            }
                        }
                    }

                    audioBatchProgress.errorMessage?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    audioBatchProgress.completedMessage?.let { ok ->
                        Text(ok, style = MaterialTheme.typography.bodySmall, color = EmeraldOnline)
                    }
                }
            }
        }

        // Sync Controls & Progress
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Unduh Teks Alkitab (${translation.uppercase()}) ke SQLite",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Otomatis melewati pasal yang sudah diunduh dan dapat dilanjutkan bila koneksi terputus.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (syncProgress.isRunning) {
                        Text(
                            text = "Mengunduh ${syncProgress.currentBookName} ${syncProgress.currentChapter} (${syncProgress.completedChapters}/${syncProgress.totalChapters})...",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        LinearProgressIndicator(
                            progress = { syncProgress.progressFraction },
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.secondary
                        )
                        OutlinedButton(
                            onClick = onPauseSync,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("library_pause_sync_button")
                        ) {
                            Icon(Icons.Default.Pause, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Jeda Sinkronisasi")
                        }
                    } else {
                        if (activeCheckpoint != null) {
                            Button(
                                onClick = onResumeSync,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("library_resume_checkpoint_button")
                            ) {
                                Icon(Icons.Default.CloudDownload, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Lanjutkan ${activeCheckpoint.scopeLabel} (${activeCheckpoint.completedChapters}/${activeCheckpoint.totalChapters})")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showBookDownloadPicker = true },
                                enabled = isOnline,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("library_download_book_button")
                            ) {
                                Text("Unduh 1 Kitab", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onDownloadTestament(Testament.NEW) },
                                enabled = isOnline,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("library_download_nt_button")
                            ) {
                                Text("Perj. Baru", maxLines = 1)
                            }
                        }
                        Button(
                            onClick = onDownloadFullBible,
                            enabled = isOnline,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("library_download_full_bible_button")
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Sinkronkan Seluruh Alkitab (1.189 Pasal)")
                        }
                    }

                    syncProgress.errorMessage?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    syncProgress.completedMessage?.let { done ->
                        Text(done, style = MaterialTheme.typography.bodySmall, color = EmeraldOnline)
                    }
                }
            }
        }

        // Offline Full-Text Search Bar
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        onSearchOffline(it)
                    },
                    placeholder = { Text("Cari ayat secara offline di SQLite lokal...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("library_offline_search_input")
                )

                if (searchQuery.length >= 2 && offlineSearchResults.isNotEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Hasil Pencarian Offline (${offlineSearchResults.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            offlineSearchResults.take(6).forEach { verse ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onOpenSyncedChapter(BibleCatalog.findByAbbr(verse.bookAbbr), verse.chapter)
                                        }
                                        .padding(vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "${verse.bookName} ${verse.chapter}:${verse.verseNumber}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = verse.content,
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

        // Tab Switcher
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = { Text("Audio Offline (${generatedAudioList.size})") },
                    modifier = Modifier.testTag("library_tab_audio")
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    label = { Text("Teks SQLite (${syncedChapters.size})") },
                    modifier = Modifier.testTag("library_tab_text")
                )
            }
        }

        if (selectedTab == 0) {
            if (generatedAudioList.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            text = "Belum ada audio pasal tersimpan offline. Buat narasi pertama Anda di tab Studio AI.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                items(generatedAudioList, key = { it.id }) { audio ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${audio.bookName} Pasal ${audio.chapter}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${audio.narratorName} • ${audio.narrationStyle}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Tersedia Offline • ${GendevBibleViewModel.formatDuration(audio.durationMs)} • ${GendevBibleViewModel.formatFileSize(audio.fileSizeBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldOnline
                                )
                            }
                            IconButton(
                                onClick = { onPlayAudio(audio) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Putar audio", tint = MaterialTheme.colorScheme.secondary)
                            }
                            IconButton(
                                onClick = { audioToDelete = audio },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Hapus audio", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        } else {
            if (syncedChapters.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            text = "Belum ada teks pasal di SQLite lokal. Buka tab Alkitab atau tekan tombol Sinkronkan di atas.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                items(syncedChapters, key = { it.id }) { chapter ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${chapter.bookName} Pasal ${chapter.chapter} (${chapter.translation.uppercase()})",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "${chapter.verseCount} ayat • ${chapter.sourceName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = {
                                    onOpenSyncedChapter(BibleCatalog.findByAbbr(chapter.bookAbbr), chapter.chapter)
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.MenuBook, contentDescription = "Baca pasal", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(
                                onClick = { chapterToDelete = chapter },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Hapus pasal offline", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}
