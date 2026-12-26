package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.catalog.CatalogSnapshot
import com.example.data.catalog.OfficialAnnouncementItem
import com.example.data.catalog.OfficialCatalog
import com.example.data.catalog.StructuredOfficialBonus
import com.example.data.local.ChildEntity
import com.example.data.local.RedemptionEntity
import com.example.data.model.Channel
import com.example.data.model.OfficialProduct
import com.example.ui.ChildWeeklyStatus
import com.example.ui.WeeklyUiState
import com.example.ui.components.ChannelBadge
import com.example.ui.components.ChildEditorDialog
import com.example.ui.components.DataSourceFooterCard
import com.example.ui.components.RecordRedemptionDialog
import com.example.ui.components.openExternalUrlSafely
import com.example.util.TaipeiDateUtil

@Composable
fun WeeklyScreen(
    uiState: WeeklyUiState,
    catalogSnapshot: CatalogSnapshot,
    onAddChild: (name: String, note: String) -> Unit,
    onUpdateChild: (child: ChildEntity, name: String, note: String) -> Unit,
    onDeleteChild: (child: ChildEntity) -> Unit,
    onRecordRedemption: (child: ChildEntity, channel: Channel, product: OfficialProduct, dateIso: String) -> Unit,
    onCancelRedemption: (redemptionId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showAddChildDialog by remember { mutableStateOf(false) }
    var editingChild by remember { mutableStateOf<ChildEntity?>(null) }
    var deletingChild by remember { mutableStateOf<ChildEntity?>(null) }
    var recordingForChild by remember { mutableStateOf<ChildEntity?>(null) }
    var cancelingRedemption by remember { mutableStateOf<RedemptionEntity?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("weekly_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. 晨間清爽鮮奶主題 Hero 週期卡
        item(key = "weekly_hero") {
            WeeklyHeroCard(uiState = uiState)
        }

        // 2. 官網自動檢查之加碼週或近期活動公告提示
        uiState.activeStructuredBonus?.let { bonus ->
            item(key = "bonus_week_banner") {
                BonusWeekBannerCard(
                    bonus = bonus,
                    onOpenOfficial = { openExternalUrlSafely(context, bonus.sourceUrl) },
                )
            }
        } ?: uiState.recentPromotionNotice?.let { notice ->
            item(key = "recent_promotion_notice_banner") {
                RecentOfficialPromotionBannerCard(
                    notice = notice,
                    onOpenOfficial = { openExternalUrlSafely(context, OfficialCatalog.OFFICIAL_ANNOUNCEMENTS_URL) },
                )
            }
        }

        // 3. 孩子區塊標題與新增按鈕
        item(key = "children_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "本週兌換清單",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    val summaryText = if (uiState.totalChildrenCount == 0) {
                        "尚未新增孩子"
                    } else {
                        "已完成 ${uiState.completedChildrenCount} / ${uiState.totalChildrenCount} 位孩子"
                    }
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                FilledTonalButton(
                    onClick = { showAddChildDialog = true },
                    modifier = Modifier.testTag("add_child_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("新增孩子")
                }
            }
        }

        // 4. 孩子列表或空狀態
        if (uiState.childStatuses.isEmpty()) {
            item(key = "empty_children") {
                EmptyChildrenCard(onAddFirstChild = { showAddChildDialog = true })
            }
        } else {
            items(
                items = uiState.childStatuses,
                key = { it.child.id },
            ) { status ->
                ChildWeeklyCard(
                    status = status,
                    channelIconUrls = catalogSnapshot.channelIconUrls,
                    onEditChild = { editingChild = status.child },
                    onDeleteChild = { deletingChild = status.child },
                    onMarkRedeemed = { recordingForChild = status.child },
                    onCancelRedemption = { cancelingRedemption = it },
                )
            }
        }

        // 5. 官方資料來源標示
        item(key = "weekly_footer") {
            DataSourceFooterCard(
                dataSourceText = catalogSnapshot.dataSourceText,
                extraNote = "每週一 00:00 至週日 23:59 憑數位卡證於七大通路全台門市兌換；所有紀錄僅儲存於本機裝置。",
            )
            Spacer(Modifier.height(8.dp))
        }
    }

    if (showAddChildDialog) {
        ChildEditorDialog(
            onDismiss = { showAddChildDialog = false },
            onConfirm = { name, note ->
                onAddChild(name, note)
                showAddChildDialog = false
            },
        )
    }

    editingChild?.let { target ->
        ChildEditorDialog(
            initialChild = target,
            onDismiss = { editingChild = null },
            onConfirm = { name, note ->
                onUpdateChild(target, name, note)
                editingChild = null
            },
        )
    }

    deletingChild?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingChild = null },
            title = { Text("刪除孩子資料") },
            text = {
                Text("確定要刪除「${target.name}」嗎？既有歷史兌換紀錄將保留於「紀錄」分頁，不會一併消失。")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteChild(target)
                        deletingChild = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("確認刪除")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingChild = null }) {
                    Text("取消")
                }
            },
        )
    }

    recordingForChild?.let { child ->
        RecordRedemptionDialog(
            child = child,
            weekWindow = uiState.weekWindow,
            catalogSnapshot = catalogSnapshot,
            onDismiss = { recordingForChild = null },
            onConfirm = { channel, product, dateIso ->
                onRecordRedemption(child, channel, product, dateIso)
                recordingForChild = null
            },
        )
    }

    cancelingRedemption?.let { record ->
        AlertDialog(
            onDismissRequest = { cancelingRedemption = null },
            title = { Text("取消此筆兌換紀錄") },
            text = {
                Text("確定要取消「${record.childNameSnapshot}」於 ${TaipeiDateUtil.formatDisplayDate(record.redeemedDate)} 兌換的「${record.productNameSnapshot}」嗎？")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCancelRedemption(record.id)
                        cancelingRedemption = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("取消兌換")
                }
            },
            dismissButton = {
                TextButton(onClick = { cancelingRedemption = null }) {
                    Text("保留")
                }
            },
        )
    }
}

