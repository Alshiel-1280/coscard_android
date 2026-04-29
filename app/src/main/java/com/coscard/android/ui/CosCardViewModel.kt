package com.coscard.android.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.coscard.android.data.BusinessCardHistoryEntity
import com.coscard.android.data.CosCardRepository
import com.coscard.android.data.OutgoingQr
import com.coscard.android.data.PeerContactEntity
import com.coscard.android.data.ProfileDraft
import com.coscard.android.data.ScannedExchange
import com.coscard.android.data.UserProfileEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProfileFormState(
    val displayName: String = "",
    val cosplayCharacterName: String = "",
    val twitterURL: String = "",
    val instagramURL: String = "",
    val tiktokURL: String = "",
    val iconThumbnailData: ByteArray? = null,
    val businessCardImageData: ByteArray? = null
)

data class ExchangeDraftState(
    val scanned: ScannedExchange? = null,
    val memo: String = "",
    val eventTag: String = "",
    val error: String? = null,
    val savedPeerId: String? = null
)

data class CosCardUiState(
    val profile: UserProfileEntity? = null,
    val peers: List<PeerContactEntity> = emptyList(),
    val history: List<BusinessCardHistoryEntity> = emptyList(),
    val form: ProfileFormState = ProfileFormState(),
    val outgoingQr: OutgoingQr? = null,
    val exchangeDraft: ExchangeDraftState = ExchangeDraftState(),
    val message: String? = null
)

class CosCardViewModel(private val repository: CosCardRepository) : ViewModel() {
    private val form = MutableStateFlow(ProfileFormState())
    private val outgoingQr = MutableStateFlow<OutgoingQr?>(null)
    private val exchangeDraft = MutableStateFlow(ExchangeDraftState())
    private val message = MutableStateFlow<String?>(null)

    val uiState: StateFlow<CosCardUiState> = combine(
        repository.observeProfile(),
        repository.observePeers(),
        repository.observeBusinessCardHistory(),
        form,
        outgoingQr,
        exchangeDraft,
        message
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val profile = values[0] as UserProfileEntity?
        @Suppress("UNCHECKED_CAST")
        val peers = values[1] as List<PeerContactEntity>
        @Suppress("UNCHECKED_CAST")
        val history = values[2] as List<BusinessCardHistoryEntity>
        CosCardUiState(
            profile = profile,
            peers = peers,
            history = history,
            form = values[3] as ProfileFormState,
            outgoingQr = values[4] as OutgoingQr?,
            exchangeDraft = values[5] as ExchangeDraftState,
            message = values[6] as String?
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CosCardUiState())

    fun loadProfileIntoForm(profile: UserProfileEntity?) {
        form.value = ProfileFormState(
            displayName = profile?.displayName.orEmpty(),
            cosplayCharacterName = profile?.cosplayCharacterName.orEmpty(),
            twitterURL = profile?.twitterURL.orEmpty(),
            instagramURL = profile?.instagramURL.orEmpty(),
            tiktokURL = profile?.tiktokURL.orEmpty(),
            iconThumbnailData = profile?.iconThumbnailData,
            businessCardImageData = profile?.businessCardImageData
        )
    }

    fun updateForm(transform: (ProfileFormState) -> ProfileFormState) {
        form.value = transform(form.value)
    }

    fun pickImage(context: Context, uri: Uri, target: ImageTarget) {
        viewModelScope.launch {
            val data = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (data != null) {
                updateForm {
                    when (target) {
                        ImageTarget.Icon -> it.copy(iconThumbnailData = data)
                        ImageTarget.BusinessCard -> it.copy(businessCardImageData = data)
                    }
                }
            }
        }
    }

    fun saveProfile(onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            val current = form.value
            if (current.displayName.trim().isEmpty()) {
                message.value = "表示名を入力してください"
                return@launch
            }
            repository.saveProfile(
                ProfileDraft(
                    displayName = current.displayName,
                    cosplayCharacterName = current.cosplayCharacterName,
                    twitterURL = current.twitterURL,
                    instagramURL = current.instagramURL,
                    tiktokURL = current.tiktokURL,
                    iconThumbnailData = current.iconThumbnailData,
                    businessCardImageData = current.businessCardImageData
                )
            )
            message.value = "プロフィールを保存しました"
            onSaved()
        }
    }

    fun createQr() {
        viewModelScope.launch {
            runCatching { repository.createOutgoingQr() }
                .onSuccess { outgoingQr.value = it }
                .onFailure { message.value = "プロフィール保存後にQRを表示できます" }
        }
    }

    fun decodeQr(qrText: String) {
        viewModelScope.launch {
            runCatching { repository.decodeScannedQr(qrText) }
                .onSuccess { exchangeDraft.value = ExchangeDraftState(scanned = it) }
                .onFailure { exchangeDraft.value = exchangeDraft.value.copy(error = it.message ?: "QRを読み取れません") }
        }
    }

    fun updateExchangeDraft(memo: String? = null, eventTag: String? = null) {
        exchangeDraft.value = exchangeDraft.value.copy(
            memo = memo ?: exchangeDraft.value.memo,
            eventTag = eventTag ?: exchangeDraft.value.eventTag
        )
    }

    fun saveScannedExchange(skipDuplicate: Boolean = false, onSaved: (String?) -> Unit = {}) {
        viewModelScope.launch {
            val scanned = exchangeDraft.value.scanned ?: return@launch
            runCatching {
                repository.saveScannedExchange(
                    scanned = scanned,
                    memo = exchangeDraft.value.memo,
                    eventTag = exchangeDraft.value.eventTag,
                    skipDuplicate = skipDuplicate
                )
            }.onSuccess { peer ->
                exchangeDraft.value = exchangeDraft.value.copy(savedPeerId = peer?.id)
                message.value = if (peer == null) "重複をスキップしました" else "交換を保存しました"
                onSaved(peer?.id)
            }.onFailure {
                exchangeDraft.value = exchangeDraft.value.copy(error = it.message ?: "保存できませんでした")
            }
        }
    }

    fun updateMemo(peerId: String, memo: String) {
        viewModelScope.launch { repository.updatePeerMemo(peerId, memo) }
    }

    fun hidePeer(peerId: String) {
        viewModelScope.launch { repository.setPeerHidden(peerId, true) }
    }

    fun clearMessage() {
        message.value = null
    }

    @Suppress("UNCHECKED_CAST")
    class Factory(private val repository: CosCardRepository) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T = CosCardViewModel(repository) as T
    }
}

enum class ImageTarget {
    Icon,
    BusinessCard
}
