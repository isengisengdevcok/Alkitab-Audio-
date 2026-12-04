package com.example.audio

import com.example.domain.CinematicMood
import com.example.domain.NarrationStyle
import com.example.domain.NarratorProfile

/**
 * Prepares Indonesian Scripture strings strictly for speech synthesis (never altering
 * stored SQLite or displayed UI text) so local Indonesian Android TTS pronounces
 * divine titles, quotations, and dramatic breathing pauses cleanly and professionally.
 */
object IndonesianPronunciationHelper {

    private val ALL_CAPS_ALLAH = Regex("\\bALLAH\\b")
    private val ALL_CAPS_TUHAN = Regex("\\bTUHAN\\b")
    private val ALL_CAPS_YAHWEH = Regex("\\bYAHWEH\\b")
    private val ALL_CAPS_ELOHIM = Regex("\\bELOHIM\\b")
    private val ALL_CAPS_ADONAI = Regex("\\bADONAI\\b")
    private val ALL_CAPS_HALELUYA = Regex("\\bHALELUYA\\b")
    private val ALL_CAPS_AMIN = Regex("\\bAMIN\\b")
    private val ALL_CAPS_HOSANA = Regex("\\bHOSANA\\b")
    private val ALL_CAPS_SELA = Regex("\\bSELA\\b")
    private val ELLIPSIS_REGEX = Regex("\\.{3,}|…")
    private val REPEATED_COMMA_REGEX = Regex("[,\\s]*,[\\s,]*")
    private val MULTI_SPACE = Regex("\\s{2,}")

    /**
     * Normalizes ALL-CAPS divine titles and typographic punctuation strictly for
     * local audio synthesis so Android TTS never spells letters (`T-U-H-A-N` / `A-L-L-A-H`),
     * speaks "Allah" and "Tuhan" with clear vowel/consonant boundaries, and inserts natural
     * storytelling breathing pauses at colons, dashes, semicolons, and ellipses.
     *
     * Every Scripture word remains 100% verbatim in Indonesian.
     */
    fun prepareSpokenScripture(verbatimText: String): String {
        val trimmed = verbatimText.trim()
        if (trimmed.isEmpty()) return ""

        return trimmed
            // Convert ALL-CAPS sacred titles & liturgical words to natural Title Case
            .replace(ALL_CAPS_ALLAH, "Allah")
            .replace(ALL_CAPS_TUHAN, "Tuhan")
            .replace(ALL_CAPS_YAHWEH, "Yahweh")
            .replace(ALL_CAPS_ELOHIM, "Elohim")
            .replace(ALL_CAPS_ADONAI, "Adonai")
            .replace(ALL_CAPS_HALELUYA, "Haleluya")
            .replace(ALL_CAPS_AMIN, "Amin")
            .replace(ALL_CAPS_HOSANA, "Hosana")
            .replace(ALL_CAPS_SELA, "Sela")
            // Clean typographic quotes so TTS flows smoothly into direct speech
            .replace('“', ' ')
            .replace('”', ' ')
            .replace('"', ' ')
            .replace('‘', '\'')
            .replace('’', '\'')
            // Natural dramatic breathing pauses for storytelling cadence
            .replace(ELLIPSIS_REGEX, ", ")
            .replace("—", ", ")
            .replace("–", ", ")
            .replace(" -- ", ", ")
            .replace(": \"", ", ")
            .replace(": ", ", ")
            .replace("; ", ", ")
            // Tidy redundant commas & spaces around punctuation
            .replace(REPEATED_COMMA_REGEX, ", ")
            .replace(" .", ".")
            .replace(" ?", "?")
            .replace(" !", "!")
            .replace(MULTI_SPACE, " ")
            .trim()
    }

