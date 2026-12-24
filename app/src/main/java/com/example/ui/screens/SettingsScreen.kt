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
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Remove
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.local.BonusWeekConfig
import com.example.data.local.ChildEntity
import com.example.data.local.ReminderConfig
import com.example.reminder.ReminderScheduler
import com.example.ui.components.ChildEditorDialog
import com.example.ui.components.DataSourceFooterCard
import com.example.ui.components.openExternalUrlSafely
import com.example.util.TaipeiDateUtil

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    preferences: AppPreferences,
    children: List<ChildEntity>,
    catalogSnapshot: CatalogSnapshot,
    onUpdateReminder: (ReminderConfig) -> Unit,
    onUpdateBonusWeek: (BonusWeekConfig) -> Unit,
    onUpdateExperimentalInventoryEnabled: (Boolean) -> Unit,
    onAddChild: (name: String, note: String) -> Unit,
    onUpdateChild: (child: ChildEntity, name: String, note: String) -> Unit,
    onDeleteChild: (child: ChildEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    // 提醒時間對話框狀態
    var showTimePickerDialog by remember { mutableStateOf(false) }

    // 加碼週表單狀態
    var bonusEnabled by remember { mutableStateOf(preferences.bonusWeek.enabled) }
    var bonusTitle by remember { mutableStateOf(preferences.bonusWeek.title) }
    var bonusStart by remember { mutableStateOf(preferences.bonusWeek.startDateIso) }
    var bonusEnd by remember { mutableStateOf(preferences.bonusWeek.endDateIso) }
    var bonusBottles by remember { mutableIntStateOf(preferences.bonusWeek.bottlesPerWeek) }
    var bonusValidationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(preferences.bonusWeek) {
        bonusEnabled = preferences.bonusWeek.enabled
        bonusTitle = preferences.bonusWeek.title
        bonusStart = preferences.bonusWeek.startDateIso
        bonusEnd = preferences.bonusWeek.endDateIso
        bonusBottles = preferences.bonusWeek.bottlesPerWeek
    }

    // 孩子管理 BottomSheet 狀態
    var showChildrenManager by remember { mutableStateOf(false) }
    var showAddChildDialog by remember { mutableStateOf(false) }
    var editingChild by remember { mutableStateOf<ChildEntity?>(null) }
    var deletingChild by remember { mutableStateOf<ChildEntity?>(null) }

    // 通知權限（Android 13+）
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
            }
        }

        // 3. 加碼週設定
        item(key = "settings_bonus_week") {
            SettingsCard(
                icon = Icons.Default.AutoAwesome,
                title = "加碼週設定",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "啟用加碼週提醒與額度",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "活動期間內首頁將顯示加碼提示，每位孩子可記錄至設定瓶數。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = bonusEnabled,
                        onCheckedChange = { checked ->
                            bonusEnabled = checked
                            if (checked && bonusStart.isBlank() && bonusEnd.isBlank()) {
                                val week = TaipeiDateUtil.currentWeekWindow()
                                bonusStart = week.weekStartIso
                                bonusEnd = week.weekEndIso
                            }
                            if (!checked) {
                                bonusValidationError = null
                                onUpdateBonusWeek(
                                    BonusWeekConfig(
                                        enabled = false,
                                        title = bonusTitle,
                                        startDateIso = bonusStart,
                                        endDateIso = bonusEnd,
                                        bottlesPerWeek = bonusBottles,
                                    ),
                                )
                            }
                        },
                        modifier = Modifier.testTag("bonus_enable_switch"),
                    )
                }

                OutlinedTextField(
                    value = bonusTitle,
                    onValueChange = { bonusTitle = it },
                    label = { Text("活動名稱") },
                    placeholder = { Text("例如：兒童節加碼週") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bonus_title_input"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = bonusStart,
                        onValueChange = { bonusStart = it },
                        label = { Text("開始日期") },
                        placeholder = { Text("YYYY-MM-DD") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bonus_start_input"),
                    )
                    OutlinedTextField(
                        value = bonusEnd,
                        onValueChange = { bonusEnd = it },
                        label = { Text("結束日期") },
                        placeholder = { Text("YYYY-MM-DD") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bonus_end_input"),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "每週可兌換瓶數",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (bonusBottles > 1) bonusBottles-- },
                            modifier = Modifier.testTag("bonus_bottles_minus"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Remove,
                                contentDescription = "減少每週瓶數",
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Text(
                            text = "$bonusBottles 瓶",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                        IconButton(
                            onClick = { if (bonusBottles < 7) bonusBottles++ },
                            modifier = Modifier.testTag("bonus_bottles_plus"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "增加每週瓶數",
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                bonusValidationError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            val week = TaipeiDateUtil.currentWeekWindow()
                            bonusStart = week.weekStartIso
                            bonusEnd = week.weekEndIso
                            bonusValidationError = null
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("填入本週日期")
                    }
                    Button(
                        onClick = {
                            if (bonusEnabled) {
                                val startCal = TaipeiDateUtil.parseIsoDate(bonusStart.trim())
                                val endCal = TaipeiDateUtil.parseIsoDate(bonusEnd.trim())
                                when {
                                    startCal == null || endCal == null -> {
                                        bonusValidationError = "日期格式請填寫為 YYYY-MM-DD（例如：2026-12-21）。"
                                        return@Button
                                    }
                                    endCal.before(startCal) -> {
                                        bonusValidationError = "結束日期不可早於開始日期。"
                                        return@Button
                                    }
                                }
                            }
                            bonusValidationError = null
                            onUpdateBonusWeek(
                                BonusWeekConfig(
                                    enabled = bonusEnabled,
                                    title = bonusTitle.trim(),
                                    startDateIso = bonusStart.trim(),
                                    endDateIso = bonusEnd.trim(),
                                    bottlesPerWeek = bonusBottles,
                                ),
                            )
                            Toast.makeText(context, "已儲存加碼週設定", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bonus_save_button"),
                    ) {
                        Text("儲存設定")
                    }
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

        // 4. 政策簡介與官方網站
        item(key = "settings_policy") {
            SettingsCard(
                icon = Icons.Default.Info,
                title = "政策簡介與官方網站",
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
                        Text("官方網站")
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

        // 5. 非官方聲明與開源資訊
        item(key = "settings_disclaimer_opensource") {
            SettingsCard(
                icon = Icons.Default.Code,
                title = "非官方聲明與開源資訊",
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.unofficial_disclaimer),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }

                Text(
                    text = "GitHub：https://github.com/lsteng/milk-weekly-app",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "本開源專案採用 MIT 授權，歡迎檢視原始碼或回報問題。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = { openExternalUrlSafely(context, "https://github.com/lsteng/milk-weekly-app") },
                    modifier = Modifier.testTag("open_github_home_button"),
                ) {
                    Text("開啟 GitHub 專案頁")
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = stringResource(R.string.cd_open_external),
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }

        // 6. 隱私權說明
        item(key = "settings_privacy") {
            SettingsCard(
                icon = Icons.Default.PrivacyTip,
                title = "隱私權說明",
            ) {
                Text(
                    text = "• 不需登入帳號，不含廣告 SDK。\n" +
                        "• 孩子名單、本週兌換狀態、歷史紀錄與提醒設定全數儲存在本機裝置，不會上傳至任何伺服器。\n" +
                        "• 本 App 使用 Google Firebase Analytics（僅啟用預設基本統計，未埋設自訂事件）與 Firebase Crashlytics（當機回報）以改善穩定性，並以裝置 Android ID 設定診斷用識別碼（詳見 PRIVACY.md）。\n" +
                        "• 定位權限僅於您主動點選「目前定位」時在裝置端讀取，不會在背景追蹤或留存於伺服器。\n" +
                        "• 使用「附近門市」功能時，僅會將您查詢的地點文字或當次查詢座標傳送至第三方 OpenStreetMap 公開服務（Overpass / Photon / Nominatim）以取得附近門市資訊。\n" +
                        "• App 啟動超過 24 小時或您手動點選「更新資料」時，會向臺北市鮮奶週報官方網站（milk.tp.edu.tw）唯讀抓取最新公開通路商品清單與官方商品圖，不傳送任何個人資料。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
