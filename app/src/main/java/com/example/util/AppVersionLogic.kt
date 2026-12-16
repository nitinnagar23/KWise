package com.example.util

/**
 * Pure semantic versioning & Android build-code helper supporting zero-major (0.x.y) beta releases
 * and automated CI build pipelines.
 *
 * Build code formula (strictly monotonic, safe up to major <= 20, minor <= 99, patch <= 99, build <= 9999):
 *   versionCode = major * 100_000_000 + minor * 1_000_000 + patch * 10_000 + buildNumber
 *
 * Examples:
 * - 0.1.0 (local build 0)   -> 1_000_000
 * - 0.1.0 (CI build 12)     -> 1_000_012
 * - 0.2.0 (CI build 13)     -> 2_000_013
 * - 0.2.1 (CI build 14)     -> 2_010_014
 * - 1.0.0 (CI build 15)     -> 100_000_015
 */
object AppVersionLogic {

    private val SEMVER_REGEX = Regex("^v?(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)(-[0-9A-Za-z.-]+)?$")

    enum class BumpType { NONE, PATCH, MINOR, MAJOR }

    data class SemanticVersion(
        val major: Int,
        val minor: Int,
        val patch: Int,
        val preRelease: String = ""
    ) {
        val isBeta: Boolean
            get() = major == 0 || preRelease.isNotBlank()

        val baseName: String
            get() = "$major.$minor.$patch"

        val fullName: String
            get() = if (preRelease.isBlank()) baseName else "$baseName-$preRelease"

        fun bump(type: BumpType): SemanticVersion = when (type) {
            BumpType.NONE -> this
            BumpType.PATCH -> SemanticVersion(major, minor, patch + 1)
            BumpType.MINOR -> SemanticVersion(major, minor + 1, 0)
            BumpType.MAJOR -> SemanticVersion(major + 1, 0, 0)
        }

        fun toAndroidVersionCode(buildNumber: Int = 0): Int {
            require(major in 0..20) { "Major version must be in 0..20" }
            require(minor in 0..99) { "Minor version must be in 0..99" }
            require(patch in 0..99) { "Patch version must be in 0..99" }
            val clampedBuild = buildNumber.coerceIn(0, 9999)
            return (major * 100_000_000 + minor * 1_000_000 + patch * 10_000 + clampedBuild).coerceAtLeast(1)
        }
    }

    fun parse(raw: String): SemanticVersion {
        val trimmed = raw.trim()
        val match = SEMVER_REGEX.matchEntire(trimmed)
            ?: throw IllegalArgumentException("Invalid semantic version: '$raw'")
        val major = match.groupValues[1].toInt()
        val minor = match.groupValues[2].toInt()
        val patch = match.groupValues[3].toInt()
        val preRelease = match.groupValues[4].removePrefix("-")
        return SemanticVersion(major, minor, patch, preRelease)
    }

    fun formatDisplayLabel(versionName: String, versionCode: Int): String {
        val cleanName = versionName.trim().ifBlank { "0.1.0" }
        val parsed = runCatching { parse(cleanName) }.getOrNull()
        val betaTag = if (parsed?.major == 0 && !cleanName.contains("beta", ignoreCase = true)) " (Beta)" else ""
        return "KhataWise · v$cleanName$betaTag · Build $versionCode"
    }
}
