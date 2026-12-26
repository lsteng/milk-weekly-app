package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.compose.rememberAsyncImagePainter
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.data.catalog.CatalogSnapshot
import com.example.data.catalog.OfficialCatalog
import com.example.data.catalog.OfficialCatalogParser
import com.example.data.local.ChildEntity
import com.example.data.model.Channel
import com.example.data.model.NearbyStore
import com.example.data.model.OfficialProduct
import com.example.util.TaipeiDateUtil
import com.example.util.WeekWindow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

fun openExternalUrlSafely(context: Context, url: String) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(
            context,
            "無法開啟外部連結，請確認裝置已安裝瀏覽器或通路 App。",
            Toast.LENGTH_LONG,
        ).show()
    }
}

/**
 * 開啟地圖導航至指定門市（帶名稱與座標）：
 * 1. 優先透過 geo: Intent 開啟 Google Maps 或系統地圖 App
 * 2. 若無安裝支援 geo: 的地圖 App，自動退回 Google Maps 網頁連結
 */
fun openStoreMapNavigation(context: Context, store: NearbyStore) {
    val lat = store.latitude
    val lon = store.longitude
    val encodedLabel = Uri.encode(store.name)
    val geoUri = Uri.parse("geo:$lat,$lon?q=$lat,$lon($encodedLabel)")

    val mapsPackageIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
        setPackage("com.google.android.apps.maps")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        if (mapsPackageIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(mapsPackageIntent)
            return
        }
    } catch (_: Exception) {
        // Fall through to generic geo intent
    }

    val genericGeoIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(genericGeoIntent)
        return
    } catch (_: Exception) {
        // Fall through to browser Google Maps URL
    }

    val webMapsUrl = "https://www.google.com/maps/search/?api=1&query=$lat,$lon"
    openExternalUrlSafely(context, webMapsUrl)
}

/**
 * 優先嘗試開啟已安裝之通路官方 App；若裝置未安裝或開啟失敗，自動退回公開官方網站。
 */
fun openChannelAppOrWebsite(context: Context, channel: Channel) {
    val pkg = channel.appPackageName
    if (!pkg.isNullOrBlank()) {
        try {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                return
            }
        } catch (_: Exception) {
            // Fallback to public official website below
        }
    }
    val fallbackUrl = channel.stockCheckUrl
    if (!fallbackUrl.isNullOrBlank()) {
        openExternalUrlSafely(context, fallbackUrl)
    } else {
        Toast.makeText(
            context,
            "此通路未提供公開線上庫存查詢，請以門市現場為準。",
            Toast.LENGTH_SHORT,
        ).show()
    }
}

fun formatTaipeiQueryTime(millis: Long): String {
    val fmt = SimpleDateFormat("HH:mm", Locale.TAIWAN).apply {
        timeZone = TaipeiDateUtil.taipeiTimeZone
    }
    return fmt.format(java.util.Date(millis))
}

private fun channelBadgeColors(channel: Channel?): Pair<Color, Color> = when (channel) {
    Channel.SEVEN_ELEVEN -> Color(0xFFE7F5EE) to Color(0xFF0E6B42)
    Channel.OK_MART -> Color(0xFFFFECEA) to Color(0xFFB33224)
    Channel.FAMILY_MART -> Color(0xFFE3F2FD) to Color(0xFF0D5EA6)
    Channel.PX_MART -> Color(0xFFE8EEFF) to Color(0xFF1F4299)
    Channel.SIMPLE_MART -> Color(0xFFFFF3E0) to Color(0xFF9A4E00)
    Channel.LE_JIA_KANG -> Color(0xFFEBF7E3) to Color(0xFF2D6A1F)
    Channel.HI_LIFE -> Color(0xFFFCE9F1) to Color(0xFF9C1D56)
    null -> Color(0xFFEAF0F6) to Color(0xFF3E5266)
}

/**
 * 通路徽章（附官方小圖示＋通路名稱）：
 * - 有官方 icon URL 時以 Coil 非同步載入並快取於固定尺寸白底容器，避免版面跳動
 * - URL 缺失或載入失敗時自動降級為純文字通路徽章，絕不顯示破圖或編造圖示
 */
