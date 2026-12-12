package com.kl3jvi.animity.domain.model

interface WireName {
    val rawValue: String
}

enum class MediaType : WireName {
    ANIME, MANGA, UNKNOWN, ;

    override val rawValue: String get() = name
}

enum class MediaFormat : WireName {
    TV, TV_SHORT, MOVIE, SPECIAL, OVA, ONA, MUSIC, MANGA, NOVEL, ONE_SHOT, UNKNOWN, ;

    override val rawValue: String get() = name
}

enum class MediaStatus : WireName {
    FINISHED, RELEASING, NOT_YET_RELEASED, CANCELLED, HIATUS, UNKNOWN, ;

    override val rawValue: String get() = name
}

enum class MediaSeason : WireName {
    WINTER, SPRING, SUMMER, FALL, UNKNOWN, ;

    override val rawValue: String get() = name
}

enum class MediaSource : WireName {
    ORIGINAL,
    MANGA,
    LIGHT_NOVEL,
    VISUAL_NOVEL,
    VIDEO_GAME,
    OTHER,
    NOVEL,
    DOUJINSHI,
    ANIME,
    WEB_NOVEL,
    LIVE_ACTION,
    GAME,
    COMIC,
    MULTIMEDIA_PROJECT,
    PICTURE_BOOK,
    UNKNOWN, ;

    override val rawValue: String get() = name
}
