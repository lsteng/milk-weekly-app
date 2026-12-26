# 鮮奶週報（milk-weekly-app）程式風格與開發規範

本文件記錄「鮮奶週報」（`com.milkweekly.app`）Android 專案目前採用之程式風格、架構分層、資料原則、Firebase 整合與版控／文件慣例，供後續維護與協作遵循。

## 1. 語言、工具鏈與依賴管理

- **開發語言**：全面使用 **Kotlin**，UI 全面採用 **Jetpack Compose + Material 3**（除資源與 Manifest 外不使用 XML Layout）。
- **建置工具**：Gradle Kotlin DSL（`*.gradle.kts`），依賴與外掛版本統一集中於 `gradle/libs.versions.toml`（Version Catalog）；於 `app/build.gradle.kts` 以 dot-notation 參照。
- **註解處理器**：統一使用 **KSP**（供 Room 與 Moshi codegen 使用），不混用 kapt。
- **非同步處理**：使用 Kotlin Coroutines 與 `Flow` / `StateFlow`，於 Compose 中以 `collectAsStateWithLifecycle()` 收集狀態。
- **依賴精簡**：未使用的依賴保留註解而非啟用，避免不必要地膨脹 APK／AAB 體積。

## 2. Kotlin 與 Jetpack Compose 慣例

- **單向資料流（UDF）**：
  - `MilkWeeklyViewModel` 為畫面狀態的單一來源，以 `StateFlow` 暴露不可變 UI State。
  - 各分頁 Composable（`ui/screens/*`）以參數接收狀態與回呼函式，不直接持有資料庫或網路實例。
- **集中主題與色票**：
  - 顏色、字體與主題集中於 `ui/theme/Color.kt`、`Type.kt`、`Theme.kt`。
  - Composable 內不寫死十六進位色碼，統一透過 `MaterialTheme.colorScheme` 與 `MaterialTheme.typography` 取用。
- **Edge-to-Edge 與適應性佈局**：
  - `MainActivity` 啟用 `enableEdgeToEdge()`，搭配 `Scaffold(contentWindowInsets = WindowInsets.safeDrawing)`。
  - 使用 `BoxWithConstraints` 依可用寬度切換 `NavigationBar`（手機）與 `NavigationRail`（平板／寬螢幕），不以固定螢幕寬高寫死版面。
- **無障礙與測試標記**：
  - 所有互動元件維持至少 `48.dp` 觸控目標（必要時只縮放內部 `Icon` 尺寸，不縮小 `IconButton` 本體）。
  - 具語意的圖片與圖示皆提供 `contentDescription`；純裝飾圖示設為 `null`。
  - 主要互動元件與列表區塊加上 `snake_case` 之 `Modifier.testTag("...")` 以便測試定位。
- **元件模組化**：
  - 單一檔案盡量保持簡潔可讀；跨分頁共用元件（如通路圖示頭像、孩子編輯對話框、資料來源頁尾、外部連結與地圖開啟工具）集中於 `ui/components/CommonComponents.kt`。

## 3. 命名慣例

| 類型 | 慣例 | 專案範例 |
| --- | --- | --- |
| `applicationId` / `namespace` | 固定不任意更動 | `applicationId = "com.milkweekly.app"`、`namespace = "com.example"` |
| 類別與 Composable | `PascalCase` | `MilkWeeklyViewModel`、`WeeklyScreen`、`ChannelIconAvatar` |
| 函式與變數 | `camelCase` | `pendingPromotionAlertForWeek`、`promotionAutoReminderEnabled` |
| 常數 | `UPPER_SNAKE_CASE` | `CHANNEL_ID`、`OFFICIAL_ANNOUNCEMENTS_API_URL` |
| Compose `testTag` | `snake_case` | `promotion_auto_reminder_switch`、`settings_legal_links_row` |
| Drawable 圖示 | `ic_` 前綴 + `snake_case` | `ic_stat_milk_bottle.xml` |
| Raw 音訊資源 | `snake_case` | `res/raw/milk_cow_moo.mp3` |
| 字串資源 ID | 具語意 `snake_case` | `cd_open_external`、`cd_edit_child` |

## 4. 架構分層

專案採用精簡 MVVM + Repository 分層，套件位於 `app/src/main/java/com/example/`：

- `MainActivity.kt`：App 進入點、Edge-to-Edge 設定、五大分頁導覽骨架、Firebase `setUserId` 初始化。
- `data/local/`：本機持久化層，包含 Room 資料庫（`MilkWeeklyDatabase`、`MilkWeeklyEntities`、`MilkWeeklyDaos`）與 DataStore Preferences（`AppPreferencesRepository`）。
- `data/catalog/`：官方資料層，包含內建核對清冊（`OfficialCatalog`）、官網品項同步（`OfficialCatalogSync`）與官網活動／加碼公告偵測（`OfficialPromotionSync`）。
- `data/nearby/`：附近門市查詢層，包含裝置前景單次定位（`DeviceLocationHelper`）、通路名稱比對（`ChannelMatcher`）及 OpenStreetMap Overpass / Photon / Nominatim 查詢（`OsmStoreRepository`）。
- `data/inventory/`：實驗性即時庫存抽象層（`InventoryProvider`、`InventoryService` 及 7-ELEVEN、全家、萊爾富 Provider）。
- `data/model/`：跨層領域資料模型（`Channel`、`NearbyStore`）。
- `data/repository/`：`MilkWeeklyRepository`，封裝孩子與兌換紀錄讀寫。
- `reminder/`：本地排程通知層（`ReminderScheduler`、`ReminderReceiver`、`PromotionCheckReceiver`、`BootReceiver`）。
- `ui/`：`MilkWeeklyViewModel`、`screens/`（5 分頁畫面）、`components/`、`theme/`。
- `util/`：`TaipeiDateUtil`，統一以 `Asia/Taipei` 處理週一 00:00 至週日 23:59 週次區間與日期計算。

