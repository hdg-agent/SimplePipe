package com.hdg.simplepipe.buildlogic

/**
 * Application version derived from a single semantic version string, the
 * `simplepipe.versionName` Gradle property (see docs/RELEASING.md).
 *
 * Accepted forms: `MAJOR.MINOR.PATCH` and `MAJOR.MINOR.PATCH-(alpha|beta|rc).N` with N in 1..29.
 *
 * The version code is `((MAJOR * 1000 + MINOR) * 1000 + PATCH) * 100 + suffix`, where suffix is
 * `N` for alpha, `30 + N` for beta, `60 + N` for rc and `99` for a final release, so that every
 * pre-release orders before its final release and versions sort as Android expects. MAJOR is
 * limited to 20 to stay below Int.MAX_VALUE.
 */
internal data class AppVersion(
    val name: String,
    val code: Int,
) {
    companion object {
        private val PATTERN = Regex("""^(\d+)\.(\d+)\.(\d+)(?:-(alpha|beta|rc)\.(\d+))?$""")
        private const val MAX_MAJOR = 20
        private const val MAX_MINOR_PATCH = 999
        private const val MAX_PRE_RELEASE = 29
        private const val FINAL_SUFFIX = 99

        fun parse(name: String): AppVersion {
            val match =
                requireNotNull(PATTERN.matchEntire(name)) {
                    "Invalid simplepipe.versionName '$name': expected MAJOR.MINOR.PATCH[-(alpha|beta|rc).N]"
                }
            val major = match.groupValues[1].toInt()
            val minor = match.groupValues[2].toInt()
            val patch = match.groupValues[3].toInt()
            require(major <= MAX_MAJOR && minor <= MAX_MINOR_PATCH && patch <= MAX_MINOR_PATCH) {
                "Version '$name' is out of range for the version code scheme"
            }
            val stage = match.groupValues[4]
            val suffix =
                if (stage.isEmpty()) {
                    FINAL_SUFFIX
                } else {
                    val number = match.groupValues[5].toInt()
                    require(number in 1..MAX_PRE_RELEASE) {
                        "Pre-release number in '$name' must be 1..$MAX_PRE_RELEASE"
                    }
                    when (stage) {
                        "alpha" -> number
                        "beta" -> 30 + number
                        else -> 60 + number
                    }
                }
            return AppVersion(name, ((major * 1000 + minor) * 1000 + patch) * 100 + suffix)
        }
    }
}
