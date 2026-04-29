package com.coscard.android.wire

class CosCardWireException(
    val reason: Reason,
    cause: Throwable? = null
) : IllegalArgumentException(reason.name, cause) {
    enum class Reason {
        InvalidPayload,
        ChecksumMismatch,
        UnsupportedSchemaVersion,
        EnvelopeExpired,
        TokenAlreadyUsed
    }
}
