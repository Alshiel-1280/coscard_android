package com.coscard.android.wire

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.math.BigDecimal
import java.time.Clock
import java.time.Instant
import java.util.Base64
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalSerializationApi::class)
object WireMessageEncoder {
    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    fun encodeLightweightProfileQr(
        payload: LightweightProfilePayload,
        exchangeId: String = UUID.randomUUID().toString().uppercase(Locale.US),
        clock: Clock = Clock.systemUTC(),
        ttlSeconds: Long = QR_TTL_SECONDS
    ): String {
        val issuedAt = wireDate(clock.instant())
        val expiresAt = issuedAt.plusSeconds(ttlSeconds)
        val envelopeBytes = encodeEnvelope(
            messageType = WireMessageType.LIGHTWEIGHT_PROFILE,
            exchangeId = exchangeId,
            payload = payload,
            issuedAt = issuedAt,
            expiresAt = expiresAt
        )
        return Base64.getEncoder().encodeToString(envelopeBytes)
    }

    fun encodeEnvelope(
        messageType: WireMessageType,
        exchangeId: String,
        payload: LightweightProfilePayload,
        issuedAt: Instant,
        expiresAt: Instant? = null
    ): ByteArray {
        val snappedIssuedAt = wireDate(issuedAt)
        val snappedExpiresAt = expiresAt?.let(::wireDate)
        val payloadBytes = json.encodeToString(payload).toByteArray(Charsets.UTF_8)
        val normalizedExchangeId = normalizeUuidForWire(exchangeId)
        val checksum = makeChecksum(
            schemaVersion = WIRE_SCHEMA_VERSION,
            messageType = messageType,
            exchangeId = normalizedExchangeId,
            issuedAt = snappedIssuedAt,
            expiresAt = snappedExpiresAt,
            payload = payloadBytes
        )
        val transport = WireEnvelopeTransport(
            schemaVersion = WIRE_SCHEMA_VERSION,
            messageType = messageType,
            exchangeId = normalizedExchangeId,
            issuedAt = snappedIssuedAt,
            expiresAt = snappedExpiresAt,
            payloadBase64 = Base64.getEncoder().encodeToString(payloadBytes),
            checksum = checksum
        )
        return json.encodeToString(transport).toByteArray(Charsets.UTF_8)
    }

    fun decodeQrBase64(qrText: String): WireEnvelope {
        val raw = decodeBase64(qrText.trim())
        return decodeEnvelope(raw)
    }

    fun decodeEnvelope(data: ByteArray): WireEnvelope {
        val jsonText = data.toString(Charsets.UTF_8)
        val schemaVersion = try {
            json.decodeFromString(WireEnvelopeVersionProbe.serializer(), jsonText).schemaVersion
        } catch (error: Throwable) {
            throw CosCardWireException(CosCardWireException.Reason.InvalidPayload, error)
        }

        if (schemaVersion < 1) {
            throw CosCardWireException(CosCardWireException.Reason.InvalidPayload)
        }
        if (schemaVersion > WIRE_SCHEMA_VERSION) {
            throw CosCardWireException(CosCardWireException.Reason.UnsupportedSchemaVersion)
        }

        val transport = try {
            json.decodeFromString(WireEnvelopeTransport.serializer(), jsonText)
        } catch (error: Throwable) {
            throw CosCardWireException(CosCardWireException.Reason.InvalidPayload, error)
        }

        val payload = decodeBase64(transport.payloadBase64)
        val expected = makeChecksum(
            schemaVersion = transport.schemaVersion,
            messageType = transport.messageType,
            exchangeId = normalizeUuidForWire(transport.exchangeId),
            issuedAt = transport.issuedAt,
            expiresAt = transport.expiresAt,
            payload = payload
        )
        if (expected != transport.checksum) {
            throw CosCardWireException(CosCardWireException.Reason.ChecksumMismatch)
        }

        validateJsonPayload(payload)
        return WireEnvelope(
            schemaVersion = transport.schemaVersion,
            messageType = transport.messageType,
            exchangeId = normalizeUuidForWire(transport.exchangeId),
            issuedAt = transport.issuedAt,
            expiresAt = transport.expiresAt,
            payload = payload,
            checksum = transport.checksum
        )
    }

    fun decodeLightweightProfilePayload(envelope: WireEnvelope): LightweightProfilePayload {
        if (envelope.messageType != WireMessageType.LIGHTWEIGHT_PROFILE) {
            throw CosCardWireException(CosCardWireException.Reason.InvalidPayload)
        }
        return try {
            json.decodeFromString(
                LightweightProfilePayload.serializer(),
                envelope.payload.toString(Charsets.UTF_8)
            )
        } catch (error: Throwable) {
            throw CosCardWireException(CosCardWireException.Reason.InvalidPayload, error)
        }
    }

    fun ensureEnvelopeNotExpired(envelope: WireEnvelope, now: Instant = Instant.now()) {
        val expiresAt = envelope.expiresAt ?: return
        if (expiresAt.isBefore(now)) {
            throw CosCardWireException(CosCardWireException.Reason.EnvelopeExpired)
        }
    }

    fun makeChecksum(
        schemaVersion: Int,
        messageType: WireMessageType,
        exchangeId: String,
        issuedAt: Instant,
        expiresAt: Instant?,
        payload: ByteArray
    ): String {
        val expiresPart = expiresAt?.swiftEpochString().orEmpty()
        val parts = listOf(
            schemaVersion.toString(),
            messageType.wireValue,
            normalizeUuidForWire(exchangeId),
            issuedAt.swiftEpochString(),
            expiresPart,
            Checksum.sha256Hex(payload)
        )
        return Checksum.sha256Hex(parts.joinToString(separator = "|"))
    }

    fun wireDate(instant: Instant): Instant = Instant.ofEpochSecond(instant.epochSecond)

    fun normalizeUuidForWire(value: String): String =
        UUID.fromString(value).toString().uppercase(Locale.US)

    private fun decodeBase64(value: String): ByteArray =
        try {
            Base64.getDecoder().decode(value)
        } catch (error: Throwable) {
            throw CosCardWireException(CosCardWireException.Reason.InvalidPayload, error)
        }

    private fun validateJsonPayload(payload: ByteArray) {
        try {
            json.parseToJsonElement(payload.toString(Charsets.UTF_8))
        } catch (error: Throwable) {
            throw CosCardWireException(CosCardWireException.Reason.InvalidPayload, error)
        }
    }

    private fun Instant.swiftEpochString(): String {
        if (nano == 0) return "$epochSecond.0"
        val seconds = BigDecimal(epochSecond)
        val fraction = BigDecimal(nano).divide(BigDecimal(1_000_000_000))
        return seconds.add(fraction).stripTrailingZeros().toPlainString()
    }
}
