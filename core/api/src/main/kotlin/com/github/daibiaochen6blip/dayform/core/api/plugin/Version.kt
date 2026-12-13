package com.github.daibiaochen6blip.dayform.core.api.plugin

/**
 * 语义化版本 MAJOR.MINOR.PATCH，用于插件版本与内核版本兼容性检查。
 */
data class Version(
    val major: Int,
    val minor: Int,
    val patch: Int,
) : Comparable<Version> {

    override fun compareTo(other: Version): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        return patch.compareTo(other.patch)
    }

    override fun toString(): String = "$major.$minor.$patch"

    companion object {
        val KERNEL: Version = Version(1, 0, 0)

        fun parse(raw: String): Version {
            val normalized = raw.trim().substringBefore('-').substringBefore('+')
            val parts = normalized.split('.')
            require(parts.size == 3) { "非法的版本号: $raw" }
            return Version(parts[0].toInt(), parts[1].toInt(), parts[2].toInt())
        }
    }
}
