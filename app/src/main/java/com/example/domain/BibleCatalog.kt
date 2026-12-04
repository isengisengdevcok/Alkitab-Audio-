package com.example.domain

enum class Testament(val labelId: String) {
    OLD("Perjanjian Lama"),
    NEW("Perjanjian Baru")
}

enum class CinematicMood(
    val id: String,
    val title: String,
    val subtitle: String,
    val description: String
) {
    CREATION(
        id = "creation",
        title = "Creation",
        subtitle = "Penciptaan Megah",
        description = "Suasana penciptaan yang megah dengan lapisan string hangat dan resonansi luas."
    ),
    WORSHIP(
        id = "worship",
        title = "Worship",
        subtitle = "Piano & String Lembut",
        description = "Alunan piano hangat dan string lembut untuk penyembahan dan perenungan."
    ),
    MIRACLE(
        id = "miracle",
        title = "Miracle",
        subtitle = "Penuh Harapan",
        description = "Harmoni cerah penuh pengharapan dan keajaiban kasih Tuhan."
    ),
    PASSION(
        id = "passion",
        title = "Passion",
        subtitle = "Emosional & Mendalam",
        description = "Nuansa minor yang syahdu, mendalam, dan menyentuh hati."
    ),
    VICTORY(
        id = "victory",
        title = "Victory",
        subtitle = "Orkestra Kemenangan",
        description = "Nuansa orkestra agung penuh kemenangan dan keteguhan iman."
    ),
    PEACE(
        id = "peace",
        title = "Peace",
        subtitle = "Ambient Doa & Istirahat",
        description = "Ambient tenang dan lembut untuk doa malam, meditasi, dan istirahat."
    ),
    NONE(
        id = "none",
        title = "Tanpa Musik",
        subtitle = "Narasi Murni",
        description = "Mematikan musik latar sepenuhnya, hanya suara narator."
    );

    companion object {
        fun fromId(id: String?): CinematicMood =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: WORSHIP
    }
}

enum class NarratorProfile(
    val id: String,
    val displayName: String,
    val roleLabel: String,
    val description: String,
    val isMale: Boolean,
    val defaultPitch: Float,
    val defaultRate: Float
) {
    MALE_DANIEL(
        id = "male_daniel",
        displayName = "Daniel — Narator Pria (Charon)",
        roleLabel = "Pria Dewasa • Narator Film Berwibawa",
        description = "Suara pria dewasa yang dalam, hangat, penuh perasaan, dan berwibawa seperti pencerita film dokumenter Alkitab (Gemini AI + cadangan offline).",
        isMale = true,
        defaultPitch = 0.86f,
        defaultRate = 0.90f
    ),
    FEMALE_RUTH(
        id = "female_ruth",
        displayName = "Ruth — Narator Wanita (Aoede)",
        roleLabel = "Wanita Dewasa • Lembut & Penuh Penghayatan",
        description = "Suara wanita dewasa yang jernih, merdu, lembut, dan penuh empati mendalam (Gemini AI + cadangan offline).",
        isMale = false,
        defaultPitch = 1.05f,
        defaultRate = 0.92f
    );

    companion object {
        fun fromId(id: String?): NarratorProfile =
            entries.firstOrNull { it.id == id } ?: MALE_DANIEL
    }
}

enum class NarrationStyle(
    val id: String,
    val label: String,
    val rateFactor: Float,
    val pitchOffset: Float,
    val defaultPauseMs: Long,
    val description: String
) {
    CINEMATIC("CINEMATIC", "Sinematik Film", 0.94f, -0.02f, 850L, "Tempo tenang dengan jeda dramatis antarsegmen ayat."),
    REVERENT("REVERENT", "Khidmat & Doa", 0.88f, -0.04f, 1050L, "Intonasi teduh penuh hormat, cocok untuk Mazmur dan doa."),
    WARM_STORY("WARM_STORY", "Kisah Hangat", 0.98f, 0.01f, 700L, "Mengalir alami seperti audiobook kisah Injil dan sejarah."),
    DRAMATIC("DRAMATIC", "Dramatis & Agung", 0.92f, -0.05f, 950L, "Berwibawa untuk nubuat, penciptaan, dan Wahyu."),
    GENTLE("GENTLE", "Lembut & Tenang", 0.86f, 0.02f, 1150L, "Sangat tenang untuk renungan malam dan istirahat.");

    companion object {
        fun fromId(id: String?): NarrationStyle =
            entries.firstOrNull { it.id == id } ?: CINEMATIC
    }
}

