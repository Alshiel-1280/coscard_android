package com.coscard.android.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM user_profiles WHERE id = :id LIMIT 1")
    suspend fun getProfile(id: String = CURRENT_USER_PROFILE_ID): UserProfileEntity?

    @Query("SELECT * FROM user_profiles WHERE id = :id LIMIT 1")
    fun observeProfile(id: String = CURRENT_USER_PROFILE_ID): Flow<UserProfileEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(entity: UserProfileEntity)

    @Query("UPDATE user_profiles SET publicProfileId = :publicProfileId, updatedAtEpochMillis = :updatedAt WHERE id = :id")
    suspend fun updatePublicProfileId(
        publicProfileId: String,
        updatedAt: Long,
        id: String = CURRENT_USER_PROFILE_ID
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBusinessCardHistory(entity: BusinessCardHistoryEntity)

    @Query("SELECT * FROM business_card_history ORDER BY createdAtEpochMillis DESC LIMIT :limit")
    fun observeBusinessCardHistory(limit: Int = 100): Flow<List<BusinessCardHistoryEntity>>
}

@Dao
interface PeerDao {
    @Query("SELECT * FROM peer_contacts WHERE isHidden = 0 ORDER BY lastMetAtEpochMillis DESC")
    fun observeVisiblePeers(): Flow<List<PeerContactEntity>>

    @Query("SELECT * FROM peer_contacts WHERE isBlocked = 1 ORDER BY lastMetAtEpochMillis DESC")
    fun observeBlockedPeers(): Flow<List<PeerContactEntity>>

    @Query("SELECT * FROM peer_contacts WHERE id = :id LIMIT 1")
    suspend fun getPeer(id: String): PeerContactEntity?

    @Query("SELECT * FROM peer_contacts WHERE localPeerKey = :localPeerKey LIMIT 1")
    suspend fun getPeerByLocalPeerKey(localPeerKey: String): PeerContactEntity?

    @Query("SELECT * FROM peer_contacts WHERE lower(publicProfileId) = lower(:publicProfileId) LIMIT 1")
    suspend fun getPeerByPublicProfileId(publicProfileId: String): PeerContactEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM peer_contacts WHERE localPeerKey = :localPeerKey)")
    suspend fun existsByLocalPeerKey(localPeerKey: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM peer_contacts WHERE lower(publicProfileId) = lower(:publicProfileId))")
    suspend fun existsByPublicProfileId(publicProfileId: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM peer_contacts WHERE localPeerKey = :localPeerKey AND isBlocked = 1)")
    suspend fun isBlockedLocalPeerKey(localPeerKey: String): Boolean

    @Query("SELECT lower(publicProfileId) FROM peer_contacts WHERE isBlocked = 1 AND publicProfileId IS NOT NULL")
    suspend fun blockedPublicProfileIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPeer(entity: PeerContactEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(entity: LightweightProfileSnapshotEntity)

    @Query("UPDATE peer_contacts SET memo = :memo, updatedAtEpochMillis = :updatedAt WHERE id = :peerId")
    suspend fun updateMemo(peerId: String, memo: String?, updatedAt: Long)

    @Query("UPDATE peer_contacts SET isBlocked = :blocked, updatedAtEpochMillis = :updatedAt WHERE id = :peerId")
    suspend fun updateBlocked(peerId: String, blocked: Boolean, updatedAt: Long)

    @Query("UPDATE peer_contacts SET isHidden = :hidden, updatedAtEpochMillis = :updatedAt WHERE id = :peerId")
    suspend fun updateHidden(peerId: String, hidden: Boolean, updatedAt: Long)
}

@Dao
interface ExchangeSessionDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entity: ExchangeSessionEntity): Long

    @Query("SELECT * FROM exchange_sessions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ExchangeSessionEntity?

    @Query("SELECT * FROM exchange_sessions WHERE peerContactId = :peerContactId ORDER BY startedAtEpochMillis DESC")
    fun observeSessionsForPeer(peerContactId: String): Flow<List<ExchangeSessionEntity>>

    @Query(
        """
        UPDATE exchange_sessions
        SET state = :state,
            result = :result,
            failureReason = :failureReason,
            confirmationCode = :confirmationCode,
            eventTag = :eventTag,
            peerContactId = :peerContactId,
            endedAtEpochMillis = :endedAt
        WHERE id = :id
        """
    )
    suspend fun complete(
        id: String,
        state: String,
        result: String?,
        failureReason: String?,
        confirmationCode: String?,
        eventTag: String?,
        peerContactId: String?,
        endedAt: Long
    )
}

@Dao
interface TokenDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entity: ExchangeTokenEntity): Long

    @Query("SELECT EXISTS(SELECT 1 FROM exchange_tokens WHERE tokenValue = :tokenValue)")
    suspend fun existsByValue(tokenValue: String): Boolean

    @Query(
        """
        UPDATE exchange_tokens
        SET isConsumed = 1,
            linkedSessionId = :sessionId,
            linkedPeerContactId = :peerContactId
        WHERE tokenValue = :tokenValue
        """
    )
    suspend fun markConsumed(tokenValue: String, sessionId: String?, peerContactId: String?)

    @Query("DELETE FROM exchange_tokens WHERE expiresAtEpochMillis < :now AND isConsumed = 0")
    suspend fun deleteExpiredUnconsumed(now: Long)
}