@Composable
fun ChannelBadge(
    channel: Channel,
    modifier: Modifier = Modifier,
    iconUrl: String? = null,
    showIcon: Boolean = true,
) {
    val (bg, fg) = channelBadgeColors(channel)
    val context = LocalContext.current
    val effectiveUrl = if (showIcon) iconUrl?.takeIf { it.isNotBlank() } else null

    val painter = if (effectiveUrl != null) {
        val request = remember(effectiveUrl, context) {
            ImageRequest.Builder(context)
                .data(effectiveUrl)
                .crossfade(true)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .build()
        }
        rememberAsyncImagePainter(model = request)
    } else {
        null
    }

    val showImageSlot = painter != null && painter.state !is AsyncImagePainter.State.Error

    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(
                start = if (showImageSlot) 5.dp else 8.dp,
                end = 8.dp,
                top = 4.dp,
                bottom = 4.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (showImageSlot && painter != null) {
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.size(18.dp),
                ) {
                    Image(
                        painter = painter,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(1.5.dp),
                    )
                }
            }
            Text(
                text = channel.shortName,
                color = fg,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 門市清單／詳情頁專用固定尺寸官方通路圖示元件：
 * - 固定尺寸與純白襯底，使用 Coil 非同步載入並快取官方通路圖
 * - 載入中、載入失敗、URL 缺失或無法對應通路時，自動降級為固定尺寸文字徽章
 */
@Composable
fun ChannelIconAvatar(
    channel: Channel?,
    iconUrl: String?,
    modifier: Modifier = Modifier,
    fallbackLabel: String = channel?.shortName.orEmpty(),
    size: Dp = 42.dp,
    cornerRadius: Dp = 10.dp,
) {
    val context = LocalContext.current
    val effectiveUrl = iconUrl?.takeIf { it.isNotBlank() }
    val accessibleName = channel?.displayName ?: fallbackLabel.ifBlank { "合作通路" }
    val innerPadding = if (size <= 32.dp) 2.5.dp else 4.dp

    if (effectiveUrl == null) {
        ChannelTextFallbackTile(
            channel = channel,
            label = fallbackLabel,
            accessibleName = accessibleName,
            size = size,
            cornerRadius = cornerRadius,
            modifier = modifier,
        )
    } else {
        val request = remember(effectiveUrl, context) {
            ImageRequest.Builder(context)
                .data(effectiveUrl)
                .crossfade(true)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .build()
        }
        SubcomposeAsyncImage(
            model = request,
            contentDescription = accessibleName,
            modifier = modifier.size(size),
            loading = {
                ChannelTextFallbackTile(
                    channel = channel,
                    label = fallbackLabel,
                    accessibleName = accessibleName,
                    size = size,
                    cornerRadius = cornerRadius,
                )
            },
            error = {
                ChannelTextFallbackTile(
                    channel = channel,
                    label = fallbackLabel,
                    accessibleName = accessibleName,
                    size = size,
                    cornerRadius = cornerRadius,
                )
            },
            success = { state ->
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(cornerRadius),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Image(
                        painter = state.painter,
                        contentDescription = accessibleName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    )
                }
            },
        )
    }
}

@Composable
private fun ChannelTextFallbackTile(
    channel: Channel?,
    label: String,
    accessibleName: String,
    size: Dp,
    cornerRadius: Dp,
    modifier: Modifier = Modifier,
) {
    val (bg, fg) = channelBadgeColors(channel)
    val compactText = when (channel) {
        Channel.SEVEN_ELEVEN -> "7-11"
        else -> label.ifBlank { "通路" }
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(cornerRadius),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.22f)),
        modifier = modifier
            .size(size)
            .semantics { contentDescription = accessibleName },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 3.dp),
        ) {
            Text(
                text = compactText,
                color = fg,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 官方商品縮圖／詳情圖元件：
 * - 固定尺寸與純白背景襯底，避免透明背景商品圖看不清或載入時版面跳動
 * - 使用 Coil 非同步載入＋記憶體／磁碟快取
 * - 載入中、載入失敗或無官方圖 URL 時顯示預設奶瓶圖示占位
 */
@Composable
fun ProductThumbnail(
    imageUrl: String?,
    contentDescription: String,
    size: Dp,
    cornerRadius: Dp = 14.dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(cornerRadius),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.size(size),
    ) {
        if (imageUrl.isNullOrBlank()) {
            ProductPlaceholderIcon(size = size)
        } else {
            val request = remember(imageUrl, context) {
                ImageRequest.Builder(context)
                    .data(imageUrl)
                    .crossfade(true)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .build()
            }
            SubcomposeAsyncImage(
                model = request,
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp),
                loading = { ProductPlaceholderIcon(size = size) },
                error = { ProductPlaceholderIcon(size = size) },
            )
        }
    }
}

@Composable
private fun ProductPlaceholderIcon(size: Dp) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Default.LocalDrink,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size((size * 0.42f).coerceIn(18.dp, 56.dp)),
        )
    }
}