enum class AiOperationMode(val id: String, val title: String, val subtitle: String) {
    GOOGLE_AI(
        id = "GOOGLE_AI",
        title = "Mode Google AI",
        subtitle = "Suara film Gemini AI (gemini-3.8-flash-tts) penuh perasaan + cadangan TTS offline otomatis"
    ),
    LOCAL_AI(
        id = "LOCAL_AI",
        title = "Mode AI Lokal (Offline)",
        subtitle = "Sintesis TTS lokal bahasa Indonesia 100% tanpa kuota internet & hemat baterai"
    );

    companion object {
        fun fromId(id: String?): AiOperationMode =
            entries.firstOrNull { it.id == id } ?: GOOGLE_AI
    }
}

enum class AppThemeMode(val id: String, val label: String) {
    DARK_CINEMATIC("DARK_CINEMATIC", "Dark Sinematik (Utama)"),
    MATERIAL_YOU("MATERIAL_YOU", "Material You Dinamis"),
    LIGHT_PARCHMENT("LIGHT_PARCHMENT", "Terang Perkamen");

    companion object {
        fun fromId(id: String?): AppThemeMode =
            entries.firstOrNull { it.id == id } ?: DARK_CINEMATIC
    }
}

enum class RepeatMode(val id: String, val label: String) {
    OFF("OFF", "Tidak Ulang"),
    VERSE("VERSE", "Ulang Ayat"),
    CHAPTER("CHAPTER", "Ulang Pasal");

    companion object {
        fun fromId(id: String?): RepeatMode =
            entries.firstOrNull { it.id == id } ?: OFF
    }
}

data class BibleTranslation(
    val code: String,
    val name: String,
    val shortLabel: String,
    val attribution: String
)

data class BibleBook(
    val index: Int,
    val name: String,
    val abbr: String,
    val chapters: Int,
    val testament: Testament,
    val defaultMood: CinematicMood
)

object BibleCatalog {
    val translations = listOf(
        BibleTranslation(
            code = "tb",
            name = "Terjemahan Baru (TB)",
            shortLabel = "TB",
            attribution = "Teks Alkitab Terjemahan Baru © Lembaga Alkitab Indonesia (LAI) 1974 via Alkitab Mobile SABDA / alkitab-api"
        ),
        BibleTranslation(
            code = "tl",
            name = "Terjemahan Lama (TL)",
            shortLabel = "TL",
            attribution = "Terjemahan Lama via Alkitab Mobile SABDA (YLSA) / alkitab-api"
        ),
        BibleTranslation(
            code = "bis",
            name = "Bahasa Indonesia Sehari-hari (BIS)",
            shortLabel = "BIS",
            attribution = "Alkitab Bahasa Indonesia Sehari-hari © LAI via Alkitab Mobile SABDA / alkitab-api"
        ),
        BibleTranslation(
            code = "fayh",
            name = "Firman Allah Yang Hidup (FAYH)",
            shortLabel = "FAYH",
            attribution = "Firman Allah Yang Hidup via Alkitab Mobile SABDA / alkitab-api"
        )
    )

