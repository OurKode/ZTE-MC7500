package com.example.odumonitor.data.update

/**
 * Minimal SemVer parser supporting optional leading `v`/`V` and optional pre-release suffix.
 * Pre-release versions sort below the matching stable version (e.g., 1.8.0-rc1 < 1.8.0).
 */
data class SemanticVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val preRelease: String? = null
) : Comparable<SemanticVersion> {

    override fun compareTo(other: SemanticVersion): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        if (patch != other.patch) return patch.compareTo(other.patch)

        val a = preRelease
        val b = other.preRelease
        return when {
            a == null && b == null -> 0
            a == null -> 1
            b == null -> -1
            else -> a.compareTo(b, ignoreCase = true)
        }
    }

    override fun toString(): String =
        if (preRelease.isNullOrBlank()) "$major.$minor.$patch" else "$major.$minor.$patch-$preRelease"

    companion object {
        private val SEMVER_REGEX = Regex("""^[vV]?(\d+)\.(\d+)\.(\d+)(?:-([0-9A-Za-z.-]+))?(?:\+[0-9A-Za-z.-]+)?$""")

        fun parse(raw: String): SemanticVersion? {
            val match = SEMVER_REGEX.matchEntire(raw.trim()) ?: return null
            val major = match.groupValues[1].toIntOrNull() ?: return null
            val minor = match.groupValues[2].toIntOrNull() ?: return null
            val patch = match.groupValues[3].toIntOrNull() ?: return null
            val pre = match.groupValues[4].takeIf { it.isNotBlank() }
            return SemanticVersion(major, minor, patch, pre)
        }

        fun isNewerThan(currentRaw: String, candidateRaw: String): Boolean {
            val current = parse(currentRaw) ?: return false
            val candidate = parse(candidateRaw) ?: return false
            return candidate > current
        }
    }
}
