package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.catalog.OfficialCatalog
import com.example.data.model.Channel
import com.example.data.model.OfficialProduct
import com.example.ui.ProductsUiState
import com.example.ui.components.ChannelBadge
import com.example.ui.components.DataSourceFooterCard

private data class ProductDisplayItem(
    val product: OfficialProduct,
    val channels: List<Channel>,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductsScreen(
    uiState: ProductsUiState,
    onChannelSelected: (Channel?) -> Unit,
    onSearchChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val displayItems = remember(uiState.selectedChannel, uiState.searchQuery) {
        val baseList = if (uiState.selectedChannel == null) {
            OfficialCatalog.allUniqueProducts.map { prod ->
                ProductDisplayItem(
                    product = prod,
                    channels = OfficialCatalog.getChannelsForProduct(prod.id),
                )
            }
        } else {
            OfficialCatalog.getProductsForChannel(uiState.selectedChannel).map { prod ->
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
        // 1. 標題與官方筆數摘要
        item(key = "products_header") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "官方可兌換商品清單",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                DataSourceFooterCard(
                    extraNote = "官方完整收錄：7 大通路・共 ${OfficialCatalog.totalChannelProductCount} 筆通路－商品・${OfficialCatalog.uniqueProductCount} 種品項",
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
                        label = { Text("全部 (${OfficialCatalog.uniqueProductCount}品項)") },
                    )
                }
                items(Channel.entries) { channel ->
                    val count = OfficialCatalog.getProductsForChannel(channel).size
                    FilterChip(
                        selected = uiState.selectedChannel == channel,
                        onClick = { onChannelSelected(channel) },
                        label = { Text("${channel.displayName} ($count)") },
                    )
                }
            }
        }

        // 4. 目前顯示筆數提示
        item(key = "products_result_count") {
            val scopeText = uiState.selectedChannel?.let { "${it.displayName} 可兌換" } ?: "全部品項"
            Text(
                text = "$scopeText：顯示 ${displayItems.size} 筆",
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
                ProductCatalogCard(item = item)
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProductCatalogCard(item: ProductDisplayItem) {
    val product = item.product
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("product_card_${product.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.LocalDrink,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(20.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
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
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item.channels.forEach { channel ->
                    ChannelBadge(channel = channel)
                }
            }
        }
    }
}
