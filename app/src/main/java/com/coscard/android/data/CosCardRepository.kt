package com.coscard.android.data

import com.coscard.android.util.LocalPeerKey
import com.coscard.android.util.ProfileValidation.cleanOptional
import com.coscard.android.wire.CosCardWireException
import com.coscard.android.wire.LightweightProfilePayload
import com.coscard.android.wire.QR_TTL_SECONDS
import com.coscard.android.wire.WireEnvelope
import com.coscard.android.wire.WireMessageEncoder
import kotlinx.coroutines.flow.Flow
import java.time.Clock
import java.time.Instant
import java.util.Locale
import java.util.UUID

data class ProfileDraft(
    val displayName: String,
    val cosplayCharacterName: String?,
    val twitterURL: String?,
    val instagramURL: String?,
    val tiktokURL: String?,
    val iconThumbnailData: ByteArray?,
    val businessCardImageData: ByteArray?
)

data class OutgoingQr(
    val qrText: String,
    val exchangeId: String,
    val expiresAt: Instant
)

data class ScannedExchange(
    val envelope: WireEnvelope,
    val payload: LightweightProfilePayload,
    val localPeerKey: String,
    val isDuplicate: Boolean
)

class CosCardRepository(
    private val profileDao: ProfileDao,
    private val peerDao: PeerDao,
    private val sessionDao: ExchangeSessionDao,
    private val tokenDao: TokenDao,
    private val settingsStore: SettingsStore,
    private val clock: Clock = Clock.systemUTC()
) {
    fun observeProfile(): Flow<UserProfileEntity?> = profileDao.observeProfile()

    fun observePeers(): Flow<List<PeerContactEntity>> = peerDao.observeVisiblePeers()

    fun observeBusinessCardHistory(): Flow<List<BusinessCardHistoryEntity>> =
        profileDao.observeBusinessCardHistory()

    fun observeSessionsForPeer(peerId: String): Flow<List<ExchangeSessionEntity>> =
        sessionDao.observeSessionsForPeer(peerId)

    suspend fun getPeer(peerId: String): PeerContactEntity? = peerDao.getPeer(peerId)

    suspend fun saveProfile(draft: ProfileDraft): UserProfileEntity {
        val now = clock.instant().toEpochMilli()
        val existing = profileDao.getProfile()
        val publicId = existing?.publicProfileId?.takeIf { it.isNotBlank() }
            ?: settingsStore.ensurePublicProfileId()
        val primary = primarySns(draft)
        val next = UserProfileEntity(
            displayName = draft.displayName.trim(),
            cosplayCharacterName = cleanOptional(draft.cosplayCharacterName),
            primarySNSLabel = primary?.first,
            primarySNSURL = primary?.second,
            twitterURL = cleanOptional(draft.twitterURL),
            instagramURL = cleanOptional(draft.instagramURL),
            tiktokURL = cleanOptional(draft.tiktokURL),
            iconThumbnailData = draft.iconThumbnailData,
            businessCardImageData = draft.businessCardImageData,
            profileVersion = (existing?.profileVersion ?: 0) + 1,
            publicProfileId = publicId,
            createdAtEpochMillis = existing?.createdAtEpochMillis ?: now,
            updatedAtEpochMillis = now
        )
        profileDao.upsertProfile(next)
        if (draft.businessCardImageData != null && !sameBytes(
                draft.businessCardImageData,
                existing?.businessCardImageData
            )
        ) {
            profileDao.insertBusinessCardHistory(
                BusinessCardHistoryEntity(
                    cosplayCharacterName = next.cosplayCharacterName,
                    businessCardImageData = draft.businessCardImageData,
                    createdAtEpochMillis = now
                )
            )
        }
        return next
    }

    suspend fun createOutgoingQr(): OutgoingQr {
        val profile = profileDao.getProfile()
            ?: throw IllegalStateException("profileMissing")
        val exchangeId = UUID.randomUUID().toString().uppercase(Locale.US)
        sessionDao.insertIgnore(
            ExchangeSessionEntity(
                id = exchangeId,
                state = "exchanging",
                transport = "qr",
                startedAtEpochMillis = clock.instant().toEpochMilli()
            )
        )
        val token = issueOutgoingToken(exchangeId)
        val publicId = ensurePublicProfileIdOnProfile(profile)
        val payload = LightweightProfilePayload(
            ephemeralToken = token,
            publicProfileId = publicId,
            displayName = profile.displayName,
            cosplayCharacterName = profile.cosplayCharacterName,
            bioShort = null,
            primarySNSLabel = profile.primarySNSLabel,
            primarySNSURL = profile.primarySNSURL,
            twitterURL = profile.twitterURL,
            instagramURL = profile.instagramURL,
            tiktokURL = profile.tiktokURL,
            profileVersion = profile.profileVersion,
            iconThumbnailData = null,
            businessCardImageData = null
        )
        val issuedAt = WireMessageEncoder.wireDate(clock.instant())
        val qr = WireMessageEncoder.encodeLightweightProfileQr(
            payload = payload,
            exchangeId = exchangeId,
            clock = Clock.fixed(issuedAt, java.time.ZoneOffset.UTC),
            ttlSeconds = QR_TTL_SECONDS
        )
        return OutgoingQr(
            qrText = qr,
            exchangeId = exchangeId,
            expiresAt = issuedAt.plusSeconds(QR_TTL_SECONDS)
        )
    }

    suspend fun decodeScannedQr(qrText: String): ScannedExchange {
        val envelope = WireMessageEncoder.decodeQrBase64(qrText)
        WireMessageEncoder.ensureEnvelopeNotExpired(envelope, clock.instant())
        val payload = WireMessageEncoder.decodeLightweightProfilePayload(envelope)
        if (tokenDao.existsByValue(payload.ephemeralToken)) {
            throw CosCardWireException(CosCardWireException.Reason.TokenAlreadyUsed)
        }
        val localPeerKey = LocalPeerKey.make(payload)
        if (peerDao.isBlockedLocalPeerKey(localPeerKey)) {
            throw IllegalStateException("blockedPeer")
        }
        val publicId = normalizePublicProfileId(payload.publicProfileId)
        val duplicate = publicId?.let { peerDao.existsByPublicProfileId(it) } == true ||
            peerDao.existsByLocalPeerKey(localPeerKey)
        return ScannedExchange(
            envelope = envelope,
            payload = payload,
            localPeerKey = localPeerKey,
            isDuplicate = duplicate
        )
    }

    suspend fun saveScannedExchange(
        scanned: ScannedExchange,
        memo: String?,
        eventTag: String?,
        skipDuplicate: Boolean = false
    ): PeerContactEntity? {
        val inserted = tokenDao.insertIgnore(
            ExchangeTokenEntity(
                tokenValue = scanned.payload.ephemeralToken,
                direction = "incoming",
                issuedAtEpochMillis = scanned.envelope.issuedAt.toEpochMilli(),
                expiresAtEpochMillis = scanned.envelope.expiresAt?.toEpochMilli()
                    ?: clock.instant().plusSeconds(QR_TTL_SECONDS).toEpochMilli(),
                isConsumed = true,
                linkedSessionId = scanned.envelope.exchangeId
            )
        )
        if (inserted == -1L) {
            throw CosCardWireException(CosCardWireException.Reason.TokenAlreadyUsed)
        }
        sessionDao.insertIgnore(
            ExchangeSessionEntity(
                id = scanned.envelope.exchangeId,
                state = "saving",
                transport = "qr",
                peerPreviewName = scanned.payload.displayName,
                startedAtEpochMillis = scanned.envelope.issuedAt.toEpochMilli()
            )
        )
        if (skipDuplicate && scanned.isDuplicate) {
            sessionDao.complete(
                id = scanned.envelope.exchangeId,
                state = "succeeded",
                result = "skippedDuplicate",
                failureReason = null,
                confirmationCode = null,
                eventTag = eventTag,
                peerContactId = null,
                endedAt = clock.instant().toEpochMilli()
            )
            return null
        }

        val peer = upsertPeer(scanned, memo, eventTag)
        tokenDao.markConsumed(
            tokenValue = scanned.payload.ephemeralToken,
            sessionId = scanned.envelope.exchangeId,
            peerContactId = peer.id
        )
        sessionDao.complete(
            id = scanned.envelope.exchangeId,
            state = "succeeded",
            result = if (scanned.isDuplicate) "updatedDuplicate" else "saved",
            failureReason = null,
            confirmationCode = null,
            eventTag = eventTag,
            peerContactId = peer.id,
            endedAt = clock.instant().toEpochMilli()
        )
        return peer
    }

    suspend fun updatePeerMemo(peerId: String, memo: String?) {
        peerDao.updateMemo(peerId, cleanOptional(memo), clock.instant().toEpochMilli())
    }

    suspend fun setPeerBlocked(peerId: String, blocked: Boolean) {
        peerDao.updateBlocked(peerId, blocked, clock.instant().toEpochMilli())
    }

    suspend fun setPeerHidden(peerId: String, hidden: Boolean) {
        peerDao.updateHidden(peerId, hidden, clock.instant().toEpochMilli())
    }

    private suspend fun ensurePublicProfileIdOnProfile(profile: UserProfileEntity): String {
        profile.publicProfileId?.takeIf { it.isNotBlank() }?.let { return it }
        val generated = settingsStore.ensurePublicProfileId()
        profileDao.updatePublicProfileId(generated, clock.instant().toEpochMilli())
        return generated
    }

    private suspend fun issueOutgoingToken(exchangeId: String): String {
        tokenDao.deleteExpiredUnconsumed(clock.instant().toEpochMilli())
        while (true) {
            val token = UUID.randomUUID().toString().uppercase(Locale.US)
            val inserted = tokenDao.insertIgnore(
                ExchangeTokenEntity(
                    tokenValue = token,
                    direction = "outgoing",
                    issuedAtEpochMillis = clock.instant().toEpochMilli(),
                    expiresAtEpochMillis = clock.instant().plusSeconds(QR_TTL_SECONDS).toEpochMilli(),
                    linkedSessionId = exchangeId
                )
            )
            if (inserted != -1L) return token
        }
    }

    private suspend fun upsertPeer(
        scanned: ScannedExchange,
        memo: String?,
        eventTag: String?
    ): PeerContactEntity {
        val now = clock.instant().toEpochMilli()
        val payload = scanned.payload
        val publicId = normalizePublicProfileId(payload.publicProfileId)
        val existing = publicId?.let { peerDao.getPeerByPublicProfileId(it) }
            ?: peerDao.getPeerByLocalPeerKey(scanned.localPeerKey)
        val next = if (existing == null) {
            PeerContactEntity(
                localPeerKey = scanned.localPeerKey,
                publicProfileId = publicId,
                latestDisplayName = payload.displayName,
                latestCosplayCharacterName = payload.cosplayCharacterName,
                latestBio = payload.bioShort,
                latestSNSLabel = payload.primarySNSLabel,
                latestSNSURL = payload.primarySNSURL,
                latestTwitterURL = payload.twitterURL,
                latestInstagramURL = payload.instagramURL,
                latestTiktokURL = payload.tiktokURL,
                firstMetAtEpochMillis = now,
                lastMetAtEpochMillis = now,
                lastEventTag = cleanOptional(eventTag),
                memo = cleanOptional(memo),
                lastReceivedProfileVersion = payload.profileVersion,
                createdAtEpochMillis = now,
                updatedAtEpochMillis = now
            )
        } else {
            existing.copy(
                publicProfileId = publicId ?: existing.publicProfileId,
                latestDisplayName = payload.displayName,
                latestCosplayCharacterName = payload.cosplayCharacterName,
                latestBio = payload.bioShort,
                latestSNSLabel = payload.primarySNSLabel,
                latestSNSURL = payload.primarySNSURL,
                latestTwitterURL = payload.twitterURL,
                latestInstagramURL = payload.instagramURL,
                latestTiktokURL = payload.tiktokURL,
                lastMetAtEpochMillis = now,
                lastEventTag = cleanOptional(eventTag) ?: existing.lastEventTag,
                memo = cleanOptional(memo) ?: existing.memo,
                lastReceivedProfileVersion = payload.profileVersion,
                updatedAtEpochMillis = now
            )
        }
        peerDao.upsertPeer(next)
        peerDao.insertSnapshot(
            LightweightProfileSnapshotEntity(
                ownerReferenceId = next.id,
                displayName = payload.displayName,
                cosplayCharacterName = payload.cosplayCharacterName,
                bio = payload.bioShort,
                primarySNSLabel = payload.primarySNSLabel,
                primarySNSURL = payload.primarySNSURL,
                twitterURL = payload.twitterURL,
                instagramURL = payload.instagramURL,
                tiktokURL = payload.tiktokURL,
                profileVersion = payload.profileVersion,
                capturedAtEpochMillis = now
            )
        )
        return next
    }

    private fun primarySns(draft: ProfileDraft): Pair<String, String>? =
        cleanOptional(draft.twitterURL)?.let { "X" to it }
            ?: cleanOptional(draft.instagramURL)?.let { "Instagram" to it }
            ?: cleanOptional(draft.tiktokURL)?.let { "TikTok" to it }

    private fun sameBytes(left: ByteArray?, right: ByteArray?): Boolean =
        left === right || (left != null && right != null && left.contentEquals(right))

    private fun normalizePublicProfileId(publicProfileId: String?): String? =
        publicProfileId?.trim()?.takeIf { it.isNotBlank() }?.lowercase(Locale.US)
}
