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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.AudioPlayerState
import com.example.data.local.GeneratedAudioEntity
import com.example.data.local.SyncCheckpointEntity
import com.example.data.local.UserSettings
import com.example.data.repository.SyncProgressState
import com.example.domain.BibleBook
import com.example.domain.BibleCatalog
import com.example.ui.components.CinematicSectionHeader
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.EmeraldOnline
import com.example.viewmodel.GendevBibleViewModel
import java.util.Calendar

private data class FeaturedPassage(
    val bookAbbr: String,
    val chapter: Int,
    val title: String,
    val moodTag: String
)

@Composable
fun HomeScreen(
    settings: UserSettings,
    isOnline: Boolean,
    playerState: AudioPlayerState,
    syncedChapterCount: Int,
    generatedAudioList: List<GeneratedAudioEntity>,
    syncProgress: SyncProgressState,
    activeCheckpoint: SyncCheckpointEntity?,
    onOpenReader: (BibleBook, Int) -> Unit,
    onResumeListening: () -> Unit,
    onOpenPlayer: () -> Unit,
    onOpenStudio: () -> Unit,
    onOpenAssistant: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenSettings: () -> Unit,
    onPlayAudio: (GeneratedAudioEntity) -> Unit,
    onResumeSync: () -> Unit
) {
    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when (hour) {
            in 4..10 -> "Selamat Pagi"
            in 11..14 -> "Selamat Siang"
            in 15..18 -> "Selamat Sore"
            else -> "Selamat Malam"
        }
    }

    val lastBook = remember(settings.lastBookAbbr) {
        BibleCatalog.findByAbbr(settings.lastBookAbbr)
    }

    val featuredPassages = remember {
        listOf(
            FeaturedPassage("Kej", 1, "Penciptaan Langit & Bumi", "Creation"),
            FeaturedPassage("Mzm", 23, "TUHAN, Gembalaku yang Baik", "Worship"),
            FeaturedPassage("Ams", 3, "Nasihat Hikmat & Percaya", "Peace"),
            FeaturedPassage("Yes", 40, "Kekuatan Bagi yang Lelah", "Miracle"),
            FeaturedPassage("Yoh", 3, "Kasih Allah Bagi Dunia", "Worship"),
            FeaturedPassage("Rm", 8, "Lebih dari Pemenang", "Victory"),
            FeaturedPassage("Why", 21, "Langit & Bumi yang Baru", "Victory")
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentPadding = PaddingValues(bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // 1. Full-bleed Atmospheric Cinematic Hero
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(270.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_cinematic_1796354689790),
                    contentDescription = "Latar sinematik Gendev Audio Bible",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.35f),
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.65f),
                                    MaterialTheme.colorScheme.background
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPillBadge(
                            label = if (isOnline) "Online • ${settings.translation.uppercase()}" else "Offline • SQLite Lokal",
                            icon = if (isOnline) Icons.Default.CloudDone else Icons.Default.CloudOff,
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                            contentColor = if (isOnline) EmeraldOnline else MaterialTheme.colorScheme.secondary
                        )

                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
                        ) {
                            IconButton(
                                onClick = onOpenSettings,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("home_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "Pengaturan Aplikasi",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = greeting.uppercase(),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "Gendev Audio Bible",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Cinematic Edition • Narasi Indonesia, Musik Film & Studi Alkitab AI",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 2. Active / Resumable Sync Banner if present
        if (syncProgress.isRunning || activeCheckpoint != null) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (syncProgress.isRunning) {
                            Text(
                                text = "Sinkronisasi Alkitab: ${syncProgress.currentBookName} ${syncProgress.currentChapter}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            LinearProgressIndicator(
                                progress = { syncProgress.progressFraction },
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = "${syncProgress.completedChapters} / ${syncProgress.totalChapters} pasal (dilewati: ${syncProgress.skippedAlreadyDownloaded})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (activeCheckpoint != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Unduhan Alkitab Dijeda",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "${activeCheckpoint.scopeLabel}: ${activeCheckpoint.completedChapters}/${activeCheckpoint.totalChapters} pasal",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = onResumeSync,
                                    modifier = Modifier.testTag("home_resume_sync_button")
                                ) {
                                    Text("Lanjutkan")
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Continue Listening Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPillBadge(
                            label = if (playerState.isPlaying) "Sedang Diputar" else "Lanjutkan Mendengarkan",
                            icon = Icons.Default.Headphones,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = settings.translation.uppercase(),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Text(
                        text = if (playerState.isLoaded) {
                            "${playerState.bookName} Pasal ${playerState.chapter}"
                        } else {
                            "${lastBook.name} Pasal ${settings.lastChapter}"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Text(
                        text = if (playerState.isLoaded) {
                            "Ayat ${playerState.activeVerseNumber} • ${playerState.narratorName} • Musik ${playerState.mood.title}"
                        } else {
                            "Terakhir di Ayat ${settings.lastVerse} • ${settings.narrator.displayName} • Musik ${settings.selectedMood.title}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onResumeListening,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("home_continue_listen_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Putar Sinematik", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = onOpenPlayer,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("home_open_player_button")
                        ) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Pemutar")
                        }
                    }
                }
            }
        }

        // 4. Quick Access Hub (2x2 Grid)
        item {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CinematicSectionHeader(
                    title = "Akses Cepat",
                    subtitle = "$syncedChapterCount pasal tersinkronisasi • ${generatedAudioList.size} audio offline"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    QuickFeatureTile(
                        title = "Baca Alkitab",
                        subtitle = "66 Kitab • ${settings.translation.uppercase()}",
                        icon = Icons.Default.MenuBook,
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = { onOpenReader(lastBook, settings.lastChapter) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_tile_reader")
                    )
                    QuickFeatureTile(
                        title = "AI Audio Studio",
                        subtitle = "Narasi & Musik Film",
                        icon = Icons.Default.Mic,
                        tint = MaterialTheme.colorScheme.secondary,
                        onClick = onOpenStudio,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_tile_studio")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    QuickFeatureTile(
                        title = "AI Bible Assistant",
                        subtitle = "Konteks & Studi Ayat",
                        icon = Icons.Default.AutoAwesome,
                        tint = MaterialTheme.colorScheme.tertiary,
                        onClick = onOpenAssistant,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_tile_assistant")
                    )
                    QuickFeatureTile(
                        title = "Pustaka Offline",
                        subtitle = "${generatedAudioList.size} Audio Tersimpan",
                        icon = Icons.Default.DownloadForOffline,
                        tint = EmeraldOnline,
                        onClick = onOpenLibrary,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_tile_library")
                    )
                }
            }
        }

        // 5. Featured Books & Chapters
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CinematicSectionHeader(
                    title = "Kitab & Pasal Pilihan",
                    subtitle = "Ketuk untuk membaca atau langsung membuat narasi sinematik",
                    actionLabel = "Semua Kitab",
                    onActionClick = { onOpenReader(lastBook, settings.lastChapter) },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(featuredPassages) { item ->
                        val book = BibleCatalog.findByAbbr(item.bookAbbr)
                        Card(
                            onClick = { onOpenReader(book, item.chapter) },
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .width(196.dp)
                                .testTag("featured_${item.bookAbbr}_${item.chapter}")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = item.moodTag.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = "${book.name} ${item.chapter}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. Downloaded Offline Audio Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CinematicSectionHeader(
                    title = "Audio Siap Offline",
                    subtitle = "Putar kapan saja tanpa internet & saat layar terkunci",
                    actionLabel = "Kelola",
                    onActionClick = onOpenLibrary,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                if (generatedAudioList.isEmpty()) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        ),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Belum ada audio pasal tersimpan",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Buka AI Audio Studio atau tekan tombol Putar Sinematik untuk menghasilkan narasi pasal pertama Anda ke perangkat.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = onOpenStudio,
                                modifier = Modifier.testTag("home_empty_open_studio")
                            ) {
                                Text("Buka AI Audio Studio")
                            }
                        }
                    }
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(generatedAudioList.take(8), key = { it.id }) { audio ->
                            Card(
                                onClick = { onPlayAudio(audio) },
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                                modifier = Modifier.width(210.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${audio.bookName} ${audio.chapter}",
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = "Putar",
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    Text(
                                        text = "${audio.narratorName} • ${GendevBibleViewModel.formatDuration(audio.durationMs)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Offline • ${GendevBibleViewModel.formatFileSize(audio.fileSizeBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldOnline
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickFeatureTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
