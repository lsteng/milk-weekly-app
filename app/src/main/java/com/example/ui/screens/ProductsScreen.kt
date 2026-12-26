package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.catalog.CatalogSnapshot
import com.example.data.catalog.OfficialCatalog
import com.example.data.model.Channel
import com.example.data.model.OfficialProduct
import com.example.ui.ProductsUiState
import com.example.ui.components.ChannelIconAvatar
import com.example.ui.components.DataSourceFooterCard
import com.example.ui.components.ProductThumbnail

private data class ProductDisplayItem(
    val product: OfficialProduct,
    val channels: List<Channel>,
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ProductsScreen(
    uiState: ProductsUiState,
    catalogSnapshot: CatalogSnapshot,
    onChannelSelected: (Channel?) -> Unit,
    onSearchChanged: (String) -> Unit,
    onRefreshCatalog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedProductDetail by remember { mutableStateOf<ProductDisplayItem?>(null) }

    val displayItems = remember(uiState.selectedChannel, uiState.searchQuery, catalogSnapshot) {
        val baseList = if (uiState.selectedChannel == null) {
            catalogSnapshot.allUniqueProducts.map { prod ->
                ProductDisplayItem(
                    product = prod,
                    channels = catalogSnapshot.getChannelsForProduct(prod.id),
                )
            }
        } else {
            catalogSnapshot.getProductsForChannel(uiState.selectedChannel).map { prod ->
                ProductDisplayItem(
                    product = prod,
                    channels = listOf(uiState.selectedChannel),
                )
            }
        }

        val query = uiState.searchQuery.trim().lowercase()
        if (query.isEmpty()) {
            baseList
        } else {
            baseList.filter { item ->
                item.product.fullTitle.lowercase().contains(query) ||
                    item.product.name.lowercase().contains(query) ||
                    item.product.volume.lowercase().contains(query) ||
                    item.product.type.label.contains(query) ||
                    item.channels.any { it.displayName.lowercase().contains(query) }
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("products_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. 標題、手動重新整理與官方資料／圖片來源摘要
        item(key = "products_header") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "官方可兌換商品清單",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                    FilledTonalButton(
                        onClick = onRefreshCatalog,
                        enabled = !uiState.isSyncingCatalog,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("refresh_catalog_button"),
                    ) {
                        if (uiState.isSyncingCatalog) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "重新整理官方商品資料",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(if (uiState.isSyncingCatalog) "更新中" else "更新資料")
                    }
                }

                uiState.syncStatusMessage?.let { msg ->
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }

                DataSourceFooterCard(
                    dataSourceText = catalogSnapshot.dataSourceText,
                    extraNote = "官方收錄：${catalogSnapshot.channelCount} 大通路・共 ${catalogSnapshot.totalChannelProductCount} 筆通路－商品・${catalogSnapshot.uniqueProductCount} 種品項。\n${OfficialCatalog.IMAGE_ATTRIBUTION_TEXT}。",
                )
            }
        }

        // 2. 搜尋列
        item(key = "products_search") {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchChanged,
                label = { Text("搜尋品名、品牌或容量") },
                placeholder = { Text("例如：瑞穗、光泉、義美、豆漿、290ml") },
                singleLine = true,
                leadingIcon = {
                    Icon(imageVector = Icons.Default.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChanged("") }) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = stringResource(R.string.cd_clear_search),
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("products_search_input"),
            )
        }

        // 3. 通路篩選列（全部 + 七大通路）
        item(key = "products_channel_filter") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.testTag("products_channel_filter_row"),
            ) {
                item {
                    FilterChip(
                        selected = uiState.selectedChannel == null,
                        onClick = { onChannelSelected(null) },
                        label = { Text("全部 (${catalogSnapshot.uniqueProductCount}品項)") },
                    )
                }
                items(Channel.entries) { channel ->
                    val count = catalogSnapshot.getProductsForChannel(channel).size
                    if (count > 0) {
                        FilterChip(
                            selected = uiState.selectedChannel == channel,
                            onClick = { onChannelSelected(channel) },
                            label = { Text("${channel.displayName} ($count)") },
                        )
                    }
                }
            }
        }

        // 4. 目前顯示筆數提示
        item(key = "products_result_count") {
            val scopeText = uiState.selectedChannel?.let { "${it.displayName} 可兌換" } ?: "全部品項"
            Text(
                text = "$scopeText：顯示 ${displayItems.size} 筆（點選商品可看詳情）",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        // 5. 商品卡片清單
        if (displayItems.isEmpty()) {
            item(key = "products_empty") {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "找不到符合「${uiState.searchQuery}」的官方商品",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "請試著清除搜尋關鍵字或切換其他通路篩選。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(
                items = displayItems,
                key = { "${uiState.selectedChannel?.id ?: "all"}_${it.product.id}" },
            ) { item ->
                ProductCatalogCard(
                    item = item,
                    channelIconUrls = catalogSnapshot.channelIconUrls,
                    onClick = {
                        selectedProductDetail = ProductDisplayItem(
                            product = item.product,
                            channels = catalogSnapshot.getChannelsForProduct(item.product.id),
                        )
                    },
                )
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }

    // 商品詳情 BottomSheet（大圖＋完整通路清單＋圖片來源標示）
    selectedProductDetail?.let { detail ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedProductDetail = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            ProductDetailSheetContent(
                item = detail,
                catalogSnapshot = catalogSnapshot,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProductCatalogCard(
    item: ProductDisplayItem,
    channelIconUrls: Map<Channel, String>,
    onClick: () -> Unit,
) {
    val product = item.product
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("product_card_${product.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ProductThumbnail(
                    imageUrl = product.imageUrl,
                    contentDescription = product.fullTitle,
                    size = 64.dp,
                    cornerRadius = 14.dp,
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (product.volume.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                Text(
                                    text = product.volume,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                        Text(
                            text = product.type.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (product.exchangeCountPerQuota > 1) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                Text(
                                    text = "可兌換${product.exchangeCountPerQuota}瓶",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item.channels.forEach { channel ->
                    ChannelIconAvatar(
                        channel = channel,
                        iconUrl = channelIconUrls[channel],
                        size = 30.dp,
                        cornerRadius = 8.dp,
                        modifier = Modifier.testTag("product_channel_icon_${product.id}_${channel.id}"),
                    )
                }
            }
        }
    }
}

@Composable
private fun ProductDetailSheetContent(
    item: ProductDisplayItem,
    catalogSnapshot: CatalogSnapshot,
) {
    val product = item.product
    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("product_detail_sheet_${product.id}"),
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ProductThumbnail(
                    imageUrl = product.imageUrl,
                    contentDescription = product.fullTitle,
                    size = 164.dp,
                    cornerRadius = 20.dp,
                )
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (product.volume.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = product.volume,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = product.type.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    if (product.exchangeCountPerQuota > 1) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = "單次可兌換 ${product.exchangeCountPerQuota} 瓶",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
                Text(
                    text = OfficialCatalog.IMAGE_ATTRIBUTION_TEXT,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "可兌換合作通路（共 ${item.channels.size} 家）",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        items(item.channels, key = { it.id }) { channel ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ChannelIconAvatar(
                        channel = channel,
                        iconUrl = catalogSnapshot.getChannelIconUrl(channel),
                        size = 36.dp,
                        cornerRadius = 9.dp,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = channel.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = channel.outOfStockGuidance,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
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
