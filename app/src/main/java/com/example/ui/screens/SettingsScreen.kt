package com.example.ui.screens

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.catalog.CatalogSnapshot
import com.example.data.catalog.OfficialCatalog
import com.example.data.local.AppPreferences
import com.example.data.local.ChildEntity
import com.example.data.local.ReminderConfig
import com.example.reminder.ReminderScheduler
import com.example.ui.PromotionUiState
import com.example.ui.components.ChildEditorDialog
import com.example.ui.components.DataSourceFooterCard
import com.example.ui.components.openExternalUrlSafely

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    preferences: AppPreferences,
    children: List<ChildEntity>,
    catalogSnapshot: CatalogSnapshot,
    promotionUiState: PromotionUiState,
    onUpdatePromotionAutoReminderEnabled: (Boolean) -> Unit,
    onUpdateReminder: (ReminderConfig) -> Unit,
    onUpdateExperimentalInventoryEnabled: (Boolean) -> Unit,
    onAddChild: (name: String, note: String) -> Unit,
    onUpdateChild: (child: ChildEntity, name: String, note: String) -> Unit,
    onDeleteChild: (child: ChildEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    // 提醒時間對話框狀態
    var showTimePickerDialog by remember { mutableStateOf(false) }

    // 孩子管理 BottomSheet 狀態
    var showChildrenManager by remember { mutableStateOf(false) }
    var showAddChildDialog by remember { mutableStateOf(false) }
    var editingChild by remember { mutableStateOf<ChildEntity?>(null) }
    var deletingChild by remember { mutableStateOf<ChildEntity?>(null) }

    // 通知權限（Android 13+）：週末提醒
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onUpdateReminder(preferences.reminder.copy(enabled = true))
            Toast.makeText(context, "已開啟週五、週六、週日本地兌換提醒", Toast.LENGTH_SHORT).show()
        } else {
            onUpdateReminder(preferences.reminder.copy(enabled = false))
            Toast.makeText(
                context,
                "未授予通知權限，無法發送本地提醒。您可稍後於系統設定開啟通知權限。",
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    // 通知權限（Android 13+）：官網加碼週自動提醒
    val promotionNotificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onUpdatePromotionAutoReminderEnabled(true)
            Toast.makeText(context, "已開啟官網加碼週與活動自動通知", Toast.LENGTH_SHORT).show()
        } else {
            onUpdatePromotionAutoReminderEnabled(false)
            Toast.makeText(
                context,
                "未授予通知權限，無法自動發送加碼活動通知。您可稍後於系統設定開啟通知權限。",
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "settings_title") {
            Text(
                text = "設定與說明",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        // 1. 孩子管理入口
        item(key = "settings_children") {
            SettingsCard(
                icon = Icons.Default.FamilyRestroom,
                title = "孩子名單管理",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "目前已登錄 ${children.size} 位孩子",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "可新增、編輯或刪除孩子資料（僅存於本機）",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FilledTonalButton(
                        onClick = { showChildrenManager = true },
                        modifier = Modifier.testTag("open_children_manager_button"),
                    ) {
                        Text("管理名單")
                    }
                }
            }
        }

        // 2. 本地提醒設定（週五／六／日）
        item(key = "settings_reminder") {
            SettingsCard(
                icon = Icons.Default.NotificationsActive,
                title = "週五／六／日本地兌換提醒",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "開啟週末提醒通知",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "於週五、週六、週日檢查本地紀錄，僅在尚有孩子未兌換時提醒。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = preferences.reminder.enabled,
                        onCheckedChange = { wantEnable ->
                            if (!wantEnable) {
                                onUpdateReminder(preferences.reminder.copy(enabled = false))
                            } else {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !ReminderScheduler.hasNotificationPermission(context)
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onUpdateReminder(preferences.reminder.copy(enabled = true))
                                    Toast.makeText(context, "已開啟週五、週六、週日本地提醒", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier.testTag("reminder_enable_switch"),
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Column {
                            Text(
                                text = "提醒時間",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = String.format("%02d:%02d", preferences.reminder.hour, preferences.reminder.minute),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { showTimePickerDialog = true },
                        modifier = Modifier.testTag("reminder_time_button"),
                    ) {
                        Text("變更時間")
                    }
                }

                Text(
                    text = "通知音效來源：臺北市鮮奶週報官方網站（milk.tp.edu.tw/mp3/index.mp3），版權歸屬臺北市政府教育局。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 3. 優惠活動／加碼週自動提醒（僅留單一開關，其餘由 App 自動查詢官網並排程通知）
        item(key = "settings_bonus_week") {
            val promo = promotionUiState.snapshot
            SettingsCard(
                icon = Icons.Default.AutoAwesome,
                title = "優惠活動／加碼週自動提醒",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "自動偵測官網加碼週並通知",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "開啟後 App 將於啟動及每日背景自動查詢官網公告，偵測到加碼週或最新活動時主動發送通知，無需手動設定或操作。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = preferences.promotionAutoReminderEnabled,
                        onCheckedChange = { wantEnable ->
                            if (!wantEnable) {
                                onUpdatePromotionAutoReminderEnabled(false)
                                Toast.makeText(context, "已關閉官網加碼週自動通知", Toast.LENGTH_SHORT).show()
                            } else {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !ReminderScheduler.hasNotificationPermission(context)
                                ) {
                                    promotionNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onUpdatePromotionAutoReminderEnabled(true)
                                    Toast.makeText(context, "已開啟官網加碼週與活動自動通知", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier.testTag("promotion_auto_reminder_switch"),
                    )
                }

                if (promo.hasEverChecked) {
                    val highlight = promo.recentPromotionAnnouncements.firstOrNull() ?: promo.latestAnnouncement
                    val autoStatusText = buildString {
                        append("上次自動同步：${promo.checkedDateLabel}")
                        if (highlight != null) {
                            append("・最新相關公告（${highlight.publishDateIso}）：${highlight.title}")
                        }
                    }
                    Text(
                        text = autoStatusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("official_promotion_status_text"),
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("promotion_historical_reference_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "歷年常見活動類型參考（非現行活動）",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "• 世界乳品日／世界學校乳品日加碼：曾於 2026 年 5 月世界乳品日、9/30 世界學校乳品日當週加發 1 瓶（當週 2 瓶）。\n" +
                                "• 寒暑假續領：2.0 起全年無休，曾開放 2026 年 6 月畢業生持原卡續領至 8/30。\n" +
                                "• 抽獎與學習任務：如「週週喝、月月抽」、2.0 抽獎三重奏（月月抽、達標／百萬人次、全勤獎）、酷AI課程包自主學習。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "※ 以上僅為歷年活動紀錄參考，不代表現行活動；實際加碼週、資格與辦法均以官網公告為準。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                TextButton(
                    onClick = { openExternalUrlSafely(context, OfficialCatalog.OFFICIAL_ANNOUNCEMENTS_URL) },
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                    modifier = Modifier.testTag("official_promotion_source_link"),
                ) {
                    Text(
                        text = "資料來源：臺北市鮮奶週報官網公告（milk.tp.edu.tw）",
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = stringResource(R.string.cd_open_external),
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }

        // 3.5 即時庫存查詢（實驗性）開關
        item(key = "settings_experimental_inventory") {
            SettingsCard(
                icon = Icons.Default.Inventory2,
                title = "即時庫存查詢（實驗性）",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "啟用三家通路實驗性庫存查詢",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "僅於開啟門市頁或手動重新整理時查詢，結果快取 10 分鐘。若 7-ELEVEN、全家或萊爾富無公開免登入介面或查詢異常，將自動降級為「庫存請至通路 App 查詢」。關閉後一律不發送庫存請求。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = preferences.experimentalInventoryEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateExperimentalInventoryEnabled(enabled)
                            val msg = if (enabled) {
                                "已開啟即時庫存查詢（實驗性）"
                            } else {
                                "已關閉即時庫存查詢，所有門市將降級為「庫存請至通路 App 查詢」"
                            }
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.testTag("experimental_inventory_switch"),
                    )
                }
            }
        }

        // 4. 臺北市政策簡介與官方網站
        item(key = "settings_policy") {
            SettingsCard(
                icon = Icons.Default.Info,
                title = "臺北市鮮奶週報・政策簡介",
            ) {
                Text(
                    text = "臺北市「鮮奶週報－生生喝鮮奶」提供符合資格之學童，每週一 00:00 至週日 23:59 憑數位卡證至 7-ELEVEN、OK、全家、全聯福利中心、美廉社Simple Mart、樂家康超市及萊爾富全台門市兌換 1 瓶鮮乳或豆漿（實際資格、加碼週與品項調整均以官方公告為準）。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { openExternalUrlSafely(context, OfficialCatalog.OFFICIAL_HOME_URL) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("open_official_home_button"),
                    ) {
                        Text("北市官網")
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = stringResource(R.string.cd_open_external),
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    OutlinedButton(
                        onClick = { openExternalUrlSafely(context, OfficialCatalog.OFFICIAL_PRODUCTS_URL) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("open_official_products_button"),
                    ) {
                        Text("官方品項頁")
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = stringResource(R.string.cd_open_external),
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }

                DataSourceFooterCard(
                    dataSourceText = catalogSnapshot.dataSourceText,
                    extraNote = "${OfficialCatalog.IMAGE_ATTRIBUTION_TEXT}。",
                )
            }
        }

        // 5. 新北市鮮奶幸福週介紹說明（雙北用戶參考）
        item(key = "settings_ntpc_milk_week") {
            SettingsCard(
                icon = Icons.Default.LocationCity,
                title = "新北市「鮮奶幸福週－生生喝鮮乳」",
            ) {
                Text(
                    text = "• 補助對象：滿 2 歲至 15 歲學齡（小學、國中應屆畢業當年 7 月 31 日止），學籍或戶籍在新北市之學幼童。\n" +
                        "• 使用卡證：學前階段（滿 2 歲至入學前）持「新北幸福卡」、小學階段（滿 6 至 12 歲學齡）持「新北兒童卡」、國中階段（滿 12 至 15 歲學齡）持「數位學生證」。\n" +
                        "• 兌領內容與週期：每週一 00:00 至週日 23:59 靠卡感應兌領 1 瓶指定乳品（鮮乳、豆漿，或全聯門市優酪乳），全年 52 週寒暑假不中斷；當週未兌領不累積至次週。\n" +
                        "• 合作通路：超商（7-ELEVEN、全家、萊爾富、OK）及超市（全聯、美廉社、樂家康部分超市）。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Text(
                    text = "資料來源：新北市政府福利補助自己查（主辦：新北市教育局衛生保健及環境教育科，電話 (02)2960-3456 分機 2780）。實際資格、卡證申辦、通路與品項均以新北市官方公告為準。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { openExternalUrlSafely(context, OfficialCatalog.NTPC_WELFARE_MILK_URL) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("open_ntpc_welfare_button"),
                    ) {
                        Text("新北福利專頁")
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = stringResource(R.string.cd_open_external),
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    OutlinedButton(
                        onClick = { openExternalUrlSafely(context, OfficialCatalog.NTPC_MILK_HOME_URL) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("open_ntpc_milk_home_button"),
                    ) {
                        Text("鮮奶幸福週網站")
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

        // 6. 精簡單行連結（非官方聲明、隱私權政策、GitHub 開源）
        item(key = "settings_compact_legal_links") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .testTag("settings_legal_links_row"),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "民間開源非官方",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "・",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
                TextButton(
                    onClick = { openExternalUrlSafely(context, OfficialCatalog.PRIVACY_POLICY_URL) },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("open_privacy_policy_link"),
                ) {
                    Text(
                        text = "隱私權政策",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                Text(
                    text = "・",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
                TextButton(
                    onClick = { openExternalUrlSafely(context, OfficialCatalog.GITHUB_REPO_URL) },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("open_github_home_button"),
                ) {
                    Text(
                        text = "GitHub 開源",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }

    // 提醒時間選擇器
    if (showTimePickerDialog) {
        val timePickerState = rememberTimePickerState(
            initialHour = preferences.reminder.hour,
            initialMinute = preferences.reminder.minute,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { showTimePickerDialog = false },
            title = { Text("設定週五／六／日提醒時間") },
            text = {
                TimePicker(state = timePickerState)
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateReminder(
                            preferences.reminder.copy(
                                hour = timePickerState.hour,
                                minute = timePickerState.minute,
                            ),
                        )
                        showTimePickerDialog = false
                        Toast.makeText(
                            context,
                            String.format("已更新提醒時間為 %02d:%02d", timePickerState.hour, timePickerState.minute),
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                ) {
                    Text("確認")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePickerDialog = false }) {
                    Text("取消")
                }
            },
        )
    }

    // 孩子管理 BottomSheet
    if (showChildrenManager) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showChildrenManager = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "孩子名單管理",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    FilledTonalButton(onClick = { showAddChildDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("新增")
                    }
                }

                if (children.isEmpty()) {
                    Text(
                        text = "目前尚未新增孩子，點選右上角「新增」即可建立。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        items(children, key = { it.id }) { child ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = child.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        if (child.note.isNotBlank()) {
                                            Text(
                                                text = child.note,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    IconButton(onClick = { editingChild = child }) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = stringResource(R.string.cd_edit_child),
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    IconButton(onClick = { deletingChild = child }) {
                                        Icon(
                                            imageVector = Icons.Outlined.Delete,
                                            contentDescription = stringResource(R.string.cd_delete_child),
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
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

    editingChild?.let { child ->
        ChildEditorDialog(
            initialChild = child,
            onDismiss = { editingChild = null },
            onConfirm = { name, note ->
                onUpdateChild(child, name, note)
                editingChild = null
            },
        )
    }

    deletingChild?.let { child ->
        AlertDialog(
            onDismissRequest = { deletingChild = null },
            title = { Text("刪除孩子資料") },
            text = { Text("確定要刪除「${child.name}」嗎？既有歷史紀錄仍會保留。") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteChild(child)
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
}

@Composable
private fun SettingsCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    content: @Composable () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            content()
        }
    }
}
