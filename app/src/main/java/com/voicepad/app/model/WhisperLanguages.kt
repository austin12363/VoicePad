package com.voicepad.app.model

import java.util.Locale

data class WhisperLanguage(
    val code: String,
    val displayName: String,
    val nativeName: String,
)

object WhisperLanguages {
    val AUTO_DETECT = WhisperLanguage(
        code = "",
        displayName = "Auto-Detect",
        nativeName = "Automatic",
    )

    /**
     * Exact 99 multilingual ISO codes supported by OpenAI Whisper models.
     */
    val ALL_LANGUAGES: List<WhisperLanguage> = listOf(
        WhisperLanguage("en", "English", "English"),
        WhisperLanguage("zh", "Chinese", "中文"),
        WhisperLanguage("de", "German", "Deutsch"),
        WhisperLanguage("es", "Spanish", "Español"),
        WhisperLanguage("ru", "Russian", "Русский"),
        WhisperLanguage("ko", "Korean", "한국어"),
        WhisperLanguage("fr", "French", "Français"),
        WhisperLanguage("ja", "Japanese", "日本語"),
        WhisperLanguage("pt", "Portuguese", "Português"),
        WhisperLanguage("tr", "Turkish", "Türkçe"),
        WhisperLanguage("pl", "Polish", "Polski"),
        WhisperLanguage("ca", "Catalan", "Català"),
        WhisperLanguage("nl", "Dutch", "Nederlands"),
        WhisperLanguage("ar", "Arabic", "العربية"),
        WhisperLanguage("sv", "Swedish", "Svenska"),
        WhisperLanguage("it", "Italian", "Italiano"),
        WhisperLanguage("id", "Indonesian", "Bahasa Indonesia"),
        WhisperLanguage("hi", "Hindi", "हिन्दी"),
        WhisperLanguage("fi", "Finnish", "Suomi"),
        WhisperLanguage("vi", "Vietnamese", "Tiếng Việt"),
        WhisperLanguage("he", "Hebrew", "עברית"),
        WhisperLanguage("uk", "Ukrainian", "Українська"),
        WhisperLanguage("el", "Greek", "Ελληνικά"),
        WhisperLanguage("ms", "Malay", "Bahasa Melayu"),
        WhisperLanguage("cs", "Czech", "Čeština"),
        WhisperLanguage("ro", "Romanian", "Română"),
        WhisperLanguage("da", "Danish", "Dansk"),
        WhisperLanguage("hu", "Hungarian", "Magyar"),
        WhisperLanguage("ta", "Tamil", "தமிழ்"),
        WhisperLanguage("no", "Norwegian", "Norsk"),
        WhisperLanguage("th", "Thai", "ไทย"),
        WhisperLanguage("ur", "Urdu", "اردو"),
        WhisperLanguage("hr", "Croatian", "Hrvatski"),
        WhisperLanguage("bg", "Bulgarian", "Български"),
        WhisperLanguage("lt", "Lithuanian", "Lietuvių"),
        WhisperLanguage("la", "Latin", "Latina"),
        WhisperLanguage("mi", "Maori", "Te Reo Māori"),
        WhisperLanguage("ml", "Malayalam", "മലയാളം"),
        WhisperLanguage("cy", "Welsh", "Cymraeg"),
        WhisperLanguage("sk", "Slovak", "Slovenčina"),
        WhisperLanguage("te", "Telugu", "తెలుగు"),
        WhisperLanguage("fa", "Persian", "فارسی"),
        WhisperLanguage("lv", "Latvian", "Latviešu"),
        WhisperLanguage("bn", "Bengali", "বাংলা"),
        WhisperLanguage("sr", "Serbian", "Српски"),
        WhisperLanguage("az", "Azerbaijani", "Azərbaycanca"),
        WhisperLanguage("sl", "Slovenian", "Slovenščina"),
        WhisperLanguage("kn", "Kannada", "ಕನ್ನಡ"),
        WhisperLanguage("et", "Estonian", "Eesti"),
        WhisperLanguage("mk", "Macedonian", "Македонски"),
        WhisperLanguage("br", "Breton", "Brezhoneg"),
        WhisperLanguage("eu", "Basque", "Euskara"),
        WhisperLanguage("is", "Icelandic", "Íslenska"),
        WhisperLanguage("hy", "Armenian", "Հայերեն"),
        WhisperLanguage("ne", "Nepali", "नेपाली"),
        WhisperLanguage("mn", "Mongolian", "Монгол"),
        WhisperLanguage("bs", "Bosnian", "Bosanski"),
        WhisperLanguage("kk", "Kazakh", "Қазақша"),
        WhisperLanguage("sq", "Albanian", "Shqip"),
        WhisperLanguage("sw", "Swahili", "Kiswahili"),
        WhisperLanguage("gl", "Galician", "Galego"),
        WhisperLanguage("mr", "Marathi", "मराठी"),
        WhisperLanguage("pa", "Punjabi", "ਪੰਜਾਬੀ"),
        WhisperLanguage("si", "Sinhala", "සිංහල"),
        WhisperLanguage("km", "Khmer", "ភាសាខ្មែរ"),
        WhisperLanguage("sn", "Shona", "chiShona"),
        WhisperLanguage("yo", "Yoruba", "Yorùbá"),
        WhisperLanguage("so", "Somali", "Soomaali"),
        WhisperLanguage("af", "Afrikaans", "Afrikaans"),
        WhisperLanguage("oc", "Occitan", "Occitan"),
        WhisperLanguage("ka", "Georgian", "ქართული"),
        WhisperLanguage("be", "Belarusian", "Беларуская"),
        WhisperLanguage("tg", "Tajik", "Тоҷикӣ"),
        WhisperLanguage("sd", "Sindhi", "سنڌي"),
        WhisperLanguage("gu", "Gujarati", "ગુજરાતી"),
        WhisperLanguage("am", "Amharic", "አማርኛ"),
        WhisperLanguage("yi", "Yiddish", "ייִדיש"),
        WhisperLanguage("lo", "Lao", "ລາວ"),
        WhisperLanguage("uz", "Uzbek", "Oʻzbekcha"),
        WhisperLanguage("fo", "Faroese", "Føroyskt"),
        WhisperLanguage("ht", "Haitian Creole", "Kreyòl Ayisyen"),
        WhisperLanguage("ps", "Pashto", "پښتو"),
        WhisperLanguage("tk", "Turkmen", "Türkmençe"),
        WhisperLanguage("nn", "Nynorsk", "Norsk nynorsk"),
        WhisperLanguage("mt", "Maltese", "Malti"),
        WhisperLanguage("sa", "Sanskrit", "संस्कृतम्"),
        WhisperLanguage("lb", "Luxembourgish", "Lëtzebuergesch"),
        WhisperLanguage("my", "Myanmar", "မြန်မာဘာသာ"),
        WhisperLanguage("bo", "Tibetan", "བོད་ཡིག"),
        WhisperLanguage("tl", "Tagalog / Taglish", "Tagalog"),
        WhisperLanguage("mg", "Malagasy", "Malagasy"),
        WhisperLanguage("as", "Assamese", "অসমীয়া"),
        WhisperLanguage("tt", "Tatar", "Татарча"),
        WhisperLanguage("haw", "Hawaiian", "ʻŌlelo Hawaiʻi"),
        WhisperLanguage("ln", "Lingala", "Lingála"),
        WhisperLanguage("ha", "Hausa", "Hausa"),
        WhisperLanguage("ba", "Bashkir", "Башҡортса"),
        WhisperLanguage("jw", "Javanese", "Basa Jawa"),
        WhisperLanguage("su", "Sundanese", "Basa Sunda"),
    )

