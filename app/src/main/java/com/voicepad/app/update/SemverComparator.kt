package com.voicepad.app.update

/**
 * Compares release version tags such as `"v1.2.0"`, `"1.3.0"`, or `"v1.3.0-beta.1"`.
 */
object SemverComparator {

    data class ParsedVersion(
        val major: Int,
        val minor: Int,
        val patch: Int,
        val preRelease: String? = null,
    ) : Comparable<ParsedVersion> {
        override fun compareTo(other: ParsedVersion): Int {
            if (major != other.major) return major.compareTo(other.major)
            if (minor != other.minor) return minor.compareTo(other.minor)
            if (patch != other.patch) return patch.compareTo(other.patch)
            return comparePreRelease(this.preRelease, other.preRelease)
        }
    }

    fun parse(raw: String): ParsedVersion? {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("+")
        if (cleaned.isEmpty()) return null

        val core = cleaned.substringBefore("-")
        val preRelease = if (cleaned.contains("-")) {
            cleaned.substringAfter("-").takeIf { it.isNotBlank() }
        } else {
            null
        }
        val parts = core.split(".")
        if (parts.isEmpty() || parts.size > 4) return null

        val major = parts.getOrNull(0)?.toIntOrNull()?.takeIf { it >= 0 } ?: return null
        val minor = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it >= 0 } ?: 0
        val patch = parts.getOrNull(2)?.toIntOrNull()?.takeIf { it >= 0 } ?: 0
        return ParsedVersion(major = major, minor = minor, patch = patch, preRelease = preRelease)
    }

    fun isNewerVersion(candidate: String, current: String): Boolean {
        val cand = parse(candidate) ?: return false
        val curr = parse(current) ?: return false
        return cand > curr
    }

    private fun comparePreRelease(a: String?, b: String?): Int {
        if (a == b) return 0
        if (a == null) return 1 // stable > pre-release
        if (b == null) return -1

        val aParts = a.split(".")
        val bParts = b.split(".")
        val maxLen = maxOf(aParts.size, bParts.size)
        for (i in 0 until maxLen) {
            val left = aParts.getOrNull(i) ?: return -1
            val right = bParts.getOrNull(i) ?: return 1
            if (left == right) continue
            val leftNum = left.toIntOrNull()
            val rightNum = right.toIntOrNull()
            return when {
                leftNum != null && rightNum != null -> leftNum.compareTo(rightNum)
                leftNum != null -> -1
                rightNum != null -> 1
                else -> left.compareTo(right)
            }
        }
        return 0
    }
}