    val books: List<BibleBook> = listOf(
        // Perjanjian Lama (39 Kitab)
        BibleBook(1, "Kejadian", "Kej", 50, Testament.OLD, CinematicMood.CREATION),
        BibleBook(2, "Keluaran", "Kel", 40, Testament.OLD, CinematicMood.MIRACLE),
        BibleBook(3, "Imamat", "Im", 27, Testament.OLD, CinematicMood.WORSHIP),
        BibleBook(4, "Bilangan", "Bil", 36, Testament.OLD, CinematicMood.CREATION),
        BibleBook(5, "Ulangan", "Ul", 34, Testament.OLD, CinematicMood.VICTORY),
        BibleBook(6, "Yosua", "Yos", 24, Testament.OLD, CinematicMood.VICTORY),
        BibleBook(7, "Hakim-hakim", "Hak", 21, Testament.OLD, CinematicMood.VICTORY),
        BibleBook(8, "Rut", "Rut", 4, Testament.OLD, CinematicMood.PEACE),
        BibleBook(9, "1 Samuel", "1Sam", 31, Testament.OLD, CinematicMood.VICTORY),
        BibleBook(10, "2 Samuel", "2Sam", 24, Testament.OLD, CinematicMood.VICTORY),
        BibleBook(11, "1 Raja-raja", "1Raj", 22, Testament.OLD, CinematicMood.CREATION),
        BibleBook(12, "2 Raja-raja", "2Raj", 25, Testament.OLD, CinematicMood.MIRACLE),
        BibleBook(13, "1 Tawarikh", "1Taw", 29, Testament.OLD, CinematicMood.WORSHIP),
        BibleBook(14, "2 Tawarikh", "2Taw", 36, Testament.OLD, CinematicMood.WORSHIP),
        BibleBook(15, "Ezra", "Ezr", 10, Testament.OLD, CinematicMood.MIRACLE),
        BibleBook(16, "Nehemia", "Neh", 13, Testament.OLD, CinematicMood.VICTORY),
        BibleBook(17, "Ester", "Est", 10, Testament.OLD, CinematicMood.MIRACLE),
        BibleBook(18, "Ayub", "Ayb", 42, Testament.OLD, CinematicMood.PASSION),
        BibleBook(19, "Mazmur", "Mzm", 150, Testament.OLD, CinematicMood.WORSHIP),
        BibleBook(20, "Amsal", "Ams", 31, Testament.OLD, CinematicMood.PEACE),
        BibleBook(21, "Pengkhotbah", "Pkh", 12, Testament.OLD, CinematicMood.PEACE),
        BibleBook(22, "Kidung Agung", "Kid", 8, Testament.OLD, CinematicMood.WORSHIP),
        BibleBook(23, "Yesaya", "Yes", 66, Testament.OLD, CinematicMood.CREATION),
        BibleBook(24, "Yeremia", "Yer", 52, Testament.OLD, CinematicMood.PASSION),
        BibleBook(25, "Ratapan", "Rat", 5, Testament.OLD, CinematicMood.PASSION),
        BibleBook(26, "Yehezkiel", "Yeh", 48, Testament.OLD, CinematicMood.CREATION),
        BibleBook(27, "Daniel", "Dan", 12, Testament.OLD, CinematicMood.MIRACLE),
        BibleBook(28, "Hosea", "Hos", 14, Testament.OLD, CinematicMood.PASSION),
        BibleBook(29, "Yoel", "Yl", 3, Testament.OLD, CinematicMood.CREATION),
        BibleBook(30, "Amos", "Am", 9, Testament.OLD, CinematicMood.PASSION),
        BibleBook(31, "Obaja", "Ob", 1, Testament.OLD, CinematicMood.VICTORY),
        BibleBook(32, "Yunus", "Yun", 4, Testament.OLD, CinematicMood.MIRACLE),
        BibleBook(33, "Mikha", "Mi", 7, Testament.OLD, CinematicMood.PEACE),
        BibleBook(34, "Nahum", "Nah", 3, Testament.OLD, CinematicMood.VICTORY),
        BibleBook(35, "Habakuk", "Hab", 3, Testament.OLD, CinematicMood.WORSHIP),
        BibleBook(36, "Zefanya", "Zef", 3, Testament.OLD, CinematicMood.VICTORY),
        BibleBook(37, "Hagai", "Hag", 2, Testament.OLD, CinematicMood.CREATION),
        BibleBook(38, "Zakharia", "Za", 14, Testament.OLD, CinematicMood.MIRACLE),
        BibleBook(39, "Maleakhi", "Mal", 4, Testament.OLD, CinematicMood.WORSHIP),
        // Perjanjian Baru (27 Kitab)
        BibleBook(40, "Matius", "Mat", 28, Testament.NEW, CinematicMood.MIRACLE),
        BibleBook(41, "Markus", "Mrk", 16, Testament.NEW, CinematicMood.MIRACLE),
        BibleBook(42, "Lukas", "Luk", 24, Testament.NEW, CinematicMood.PEACE),
        BibleBook(43, "Yohanes", "Yoh", 21, Testament.NEW, CinematicMood.WORSHIP),
        BibleBook(44, "Kisah Para Rasul", "Kis", 28, Testament.NEW, CinematicMood.VICTORY),
        BibleBook(45, "Roma", "Rm", 16, Testament.NEW, CinematicMood.VICTORY),
        BibleBook(46, "1 Korintus", "1Kor", 16, Testament.NEW, CinematicMood.WORSHIP),
        BibleBook(47, "2 Korintus", "2Kor", 13, Testament.NEW, CinematicMood.PASSION),
        BibleBook(48, "Galatia", "Gal", 6, Testament.NEW, CinematicMood.VICTORY),
        BibleBook(49, "Efesus", "Ef", 6, Testament.NEW, CinematicMood.WORSHIP),
        BibleBook(50, "Filipi", "Flp", 4, Testament.NEW, CinematicMood.PEACE),
        BibleBook(51, "Kolose", "Kol", 4, Testament.NEW, CinematicMood.CREATION),
        BibleBook(52, "1 Tesalonika", "1Tes", 5, Testament.NEW, CinematicMood.PEACE),
        BibleBook(53, "2 Tesalonika", "2Tes", 3, Testament.NEW, CinematicMood.VICTORY),
        BibleBook(54, "1 Timotius", "1Tim", 6, Testament.NEW, CinematicMood.PEACE),
        BibleBook(55, "2 Timotius", "2Tim", 4, Testament.NEW, CinematicMood.PASSION),
        BibleBook(56, "Titus", "Tit", 3, Testament.NEW, CinematicMood.PEACE),
        BibleBook(57, "Filemon", "Flm", 1, Testament.NEW, CinematicMood.PEACE),
        BibleBook(58, "Ibrani", "Ibr", 13, Testament.NEW, CinematicMood.VICTORY),
        BibleBook(59, "Yakobus", "Yak", 5, Testament.NEW, CinematicMood.PEACE),
        BibleBook(60, "1 Petrus", "1Ptr", 5, Testament.NEW, CinematicMood.PASSION),
        BibleBook(61, "2 Petrus", "2Ptr", 3, Testament.NEW, CinematicMood.VICTORY),
        BibleBook(62, "1 Yohanes", "1Yoh", 5, Testament.NEW, CinematicMood.WORSHIP),
        BibleBook(63, "2 Yohanes", "2Yoh", 1, Testament.NEW, CinematicMood.PEACE),
        BibleBook(64, "3 Yohanes", "3Yoh", 1, Testament.NEW, CinematicMood.PEACE),
        BibleBook(65, "Yudas", "Yud", 1, Testament.NEW, CinematicMood.VICTORY),
        BibleBook(66, "Wahyu", "Why", 22, Testament.NEW, CinematicMood.VICTORY)
    )

    val totalChapters: Int = books.sumOf { it.chapters }

    fun findByAbbr(abbr: String): BibleBook =
        books.firstOrNull { it.abbr.equals(abbr, ignoreCase = true) } ?: books.first()

    fun findByName(name: String): BibleBook? =
        books.firstOrNull { it.name.equals(name, ignoreCase = true) || it.abbr.equals(name, ignoreCase = true) }

    fun getTranslation(code: String): BibleTranslation =
        translations.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: translations.first()

    fun nextChapter(bookAbbr: String, chapter: Int): Pair<BibleBook, Int>? {
        val book = findByAbbr(bookAbbr)
        return if (chapter < book.chapters) {
            book to (chapter + 1)
        } else {
            val nextBook = books.firstOrNull { it.index == book.index + 1 }
            nextBook?.let { it to 1 }
        }
    }

    fun previousChapter(bookAbbr: String, chapter: Int): Pair<BibleBook, Int>? {
        val book = findByAbbr(bookAbbr)
        return if (chapter > 1) {
            book to (chapter - 1)
        } else {
            val prevBook = books.firstOrNull { it.index == book.index - 1 }
            prevBook?.let { it to it.chapters }
        }
    }
}
