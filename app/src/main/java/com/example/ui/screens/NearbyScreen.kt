package com.example.ui.screens

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.catalog.CatalogSnapshot
import com.example.data.catalog.OfficialCatalog
import com.example.data.inventory.InventoryResult
import com.example.data.inventory.StoreInventoryStatus
import com.example.data.inventory.StoreStockSummary
import com.example.data.model.Channel
import com.example.data.model.NearbyStore
import com.example.data.nearby.DeviceLocationHelper
import com.example.ui.NearbySearchState
import com.example.ui.NearbyUiState
import com.example.ui.StoreDetailState
import com.example.ui.components.ChannelBadge
import com.example.ui.components.ChannelIconAvatar
import com.example.ui.components.DataSourceFooterCard
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.formatTaipeiQueryTime
import com.example.ui.components.openChannelAppOrWebsite

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NearbyScreen(
    uiState: NearbyUiState,
    catalogSnapshot: CatalogSnapshot,
    experimentalInventoryEnabled: Boolean,
    onQueryChanged: (String) -> Unit,
    onSearchAddress: () -> Unit,
    onSearchCurrentLocation: () -> Unit,
    onRetry: () -> Unit,
    onChannelFilterSelected: (Channel?) -> Unit,
    onStoreClicked: (NearbyStore) -> Unit,
    onRefreshSelectedStoreInventory: () -> Unit,
    onDismissStoreDetail: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            onSearchCurrentLocation()
        } else {
            Toast.makeText(
                context,
                "未授予定位權限，您仍可於上方手動輸入地址或地標查詢附近門市。",
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("nearby_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. 標題與庫存誠實聲明
        item(key = "nearby_header") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "附近七大合作通路門市",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        val infoText = if (experimentalInventoryEnabled) {
                            "門市位置來自 OpenStreetMap（Overpass / Photon / Nominatim，結果快取 10 分鐘）。點選門市可查看官方品項與即時庫存狀態；若通路無公開免登入介面或查詢異常，將自動降級為「庫存請至通路 App 查詢」。"
                        } else {
                            "已於「設定」關閉即時庫存查詢（實驗性），所有門市一律顯示「庫存請至通路 App 查詢」且不發送庫存請求。"
                        }
                        Text(
                            text = infoText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
        }

        // 2. 搜尋輸入列與定位按鈕
        item(key = "nearby_search_controls") {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = uiState.queryInput,
                        onValueChange = onQueryChanged,
                        label = { Text("輸入地點、捷運站或地址") },
                        placeholder = { Text("例如：台北車站、Taipei、市府路1號") },
                        singleLine = true,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                            )
                        },
                        trailingIcon = {
                            if (uiState.queryInput.isNotEmpty()) {
                                IconButton(onClick = { onQueryChanged("") }) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = stringResource(R.string.cd_clear_search),
                                    )
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                keyboardController?.hide()
                                onSearchAddress()
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("nearby_address_input"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = {
                                keyboardController?.hide()
                                onSearchAddress()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("nearby_search_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("搜尋地址")
                        }

                        FilledTonalButton(
                            onClick = {
                                keyboardController?.hide()
                                if (DeviceLocationHelper.hasLocationPermission(context)) {
                                    onSearchCurrentLocation()
                                } else {
                                    locationPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_COARSE_LOCATION,
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                        ),
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("nearby_gps_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.MyLocation,
                                contentDescription = stringResource(R.string.cd_use_gps),
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("目前定位")
                        }
                    }

                    Text(
                        text = "定位權限僅用於裝置端取得查詢座標，不留存亦不上傳至開發者伺服器。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // 3. 查詢結果狀態
        when (val state = uiState.searchState) {
            is NearbySearchState.Idle -> {
                item(key = "nearby_idle") {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Storefront,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp),
                            )
                            Text(
                                text = "查詢附近可兌換的七大通路門市",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "點選「目前定位」或輸入地址（如：台北車站、Taipei、信義區市府路），即可搜尋附近 7-ELEVEN、OK、全家、全聯、美廉社、樂家康、萊爾富門市，並查看各通路官方可兌換商品。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            is NearbySearchState.Loading -> {
                item(key = "nearby_loading") {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = state.statusMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            is NearbySearchState.Error -> {
                item(key = "nearby_error") {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                )
                                Text(
                                    text = "無法取得附近門市",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Button(
                                onClick = onRetry,
                                modifier = Modifier.testTag("nearby_retry_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("重試")
                            }
                        }
                    }
                }
            }

            is NearbySearchState.Success -> {
                val filteredStores = if (uiState.selectedChannelFilter == null) {
                    state.stores
                } else {
                    state.stores.filter { it.channel == uiState.selectedChannelFilter }
                }

                item(key = "nearby_summary") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "搜尋中心：${state.locationLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "共找到 ${filteredStores.size} 間合作通路門市（依距離排序）",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = uiState.selectedChannelFilter == null,
                                    onClick = { onChannelFilterSelected(null) },
                                    label = { Text("全部 (${state.stores.size})") },
                                )
                            }
                            items(Channel.entries) { ch ->
                                val count = state.stores.count { it.channel == ch }
                                if (count > 0 || uiState.selectedChannelFilter == ch) {
                                    FilterChip(
                                        selected = uiState.selectedChannelFilter == ch,
                                        onClick = { onChannelFilterSelected(ch) },
                                        label = { Text("${ch.shortName} ($count)") },
                                    )
                                }
                            }
                        }
                    }
                }

                if (filteredStores.isEmpty()) {
                    item(key = "nearby_empty_result") {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = if (state.stores.isEmpty()) {
                                        "此地點周邊未查得符合七大合作通路的 OpenStreetMap 門市資料。"
                                    } else {
                                        "所選通路於此範圍內無門市資料。"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (uiState.selectedChannelFilter != null) {
                                        OutlinedButton(onClick = { onChannelFilterSelected(null) }) {
                                            Text("顯示全部通路")
                                        }
                                    }
                                    Button(onClick = onRetry) {
                                        Text("重新搜尋")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(filteredStores, key = { it.id }) { store ->
                        val inventoryStatus = uiState.storeInventoryMap[store.id]
                            ?: StoreInventoryStatus.Idle
                        val channelIconUrl = catalogSnapshot.getChannelIconUrl(store.channel)
                            ?: catalogSnapshot.getChannelIconUrlByName(store.name)
                        NearbyStoreCard(
                            store = store,
                            channelIconUrl = channelIconUrl,
                            inventoryStatus = inventoryStatus,
                            onClick = { onStoreClicked(store) },
                            onOpenChannelApp = { openChannelAppOrWebsite(context, store.channel) },
                        )
                    }
                }
            }
        }

        item(key = "nearby_footer") {
            DataSourceFooterCard(
                dataSourceText = catalogSnapshot.dataSourceText,
                extraNote = "地圖與門市節點資料由 OpenStreetMap 社群貢獻者提供（© OpenStreetMap contributors）。\n${OfficialCatalog.IMAGE_ATTRIBUTION_TEXT}。",
            )
            Spacer(Modifier.height(8.dp))
        }
    }

    // 門市詳情 BottomSheet
    uiState.selectedStoreDetail?.let { detail ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismissStoreDetail,
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            StoreDetailSheetContent(
                detail = detail,
                catalogSnapshot = catalogSnapshot,
                experimentalInventoryEnabled = experimentalInventoryEnabled,
                onRefreshInventory = onRefreshSelectedStoreInventory,
                onOpenChannelAppOrWebsite = { openChannelAppOrWebsite(context, detail.store.channel) },
            )
        }
    }
}

@Composable
private fun StoreStockBadge(status: StoreInventoryStatus) {
    val (label, bgColor, textColor) = when (status) {
        is StoreInventoryStatus.Loading -> Triple(
            "庫存查詢中",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
        )

        is StoreInventoryStatus.Loaded -> when (status.summary) {
            StoreStockSummary.IN_STOCK -> Triple(
                "有貨 ${status.inStockCount} 項",
                MaterialTheme.colorScheme.tertiaryContainer,
                MaterialTheme.colorScheme.onTertiaryContainer,
            )

            StoreStockSummary.OUT_OF_STOCK -> Triple(
                "缺貨",
                MaterialTheme.colorScheme.errorContainer,
                MaterialTheme.colorScheme.onErrorContainer,
            )

            StoreStockSummary.UNKNOWN -> Triple(
                "庫存未知",
                MaterialTheme.colorScheme.surfaceVariant,
                MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        is StoreInventoryStatus.Degraded,
        is StoreInventoryStatus.Idle,
        -> Triple(
            "庫存未知",
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(999.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun NearbyStoreCard(
    store: NearbyStore,
    channelIconUrl: String?,
    inventoryStatus: StoreInventoryStatus,
    onClick: () -> Unit,
    onOpenChannelApp: () -> Unit,
) {
    val isDegradedOrUnknown = inventoryStatus is StoreInventoryStatus.Degraded ||
        inventoryStatus is StoreInventoryStatus.Idle ||
        (inventoryStatus is StoreInventoryStatus.Loaded && inventoryStatus.summary == StoreStockSummary.UNKNOWN)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("nearby_store_${store.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ChannelIconAvatar(
                    channel = store.channel,
                    iconUrl = channelIconUrl,
                    size = 44.dp,
                    cornerRadius = 11.dp,
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            ChannelBadge(
                                channel = store.channel,
                                showIcon = false,
                            )
                            StoreStockBadge(status = inventoryStatus)
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Text(
                                text = store.formattedDistance,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Text(
                        text = store.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = store.address ?: "地址未提供（座標：${store.formattedCoordinates}）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isDegradedOrUnknown) {
                    Text(
                        text = InventoryResult.DEFAULT_FALLBACK_MESSAGE,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (inventoryStatus is StoreInventoryStatus.Loaded) {
                    Text(
                        text = "查詢時間 ${formatTaipeiQueryTime(inventoryStatus.fetchedAtMillis)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = "查詢中…",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (isDegradedOrUnknown && store.channel.hasStockCheckEntry) {
                    TextButton(
                        onClick = onOpenChannelApp,
                        modifier = Modifier.testTag("card_open_channel_app_${store.id}"),
                    ) {
                        Text(
                            text = "開啟通路 App",
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Spacer(Modifier.width(3.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = stringResource(R.string.cd_open_external),
                            modifier = Modifier.size(14.dp),
                        )
                    }
                } else {
                    Text(
                        text = "查看官方商品 ›",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun StoreDetailSheetContent(
    detail: StoreDetailState,
    catalogSnapshot: CatalogSnapshot,
    experimentalInventoryEnabled: Boolean,
    onRefreshInventory: () -> Unit,
    onOpenChannelAppOrWebsite: () -> Unit,
) {
    val store = detail.store
    val channel = store.channel
    val inventoryStatus = detail.inventoryStatus

    val itemResultByProductId = when (inventoryStatus) {
        is StoreInventoryStatus.Loaded -> inventoryStatus.items.associate { it.product.id to it.result }
        else -> emptyMap()
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            val detailChannelIconUrl = catalogSnapshot.getChannelIconUrl(channel)
                ?: catalogSnapshot.getChannelIconUrlByName(store.name)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ChannelBadge(
                            channel = channel,
                            showIcon = false,
                        )
                        StoreStockBadge(status = inventoryStatus)
                        Text(
                            text = "約 ${store.formattedDistance}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    if (experimentalInventoryEnabled && channel.hasStockCheckEntry) {
                        IconButton(
                            onClick = onRefreshInventory,
                            enabled = !detail.isRefreshingInventory,
                            modifier = Modifier.testTag("refresh_store_inventory_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "重新整理庫存",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ChannelIconAvatar(
                        channel = channel,
                        iconUrl = detailChannelIconUrl,
                        size = 44.dp,
                        cornerRadius = 11.dp,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = store.name,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = store.address ?: "地址未提供（座標：${store.formattedCoordinates}）",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // 即時庫存區塊（支援成功顯示查詢時間與聲明，或清楚降級與開啟通路 App/網站按鈕）
        item {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when (inventoryStatus) {
                        is StoreInventoryStatus.Loading -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                )
                                Text(
                                    text = "正在查詢門市庫存狀態…",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }

                        is StoreInventoryStatus.Loaded -> {
                            val summaryHeadline = when (inventoryStatus.summary) {
                                StoreStockSummary.IN_STOCK -> "有貨 ${inventoryStatus.inStockCount} 項"
                                StoreStockSummary.OUT_OF_STOCK -> "目前查無現貨（缺貨）"
                                StoreStockSummary.UNKNOWN -> "庫存狀態未知"
                            }
                            Text(
                                text = "即時庫存狀態：$summaryHeadline",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = "查詢時間：${formatTaipeiQueryTime(inventoryStatus.fetchedAtMillis)}（10 分鐘快取）",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "庫存為通路系統資料，實際以門市為準。",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }

                        is StoreInventoryStatus.Degraded,
                        is StoreInventoryStatus.Idle,
                        -> {
                            val userMsg = (inventoryStatus as? StoreInventoryStatus.Degraded)?.userMessage
                                ?: InventoryResult.DEFAULT_FALLBACK_MESSAGE
                            Text(
                                text = "即時庫存狀態：$userMsg",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            val subNotice = if (!experimentalInventoryEnabled) {
                                "庫存為通路系統資料，實際以門市為準。您已於「設定」關閉即時庫存查詢（實驗性），目前不發送庫存查詢請求。"
                            } else {
                                "庫存為通路系統資料，實際以門市為準。此通路目前無免登入公開介面或暫無法查詢，本 App 不顯示編造數量。"
                            }
                            Text(
                                text = subNotice,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (channel.hasStockCheckEntry && channel.stockCheckButtonLabel != null) {
                        Button(
                            onClick = onOpenChannelAppOrWebsite,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("open_channel_stock_url"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(channel.stockCheckButtonLabel)
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = stringResource(R.string.cd_open_external),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }

        // 缺貨處理方式
        item {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "缺貨處理說明",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Text(
                            text = channel.outOfStockGuidance,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
        }

        item {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${channel.displayName} 官方可兌換品項（共 ${detail.officialProducts.size} 項）",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = OfficialCatalog.IMAGE_ATTRIBUTION_TEXT,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        items(detail.officialProducts, key = { it.id }) { product ->
            val productResult = itemResultByProductId[product.id]
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ProductThumbnail(
                        imageUrl = product.imageUrl,
                        contentDescription = product.fullTitle,
                        size = 48.dp,
                        cornerRadius = 10.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${product.name} ${product.volume}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = product.type.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (product.exchangeCountPerQuota > 1) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text(
                                    text = "可兌換${product.exchangeCountPerQuota}瓶",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }

                        if (inventoryStatus is StoreInventoryStatus.Loaded) {
                            ProductInventoryBadge(result = productResult ?: InventoryResult.Unknown())
                        }
                    }
                }
            }
        }

        item {
            DataSourceFooterCard(
                dataSourceText = catalogSnapshot.dataSourceText,
                extraNote = "${OfficialCatalog.IMAGE_ATTRIBUTION_TEXT}；實際供應與包裝以門市現場為準。",
            )
        }
    }
}

@Composable
private fun ProductInventoryBadge(result: InventoryResult) {
    val (label, bg, fg) = when (result) {
        is InventoryResult.Available -> Triple(
            result.quantity?.let { "有貨 $it 瓶" } ?: "有貨",
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
        )

        is InventoryResult.Unavailable -> Triple(
            "缺貨",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
        )

        is InventoryResult.Unknown,
        is InventoryResult.Error,
        -> Triple(
            "未知",
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}
