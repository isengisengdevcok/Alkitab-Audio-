package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TextDecrease
import androidx.compose.material.icons.filled.TextIncrease
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AudioPlayerState
import com.example.data.local.BibleVerseEntity
import com.example.data.local.GeneratedAudioEntity
import com.example.data.local.UserSettings
import com.example.domain.BibleBook
import com.example.domain.BibleCatalog
import com.example.ui.components.BookChapterPickerSheet
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.LoraScriptureFamily
import com.example.viewmodel.ChapterLoadState
import com.example.viewmodel.GendevBibleViewModel

@Composable
fun BibleReaderScreen(
    settings: UserSettings,
    selectedBook: BibleBook,
    selectedChapter: Int,
    chapterLoadState: ChapterLoadState,
    verses: List<BibleVerseEntity>,
    chapterAudio: GeneratedAudioEntity?,
    playerState: AudioPlayerState,
    onSelectChapter: (BibleBook, Int) -> Unit,
    onRefreshChapter: () -> Unit,
    onDownloadBook: () -> Unit,
    onListenChapter: (Int) -> Unit,
    onOpenStudioForChapter: () -> Unit,
    onAskAssistantAboutVerse: (BibleVerseEntity) -> Unit,
    onUpdateFontSize: (Float) -> Unit
) {
    var showBookPicker by remember { mutableStateOf(false) }

    if (showBookPicker) {
        BookChapterPickerSheet(
            currentBook = selectedBook,
            currentChapter = selectedChapter,
            onDismiss = { showBookPicker = false },
            onSelect = { book, chapter -> onSelectChapter(book, chapter) }
        )
    }

    val translationInfo = remember(settings.translation) {
        BibleCatalog.getTranslation(settings.translation)
    }

    val isCurrentChapterPlaying = playerState.isLoaded &&
        playerState.bookAbbr == selectedBook.abbr &&
        playerState.chapter == selectedChapter

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("bible_reader_screen")
    ) {
        // Reader Top Toolbar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = { showBookPicker = true },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.testTag("reader_book_picker_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "${selectedBook.name} $selectedChapter",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = translationInfo.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Icon(
                                imageVector = Icons.Default.ExpandMore,
                                contentDescription = "Pilih kitab dan pasal",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onUpdateFontSize(settings.readerFontSizeSp - 2f) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("reader_font_decrease")
                        ) {
                            Icon(Icons.Default.TextDecrease, contentDescription = "Perkecil huruf")
                        }
                        IconButton(
                            onClick = { onUpdateFontSize(settings.readerFontSizeSp + 2f) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("reader_font_increase")
                        ) {
                            Icon(Icons.Default.TextIncrease, contentDescription = "Perbesar huruf")
                        }
                        IconButton(
                            onClick = onDownloadBook,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("reader_download_book_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = "Unduh satu kitab ke SQLite lokal",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }

                // Audio status & action bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { onListenChapter(1) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("reader_listen_button")
                    ) {
                        Icon(
                            imageVector = if (chapterAudio != null) Icons.Default.PlayArrow else Icons.Default.Headphones,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (chapterAudio != null) "Putar Audio Offline" else "Dengarkan Pasal",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenStudioForChapter,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("reader_download_audio_button")
                    ) {
                        Icon(
                            imageVector = if (chapterAudio != null) Icons.Default.DownloadDone else Icons.Default.Download,
                            contentDescription = null,
                            tint = if (chapterAudio != null) EmeraldOnline else MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (chapterAudio != null) "Tersimpan" else "Studio Audio")
                    }
                }
            }
        }

        // Body Content
        when {
            chapterLoadState is ChapterLoadState.Loading && verses.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
                        Text(
                            text = "Menyiapkan ${selectedBook.name} $selectedChapter dari penyimpanan offline...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            chapterLoadState is ChapterLoadState.Error && verses.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Pasal Belum Tersedia Offline",
                                style = MaterialTheme.typography.headlineSmall
                            )
                            Text(
                                text = chapterLoadState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onRefreshChapter,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("reader_retry_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Coba Muat Ulang")
                            }
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 16.dp,
                        bottom = 140.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Chapter status pills
                    item {
                        Row(
                            modifier = Modifier
                                .widthIn(max = 760.dp)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPillBadge(
                                label = "Teks Offline SQLite",
                                icon = Icons.Default.CloudDone,
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                contentColor = EmeraldOnline
                            )
                            if (chapterAudio != null) {
                                StatusPillBadge(
                                    label = "Audio ${GendevBibleViewModel.formatFileSize(chapterAudio.fileSizeBytes)}",
                                    icon = Icons.Default.DownloadDone,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }

                    // Verses & Perikop Titles
                    items(verses, key = { it.id }) { verse ->
                        if (verse.type == "title") {
                            Text(
                                text = verse.content,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier
                                    .widthIn(max = 760.dp)
                                    .fillMaxWidth()
                                    .padding(top = 10.dp, bottom = 2.dp)
                            )
                        } else {
                            val isActiveVerse = isCurrentChapterPlaying &&
                                playerState.activeVerseNumber == verse.verseNumber
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isActiveVerse) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                } else {
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.01f)
                                },
                                border = if (isActiveVerse) {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
                                } else null,
                                modifier = Modifier
                                    .widthIn(max = 760.dp)
                                    .fillMaxWidth()
                                    .clickable { onListenChapter(verse.verseNumber) }
                                    .testTag("verse_row_${verse.verseNumber}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text(
                                        text = buildAnnotatedString {
                                            withStyle(
                                                SpanStyle(
                                                    color = MaterialTheme.colorScheme.secondary,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = (settings.readerFontSizeSp * 0.8f).sp
                                                )
                                            ) {
                                                append("${verse.verseNumber}  ")
                                            }
                                            withStyle(
                                                SpanStyle(
                                                    color = MaterialTheme.colorScheme.onBackground,
                                                    fontFamily = LoraScriptureFamily,
                                                    fontSize = settings.readerFontSizeSp.sp
                                                )
                                            ) {
                                                append(verse.content)
                                            }
                                        },
                                        lineHeight = (settings.readerFontSizeSp * 1.62f).sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { onAskAssistantAboutVerse(verse) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("verse_ask_ai_${verse.verseNumber}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = "Tanya konteks ayat ${verse.verseNumber} ke AI",
                                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Prev / Next Chapter Controls
                    item {
                        Spacer(Modifier.height(8.dp))
                        val prev = BibleCatalog.previousChapter(selectedBook.abbr, selectedChapter)
                        val next = BibleCatalog.nextChapter(selectedBook.abbr, selectedChapter)
                        Row(
                            modifier = Modifier
                                .widthIn(max = 760.dp)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = { prev?.let { onSelectChapter(it.first, it.second) } },
                                enabled = prev != null,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("reader_prev_chapter")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(prev?.let { "${it.first.abbr} ${it.second}" } ?: "Awal")
                            }
                            Button(
                                onClick = { next?.let { onSelectChapter(it.first, it.second) } },
                                enabled = next != null,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("reader_next_chapter")
                            ) {
                                Text(next?.let { "${it.first.abbr} ${it.second}" } ?: "Akhir")
                                Spacer(Modifier.width(6.dp))
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                            }
                        }
                    }

                    // Source Attribution Footer
                    item {
                        Card(
                            modifier = Modifier
                                .widthIn(max = 760.dp)
                                .fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Sumber Teks: ${translationInfo.name}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = translationInfo.attribution,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