    val TAGLISH = WhisperLanguage(
        code = "tl,en",
        displayName = "Taglish (TL + EN)",
        nativeName = "Tagalog + English · Auto-Switch",
    )

    val CODE_SWITCH_PRESETS: List<WhisperLanguage> = listOf(TAGLISH)

    sealed interface LanguageSpec {
        data object Auto : LanguageSpec
        data class Fixed(val code: String) : LanguageSpec
        data class CodeSwitch(val candidates: List<String>) : LanguageSpec
    }

    private val languagesByCode: Map<String, WhisperLanguage> =
        ALL_LANGUAGES.associateBy { it.code.lowercase(Locale.ROOT) }

    val PINNED_LANGUAGES: List<WhisperLanguage> = listOf(
        AUTO_DETECT,
        TAGLISH,
        byCode("tl")!!,
        byCode("en")!!,
    )

    fun parseLanguageSpec(rawCode: String): LanguageSpec {
        val codes = rawCode
            .split(',')
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() && languagesByCode.containsKey(it) }
            .distinct()
        return when (codes.size) {
            0 -> LanguageSpec.Auto
            1 -> LanguageSpec.Fixed(codes[0])
            else -> LanguageSpec.CodeSwitch(codes)
        }
    }

    fun normalizeCode(rawCode: String): String {
        val trimmed = rawCode.trim().lowercase(Locale.ROOT)
        if (trimmed.isEmpty()) return ""
        return when (val spec = parseLanguageSpec(trimmed)) {
            LanguageSpec.Auto -> {
                if (trimmed.contains(',')) "" else trimmed
            }
            is LanguageSpec.Fixed -> spec.code
            is LanguageSpec.CodeSwitch -> spec.candidates.joinToString(",")
        }
    }

    fun byCode(code: String): WhisperLanguage? {
        val normalized = code.trim().lowercase(Locale.ROOT)
        if (normalized.isEmpty()) return AUTO_DETECT
        CODE_SWITCH_PRESETS.firstOrNull { it.code.equals(normalized, ignoreCase = true) }?.let {
            return it
        }
        languagesByCode[normalized]?.let { return it }
        if (normalized.contains(',')) {
            val spec = parseLanguageSpec(normalized)
            if (spec is LanguageSpec.CodeSwitch) {
                val joinedCode = spec.candidates.joinToString(",")
                CODE_SWITCH_PRESETS.firstOrNull { it.code == joinedCode }?.let { return it }
                val names = spec.candidates.mapNotNull { languagesByCode[it]?.displayName }
                val badges = spec.candidates.joinToString(" + ") { it.uppercase(Locale.ROOT) }
                return WhisperLanguage(
                    code = joinedCode,
                    displayName = "${names.joinToString(" + ")} ($badges)",
                    nativeName = "Code-Switch · Auto-Switch",
                )
            }
        }
        return null
    }

    fun search(query: String): List<WhisperLanguage> {
        val normalized = query.trim().lowercase(Locale.ROOT)
        if (normalized.isEmpty()) return ALL_LANGUAGES
        return (CODE_SWITCH_PRESETS + ALL_LANGUAGES).filter { lang ->
            lang.displayName.lowercase(Locale.ROOT).contains(normalized) ||
                lang.nativeName.lowercase(Locale.ROOT).contains(normalized) ||
                lang.code.lowercase(Locale.ROOT).contains(normalized)
        }
    }

    fun displayNameFor(code: String): String {
        val normalized = code.trim().lowercase(Locale.ROOT)
        if (normalized.isEmpty()) return AUTO_DETECT.displayName
        CODE_SWITCH_PRESETS.firstOrNull { it.code == normalized }?.let { return it.displayName }
        languagesByCode[normalized]?.let { return it.displayName }
        if (normalized.contains(',')) {
            val spec = parseLanguageSpec(normalized)
            if (spec is LanguageSpec.CodeSwitch) {
                val joinedCode = spec.candidates.joinToString(",")
                CODE_SWITCH_PRESETS.firstOrNull { it.code == joinedCode }?.let { return it.displayName }
                return spec.candidates.joinToString(" + ") { candidate ->
                    languagesByCode[candidate]?.displayName ?: candidate.uppercase(Locale.ROOT)
                }
            }
            if (spec is LanguageSpec.Fixed) {
                return languagesByCode[spec.code]?.displayName ?: spec.code.uppercase(Locale.ROOT)
            }
            return AUTO_DETECT.displayName
        }
        return normalized.uppercase(Locale.ROOT)
    }

    fun badgeFor(code: String): String {
        val normalized = code.trim().lowercase(Locale.ROOT)
        if (normalized.isEmpty()) return "AUTO"
        if (normalized.contains(',')) {
            return when (val spec = parseLanguageSpec(normalized)) {
                LanguageSpec.Auto -> "AUTO"
                is LanguageSpec.Fixed -> spec.code.uppercase(Locale.ROOT)
                is LanguageSpec.CodeSwitch -> spec.candidates.joinToString("/") { it.uppercase(Locale.ROOT) }
            }
        }
        return normalized.uppercase(Locale.ROOT)
    }
}
