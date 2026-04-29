package com.coscard.android.util

import com.coscard.android.wire.Checksum
import com.coscard.android.wire.LightweightProfilePayload

object LocalPeerKey {
    fun make(profile: LightweightProfilePayload): String {
        val publicId = profile.publicProfileId?.trimmedCoscard()?.lowercase().orEmpty()
        if (publicId.isNotEmpty()) {
            val source = listOf("pid", publicId, profile.profileVersion.toString()).joinToString("|")
            return Checksum.sha256Hex(source).take(40)
        }

        val source = listOf(
            "legacy",
            profile.profileVersion.toString(),
            profile.displayName.normalizedForPeerKey(),
            (profile.primarySNSURL ?: "").normalizedSnsForPeerKey(),
            Checksum.sha256Hex(ByteArray(0))
        ).joinToString("|")
        return Checksum.sha256Hex(source).take(40)
    }
}
