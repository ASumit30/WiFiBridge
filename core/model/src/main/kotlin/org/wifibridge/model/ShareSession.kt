package org.wifibridge.model

/**
 * Pure Kotlin session lifecycle; Phase 2 Android service must drive this
 * machine and close real sockets on STOPPING. No network operations here.
 */
enum class ShareStage {
    IDLE, CHECKING_WIFI, STARTING_LOCAL_LINK, WAITING_FOR_CLIENT,
    STARTING_PROXY, SHARING, STOPPING, FAILED
}

enum class ShareEvent {
    START_REQUESTED, WIFI_VALIDATED, WIFI_MISSING, LOCAL_LINK_READY,
    LOCAL_LINK_FAILED, CLIENT_CONNECTED, PROXY_READY, PROXY_FAILED,
    WIFI_LOST, VPN_DETECTED, PERMISSION_REVOKED, STOP_REQUESTED,
    CLEANUP_COMPLETE, RESET
}

object ShareSessionTransitions {
    private val active = setOf(
        ShareStage.CHECKING_WIFI, ShareStage.STARTING_LOCAL_LINK,
        ShareStage.WAITING_FOR_CLIENT, ShareStage.STARTING_PROXY, ShareStage.SHARING
    )

    /** Invalid transitions leave state unchanged; never imply connectivity. */
    fun next(current: ShareStage, event: ShareEvent): ShareStage = when {
        current in active && event in setOf(
            ShareEvent.WIFI_LOST, ShareEvent.VPN_DETECTED,
            ShareEvent.PERMISSION_REVOKED, ShareEvent.STOP_REQUESTED
        ) -> ShareStage.STOPPING
        current == ShareStage.IDLE && event == ShareEvent.START_REQUESTED -> ShareStage.CHECKING_WIFI
        current == ShareStage.CHECKING_WIFI && event == ShareEvent.WIFI_VALIDATED -> ShareStage.STARTING_LOCAL_LINK
        current == ShareStage.CHECKING_WIFI && event == ShareEvent.WIFI_MISSING -> ShareStage.STOPPING
        current == ShareStage.STARTING_LOCAL_LINK && event == ShareEvent.LOCAL_LINK_READY -> ShareStage.WAITING_FOR_CLIENT
        current == ShareStage.STARTING_LOCAL_LINK && event == ShareEvent.LOCAL_LINK_FAILED -> ShareStage.STOPPING
        current == ShareStage.WAITING_FOR_CLIENT && event == ShareEvent.CLIENT_CONNECTED -> ShareStage.STARTING_PROXY
        current == ShareStage.STARTING_PROXY && event == ShareEvent.PROXY_READY -> ShareStage.SHARING
        current == ShareStage.STARTING_PROXY && event == ShareEvent.PROXY_FAILED -> ShareStage.STOPPING
        current == ShareStage.STOPPING && event == ShareEvent.CLEANUP_COMPLETE -> ShareStage.IDLE
        current == ShareStage.FAILED && event == ShareEvent.RESET -> ShareStage.IDLE
        else -> current
    }
}
