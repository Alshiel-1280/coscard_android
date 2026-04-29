package com.coscard.android.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.coscard.android.data.CosCardRepository
import com.coscard.android.data.PeerContactEntity
import com.coscard.android.data.UserProfileEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CosCardApp(repository: CosCardRepository) {
    val viewModel: CosCardViewModel = viewModel(factory = CosCardViewModel.Factory(repository))
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var screen by remember { mutableStateOf<Screen>(Screen.Home()) }

    LaunchedEffect(state.profile?.id) {
        if (state.profile == null) screen = Screen.EditProfile
    }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    MaterialTheme {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (state.profile != null && screen is Screen.Home) {
                    BottomTabs(
                        selected = (screen as Screen.Home).tab,
                        onSelect = { screen = Screen.Home(it) }
                    )
                }
            }
        ) { padding ->
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                when (val current = screen) {
                    Screen.EditProfile -> ProfileEditScreen(
                        state = state.form,
                        profile = state.profile,
                        viewModel = viewModel,
                        onDone = { screen = Screen.Home(HomeTab.MyCard) }
                    )
                    is Screen.Home -> HomeScreen(
                        tab = current.tab,
                        state = state,
                        onEdit = {
                            viewModel.loadProfileIntoForm(state.profile)
                            screen = Screen.EditProfile
                        },
                        onQr = {
                            viewModel.createQr()
                            screen = Screen.QrDisplay
                        },
                        onScan = { screen = Screen.QrScan },
                        onPeer = { screen = Screen.Detail(it) }
                    )
                    Screen.QrDisplay -> QrDisplayScreen(state = state, onBack = { screen = Screen.Home(HomeTab.Exchange) })
                    Screen.QrScan -> QrScanScreen(
                        state = state,
                        viewModel = viewModel,
                        onBack = { screen = Screen.Home(HomeTab.Exchange) },
                        onConfirm = { screen = Screen.ExchangeConfirm }
                    )
                    Screen.ExchangeConfirm -> ExchangeConfirmScreen(
                        state = state,
                        viewModel = viewModel,
                        onDone = { peerId ->
                            screen = peerId?.let { Screen.Detail(it) } ?: Screen.Home(HomeTab.Exchange)
                        }
                    )
                    is Screen.Detail -> DetailScreen(
                        peerId = current.peerId,
                        state = state,
                        viewModel = viewModel,
                        onBack = { screen = Screen.Home(HomeTab.Exchange) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    tab: HomeTab,
    state: CosCardUiState,
    onEdit: () -> Unit,
    onQr: () -> Unit,
    onScan: () -> Unit,
    onPeer: (String) -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        when (tab) {
            HomeTab.MyCard -> MyCardScreen(state.profile, onEdit, onQr)
            HomeTab.Exchange -> ExchangeScreen(state.peers, onScan, onPeer)
            HomeTab.History -> HistoryScreen(state)
        }
    }
}

@Composable
private fun MyCardScreen(profile: UserProfileEntity?, onEdit: () -> Unit, onQr: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(profile?.iconThumbnailData, 72)
                Column(Modifier.weight(1f).padding(start = 16.dp)) {
                    Text(profile?.displayName.orEmpty(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(profile?.cosplayCharacterName ?: "キャラクター未設定")
                }
                IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "編集") }
            }
        }
        item { BusinessCardImage(profile?.businessCardImageData) }
        item {
            Button(onClick = onQr, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.QrCode, contentDescription = null)
                Text(" QRを表示")
            }
        }
        item { SnsList(profile?.twitterURL, profile?.instagramURL, profile?.tiktokURL) }
    }
}

@Composable
private fun ExchangeScreen(peers: List<PeerContactEntity>, onScan: () -> Unit, onPeer: (String) -> Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Button(onClick = onScan, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                Text(" QRを読み取る")
            }
        }
        items(peers, key = { it.id }) { peer ->
            PeerRow(peer = peer, onClick = { onPeer(peer.id) })
        }
    }
}

