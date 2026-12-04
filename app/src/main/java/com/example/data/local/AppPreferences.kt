package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.AiOperationMode
import com.example.domain.AppThemeMode
import com.example.domain.CinematicMood
import com.example.domain.NarrationStyle
import com.example.domain.NarratorProfile
import com.example.domain.RepeatMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "gendev_bible_prefs")

data class UserSettings(
    val translation: String = "tb",
    val alkitabGraphQlUrl: String = "",
    val narrator: NarratorProfile = NarratorProfile.MALE_DANIEL,
    val narrationStyle: NarrationStyle = NarrationStyle.CINEMATIC,
    val narratorVolume: Float = 1.0f,
    val musicVolume: Float = 0.42f,
    val musicMuted: Boolean = false,
    val autoDucking: Boolean = true,
    val selectedMood: CinematicMood = CinematicMood.WORSHIP,
    val playbackSpeed: Float = 1.0f,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val autoAdvanceChapter: Boolean = true,
    val aiMode: AiOperationMode = AiOperationMode.GOOGLE_AI,
    val themeMode: AppThemeMode = AppThemeMode.DARK_CINEMATIC,
    val lastBookAbbr: String = "Mzm",
    val lastChapter: Int = 23,
    val lastVerse: Int = 1,
    val lastPositionMs: Long = 0L,
    val readerFontSizeSp: Float = 18f,
    val interVersePauseMs: Long = 850L,
    val smartOfflinePrefetch: Boolean = true
)

class AppPreferences(private val context: Context) {

