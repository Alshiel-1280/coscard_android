package com.coscard.android.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant
import java.util.UUID

@Entity(tableName = "user_profiles")
data class UserProfileEntity(
    @PrimaryKey val id: String = CURRENT_USER_PROFILE_ID,
    val displayName: String,
    val cosplayCharacterName: String? = null,
    val bio: String? = null,
    val primarySNSLabel: String? = null,
    val primarySNSURL: String? = null,
    val twitterURL: String? = null,
    val instagramURL: String? = null,
    val tiktokURL: String? = null,
    val iconThumbnailData: ByteArray? = null,
    val businessCardImageData: ByteArray? = null,
    val visibilityLevel: String = "public",
    val profileVersion: Int = 1,
    val publicProfileId: String? = null,
    val createdAtEpochMillis: Long = Instant.now().toEpochMilli(),
    val updatedAtEpochMillis: Long = Instant.now().toEpochMilli()
)

@Entity(
    tableName = "peer_contacts",
    indices = [
        Index(value = ["localPeerKey"], unique = true),
        Index(value = ["publicProfileId"], unique = true),
        Index(value = ["isBlocked"]),
        Index(value = ["isHidden", "lastMetAtEpochMillis"])
    ]
)
data class PeerContactEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val localPeerKey: String,
    val publicProfileId: String? = null,
    val latestDisplayName: String,
    val latestCosplayCharacterName: String? = null,
    val latestBio: String? = null,
    val latestSNSLabel: String? = null,
    val latestSNSURL: String? = null,
    val latestTwitterURL: String? = null,
    val latestInstagramURL: String? = null,
    val latestTiktokURL: String? = null,
    val latestIconThumbnailData: ByteArray? = null,
    val latestBusinessCardImageData: ByteArray? = null,
    val firstMetAtEpochMillis: Long = Instant.now().toEpochMilli(),
    val lastMetAtEpochMillis: Long = Instant.now().toEpochMilli(),
    val lastEventTag: String? = null,
    val memo: String? = null,
    val isBlocked: Boolean = false,
    val isHidden: Boolean = false,
    val lastReceivedProfileVersion: Int? = null,
    val createdAtEpochMillis: Long = Instant.now().toEpochMilli(),
    val updatedAtEpochMillis: Long = Instant.now().toEpochMilli()
)

@Entity(
    tableName = "exchange_sessions",
    indices = [Index(value = ["peerContactId"])]
)
data class ExchangeSessionEntity(
    @PrimaryKey val id: String,
    val startedAtEpochMillis: Long = Instant.now().toEpochMilli(),
    val endedAtEpochMillis: Long? = null,
    val state: String = "idle",
    val result: String? = null,
    val failureReason: String? = null,
    val transport: String = "qr",
    val confirmationCode: String? = null,
    val peerPreviewName: String? = null,
    val peerPreviewIconData: ByteArray? = null,
    val eventTag: String? = null,
    val createdAtEpochMillis: Long = Instant.now().toEpochMilli(),
    val peerContactId: String? = null
)

@Entity(
    tableName = "exchange_tokens",
    indices = [Index(value = ["tokenValue"], unique = true)]
)
data class ExchangeTokenEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val tokenValue: String,
    val direction: String,
    val issuedAtEpochMillis: Long = Instant.now().toEpochMilli(),
    val expiresAtEpochMillis: Long = Instant.now().plusSeconds(180).toEpochMilli(),
    val isConsumed: Boolean = false,
    val linkedSessionId: String? = null,
    val linkedPeerContactId: String? = null
)

@Entity(
    tableName = "lightweight_profile_snapshots",
    indices = [Index(value = ["ownerReferenceId"])]
)
data class LightweightProfileSnapshotEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val ownerType: String = "peer",
    val ownerReferenceId: String? = null,
    val displayName: String,
    val cosplayCharacterName: String? = null,
    val bio: String? = null,
    val primarySNSLabel: String? = null,
    val primarySNSURL: String? = null,
    val twitterURL: String? = null,
    val instagramURL: String? = null,
    val tiktokURL: String? = null,
    val iconThumbnailData: ByteArray? = null,
    val businessCardImageData: ByteArray? = null,
    val profileVersion: Int = 1,
    val capturedAtEpochMillis: Long = Instant.now().toEpochMilli()
)

@Entity(tableName = "business_card_history")
data class BusinessCardHistoryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val cosplayCharacterName: String? = null,
    val businessCardImageData: ByteArray? = null,
    val createdAtEpochMillis: Long = Instant.now().toEpochMilli()
)

const val CURRENT_USER_PROFILE_ID = "current"
