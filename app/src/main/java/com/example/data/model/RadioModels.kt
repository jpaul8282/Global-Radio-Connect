package com.example.data.model

import com.example.security.UrlValidator
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class RadioBrowserStationDto(
    @Json(name = "stationuuid") val stationUuid: String = "",
    @Json(name = "name") val name: String = "",
    @Json(name = "url_resolved") val urlResolved: String = "",
    @Json(name = "url") val url: String = "",
    @Json(name = "country") val country: String = "",
    @Json(name = "countrycode") val countryCode: String = "",
    @Json(name = "language") val language: String = "",
    @Json(name = "tags") val tags: String = "",
    @Json(name = "codec") val codec: String = "",
    @Json(name = "bitrate") val bitrate: Int = 0,
    @Json(name = "favicon") val favicon: String = "",
    @Json(name = "votes") val votes: Int = 0
)

data class RadioStation(
    val id: String,
    val name: String,
    val streamUrl: String,
    val country: String,
    val countryCode: String,
    val language: String,
    val tags: String,
    val codec: String,
    val bitrate: Int,
    val faviconUrl: String?,
    val frequencyLabel: String,
    val sampleBroadcastLine: String,
    val isBuiltIn: Boolean = false
)

enum class AvatarPreset(
    val id: String,
    val label: String,
    val badgeTitle: String
) {
    GLOBE_NEON("globe_neon", "Signal Globe", "DX Explorer"),
    STUDIO_MIC("studio_mic", "Studio Condenser", "Broadcast Host"),
    VINYL_WAVE("vinyl_wave", "Shortwave Disc", "Night Listener"),
    SATELLITE("satellite", "Orbital Dish", "Relay Monitor"),
    RETRO_TUNER("retro_tuner", "Analog Dial", "Frequency Hunter"),
    SYNTH_PHONES("synth_phones", "Studio Cans", "Polyglot Ear"),
    CUSTOM_PHOTO("custom_photo", "Custom Photo", "Verified Portrait");

    companion object {
        fun fromId(raw: String?): AvatarPreset {
            return entries.firstOrNull { it.id == raw } ?: GLOBE_NEON
        }
    }
}

enum class StreamQuality(val wireValue: String, val label: String, val subtitle: String) {
    HIGH("HIGH", "High Fidelity", "Prioritize 128-320 kbps AAC/MP3 streams"),
    LOW_DATA("LOW_DATA", "Data Saver", "Prefer 48-96 kbps low-bandwidth streams");

    companion object {
        fun fromWire(raw: String?): StreamQuality {
            return entries.firstOrNull { it.wireValue == raw } ?: HIGH
        }
    }
}

data class TargetLanguageOption(
    val code: String,
    val name: String,
    val nativeLabel: String
)

