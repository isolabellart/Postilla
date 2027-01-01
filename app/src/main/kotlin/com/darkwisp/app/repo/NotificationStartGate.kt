package com.darkwisp.app.repo

/**
 * Owns the start/stop handshake; caller serializes access with the controller lock.
 * A pending foreground start must reach the service before stop is allowed.
 */
internal class NotificationStartGate {
    enum class Request { NONE, START_FOREGROUND, REFRESH, STOP }

    private var pending = false
    private var running = false

    fun request(enabled: Boolean): Request {
        if (pending) return Request.NONE
        if (!enabled) return Request.STOP
        pending = true
        return if (running) Request.REFRESH else Request.START_FOREGROUND
    }

    fun coldFallback() { running = false }
    fun failed() { pending = false }

    fun delivered(promoted: Boolean) {
        pending = false
        running = promoted
    }

    // A newer accepted request may survive the destruction of the old instance.
    fun destroyed() { running = false }
}