@Composable
private fun WeeklyHeroCard(uiState: WeeklyUiState) {
    val week = uiState.weekWindow
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_milk_hero_1797817180874),
                    contentDescription = stringResource(R.string.cd_hero_banner),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0x1A0B3558),
                                    Color(0xAA0E4D82),
                                ),
                            ),
                        ),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.95f),
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(14.dp),
                            )
                            val remainText = if (week.daysAfterToday == 0) {
                                "今日（${week.dayOfWeekLabel}）最後 1 天・23:59 截止"
                            } else {
                                "本週剩餘 ${week.remainingDaysInclusive} 天（含今日 ${week.dayOfWeekLabel}）"
                            }
                            Text(
                                text = remainText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                    Text(
                        text = "臺北市鮮奶週報・生生喝鮮奶",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "本週兌換週期（週一 00:00 ～ 週日 23:59）",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = week.displayRange,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "每人每週",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = "${uiState.weeklyQuota} 瓶",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BonusWeekBannerCard(
    bonus: StructuredOfficialBonus,
    onOpenOfficial: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bonus_week_banner"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "官網加碼週進行中：${bonus.title}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Text(
                        text = "活動期間 ${bonus.startDateIso} ～ ${bonus.endDateIso}，每位孩子本週可兌換 ${bonus.bottlesPerWeek} 瓶。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
            TextButton(
                onClick = onOpenOfficial,
                modifier = Modifier
                    .align(Alignment.End)
                    .testTag("bonus_week_official_link"),
            ) {
                Text("查看官網公告")
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = stringResource(R.string.cd_open_external),
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

@Composable
private fun RecentOfficialPromotionBannerCard(
    notice: OfficialAnnouncementItem,
    onOpenOfficial: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("recent_promotion_notice_banner"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Campaign,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = "官網近期活動公告（${notice.publishDateIso}）",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Text(
                        text = notice.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Text(
                        text = "資料自動取自官網公開公告，實際活動期間與兌換規則以官網公告為準。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                    )
                }
            }
            TextButton(
                onClick = onOpenOfficial,
                modifier = Modifier
                    .align(Alignment.End)
                    .testTag("recent_promo_open_official"),
            ) {
                Text("前往官網查看公告")
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = stringResource(R.string.cd_open_external),
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

@Composable
private fun EmptyChildrenCard(onAddFirstChild: () -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.PersonAdd,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                )
            }
            Text(
                text = "開始記錄孩子的本週鮮奶",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "新增每位孩子的名稱後，即可追蹤每週一至週日的兌換進度、選擇官方通路品項，並享有週五至週日本地提醒。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onAddFirstChild,
                modifier = Modifier.testTag("empty_add_child_button"),
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("新增第一位孩子")
            }
        }
    }
}

@Composable
private fun ChildWeeklyCard(
    status: ChildWeeklyStatus,
    channelIconUrls: Map<Channel, String>,
    onEditChild: () -> Unit,
    onDeleteChild: () -> Unit,
    onMarkRedeemed: () -> Unit,
    onCancelRedemption: (RedemptionEntity) -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (status.isCompleted) {
                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("child_card_${status.child.id}"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            if (status.isCompleted) MaterialTheme.colorScheme.tertiaryContainer
                            else MaterialTheme.colorScheme.primaryContainer,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (status.isCompleted) Icons.Default.CheckCircle else Icons.Default.LocalDrink,
                        contentDescription = null,
                        tint = if (status.isCompleted) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = status.child.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (status.child.note.isNotBlank()) {
                        Text(
                            text = status.child.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // 狀態標籤
                Surface(
                    color = if (status.isCompleted) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    shape = RoundedCornerShape(999.dp),
                ) {
                    val statusLabel = when {
                        status.quota == 1 && status.isCompleted -> "本週已換"
                        status.quota == 1 -> "尚未兌換"
                        status.isCompleted -> "已完成 ${status.redeemedCount}/${status.quota} 瓶"
                        else -> "已換 ${status.redeemedCount}/${status.quota} 瓶"
                    }
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (status.isCompleted) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }

                IconButton(
                    onClick = onEditChild,
                    modifier = Modifier.testTag("edit_child_${status.child.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.cd_edit_child),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }

                IconButton(
                    onClick = onDeleteChild,
                    modifier = Modifier.testTag("delete_child_${status.child.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.cd_delete_child),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            if (status.redemptions.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    status.redemptions.forEach { record ->
                        val channel = Channel.fromId(record.channelId)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (channel != null) {
                                        ChannelBadge(
                                            channel = channel,
                                            iconUrl = channelIconUrls[channel],
                                        )
                                    }
                                    Text(
                                        text = TaipeiDateUtil.formatDisplayDate(record.redeemedDate),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = record.productNameSnapshot,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            IconButton(
                                onClick = { onCancelRedemption(record) },
                                modifier = Modifier.testTag("cancel_redemption_${record.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "取消兌換",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (!status.isCompleted) {
                Button(
                    onClick = onMarkRedeemed,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mark_redeemed_${status.child.id}"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.LocalDrink,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (status.quota > 1) {
                            "標記已兌換（第 ${status.redeemedCount + 1}/${status.quota} 瓶）"
                        } else {
                            "標記本週已兌換"
                        },
                    )
                }
            }
        }
    }
}
