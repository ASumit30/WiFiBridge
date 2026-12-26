package org.wifibridge.model

/**
 * Allows short validation gaps during Android STA/AP concurrency transitions.
 * This policy delays LOCAL HOTSPOT teardown, not internet forwarding: proxy
 * egress must independently fail closed immediately when Wi-Fi is unavailable.
 */
class UpstreamTransitionPolicy(private val graceMs: Long = 8_000L) {
    enum class Result { STABLE, RECOVERING, EXPIRED, HARD_FAILURE }

    private var firstUnstableAtMs: Long? = null

    fun observe(nowMs: Long, stable: Boolean, hardFailure: Boolean = false): Result {
        if (hardFailure) {
            firstUnstableAtMs = null
            return Result.HARD_FAILURE
        }
        if (stable) {
            firstUnstableAtMs = null
            return Result.STABLE
        }
        val started = firstUnstableAtMs ?: nowMs.also { firstUnstableAtMs = it }
        return if (nowMs - started >= graceMs) Result.EXPIRED else Result.RECOVERING
    }

    fun reset() { firstUnstableAtMs = null }
}
