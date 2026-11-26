package io.github.paulsnuff.betternightlight.data

enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

enum class AppLanguage(
    val code: String?,
) {
    AUTO(null),
    ENGLISH("en"),
    POLISH("pl"),
}

/** How the Night Light color temperature is written to the system. */
enum class TemperatureMethod {
    /** Settings.Secure write (upstream behavior); the system clamps it to its minimum, e.g. 2500 K. */
    STANDARD,

    /** Direct IColorDisplayManager call through Shizuku; can go below the system minimum. */
    DEEP,
}