data class TranslationResult(
    val sourceLanguage: String,
    val targetLanguage: String,
    val originalText: String,
    val translatedText: String,
    val culturalNote: String,
    val pronunciationGuide: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class SsfSecurityBadge(
    val id: String,
    val title: String,
    val status: String,
    val summary: String,
    val category: String
)

object WorldRadioCatalog {
    val supportedTargetLanguages = listOf(
        TargetLanguageOption("en", "English", "English"),
        TargetLanguageOption("nl", "Dutch", "Nederlands"),
        TargetLanguageOption("es", "Spanish", "Español"),
        TargetLanguageOption("fr", "French", "Français"),
        TargetLanguageOption("de", "German", "Deutsch"),
        TargetLanguageOption("ja", "Japanese", "日本語"),
        TargetLanguageOption("pt", "Portuguese", "Português"),
        TargetLanguageOption("it", "Italian", "Italiano"),
        TargetLanguageOption("ko", "Korean", "한국어"),
        TargetLanguageOption("ar", "Arabic", "العربية"),
        TargetLanguageOption("hi", "Hindi", "हिन्दी")
    )

    val builtInChannels: List<RadioStation> = listOf(
        RadioStation(
            id = "fip_paris_fr",
            name = "FIP Paris",
            streamUrl = "https://icecast.radiofrance.fr/fip-midfi.mp3",
            country = "France",
            countryCode = "FR",
            language = "French",
            tags = "eclectic, jazz, world, paris",
            codec = "MP3",
            bitrate = 128,
            faviconUrl = null,
            frequencyLabel = "105.1 FM • Paris",
            sampleBroadcastLine = "Bienvenue sur FIP, votre voyage musical sans frontières à travers Paris ce soir.",
            isBuiltIn = true
        ),
        RadioStation(
            id = "france_inter_fr",
            name = "France Inter",
            streamUrl = "https://icecast.radiofrance.fr/franceinter-midfi.mp3",
            country = "France",
            countryCode = "FR",
            language = "French",
            tags = "news, talk, culture",
            codec = "MP3",
            bitrate = 128,
            faviconUrl = null,
            frequencyLabel = "87.8 FM • France",
            sampleBroadcastLine = "Voici les titres de l'actualité internationale et les dernières analyses en direct de la rédaction.",
            isBuiltIn = true
        ),
        RadioStation(
            id = "dlf_germany",
            name = "Deutschlandfunk",
            streamUrl = "https://st01.sslstream.dlf.de/dlf/01/128/mp3/stream.mp3",
            country = "Germany",
            countryCode = "DE",
            language = "German",
            tags = "news, public radio, culture",
            codec = "MP3",
            bitrate = 128,
            faviconUrl = null,
            frequencyLabel = "102.8 FM • Köln",
            sampleBroadcastLine = "Guten Abend aus Köln: Wir berichten über die neuen Entwicklungen in Europa und der Weltwirtschaft.",
            isBuiltIn = true
        ),
        RadioStation(
            id = "swiss_jazz_ch",
            name = "Radio Swiss Jazz",
            streamUrl = "https://stream.srg-ssr.ch/m/rsj/mp3_128",
            country = "Switzerland",
            countryCode = "CH",
            language = "German / French",
            tags = "jazz, soul, blues",
            codec = "MP3",
            bitrate = 128,
            faviconUrl = null,
            frequencyLabel = "DAB+ • Bern",
            sampleBroadcastLine = "Sie hören Radio Swiss Jazz mit ausgewählten Klassikern und modernen Aufnahmen rund um die Uhr.",
            isBuiltIn = true
        ),
        RadioStation(
            id = "swiss_classic_ch",
            name = "Radio Swiss Classic",
            streamUrl = "https://stream.srg-ssr.ch/m/rsc_de/mp3_128",
            country = "Switzerland",
            countryCode = "CH",
            language = "German",
            tags = "classical, symphony, europe",
            codec = "MP3",
            bitrate = 128,
            faviconUrl = null,
            frequencyLabel = "DAB+ • Basel",
            sampleBroadcastLine = "Als nächstes erklingt ein Konzert für Klavier und Orchester in d-Moll aus dem Tonhalle-Saal.",
            isBuiltIn = true
        ),
        RadioStation(
            id = "radio_paradise_us",
            name = "Radio Paradise Main",
            streamUrl = "https://stream.radioparadise.com/aac-128",
            country = "United States",
            countryCode = "US",
            language = "English",
            tags = "eclectic, indie, rock, world",
            codec = "AAC",
            bitrate = 128,
            faviconUrl = null,
            frequencyLabel = "NET • California",
            sampleBroadcastLine = "Listener-supported Radio Paradise, broadcasting commercial-free eclectic music worldwide.",
            isBuiltIn = true
        ),
        RadioStation(
            id = "somafm_groove_us",
            name = "SomaFM Groove Salad",
            streamUrl = "https://ice1.somafm.com/groovesalad-128-mp3",
            country = "United States",
            countryCode = "US",
            language = "English",
            tags = "ambient, downtempo, chill",
            codec = "MP3",
            bitrate = 128,
            faviconUrl = null,
            frequencyLabel = "NET • San Francisco",
            sampleBroadcastLine = "A nicely chilled plate of ambient and downtempo beats from San Francisco.",
            isBuiltIn = true
        ),
        RadioStation(
            id = "somafm_suburbs_goa",
            name = "SomaFM Suburbs of Goa",
            streamUrl = "https://ice1.somafm.com/suburbsofgoa-128-mp3",
            country = "India / Global",
            countryCode = "IN",
            language = "Hindi / English",
            tags = "world, indian, electronic, fusion",
            codec = "MP3",
            bitrate = 128,
            faviconUrl = null,
            frequencyLabel = "SW • World Fusion",
            sampleBroadcastLine = "Desi-influenced Asian world beats blended with global electronic rhythms.",
            isBuiltIn = true
        ),
        RadioStation(
            id = "fip_world_fr",
            name = "FIP Sacré Français",
            streamUrl = "https://icecast.radiofrance.fr/fipsacrefrancais-midfi.mp3",
            country = "France",
            countryCode = "FR",
            language = "French",
            tags = "chanson, french, pop, culture",
            codec = "MP3",
            bitrate = 128,
            faviconUrl = null,
            frequencyLabel = "WEB • Paris",
            sampleBroadcastLine = "Les plus belles voix de la chanson française d'hier et d'aujourd'hui sur FIP.",
            isBuiltIn = true
        ),
        RadioStation(
            id = "radio_24_nl",
            name = "NPO Radio 1 NL",
            streamUrl = "https://icecast.omroep.nl/radio1-bb-mp3",
            country = "Netherlands",
            countryCode = "NL",
            language = "Dutch",
            tags = "news, talk, dutch",
            codec = "MP3",
            bitrate = 192,
            faviconUrl = null,
            frequencyLabel = "98.9 FM • Hilversum",
            sampleBroadcastLine = "Welkom bij NPO Radio 1: het laatste nieuws, achtergronden en sport uit Nederland en de wereld.",
            isBuiltIn = true
        ),
        RadioStation(
            id = "rn3_es_madrid",
            name = "RNE Radio 3",
            streamUrl = "https://dispatcher.rndfnk.com/crtve/rne3/main/mp3/high",
            country = "Spain",
            countryCode = "ES",
            language = "Spanish",
            tags = "indie, culture, spanish, madrid",
            codec = "MP3",
            bitrate = 128,
            faviconUrl = null,
            frequencyLabel = "93.2 FM • Madrid",
            sampleBroadcastLine = "Estás escuchando Radio 3, la emisora cultural y musical de referencia desde Madrid.",
            isBuiltIn = true
        ),
        RadioStation(
            id = "kexp_seattle",
            name = "KEXP 90.3 FM",
            streamUrl = "https://kexp-mp3-128.streamguys1.com/kexp128.mp3",
            country = "United States",
            countryCode = "US",
            language = "English",
            tags = "alternative, live, indie, seattle",
            codec = "MP3",
            bitrate = 128,
            faviconUrl = null,
            frequencyLabel = "90.3 FM • Seattle",
            sampleBroadcastLine = "Where the music matters — live studio sessions and independent voices from Seattle.",
            isBuiltIn = true
        )
    )

    val ssfBadges: List<SsfSecurityBadge> = listOf(
        SsfSecurityBadge(
            id = "tls_enforced",
            title = "MODERN_TLS Transport Hardened",
            status = "VERIFIED",
            summary = "network_security_config.xml blocks cleartext HTTP globally, OkHttp enforces MODERN_TLS with configurable SPKI pinning, and UrlValidator blocks SSRF hosts.",
            category = "Transport"
        ),
        SsfSecurityBadge(
            id = "app_check",
            title = "Firebase App Check Attested",
            status = "ACTIVE",
            summary = "Every Gemini AI Logic translation & chat request is attested via App Check (reCAPTCHA Enterprise in release, debug token in test).",
            category = "API Integrity"
        ),
        SsfSecurityBadge(
            id = "zero_trust_rules",
            title = "Zero-Trust Firestore Rules",
            status = "TESTED",
            summary = "Emulator-verified schema validation, strict owner PII isolation on /users, immutable timestamps, owner-only edits, and channel-scoped chat queries.",
            category = "Backend"
        ),
        SsfSecurityBadge(
            id = "r8_proguard",
            title = "R8 Minification & Release Gate",
            status = "ENABLED",
            summary = "Release builds enable R8 + resource shrinking, fail (ERROR) on missing Google Services config, require signing env vars, and strip debug Log calls.",
            category = "Binary"
        ),
        SsfSecurityBadge(
            id = "play_privacy",
            title = "Zero-Permission Photo Picker",
            status = "COMPLIANT",
            summary = "Profile avatar upload uses Android PickVisualMedia without requesting broad READ_EXTERNAL_STORAGE or READ_MEDIA_IMAGES permissions.",
            category = "Privacy"
        ),
        SsfSecurityBadge(
            id = "foldable_ssf",
            title = "Foldable Posture & Adaptive Ready",
            status = "VERIFIED",
            summary = "Supports Compact, Medium Rail, Expanded Two-Pane, Book Posture vertical hinge split, and Tabletop horizontal hinge split.",
            category = "Adaptive UI"
        ),
        SsfSecurityBadge(
            id = "overlay_auto_safe",
            title = "PiP Subtitles & Android Auto Safe",
            status = "COMPLIANT",
            summary = "Live CC subtitles use an in-app bar and Android PiP with zero SYSTEM_ALERT_WINDOW. Android Auto MediaLibraryService validates HTTPS streams.",
            category = "Privacy"
        ),
        SsfSecurityBadge(
            id = "stream_health_ci",
            title = "Health Probes & Signed AAB Pipeline",
            status = "ACTIVE",
            summary = "MODERN_TLS HEAD/Range probes cache stream health with offline fallback, paired with GitHub Actions CI and ephemeral keystore AAB signing.",
            category = "Reliability"
        )
    )

    fun mapDtoToStation(dto: RadioBrowserStationDto): RadioStation? {
        val candidateUrl = dto.urlResolved.ifBlank { dto.url }.trim()
        if (!UrlValidator.isSafeHttpsUrl(candidateUrl)) return null
        val cleanName = dto.name.trim().take(100)
        if (cleanName.isBlank()) return null
        val safeId = UrlValidator.sanitizeId(dto.stationUuid, fallback = cleanName.hashCode().toString())
        val safeFavicon = dto.favicon.trim().takeIf { UrlValidator.isSafeHttpsUrl(it) }
        val lang = dto.language.trim().ifBlank { "Global" }.replaceFirstChar { it.uppercase() }
        val country = dto.country.trim().ifBlank { "International" }
        return RadioStation(
            id = safeId,
            name = cleanName,
            streamUrl = candidateUrl,
            country = country,
            countryCode = dto.countryCode.trim().uppercase().take(2).ifBlank { "GL" },
            language = lang.take(60),
            tags = dto.tags.trim().take(180),
            codec = dto.codec.trim().uppercase().ifBlank { "STREAM" }.take(16),
            bitrate = dto.bitrate.coerceIn(0, 1500),
            faviconUrl = safeFavicon,
            frequencyLabel = "${dto.codec.ifBlank { "NET" }} • ${country.take(24)}",
            sampleBroadcastLine = "Live broadcast from $cleanName ($country) in $lang.",
            isBuiltIn = false
        )
    }
}
