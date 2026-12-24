package io.github.pasci199601815.gifdownloader.update

import kotlinx.serialization.Serializable

@Serializable
data class Version(val major: Int, val minor: Int, val bugfix: Int) : Comparable<Version> {
    override fun compareTo(other: Version) = compareValuesBy(this, other, Version::major, Version::minor, Version::bugfix)

    override fun toString() = "$major.$minor.$bugfix"

    companion object {
        private val pattern = Regex("""v?(\d{1,6})\.(\d{1,6})\.(\d{1,6})""")

        /** Accepts `1.2.3` and the tag form `v1.2.3`. */
        fun parse(text: String): Version? = pattern.matchEntire(text)?.destructured?.let { (major, minor, bugfix) ->
            Version(major.toInt(), minor.toInt(), bugfix.toInt())
        }
    }
}
