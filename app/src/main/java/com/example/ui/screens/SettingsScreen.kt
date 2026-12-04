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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.LocalTtsDiagnostics
import com.example.data.local.UserSettings
import com.example.domain.AiOperationMode
import com.example.domain.AppThemeMode
import com.example.domain.BibleCatalog
import com.example.domain.CinematicMood
import com.example.domain.NarratorProfile
import com.example.ui.theme.EmeraldOnline
import com.example.viewmodel.GendevBibleViewModel

@Composable
fun SettingsScreen(
    settings: UserSettings,
    totalAudioBytes: Long,
    syncedChapterCount: Int,
    localDiagnostics: LocalTtsDiagnostics?,
    onBack: () -> Unit,
    onUpdateTranslation: (String) -> Unit,
    onUpdateGraphQlUrl: (String) -> Unit,
    onUpdateAiMode: (AiOperationMode) -> Unit,
    onUpdateNarrator: (NarratorProfile) -> Unit,
    onUpdateMood: (CinematicMood) -> Unit,
    onUpdateMusicMuted: (Boolean) -> Unit,
    onUpdateAutoDucking: (Boolean) -> Unit,
    onUpdateTheme: (AppThemeMode) -> Unit,
    onUpdateFontSize: (Float) -> Unit,
    onClearMusicCache: () -> Unit,
    onClearTextCache: () -> Unit,
    onRefreshDiagnostics: () -> Unit
) {
    var graphQlUrlInput by remember(settings.alkitabGraphQlUrl) {
        mutableStateOf(settings.alkitabGraphQlUrl)
    }
    var showClearTextConfirm by remember { mutableStateOf(false) }

    if (showClearTextConfirm) {
        AlertDialog(
            onDismissRequest = { showClearTextConfirm = false },
            title = { Text("Hapus Seluruh Cache Teks Alkitab?") },
            text = { Text("Semua $syncedChapterCount pasal tersinkronisasi akan dihapus dari SQLite lokal. File audio offline Anda tetap aman.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearTextCache()
                        showClearTextConfirm = false
                    }
                ) {
                    Text("Hapus", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearTextConfirm = false }) { Text("Batal") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 60.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Header
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("settings_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                }
                Column {
                    Text("Pengaturan & Tentang", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "Keamanan AI, Sumber Alkitab, Audio & Tema",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 1. Security & Firebase AI Logic Backend Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, EmeraldOnline.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = EmeraldOnline)
                        Text("Keamanan Google AI & Backend", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Aplikasi ini menggunakan Firebase AI Logic + Firebase App Check. Tidak ada Google AI API key yang ditanam di kode sumber, repositori GitHub, ataupun APK.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AiOperationMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.aiMode == mode,
                                onClick = { onUpdateAiMode(mode) },
                                label = { Text(mode.title) },
                                modifier = Modifier.testTag("settings_ai_mode_${mode.id}")
                            )
                        }
                    }
                }
            }
        }

        // 2. Bible Source & sonnylazuardi/alkitab-api Configuration
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Sumber Alkitab & Terjemahan", style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(BibleCatalog.translations) { tr ->
                            FilterChip(
                                selected = settings.translation == tr.code,
                                onClick = { onUpdateTranslation(tr.code) },
                                label = { Text("${tr.shortLabel} — ${tr.name.substringBefore(" (")}") },
                                modifier = Modifier.testTag("settings_translation_${tr.code}")
                            )
                        }
                    }
                    OutlinedTextField(
                        value = graphQlUrlInput,
                        onValueChange = { graphQlUrlInput = it },
                        label = { Text("URL GraphQL alkitab-api (Opsional / Self-Hosted)") },
                        placeholder = { Text("https://domain-anda.vercel.app/graphql") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_graphql_url_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onUpdateGraphQlUrl(graphQlUrlInput) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("settings_save_graphql_url")
                        ) {
                            Text("Simpan Endpoint")
                        }
                        if (settings.alkitabGraphQlUrl.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    graphQlUrlInput = ""
                                    onUpdateGraphQlUrl("")
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Gunakan Default SABDA")
                            }
                        }
                    }
                }
            }
        }

        // 3. Narrator & Background Music Preferences
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Narator & Musik Latar Default", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NarratorProfile.entries.forEach { narrator ->
                            FilterChip(
                                selected = settings.narrator == narrator,
                                onClick = { onUpdateNarrator(narrator) },
                                label = { Text(if (narrator.isMale) "Pria (Daniel)" else "Wanita (Ruth)") },
                                modifier = Modifier.testTag("settings_narrator_${narrator.id}")
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CinematicMood.entries) { mood ->
                            FilterChip(
                                selected = settings.selectedMood == mood,
                                onClick = { onUpdateMood(mood) },
                                label = { Text(mood.title) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Audio Ducking Otomatis", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = settings.autoDucking, onCheckedChange = onUpdateAutoDucking)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Matikan Musik Latar Sepenuhnya", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = settings.musicMuted, onCheckedChange = onUpdateMusicMuted)
                    }
                }
            }
        }

        // 4. Theme & Typography
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Tema & Tipografi Bacaan", style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AppThemeMode.entries) { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onUpdateTheme(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("settings_theme_${mode.id}")
                            )
                        }
                    }
                    Text("Ukuran Huruf Ayat: ${settings.readerFontSizeSp.toInt()} sp", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = settings.readerFontSizeSp,
                        onValueChange = onUpdateFontSize,
                        valueRange = 14f..26f
                    )
                }
            }
        }

        // 5. Storage & Local TTS Diagnostics
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Penyimpanan & Diagnostik Offline", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Teks tersinkron: $syncedChapterCount pasal • Audio tersimpan: ${GendevBibleViewModel.formatFileSize(totalAudioBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (localDiagnostics != null) {
                        Text(
                            text = localDiagnostics.statusSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onClearMusicCache,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Reset Skor Musik")
                        }
                        OutlinedButton(
                            onClick = onRefreshDiagnostics,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Cek TTS Lokal")
                        }
                    }
                    OutlinedButton(
                        onClick = { showClearTextConfirm = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_clear_text_cache")
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(6.dp))
                        Text("Bersihkan Cache Teks SQLite", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // 6. Attribution, Bible Licensing & About App
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text("Sumber Alkitab, Lisensi & Tentang Aplikasi", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Gendev Audio Bible — Cinematic Edition v1.0.0",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = "• Spesifikasi & Skema API: sonnylazuardi/alkitab-api (Lisensi Kode: MIT).\n" +
                            "• Sumber Data Teks: Alkitab Mobile SABDA (alkitab.mobi — Yayasan Lembaga SABDA / YLSA).\n" +
                            "• Hak Cipta Teks Terjemahan Baru (TB): © Lembaga Alkitab Indonesia (LAI) 1974. Lisensi open-source kode aplikasi TIDAK memberikan hak redistribusi massal teks Alkitab berhak cipta; teks disinkronkan langsung untuk pembacaan pribadi.\n" +
                            "• Musik Latar: Dihasilkan secara prosedural lokal (100% orisinal & bebas royalti).\n" +
                            "• Implementasi Teknis: Native Android (Kotlin, Jetpack Compose M3, Room SQLite, Media3 ExoPlayer MediaSessionService, Firebase AI Logic).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = EmeraldOnline,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Privasi Terjaga • Tidak mengirim data pribadi tanpa persetujuan.",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldOnline
                        )
                    }
                }
            }
        }
    }
}
