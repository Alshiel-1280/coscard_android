package com.coscard.android.wire

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Base64

class WireMessageEncoderCompatibilityTest {
    @Test
    fun decodeEnvelope_acceptsIosFormatLightweightProfileFixture() {
        val envelope = WireMessageEncoder.decodeEnvelope(IOS_LIGHTWEIGHT_PROFILE_FIXTURE.toByteArray(Charsets.UTF_8))
        val payload = WireMessageEncoder.decodeLightweightProfilePayload(envelope)

        assertEquals(1, envelope.schemaVersion)
        assertEquals(WireMessageType.LIGHTWEIGHT_PROFILE, envelope.messageType)
        assertEquals("11111111-2222-3333-4444-555555555555", envelope.exchangeId)
        assertEquals(Instant.parse("2023-11-14T22:13:20Z"), envelope.issuedAt)
        assertEquals(Instant.parse("2023-11-14T22:16:20Z"), envelope.expiresAt)
        assertEquals("ios-token-1", payload.ephemeralToken)
        assertEquals("pub-ios-1", payload.publicProfileId)
        assertEquals("iOS Fixture", payload.displayName)
        assertEquals("Hero", payload.cosplayCharacterName)
        assertEquals("hello", payload.bioShort)
        assertEquals("X", payload.primarySNSLabel)
        assertEquals("ios_x", payload.primarySNSURL)
        assertEquals("ios_x", payload.twitterURL)
        assertEquals("ios_ig", payload.instagramURL)
        assertEquals("ios_tt", payload.tiktokURL)
        assertEquals(7, payload.profileVersion)
        assertNull(payload.iconThumbnailData)
        assertEquals("AQID", payload.businessCardImageData)
    }

    @Test
    fun decodeQrBase64_acceptsIosQrStringLayer() {
        val qrText = Base64.getEncoder()
            .encodeToString(IOS_LIGHTWEIGHT_PROFILE_FIXTURE.toByteArray(Charsets.UTF_8))

        val envelope = WireMessageEncoder.decodeQrBase64(qrText)
        val payload = WireMessageEncoder.decodeLightweightProfilePayload(envelope)

        assertEquals(WireMessageType.LIGHTWEIGHT_PROFILE, envelope.messageType)
        assertEquals("iOS Fixture", payload.displayName)
    }

    @Test
    fun encodeLightweightProfileQr_androidGeneratedPayloadDecodes() {
        val payload = LightweightProfilePayload(
            ephemeralToken = "android-token-1",
            publicProfileId = "pub-android-1",
            displayName = "Android Fixture",
            cosplayCharacterName = "Mage",
            bioShort = "bio",
            primarySNSLabel = "Instagram",
            primarySNSURL = "android_ig",
            twitterURL = "android_x",
            instagramURL = "android_ig",
            tiktokURL = "android_tt",
            profileVersion = 3,
            iconThumbnailData = "AAE=",
            businessCardImageData = "AQID"
        )
        val clock = Clock.fixed(Instant.parse("2023-11-14T22:13:20Z"), ZoneOffset.UTC)

        val qrText = WireMessageEncoder.encodeLightweightProfileQr(
            payload = payload,
            exchangeId = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee",
            clock = clock,
            ttlSeconds = 180
        )
        val envelope = WireMessageEncoder.decodeQrBase64(qrText)
        val decodedPayload = WireMessageEncoder.decodeLightweightProfilePayload(envelope)

        assertEquals(WireMessageType.LIGHTWEIGHT_PROFILE, envelope.messageType)
        assertEquals("AAAAAAAA-BBBB-CCCC-DDDD-EEEEEEEEEEEE", envelope.exchangeId)
        assertEquals(Instant.parse("2023-11-14T22:13:20Z"), envelope.issuedAt)
        assertEquals(Instant.parse("2023-11-14T22:16:20Z"), envelope.expiresAt)
        assertEquals(payload, decodedPayload)
        assertNotNull(Base64.getDecoder().decode(qrText))
    }

