package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.local.SyncedChapterEntity
import com.example.data.local.UserSettings
import com.example.domain.BibleBook
import com.example.domain.BibleCatalog
import com.example.domain.Testament
import com.example.ui.components.CinematicSectionHeader
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.LoraScriptureFamily

@Composable
fun OfflineLibraryScreen(
    settings: UserSettings,
    syncedChapters: List<SyncedChapterEntity>,
    searchResults: List<BibleVerseEntity>,
    onSearchOffline: (String) -> Unit,
    onOpenReader: (BibleBook, Int) -> Unit,
    onListenBookInstant: (BibleBook, Int, Int) -> Unit
) {
    var verseSearchQuery by remember { mutableStateOf("") }
    var bookFilterQuery by remember { mutableStateOf("") }
    var selectedTestament by remember { mutableStateOf(Testament.NEW) }

    val centeredModifier = Modifier
        .widthIn(max = 720.dp)
        .fillMaxWidth()

    val filteredBooks = remember(selectedTestament, bookFilterQuery) {
        BibleCatalog.books.filter { book ->
            if (bookFilterQuery.isNotBlank()) {
                book.name.contains(bookFilterQuery, ignoreCase = true) ||
                    book.abbr.contains(bookFilterQuery, ignoreCase = true)
            } else {
                book.testament == selectedTestament
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("offline_library_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(
                modifier = centeredModifier,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "PUSTAKA 66 KITAB FULL OFFLINE",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "Alkitab & Audio Instan",
                    style = MaterialTheme.typography.headlineLarge
                )
                Text(
                    text = "Semua teks 66 kitab, suara TTS lokal id-ID, dan 6 musik pengiring sudah tertanam penuh di APK — langsung baca & dengar tanpa download.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Full Embedded Offline Readiness Summary
        item {
            Card(
                modifier = centeredModifier,
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, EmeraldOnline.copy(alpha = 0.45f))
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
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldOnline
                            )
                            Text(
                                text = "100% Siap Offline di APK",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = settings.translation.uppercase(),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusPillBadge(
                            label = "${syncedChapters.size.coerceAtLeast(BibleCatalog.totalChapters)} Pasal Teks",
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = EmeraldOnline
                        )
                        StatusPillBadge(
                            label = "TTS Lokal",
                            icon = Icons.Default.RecordVoiceOver,
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.secondary
                        )
                        StatusPillBadge(
                            label = "6 Musik APK",
                            icon = Icons.Default.MusicNote,
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Offline Full-Text Verse Search
        item {
            Card(
                modifier = centeredModifier,
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Cari Ayat di Seluruh 66 Kitab Offline",
                        style = MaterialTheme.typography.titleMedium
                    )
                    OutlinedTextField(
                        value = verseSearchQuery,
                        onValueChange = {
                            verseSearchQuery = it
                            onSearchOffline(it)
                        },
                        placeholder = { Text("Ketik kata (mis. gembala, kasih, damai)...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("offline_search_input")
                    )

                    if (verseSearchQuery.trim().length >= 2) {
                        if (searchResults.isEmpty()) {
                            Text(
                                text = "Tidak ada ayat ditemukan untuk \"$verseSearchQuery\".",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                searchResults.take(15).forEach { verse ->
                                    val book = BibleCatalog.findByAbbr(verse.bookAbbr)
                                    Surface(
                                        onClick = { onOpenReader(book, verse.chapter) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = "${verse.bookName} ${verse.chapter}:${verse.verseNumber}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.secondary
                                                )
                                                Text(
                                                    text = verse.content,
                                                    fontFamily = LoraScriptureFamily,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    maxLines = 3,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Button(
                                                onClick = { onListenBookInstant(book, verse.chapter, verse.verseNumber) },
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Icon(Icons.Default.Headphones, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Dengar")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // All 66 Books Browser (Read / Instant Listen)
        item {
            Column(
                modifier = centeredModifier,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CinematicSectionHeader(
                    title = "Daftar 66 Kitab Offline",
                    subtitle = "Ketuk Dengar untuk langsung memutar narasi TTS + musik pengiring"
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Testament.entries.forEach { t ->
                        FilterChip(
                            selected = selectedTestament == t && bookFilterQuery.isBlank(),
                            onClick = {
                                bookFilterQuery = ""
                                selectedTestament = t
                            },
                            label = { Text(t.labelId) },
                            modifier = Modifier.testTag("library_testament_${t.name}")
                        )
                    }
                }
                OutlinedTextField(
                    value = bookFilterQuery,
                    onValueChange = { bookFilterQuery = it },
                    placeholder = { Text("Filter nama kitab (mis. Mazmur, Matius, Wahyu)...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("library_book_filter_input")
                )
            }
        }

        items(filteredBooks, key = { it.abbr }) { book ->
            Card(
                modifier = centeredModifier.testTag("library_book_card_${book.abbr}"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = book.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${book.chapters} Pasal • Musik ${book.defaultMood.title}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = { onOpenReader(book, 1) },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("library_read_${book.abbr}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = "Baca ${book.name}",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Baca")
                    }

                    Button(
                        onClick = { onListenBookInstant(book, 1, 1) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("library_listen_${book.abbr}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Headphones,
                            contentDescription = "Dengar TTS ${book.name}",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Dengar", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