## 5. 資料來源與不編造原則

- **唯讀公開來源**：
  - 臺北市鮮奶週報官網（`https://milk.tp.edu.tw/`）：`/api/channel-data`、`/api/announcements`、官方商品圖（`/storage/products/`）、官方通路圖（`/storage/channels/`）及首頁牛叫聲通知音效（`/mp3/index.mp3`）。
  - 新北市鮮奶幸福週參考來源：`https://welfare.ntpc.gov.tw/viewService/show/268437687?actionName=list6&fromOpa=1` 與 `https://milk.ntpc.edu.tw/`。
  - OpenStreetMap 生態系：Overpass API、Komoot Photon、Nominatim（遵守節流與自訂 `User-Agent`）。
- **嚴禁編造資料**：
  - 不自行新增或臆測官方可兌換商品、門市地址或假庫存；缺失時誠實降級（如「地址未提供」、「庫存請至通路 App 查詢」）。
  - 官網公告無結構化加碼週起訖日與瓶數欄位時，一律維持每週預設 1 瓶，不從非結構化標題臆測額度；歷年活動案例僅作介紹參考與公告標題關鍵字過濾，絕不視為現行活動。
  - 商品圖與通路圖一律取自官方公開資源並標示來源，不使用搜尋引擎抓圖或 AI 生成商品圖；載入失敗時以向量占位圖或文字徽章降級。
  - 實驗性庫存查詢嚴守「免登入、不寫死或竊取憑證／Token／`MID_V`、不背景輪詢」，失敗即降級。

## 6. Firebase Analytics 與 Crashlytics 規範

- 僅啟用 **Firebase Analytics**（SDK 預設統計）與 **Firebase Crashlytics**（閃退與異常診斷）。
- **不埋設自訂 Analytics 事件**，亦不將孩子姓名、備註或兌換紀錄寫入任何分析欄位。
- 於 `MainActivity.onCreate` 中以 `runCatching` 讀取裝置原始 `Settings.Secure.ANDROID_ID`，若非空白則呼叫：
  - `FirebaseAnalytics.getInstance(this).setUserId(androidId)`
  - `FirebaseCrashlytics.getInstance().setUserId(androidId)`
- 維持使用 `ANDROID_ID` **原始值**（不額外雜湊或改寫），並確保讀取或初始化異常不會中斷 App 啟動。

## 7. 版控、設定檔與文件慣例

- **`app/google-services.json` 不進版控，CI 由 Secret 注入**：
  - 該檔必須存在於 repo 中，不可加入 `.gitignore`。
  - **AI Studio 同步注意事項**：使用 Google AI Studio 的 Sync to GitHub 功能推送時，平台內建過濾機制可能將 `app/google-services.json` 標記為 `Deleted` 而自遠端刪除。每次同步 GitHub 後務必檢查該檔是否仍存在且內容完整；若遭刪除須立即自先前提交／檢查點還原原始檔案（不可使用範例檔或空檔替代）。
- **商店素材不進 repo**：
  - Google Play 上架圖文、截圖、Feature Graphic 與 `store-assets/` 等商店素材一律不提交至 Git 儲存庫。
- **金鑰與建置設定保護**：
  - 不提交 `*.jks`、`.env`、`debug.keystore`、`local.properties`。
  - 不刪除或修改 `app/build.gradle.kts` 內既有之 `signingConfigs`、`buildTypes` 簽章指派與 `debug.keystore.base64`。
- **README 撰寫規範**：
  - `README.md` **不記載版本號**（`versionCode`／`versionName`）與 **Play 商店審查狀態**，避免文件與實際發佈狀態脫節；版本資訊以 `app/build.gradle.kts` 與 Git Tag／Release 為準。
- **測試要求**：
  - 邏輯與回歸測試寫於 `app/src/test/`（JUnit 4 + Robolectric），不撰寫依賴實體模擬器或 `adb` 的 `androidTest`。

## google-services.json（本機與 CI）

`app/google-services.json` 不進版控（已列入 `.gitignore`）。Clone 後本機建置需自備該檔，放在 `app/google-services.json`；GitHub Actions CI 則由 repository secret `GOOGLE_SERVICES_JSON_B64`（該檔內容的 Base64）在建置前解碼注入。請勿提交該檔。

## 文件同步更新

- 每次功能更新或修復，AI Studio 必須檢查 `README.md` 與 `docs/` 文件是否受影響，並同步更新受影響內容，確保文件與實際功能、行為及設定一致。
- `README.md` 與 `docs/` 文件不記載版本號或審查狀態。