    @Test
    fun decodeEnvelope_rejectsChecksumMismatch() {
        val error = assertThrows(CosCardWireException::class.java) {
            WireMessageEncoder.decodeEnvelope(
                IOS_LIGHTWEIGHT_PROFILE_FIXTURE
                    .replace(
                        "b28f8f5bf91764fdaf16ba7b9c39e0bd9dbc5f70d960baa301a210bed6b5a011",
                        "bad-checksum"
                    )
                    .toByteArray(Charsets.UTF_8)
            )
        }

        assertEquals(CosCardWireException.Reason.ChecksumMismatch, error.reason)
    }

    @Test
    fun ensureEnvelopeNotExpired_rejectsExpiredEnvelope() {
        val envelope = WireMessageEncoder.decodeEnvelope(IOS_LIGHTWEIGHT_PROFILE_FIXTURE.toByteArray(Charsets.UTF_8))

        val error = assertThrows(CosCardWireException::class.java) {
            WireMessageEncoder.ensureEnvelopeNotExpired(
                envelope,
                now = Instant.parse("2023-11-14T22:16:21Z")
            )
        }

        assertEquals(CosCardWireException.Reason.EnvelopeExpired, error.reason)
    }

    @Test
    fun decodeEnvelope_rejectsFutureSchemaBeforeCurrentTransportShape() {
        val error = assertThrows(CosCardWireException::class.java) {
            WireMessageEncoder.decodeEnvelope("""{"schemaVersion":2}""".toByteArray(Charsets.UTF_8))
        }

        assertEquals(CosCardWireException.Reason.UnsupportedSchemaVersion, error.reason)
    }

    @Test
    fun decodeLightweightProfilePayload_acceptsLegacyPayloadWithoutDedicatedSnsFields() {
        val payload = WireMessageEncoder.json.decodeFromString(
            LightweightProfilePayload.serializer(),
            """
            {
              "ephemeralToken": "legacy-token",
              "publicProfileId": "pub-legacy-1",
              "displayName": "Legacy",
              "bioShort": null,
              "primarySNSLabel": "X",
              "primarySNSURL": "legacy_x",
              "profileVersion": 1,
              "iconThumbnailData": null
            }
            """.trimIndent()
        )

        assertEquals("legacy_x", payload.primarySNSURL)
        assertNull(payload.twitterURL)
        assertNull(payload.instagramURL)
        assertNull(payload.tiktokURL)
        assertNull(payload.cosplayCharacterName)
        assertNull(payload.businessCardImageData)
    }

    private companion object {
        private const val IOS_LIGHTWEIGHT_PROFILE_FIXTURE =
            """{"schemaVersion":1,"messageType":"lightweightProfile","exchangeId":"11111111-2222-3333-4444-555555555555","issuedAt":"2023-11-14T22:13:20Z","expiresAt":"2023-11-14T22:16:20Z","payloadBase64":"eyJlcGhlbWVyYWxUb2tlbiI6Imlvcy10b2tlbi0xIiwicHVibGljUHJvZmlsZUlkIjoicHViLWlvcy0xIiwiZGlzcGxheU5hbWUiOiJpT1MgRml4dHVyZSIsImNvc3BsYXlDaGFyYWN0ZXJOYW1lIjoiSGVybyIsImJpb1Nob3J0IjoiaGVsbG8iLCJwcmltYXJ5U05TTGFiZWwiOiJYIiwicHJpbWFyeVNOU1VSTCI6Imlvc194IiwidHdpdHRlclVSTCI6Imlvc194IiwiaW5zdGFncmFtVVJMIjoiaW9zX2lnIiwidGlrdG9rVVJMIjoiaW9zX3R0IiwicHJvZmlsZVZlcnNpb24iOjcsImljb25UaHVtYm5haWxEYXRhIjpudWxsLCJidXNpbmVzc0NhcmRJbWFnZURhdGEiOiJBUUlEIn0=","checksum":"b28f8f5bf91764fdaf16ba7b9c39e0bd9dbc5f70d960baa301a210bed6b5a011"}"""
    }
}
