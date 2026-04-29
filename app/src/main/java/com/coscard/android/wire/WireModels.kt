package com.coscard.android.wire

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant

const val WIRE_SCHEMA_VERSION = 1
const val QR_TTL_SECONDS = 180L

@Serializable
enum class WireMessageType(val wireValue: String) {
    @SerialName("hello")
    HELLO("hello"),

    @SerialName("invite")
    INVITE("invite"),

    @SerialName("inviteAccepted")
    INVITE_ACCEPTED("inviteAccepted"),

    @SerialName("inviteRejected")
    INVITE_REJECTED("inviteRejected"),

    @SerialName("confirmationCode")
    CONFIRMATION_CODE("confirmationCode"),

    @SerialName("approvalState")
    APPROVAL_STATE("approvalState"),

    @SerialName("lightweightProfile")
    LIGHTWEIGHT_PROFILE("lightweightProfile"),

    @SerialName("ack")
    ACK("ack"),

    @SerialName("cancel")
    CANCEL("cancel"),

    @SerialName("error")
    ERROR("error")
}

@Serializable
data class WireEnvelopeTransport(
    val schemaVersion: Int,
    val messageType: WireMessageType,
    val exchangeId: String,
    @Serializable(with = InstantIso8601Serializer::class)
    val issuedAt: Instant,
    @Serializable(with = InstantIso8601Serializer::class)
    val expiresAt: Instant? = null,
    val payloadBase64: String,
    val checksum: String
)

data class WireEnvelope(
    val schemaVersion: Int,
    val messageType: WireMessageType,
    val exchangeId: String,
    val issuedAt: Instant,
    val expiresAt: Instant?,
    val payload: ByteArray,
    val checksum: String
)

@Serializable
data class LightweightProfilePayload(
    val ephemeralToken: String,
    val publicProfileId: String? = null,
    val displayName: String,
    val cosplayCharacterName: String? = null,
    val bioShort: String? = null,
    val primarySNSLabel: String? = null,
    val primarySNSURL: String? = null,
    val twitterURL: String? = null,
    val instagramURL: String? = null,
    val tiktokURL: String? = null,
    val profileVersion: Int = 1,
    val iconThumbnailData: String? = null,
    val businessCardImageData: String? = null
)

@Serializable
internal data class WireEnvelopeVersionProbe(val schemaVersion: Int)
