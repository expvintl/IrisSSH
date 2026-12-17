package dev.iris.ssh.core.model

enum class ConnectionState {
    DISCONNECTED,
    CONNECTING,
    VERIFYING_HOST_KEY,
    AUTHENTICATING,
    CONNECTED,
    RECONNECTING,
    FAILED,
}

