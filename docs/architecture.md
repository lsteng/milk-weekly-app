---
title: 系統架構與模組設計
id: milk-weekly-architecture
type: architecture
tags:
  - architecture
  - mvvm
  - room
  - datastore
  - alarmmanager
  - firebase
updated: 2026-12-26
summary: 記錄鮮奶週報（milk-weekly-app）的技術棧、套件分層、本機儲存、背景排程通知、Firebase 診斷整合與測試架構。
related:
  - ./overview.md
  - ./data-sources.md
  - ../CODING_STYLE.md
---

# 系統架構與模組設計

## 1. 技術棧

- **語言與 UI**：Kotlin、Jetpack Compose、Material 3（Edge-to-Edge + 響應式 `NavigationBar` / `NavigationRail`）
- **狀態管理**：`AndroidViewModel`（`MilkWeeklyViewModel`）+ `StateFlow` / `collectAsStateWithLifecycle`
- **本機持久化**：Room（SQLite，經 KSP 產生程式碼）+ Jetpack DataStore Preferences + 本機檔案快取（JSON）
- **網路與圖片**：OkHttp、Retrofit + Moshi（KSP）、Coil Compose
- **定位**：Google Play Services Location（`FusedLocationProviderClient`，僅前台單次取得）
- **本地排程**：Android `AlarmManager`（`setAndAllowWhileIdle`）+ `BroadcastReceiver`
- **使用分析與診斷**：Firebase BOM、Firebase Analytics、Firebase Crashlytics
- **測試**：JUnit 4、Kotlin Coroutines Test、Robolectric

## 2. 套件與目錄分層

程式碼位於 `app/src/main/java/com/example/`（`namespace = "com.example"`，`applicationId = "com.milkweekly.app"`）：

```text
com.example/
├── MainActivity.kt                  # 進入點、Firebase setUserId、Edge-to-Edge、五分頁導覽
├── data/
│   ├── catalog/
│   │   ├── OfficialCatalog.kt       # 內建核對清冊、官方 URL 與來源常數
│   │   ├── OfficialCatalogSync.kt   # 官網 /api/channel-data 同步、合理性檢核與本機快取
│   │   └── OfficialPromotionSync.kt # 官網 /api/announcements 解析、關鍵字比對與提醒去重
│   ├── inventory/
│   │   ├── InventoryProvider.kt     # 庫存 Provider 介面與降級實作
│   │   ├── InventoryService.kt      # 10 分鐘快取、開關控制與降級協調
│   │   ├── SevenElevenInventoryProvider.kt
│   │   ├── FamilyMartInventoryProvider.kt
│   │   └── HiLifeInventoryProvider.kt
│   ├── local/
│   │   ├── MilkWeeklyEntities.kt    # ChildEntity、RedemptionEntity
│   │   ├── MilkWeeklyDaos.kt        # ChildDao、RedemptionDao
│   │   ├── MilkWeeklyDatabase.kt    # RoomDatabase 單例
│   │   └── AppPreferencesRepository.kt # DataStore（提醒設定、活動自動提醒、實驗庫存開關、去重鍵）
│   ├── model/
│   │   ├── Channel.kt               # 七大合作通路定義
│   │   └── NearbyStore.kt           # 門市資料模型
│   ├── nearby/
│   │   ├── DeviceLocationHelper.kt  # 前台單次定位取得座標
│   │   ├── ChannelMatcher.kt        # OSM 名稱／品牌比對至七大合作通路
│   │   └── OsmStoreRepository.kt    # Nominatim / Overpass / Photon 查詢與 10 分鐘快取
│   └── repository/
│       └── MilkWeeklyRepository.kt  # 整合本機孩子與兌換紀錄操作
├── reminder/
│   ├── ReminderScheduler.kt         # 通知頻道、週末提醒與每日官網公告檢查排程、推播建立
│   └── ReminderReceiver.kt          # ReminderReceiver、PromotionCheckReceiver、BootReceiver
├── ui/
│   ├── MilkWeeklyViewModel.kt       # 單一 ViewModel 協調本機資料、官網同步、門市與庫存狀態
│   ├── components/CommonComponents.kt
│   ├── screens/                     # WeeklyScreen, NearbyScreen, ProductsScreen, HistoryScreen, SettingsScreen
│   └── theme/                       # Color.kt, Type.kt, Theme.kt
└── util/
    └── TaipeiDateUtil.kt            # Asia/Taipei 週次區間與日期解析工具
```

## 3. 本機資料與快取架構

| 儲存機制 | 存放內容 | 特性 |
| --- | --- | --- |
| Room（`MilkWeeklyDatabase`） | 孩子名單（`children`）、兌換紀錄（`redemptions`） | 透過 Flow 即時反映於 UI，完全留存本機 |
| DataStore Preferences | 週末提醒開關與時分、加碼週自動提醒開關、已推播公告去重鍵（`lastNotifiedPromotionKey`）、實驗性庫存開關 | 輕量鍵值持久化，免手動遷移 |
| App 內部檔案快取（`filesDir`） | `official_catalog_cache.json`、`official_promotion_cache.json` | 採寫入暫存檔後原子更名（atomic rename），24 小時自動同步間隔 |
| 記憶體快取 | 附近門市查詢結果（10 分鐘）、庫存查詢結果（10 分鐘） | 避免短時間重複請求外部服務 |

## 4. 本地排程與通知流程

- **通知頻道**：`ReminderScheduler.CHANNEL_ID`（`milk_weekly_reminder_cow_v2`），建立時會移除舊頻道 `milk_weekly_reminder` 並套用 `res/raw/milk_cow_moo.mp3` 音效與單色小圖示 `R.drawable.ic_stat_milk_bottle`。
- **週末兌換提醒（`ReminderReceiver`）**：使用 `AlarmManager.setAndAllowWhileIdle` 排程至下一個週五／六／日指定時間（不申請敏感精確鬧鐘權限）；觸發時讀取本機 Room 紀錄，僅在尚有未兌換孩子時發送通知，並自動排程下一次。
- **官網活動自動檢查（`PromotionCheckReceiver`）**：使用者開啟「優惠活動／加碼週自動提醒」開關後，每日於臺北時間 `09:30` 背景請求 `/api/announcements`；若偵測到尚未推播過之結構化加碼週或近 14 天內相關公告，立即發送通知並更新 `lastNotifiedPromotionKey` 去重。App 啟動時若符合 24 小時同步條件亦會自動檢查。
- **重開機復原（`BootReceiver`）**：監聽 `BOOT_COMPLETED`，依 DataStore 偏好重新註冊週末提醒與每日官網活動檢查。

## 5. Firebase 診斷整合

- `MainActivity.onCreate` 內以 `runCatching` 包裹讀取 `Settings.Secure.ANDROID_ID`，僅呼叫 `FirebaseAnalytics.setUserId(androidId)` 與 `FirebaseCrashlytics.setUserId(androidId)`。
- 不埋設自訂事件，不寫入孩子姓名或兌換內容；若於測試環境或無效值時自動略過，不影響主流程。

## 6. 測試架構

- 單元與元件測試位於 `app/src/test/java/com/example/`，使用 JUnit 4 + Robolectric 在本機 JVM 執行（涵蓋日期計算、官網清冊與公告解析、活動關鍵字與歷史非現行檢查、去重與排程計算、通知頻道與音效資源載入、OSM 通路比對與庫存降級）。
- 不建立依賴模擬器或 `adb` 的 instrumented tests。