    /**
     * Produces structured cinematic storytelling direction cues used by AI director notes
     * and narration metadata.
     */
    fun buildCinematicSpeechStyle(
        narrator: NarratorProfile,
        style: NarrationStyle,
        mood: CinematicMood,
        tempo: Float = 1.0f,
        extraDirectorNote: String? = null
    ): String {
        val personaCue = if (narrator.isMale) {
            "Gunakan suara pria dewasa Indonesia yang hangat, berat berwibawa, tenang, dan berkarisma seperti narator film dokumenter epik kelas bioskop."
        } else {
            "Gunakan suara wanita dewasa Indonesia yang lembut, hangat, merdu, jernih, dan penuh empati mendalam seperti pencerita film kisah rohani."
        }

        val styleCue = when (style) {
            NarrationStyle.CINEMATIC ->
                "Penceritaan bergaya film layar lebar: penuh penjiwaan, dinamika emosi yang hidup, jeda dramatis yang alami di setiap klausa penting, bukan pembacaan datar."
            NarrationStyle.REVERENT ->
                "Pembacaan khidmat dan teduh seperti doa syahdu di ruang kudus; nada penuh takzim, tenang, dan menyentuh batin."
            NarrationStyle.WARM_STORY ->
                "Gaya bertutur kisah yang hangat, mengalir akrab dan hidup saat membawakan narasi perjalanan maupun percakapan."
            NarrationStyle.DRAMATIC ->
                "Intonasi agung dan berkarisma untuk adegan penciptaan, nubuat, dan kemenangan; beri penekanan penuh kuasa namun tetap terkendali dan indah."
            NarrationStyle.GENTLE ->
                "Suara sangat lembut, pelan menenangkan, dan intim untuk perenungan malam dan penghiburan jiwa."
        }

        val moodCue = when (mood) {
            CinematicMood.CREATION -> "Nuansa takjub menyaksikan keagungan penciptaan alam semesta."
            CinematicMood.WORSHIP -> "Nuansa penyembahan yang tulus, syahdu, dan penuh rasa syukur."
            CinematicMood.MIRACLE -> "Nuansa penuh pengharapan, cahaya, dan kehangatan kasih yang memulihkan."
            CinematicMood.PASSION -> "Nuansa haru mendalam, empati, dan pengorbanan yang menyentuh air mata."
            CinematicMood.VICTORY -> "Nuansa keteguhan iman yang agung, tegap, dan penuh kemenangan."
            CinematicMood.PEACE -> "Nuansa damai sejahtera yang hening, teduh, dan menenangkan hati."
            CinematicMood.NONE -> "Fokus penuh pada kejernihan suara pencerita dengan artikulasi sempurna."
        }

        val paceCue = when {
            tempo < 0.88f -> "Tempo lambat dan tenang dengan ruang napas yang leluasa."
            tempo > 1.06f -> "Tempo mengalir sedikit lebih sigap namun tetap jernih tanpa tergesa."
            else -> "Tempo sedang-tenang yang terukur agar setiap kata meresap jelas."
        }

        val extra = extraDirectorNote
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.let { " Catatan sutradara tambahan: $it." }
            .orEmpty()

        return buildString {
            append("Bahasa Indonesia (id-ID) baku yang indah dan jernih. ")
            append(personaCue).append(' ')
            append(styleCue).append(' ')
            append(moodCue).append(' ')
            append(paceCue).append(' ')
            append(
                "ATURAN ARTIKULASI WAJIB: Lafalkan kata 'Allah' dengan ejaan bahasa Indonesia yang sangat jelas, bulat, mantap, dan takzim (berbunyi 'Al-lah' dengan konsonan L ganda yang tegas dan vokal A terbuka khas Indonesia, jangan pernah terdengar seperti pelafalan Inggris atau terpotong). "
            )
            append("Lafalkan 'Tuhan', 'Yesus', 'Roh Kudus', dan nama tokoh Alkitab dengan pelafalan Indonesia yang fasih, bersih dari desis kasar, dan penuh perasaan.")
            append(extra)
        }
    }
}