@Composable
fun DataSourceFooterCard(
    modifier: Modifier = Modifier,
    dataSourceText: String = OfficialCatalog.DATA_SOURCE_TEXT,
    extraNote: String? = null,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = dataSourceText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!extraNote.isNullOrBlank()) {
                    Text(
                        text = extraNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
fun ChildEditorDialog(
    initialChild: ChildEntity? = null,
    onDismiss: () -> Unit,
    onConfirm: (name: String, note: String) -> Unit,
) {
    var name by remember(initialChild) { mutableStateOf(initialChild?.name.orEmpty()) }
    var note by remember(initialChild) { mutableStateOf(initialChild?.note.orEmpty()) }
    val isEdit = initialChild != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEdit) "編輯孩子資料" else "新增孩子",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("孩子暱稱或姓名") },
                    placeholder = { Text("例如：小寶、大寶") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("child_name_input"),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("備註（選填）") },
                    placeholder = { Text("例如：國小三年級、數位卡證末四碼") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("child_note_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim(), note.trim()) },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier.testTag("child_save_button"),
            ) {
                Text(if (isEdit) "儲存變更" else "確認新增")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordRedemptionDialog(
    child: ChildEntity,
    weekWindow: WeekWindow,
    catalogSnapshot: CatalogSnapshot = OfficialCatalogParser.builtInSnapshot(),
    onDismiss: () -> Unit,
    onConfirm: (channel: Channel, product: OfficialProduct, redeemedDateIso: String) -> Unit,
) {
    var selectedChannel by remember { mutableStateOf(Channel.SEVEN_ELEVEN) }
    val channelProducts = remember(selectedChannel, catalogSnapshot) {
        catalogSnapshot.getProductsForChannel(selectedChannel)
    }
    var selectedProduct by remember(selectedChannel, catalogSnapshot) {
        mutableStateOf(channelProducts.firstOrNull())
    }

    val weekDates = remember(weekWindow.weekStartIso) {
        buildWeekDayOptions(weekWindow.weekStartIso)
    }
    var selectedDateIso by remember(weekWindow.todayIso) {
        mutableStateOf(
            if (weekDates.any { it.first == weekWindow.todayIso }) weekWindow.todayIso
            else weekWindow.weekStartIso,
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "記錄本週兌換",
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = "孩子：${child.name}・週次：${weekWindow.displayRange}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "1. 選擇兌換日期",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    weekDates.forEach { (iso, label) ->
                        FilterChip(
                            selected = selectedDateIso == iso,
                            onClick = { selectedDateIso = iso },
                            label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                        )
                    }
                }

                Text(
                    text = "2. 選擇七大合作通路",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Channel.entries.forEach { channel ->
                        FilterChip(
                            selected = selectedChannel == channel,
                            onClick = { selectedChannel = channel },
                            label = { Text(channel.shortName, style = MaterialTheme.typography.labelMedium) },
                        )
                    }
                }

                Text(
                    text = "3. 選擇「${selectedChannel.displayName}」官方品項（${channelProducts.size} 項）",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp),
                ) {
                    LazyColumn(
                        modifier = Modifier.padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(channelProducts, key = { it.id }) { product ->
                            val isSelected = selectedProduct?.id == product.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                        else Color.Transparent,
                                    )
                                    .clickable { selectedProduct = product }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ProductThumbnail(
                                    imageUrl = product.imageUrl,
                                    contentDescription = product.fullTitle,
                                    size = 40.dp,
                                    cornerRadius = 8.dp,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = product.fullTitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val prod = selectedProduct ?: return@Button
                    onConfirm(selectedChannel, prod, selectedDateIso)
                },
                enabled = selectedProduct != null,
                modifier = Modifier.testTag("confirm_redemption_button"),
            ) {
                Text("確認標記已兌換")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
    )
}

private fun buildWeekDayOptions(weekStartIso: String): List<Pair<String, String>> {
    val start = TaipeiDateUtil.parseIsoDate(weekStartIso) ?: return listOf(weekStartIso to weekStartIso)
    val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TaipeiDateUtil.taipeiTimeZone }
    val mdFmt = SimpleDateFormat("M/d", Locale.TAIWAN).apply { timeZone = TaipeiDateUtil.taipeiTimeZone }
    val weekdayNames = listOf("一", "二", "三", "四", "五", "六", "日")
    return (0..6).map { offset ->
        val day = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, offset) }
        val iso = isoFmt.format(day.time)
        val label = "${mdFmt.format(day.time)}(${weekdayNames[offset]})"
        iso to label
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
