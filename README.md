# CosCard Android QR MVP

Android prototype for CosCard QR-compatible exchange.

## Scope

- Kotlin + Jetpack Compose
- Room for local profiles, peer contacts, exchange sessions, tokens, and card history
- Preferences DataStore for stable public profile ID
- ZXing QR generation
- CameraX + ML Kit Barcode Scanning for QR reading
- kotlinx.serialization wire compatibility with the iOS `WireEnvelopeTransport`

The MVP intentionally does not implement MPC/nearby exchange. QR payloads omit image data (`iconThumbnailData` and `businessCardImageData`) to match the current iOS QR flow.

## Wire Format

QR text is:

```text
Base64(UTF-8 JSON WireEnvelopeTransport)
```

`WireEnvelopeTransport` uses:

- `schemaVersion`
- `messageType`
- `exchangeId`
- `issuedAt`
- `expiresAt`
- `payloadBase64`
- `checksum`

The checksum is:

```text
sha256Hex(
  "schemaVersion|messageType|EXCHANGE_UUID|issuedAtEpoch.0|expiresAtEpoch.0|sha256Hex(payloadBytes)"
)
```

Dates in JSON are ISO-8601 UTC strings. Dates used for checksum are floored to whole seconds and formatted like Swift `String(Double)`, for example `1700000000.0`.
