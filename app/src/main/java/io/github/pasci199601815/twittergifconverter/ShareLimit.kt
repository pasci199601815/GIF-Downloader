package io.github.pasci199601815.twittergifconverter

/**
 * Android does not tell which app sent a share, so any app on the phone can send one. Shares above this limit, which
 * nobody reaches by hand, need a tap in the app. That stops such an app from filling the storage or blocking the user.
 */
class ShareLimit(private val now: () -> Long) {
    private val recent = ArrayDeque<Long>()

    @Synchronized
    fun allow(): Boolean {
        val time = now()
        while (recent.isNotEmpty() && time - recent.first() >= PERIOD_MS) recent.removeFirst()
        if (recent.size >= MAX) return false
        recent += time
        return true
    }

    companion object {
        const val MAX = 10
        const val PERIOD_MS = 60_000L
    }
}
