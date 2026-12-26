# 鮮奶週報（milk-weekly-app） [![Android CI](https://github.com/lsteng/milk-weekly-app/actions/workflows/android.yml/badge.svg)](https://github.com/lsteng/milk-weekly-app/actions/workflows/android.yml)

一款專為臺北市「鮮奶週報－生生喝鮮奶」計畫打造的 Android 民間開源輔助工具，使用 Kotlin、Jetpack Compose 與 Material 3 開發。全程免登入、不含廣告，所有孩子與兌換紀錄皆儲存於本機裝置（另整合 Firebase Analytics 與 Crashlytics 作為基本使用統計與當機診斷，詳見 [PRIVACY.md](PRIVACY.md)）。

[Google Play 下載](https://play.google.com/store/apps/details?id=com.milkweekly.app) · [作品入口](https://lsteng.github.io/) · [MIT License](LICENSE)

## 非官方聲明

> **本 App 為民間開源工具，非臺北市政府官方 App，兌換規則以官方公告為準。**

## 主要功能

- **本週首頁**：
  - 支援多位孩子管理（新增、編輯、刪除），追蹤每位孩子本週已換／未換狀態。
  - 以臺北時區自動計算每週一 00:00 至週日 23:59 的兌換區間與本週剩餘天數。
  - 標記兌換時，從所選合作通路對應的官方品項清單中選擇，並可記錄兌換日期或隨時取消。
  - 自動查詢官網公開公告（<https://milk.tp.edu.tw/api/announcements>）偵測最新活動或加碼消息，無需手動輸入；若官網無結構化加碼日期／瓶數欄位，則自動維持每週預設 1 瓶並保留上次查詢結果，不編造活動或額度。
- **附近門市**：
  - 支援使用裝置定位（僅在裝置端取得單次前台座標）或手動輸入地址／地標搜尋附近門市。
  - 依距離排序顯示七大合作通路門市（7-ELEVEN、OK、全家、全聯福利中心、美廉社Simple Mart、樂家康超市、萊爾富）。
  - 點選門市卡片即可透過系統地圖（`geo:` Intent／Google Maps）開啟導航，亦可點選「查看商品與庫存」檢視該通路官方可兌換商品清單、庫存查詢入口與缺貨處理說明。
- **官方商品清單**：
  - 支援依七大通路篩選與品名關鍵字搜尋，清單與詳情頁皆顯示官方商品圖片縮圖，並以簡潔的官方通路圖示標示可兌換通路（保留無障礙說明）。
  - 清楚標示品名、容量、通路，以及美廉社正康豆奶／正康加鈣豆奶「可兌換 2 瓶」資訊。
  - 內建「官方資料自動更新」與手動重新整理功能，並顯示資料來源與更新日期。
- **兌換歷史紀錄**：
  - 依週次分組保存所有本機兌換紀錄，顯示週次、孩子、通路、品項與日期，並支援刪除單筆紀錄。
- **本地提醒通知**：
  - 透過 Android 內建 `AlarmManager` 於週五、週六、週日指定時間檢查本機紀錄，僅於尚有孩子未完成本週兌換時發送本地提醒；通知採用單色透明底鮮奶瓶剪影圖示，並使用官網牛叫聲作為通知音效。
  - 另於「設定」提供單一「優惠活動／加碼週自動提醒」開關，開啟後由 App 於啟動及每日背景自動查詢官網公告，依加碼（如世界乳品日／世界學校乳品日）、寒暑假與畢業生續領、抽獎與學習任務（如週週喝、月月抽、抽獎三重奏、百萬人次達標、全勤獎、酷AI自主學習）等關鍵字辨識近期新公告並主動發送本地通知（同一公告不重複推播），無需手動設定或操作；設定頁同時列出歷年常見活動類型僅供參考，不將歷史紀錄視為現行活動，實際以官網公告為準。
  - 可於「設定」自由開關及調整週末提醒時間，並處理 Android 13+ 通知權限。

## 資料來源

- 資料來源：臺北市鮮奶週報官方網站 `page3.html`，資料更新日期：`2026-12-21`。
- 臺北市官方網站：<https://milk.tp.edu.tw/>
- 臺北市官方可兌換品項清單：<https://milk.tp.edu.tw/page3.html>
- 新北市「鮮奶幸福週－生生喝鮮乳」參考說明來源：<https://welfare.ntpc.gov.tw/viewService/show/268437687?actionName=list6&fromOpa=1>（並附新北市鮮奶幸福週網站 <https://milk.ntpc.edu.tw/>，實際資格與品項以新北市官方公告為準）
- 內建清單嚴格依據 `2026-12-21` 官方公告核對，共涵蓋 **7 大通路、89 筆通路－商品對應、36 種品項**，無任何自行增減或編造內容：
  - 7-ELEVEN：9 項
  - OK：10 項
  - 全家：13 項
  - 全聯福利中心：19 項
  - 美廉社Simple Mart：10 項（含正康豆奶 170ml、正康加鈣豆奶 170ml 可兌換 2 瓶）
  - 樂家康超市：14 項
  - 萊爾富：14 項

## 商品、通路圖片與通知音效來源

- 本 App 內顯示的所有商品圖片與通路圖示皆取自臺北市鮮奶週報官方網站（<https://milk.tp.edu.tw/page3.html> 所載入之官方公開資料，包含 `https://milk.tp.edu.tw/storage/products/` 商品圖與 `https://milk.tp.edu.tw/storage/channels/` 七大通路圖示），僅供使用者辨識可兌換品項與合作通路使用，不採用搜尋引擎圖片、自行繪製或 AI 生成之圖片。
- 通知提醒音效（`res/raw/milk_cow_moo.mp3`）取自臺北市鮮奶週報官方網站首頁公開音檔（<https://milk.tp.edu.tw/mp3/index.mp3>，官網頁尾標示「版權所有 © 2025 臺北市政府教育局・製作設計:魔數電腦多媒體」），僅供本非官方開源輔助工具之本地通知提醒使用。
- 圖片採 Coil 非同步載入並搭配本機記憶體與磁碟快取；商品圖於載入中、離線或官方無圖時改以清爽鮮奶瓶占位圖示顯示，通路圖示於載入失敗、URL 缺失或無法對應通路時自動降級為通路名稱文字徽章，避免破圖或版面跳動。
- 商品清單、商品詳情、附近門市與門市可兌換清單均明確標示「圖片來源：臺北市鮮奶週報官方網站，僅供辨識」。
- 本 App 為民間開源輔助工具，非臺北市政府或各合作通路官方應用程式；實際商品包裝、容量與現場供應仍以官方公告與門市現場為準。

## 官方資料自動更新

- **自動同步與手動更新**：App 啟動時（若尚未同步過，或距上次成功同步超過 24 小時）會向官方網站公開端點（<https://milk.tp.edu.tw/api/channel-data> 與 <https://milk.tp.edu.tw/api/announcements>）發送唯讀請求，取得最新合作通路、可兌換品項、官方圖片連結與最新公告；商品頁亦提供手動重新整理按鈕。開啟「優惠活動／加碼週自動提醒」後，App 會於每日背景自動檢查官網公告並在偵測到新加碼或活動時主動推播通知。
- **資料合理性驗證與安全降級**：解析後的清冊須通過基本完整性檢核（通路數、品項數、通路－商品對應筆數不可為 0 或異常驟減，且不含空白通路）才會覆蓋本機持久化快取。若遇網路異常、網站維護或格式變動，App 會自動保留上次成功快取或內建核對清冊，並給予不打擾使用者的提示，不會顯示空白或錯誤清單。優惠活動／加碼週若官網無結構化起訖日與瓶數欄位，則維持每週預設 1 瓶，並保留上次自動同步結果。
- **更新日期標示**：成功同步官網時，介面顯示「資料來源：臺北市鮮奶週報官方網站，更新於 YYYY-MM-DD」；使用內建資料時，則顯示「資料來源：臺北市鮮奶週報官方網站 page3.html，資料更新日期：2026-12-21（內建核對）」。

## 庫存查詢功能與限制說明

本專案以 `InventoryProvider` 與 `InventoryService` 架構試作 7-ELEVEN、全家、萊爾富三家通路的實驗性即時庫存整合，並嚴格遵守「**不登入會員帳號、不寫死或竊取憑證／Token／`MID_V`、不編造假庫存**」原則：

- **非官方介面與可能失效風險**：三家通路 App 內的庫存地圖皆屬通路自用未公開介面，並非官方第三方 API，隨時可能調整格式、加上驗證或停止回應。
- **三家通路目前實作與卡點狀態**：
  - **7-ELEVEN（`SevenElevenInventoryProvider`）— 維持降級**：OPENPOINT i地圖底層介面需先以會員／裝置簽發之 `MID_V` 憑證換取短期 `AccessToken`（且會定期過期），無公開免登入介面。為避免竊取或寫死他人憑證，預設誠實降級為「庫存請至通路 App 查詢」。
  - **全家（`FamilyMartInventoryProvider`）— 維持降級**：開源社群常見之 `MapProductInfo`（`ProjectCode=202106302`）屬「友善食光」即期品庫存，與「鮮乳週報地圖」常態鮮乳庫存不同，不可混用。目前尚無公開已驗證之鮮乳週報地圖免登入端點與專屬 `ProjectCode`，因此預設不發送未驗證請求並誠實降級；類別內部已保留 9 秒逾時與 JSON 容錯解析框架供未來驗證後銜接。
  - **萊爾富（`HiLifeInventoryProvider`）— 維持降級**：Hi-Life VIP 門市商品庫存查詢屬 App 內部封閉介面，無公開免登入端點規格，維持誠實降級。
  - **其餘通路（OK、全聯福利中心、美廉社Simple Mart、樂家康超市）**：沿用 `NoVerifiedInventoryProvider`，一律顯示「庫存請至通路 App 查詢」。
- **查詢頻率節制與快取**：
  - 只在使用者點開門市詳情或手動點選重新整理時才觸發查詢，不做背景大量抓取，亦不做自動輪詢。
  - 查詢結果以「通路＋門市／座標」為鍵值快取 **10 分鐘**，快取有效期間內不重複請求；單次網路請求逾時 8–10 秒且失敗不自動連續重試。
- **「即時庫存查詢（實驗性）」開關**：
  - 可於 App「設定」頁一鍵開啟或關閉（預設開啟，並持久化於本機）。關閉後三家通路一律直接降級顯示，且完全不發送庫存查詢請求。
- **降級與顯示行為**：
  - 任一通路發生查詢失敗、逾時、格式變動、需要憑證或開關關閉時，僅該通路自動降級為「**庫存請至通路 App 查詢**」，並提供開啟對應通路 App（未安裝時自動退回公開官網）之按鈕；其他通路不受影響，UI 亦絕不暴露錯誤堆疊，且「未知」絕不會被顯示為 `0` 或「缺貨」。
  - 取得庫存資料時會標示查詢時間與「庫存為通路系統資料，實際以門市為準」。
- **缺貨處理參考**：
  - OK、萊爾富：可於門市現場登記。
  - 全聯福利中心、美廉社Simple Mart：建議改換其他可兌換品項或改至其他門市。
  - 其他通路：請以臺北市鮮奶週報官方或門市現場公告為準。

## OpenStreetMap（Overpass / Photon / Nominatim）說明

- 「附近門市」功能完全不需商業地圖 API Key，僅在使用者主動開啟或手動搜尋時發送請求，並提供 **10 分鐘** 座標結果快取：
  - **地理編碼**：透過 **Nominatim**（備援 **Komoot Photon**）將手動輸入的地址或地標轉換為經緯度座標。
  - **主查詢（Overpass API）**：以精簡 node-only QL 查詢指定座標周邊半徑 1.2 公里內之 `shop=convenience` / `shop=supermarket` 節點，單節點設定 12–13 秒逾時避免長時間卡住。
  - **公開免金鑰備援（Photon / Nominatim viewbox）**：當 Overpass 節點忙碌、逾時或回傳非 JSON 時，自動切換至 **Komoot Photon**（`photon.komoot.io`）與遵守節流規範之 **Nominatim** 邊界搜尋，同樣辨識 7-ELEVEN、全家、萊爾富等七大合作通路，絕不以假資料冒充真實門市。
- 所有對 OSM 服務的請求皆依規範帶入識別用 `User-Agent` 標頭，技術錯誤細節僅寫入 Logcat，UI 保持簡潔提示並提供重試按鈕。
- 門市地址僅由 OpenStreetMap 真實地址欄位組合；若 OSM 資料中未填寫地址，App 會誠實顯示「地址未提供」與經緯度座標，絕不編造地址。
- 地圖資料版權歸屬 © OpenStreetMap contributors（ODbL）。

## 使用分析與當機回報（Firebase）

- 本 App 整合 **Firebase Analytics**（僅啟用 SDK 預設統計，未埋設自訂事件）與 **Firebase Crashlytics**（閃退與異常診斷），協助掌握 App 穩定度與排除問題。
- 啟動時會以裝置 `Settings.Secure.ANDROID_ID` 呼叫 `setUserId` 設定診斷用識別碼；孩子名單、兌換紀錄等本機資料均不會上傳。詳細說明請見 [PRIVACY.md](PRIVACY.md)。

## 文件索引

- [CODING_STYLE.md](CODING_STYLE.md)：程式風格、架構分層、Firebase 規範與版控／文件慣例
- [PRIVACY.md](PRIVACY.md)：完整隱私權政策
- [docs/README.md](docs/README.md)：專案知識包索引（OKF，Markdown + YAML frontmatter）
  - [專案總覽與功能說明](docs/overview.md)
  - [系統架構與模組設計](docs/architecture.md)
  - [資料來源、同步策略與降級規則](docs/data-sources.md)
  - [建置、同步與發佈檢核指南](docs/release.md)
  - [隱私權與資料處理架構摘要](docs/privacy.md)

## 開源授權

本專案以 MIT License 釋出，詳見 [LICENSE](LICENSE)。隱私權說明請見 [PRIVACY.md](PRIVACY.md)。
GitHub：<https://github.com/lsteng/milk-weekly-app>

## google-services.json（本機與 CI）

`app/google-services.json` 不進版控（已列入 `.gitignore`）。Clone 後本機建置需自備該檔，放在 `app/google-services.json`；GitHub Actions CI 則由 repository secret `GOOGLE_SERVICES_JSON_B64`（該檔內容的 Base64）在建置前解碼注入。請勿提交該檔。