    private object Keys {
        val TRANSLATION = stringPreferencesKey("translation")
        val ALKITAB_GRAPHQL_URL = stringPreferencesKey("alkitab_graphql_url")
        val NARRATOR_ID = stringPreferencesKey("narrator_id")
        val NARRATION_STYLE = stringPreferencesKey("narration_style")
        val NARRATOR_VOLUME = floatPreferencesKey("narrator_volume")
        val MUSIC_VOLUME = floatPreferencesKey("music_volume")
        val MUSIC_MUTED = booleanPreferencesKey("music_muted")
        val AUTO_DUCKING = booleanPreferencesKey("auto_ducking")
        val SELECTED_MOOD = stringPreferencesKey("selected_mood")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val REPEAT_MODE = stringPreferencesKey("repeat_mode")
        val AUTO_ADVANCE = booleanPreferencesKey("auto_advance")
        val AI_MODE = stringPreferencesKey("ai_mode")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LAST_BOOK_ABBR = stringPreferencesKey("last_book_abbr")
        val LAST_CHAPTER = intPreferencesKey("last_chapter")
        val LAST_VERSE = intPreferencesKey("last_verse")
        val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
        val READER_FONT_SIZE = floatPreferencesKey("reader_font_size")
        val INTER_VERSE_PAUSE_MS = longPreferencesKey("inter_verse_pause_ms")
        val SMART_OFFLINE_PREFETCH = booleanPreferencesKey("smart_offline_prefetch")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            translation = prefs[Keys.TRANSLATION] ?: "tb",
            alkitabGraphQlUrl = prefs[Keys.ALKITAB_GRAPHQL_URL] ?: "",
            narrator = NarratorProfile.fromId(prefs[Keys.NARRATOR_ID]),
            narrationStyle = NarrationStyle.fromId(prefs[Keys.NARRATION_STYLE]),
            narratorVolume = prefs[Keys.NARRATOR_VOLUME] ?: 1.0f,
            musicVolume = prefs[Keys.MUSIC_VOLUME] ?: 0.42f,
            musicMuted = prefs[Keys.MUSIC_MUTED] ?: false,
            autoDucking = prefs[Keys.AUTO_DUCKING] ?: true,
            selectedMood = CinematicMood.fromId(prefs[Keys.SELECTED_MOOD]),
            playbackSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f,
            repeatMode = RepeatMode.fromId(prefs[Keys.REPEAT_MODE]),
            autoAdvanceChapter = prefs[Keys.AUTO_ADVANCE] ?: true,
            aiMode = AiOperationMode.fromId(prefs[Keys.AI_MODE]),
            themeMode = AppThemeMode.fromId(prefs[Keys.THEME_MODE]),
            lastBookAbbr = prefs[Keys.LAST_BOOK_ABBR] ?: "Mzm",
            lastChapter = prefs[Keys.LAST_CHAPTER] ?: 23,
            lastVerse = prefs[Keys.LAST_VERSE] ?: 1,
            lastPositionMs = prefs[Keys.LAST_POSITION_MS] ?: 0L,
            readerFontSizeSp = prefs[Keys.READER_FONT_SIZE] ?: 18f,
            interVersePauseMs = prefs[Keys.INTER_VERSE_PAUSE_MS] ?: 850L,
            smartOfflinePrefetch = prefs[Keys.SMART_OFFLINE_PREFETCH] ?: true
        )
    }

    suspend fun updateTranslation(code: String) {
        context.dataStore.edit { it[Keys.TRANSLATION] = code }
    }

    suspend fun updateAlkitabGraphQlUrl(url: String) {
        context.dataStore.edit { it[Keys.ALKITAB_GRAPHQL_URL] = url.trim() }
    }

    suspend fun updateNarrator(profile: NarratorProfile) {
        context.dataStore.edit { it[Keys.NARRATOR_ID] = profile.id }
    }

    suspend fun updateNarrationStyle(style: NarrationStyle) {
        context.dataStore.edit {
            it[Keys.NARRATION_STYLE] = style.id
            it[Keys.INTER_VERSE_PAUSE_MS] = style.defaultPauseMs
        }
    }

    suspend fun updateNarratorVolume(volume: Float) {
        context.dataStore.edit { it[Keys.NARRATOR_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun updateMusicVolume(volume: Float) {
        context.dataStore.edit { it[Keys.MUSIC_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun updateMusicMuted(muted: Boolean) {
        context.dataStore.edit { it[Keys.MUSIC_MUTED] = muted }
    }

    suspend fun updateAutoDucking(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_DUCKING] = enabled }
    }

    suspend fun updateSelectedMood(mood: CinematicMood) {
        context.dataStore.edit { it[Keys.SELECTED_MOOD] = mood.id }
    }

    suspend fun updatePlaybackSpeed(speed: Float) {
        context.dataStore.edit { it[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.6f, 1.8f) }
    }

    suspend fun updateRepeatMode(mode: RepeatMode) {
        context.dataStore.edit { it[Keys.REPEAT_MODE] = mode.id }
    }

    suspend fun updateAutoAdvance(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_ADVANCE] = enabled }
    }

    suspend fun updateAiMode(mode: AiOperationMode) {
        context.dataStore.edit { it[Keys.AI_MODE] = mode.id }
    }

    suspend fun updateThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.id }
    }

    suspend fun updateReaderFontSize(sizeSp: Float) {
        context.dataStore.edit { it[Keys.READER_FONT_SIZE] = sizeSp.coerceIn(14f, 26f) }
    }

    suspend fun updateInterVersePause(pauseMs: Long) {
        context.dataStore.edit { it[Keys.INTER_VERSE_PAUSE_MS] = pauseMs.coerceIn(250L, 2500L) }
    }

    suspend fun updateSmartOfflinePrefetch(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SMART_OFFLINE_PREFETCH] = enabled }
    }

    suspend fun saveLastPosition(bookAbbr: String, chapter: Int, verse: Int, positionMs: Long) {
        context.dataStore.edit {
            it[Keys.LAST_BOOK_ABBR] = bookAbbr
            it[Keys.LAST_CHAPTER] = chapter
            it[Keys.LAST_VERSE] = verse
            it[Keys.LAST_POSITION_MS] = positionMs
        }
    }

    suspend fun saveChapterMood(bookAbbr: String, chapter: Int, mood: CinematicMood) {
        val key = stringPreferencesKey("chapter_mood_${bookAbbr}_$chapter")
        context.dataStore.edit { it[key] = mood.id }
    }

    fun observeChapterMood(bookAbbr: String, chapter: Int, fallback: CinematicMood): Flow<CinematicMood> {
        val key = stringPreferencesKey("chapter_mood_${bookAbbr}_$chapter")
        return context.dataStore.data.map { prefs ->
            prefs[key]?.let { CinematicMood.fromId(it) } ?: fallback
        }
    }
}