@Composable
private fun HistoryScreen(state: CosCardUiState) {
    LazyColumn(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(state.history, key = { it.id }) { item ->
            Card {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(72.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                        item.businessCardImageData?.toImageBitmapOrNull()?.let {
                            Image(it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
                    }
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(item.cosplayCharacterName ?: "名刺画像", fontWeight = FontWeight.Bold)
                        Text(formatDate(item.createdAtEpochMillis))
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileEditScreen(
    state: ProfileFormState,
    profile: UserProfileEntity?,
    viewModel: CosCardViewModel,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    var imageTarget by remember { mutableStateOf(ImageTarget.BusinessCard) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { viewModel.pickImage(context, it, imageTarget) }
    }
    LaunchedEffect(profile?.id) {
        if (profile != null && state.displayName.isBlank()) viewModel.loadProfileIntoForm(profile)
    }

    LazyColumn(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("プロフィール編集", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        item { OutlinedTextField(state.displayName, { viewModel.updateForm { s -> s.copy(displayName = it) } }, Modifier.fillMaxWidth(), label = { Text("表示名") }) }
        item { OutlinedTextField(state.cosplayCharacterName, { viewModel.updateForm { s -> s.copy(cosplayCharacterName = it) } }, Modifier.fillMaxWidth(), label = { Text("キャラクター名") }) }
        item { OutlinedTextField(state.twitterURL, { viewModel.updateForm { s -> s.copy(twitterURL = it) } }, Modifier.fillMaxWidth(), label = { Text("X / Twitter") }) }
        item { OutlinedTextField(state.instagramURL, { viewModel.updateForm { s -> s.copy(instagramURL = it) } }, Modifier.fillMaxWidth(), label = { Text("Instagram") }) }
        item { OutlinedTextField(state.tiktokURL, { viewModel.updateForm { s -> s.copy(tiktokURL = it) } }, Modifier.fillMaxWidth(), label = { Text("TikTok") }) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = {
                    imageTarget = ImageTarget.Icon
                    launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { Text("アイコン選択") }
                OutlinedButton(onClick = {
                    imageTarget = ImageTarget.BusinessCard
                    launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { Text("名刺画像選択") }
            }
        }
        item { BusinessCardImage(state.businessCardImageData) }
        item { Button(onClick = { viewModel.saveProfile(onDone) }, modifier = Modifier.fillMaxWidth()) { Text("保存") } }
    }
}

@Composable
private fun QrDisplayScreen(state: CosCardUiState, onBack: () -> Unit) {
    val qr = state.outgoingQr
    Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("QR表示", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(24.dp))
        if (qr != null) {
            Image(qrTextToBitmap(qr.qrText).asImageBitmap(), contentDescription = "交換QR", modifier = Modifier.fillMaxWidth().aspectRatio(1f))
            Text("期限: ${formatDate(qr.expiresAt.toEpochMilli())}")
        }
        Spacer(Modifier.height(16.dp))
        OutlinedButton(onClick = onBack) { Text("戻る") }
    }
}

@Composable
private fun QrScanScreen(state: CosCardUiState, viewModel: CosCardViewModel, onBack: () -> Unit, onConfirm: () -> Unit) {
    LaunchedEffect(state.exchangeDraft.scanned) {
        if (state.exchangeDraft.scanned != null) onConfirm()
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = onBack) { Text("戻る") }
            Text(state.exchangeDraft.error.orEmpty(), modifier = Modifier.padding(start = 12.dp))
        }
        QrScannerView(Modifier.weight(1f), onQrRead = viewModel::decodeQr)
    }
}

@Composable
private fun ExchangeConfirmScreen(state: CosCardUiState, viewModel: CosCardViewModel, onDone: (String?) -> Unit) {
    val scanned = state.exchangeDraft.scanned
    LazyColumn(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("交換確認", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        item { Text(scanned?.payload?.displayName ?: "読み取り待ち", style = MaterialTheme.typography.titleLarge) }
        item { Text(scanned?.payload?.cosplayCharacterName ?: "キャラクター未設定") }
        item { if (scanned?.isDuplicate == true) Text("既存の相手です。保存すると情報を更新します。") }
        item { OutlinedTextField(state.exchangeDraft.memo, { viewModel.updateExchangeDraft(memo = it) }, Modifier.fillMaxWidth(), label = { Text("メモ") }) }
        item { OutlinedTextField(state.exchangeDraft.eventTag, { viewModel.updateExchangeDraft(eventTag = it) }, Modifier.fillMaxWidth(), label = { Text("イベント") }) }
        item { Button(onClick = { viewModel.saveScannedExchange(onSaved = onDone) }, Modifier.fillMaxWidth()) { Text("保存") } }
        item {
            if (scanned?.isDuplicate == true) {
                OutlinedButton(onClick = { viewModel.saveScannedExchange(skipDuplicate = true, onSaved = onDone) }, Modifier.fillMaxWidth()) { Text("重複をスキップ") }
            }
        }
    }
}

@Composable
private fun DetailScreen(peerId: String, state: CosCardUiState, viewModel: CosCardViewModel, onBack: () -> Unit) {
    val peer = state.peers.firstOrNull { it.id == peerId }
    var memo by remember(peer?.memo) { mutableStateOf(peer?.memo.orEmpty()) }
    LazyColumn(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { OutlinedButton(onClick = onBack) { Text("戻る") } }
        item { Text(peer?.latestDisplayName ?: "詳細", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        item { Text(peer?.latestCosplayCharacterName ?: "キャラクター未設定") }
        item { Text("最後に交換: ${peer?.lastMetAtEpochMillis?.let(::formatDate).orEmpty()}") }
        item { SnsList(peer?.latestTwitterURL, peer?.latestInstagramURL, peer?.latestTiktokURL) }
        item { OutlinedTextField(memo, { memo = it }, Modifier.fillMaxWidth(), label = { Text("メモ") }) }
        item { Button(onClick = { if (peer != null) viewModel.updateMemo(peer.id, memo) }, Modifier.fillMaxWidth()) { Text("メモ保存") } }
        item { OutlinedButton(onClick = { if (peer != null) viewModel.hidePeer(peer.id) }, Modifier.fillMaxWidth()) { Text("非表示") } }
    }
}

@Composable
private fun PeerRow(peer: PeerContactEntity, onClick: () -> Unit) {
    Card(onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(peer.latestIconThumbnailData, 48)
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(peer.latestDisplayName, fontWeight = FontWeight.Bold)
                Text(peer.latestCosplayCharacterName ?: peer.latestSNSLabel ?: "交換済み")
            }
            Text(formatDate(peer.lastMetAtEpochMillis))
        }
    }
}

@Composable
private fun BottomTabs(selected: HomeTab, onSelect: (HomeTab) -> Unit) {
    NavigationBar {
        HomeTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = selected == tab,
                onClick = { onSelect(tab) },
                icon = {
                    Icon(
                        when (tab) {
                            HomeTab.MyCard -> Icons.Default.Badge
                            HomeTab.Exchange -> Icons.Default.QrCodeScanner
                            HomeTab.History -> Icons.Default.History
                        },
                        contentDescription = tab.label
                    )
                },
                label = { Text(tab.label) }
            )
        }
    }
}

@Composable
private fun Avatar(data: ByteArray?, sizeDp: Int) {
    Box(
        Modifier.size(sizeDp.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        val image = data?.toImageBitmapOrNull()
        if (image != null) {
            Image(image, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icon(Icons.Default.AccountCircle, contentDescription = null, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun BusinessCardImage(data: ByteArray?) {
    Box(
        Modifier.fillMaxWidth().aspectRatio(1.65f).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        val image = data?.toImageBitmapOrNull()
        if (image != null) {
            Image(image, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Text("名刺画像なし")
        }
    }
}

@Composable
private fun SnsList(twitter: String?, instagram: String?, tiktok: String?) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("X" to twitter, "Instagram" to instagram, "TikTok" to tiktok)
            .filter { !it.second.isNullOrBlank() }
            .forEach { Text("${it.first}: ${it.second}") }
    }
}

private fun formatDate(epochMillis: Long): String =
    SimpleDateFormat("MM/dd HH:mm", Locale.JAPAN).format(Date(epochMillis))

private sealed interface Screen {
    data class Home(val tab: HomeTab = HomeTab.MyCard) : Screen
    data object EditProfile : Screen
    data object QrDisplay : Screen
    data object QrScan : Screen
    data object ExchangeConfirm : Screen
    data class Detail(val peerId: String) : Screen
}

private enum class HomeTab(val label: String) {
    MyCard("マイカード"),
    Exchange("交換"),
    History("履歴")
}
