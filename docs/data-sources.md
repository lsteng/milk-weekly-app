---
title: 資料來源、同步策略與降級規則
id: milk-weekly-data-sources
type: reference
tags:
  - data-sources
  - taipei-milk-weekly
  - ntpc-milk-week
  - openstreetmap
  - inventory
updated: 2026-12-26
summary: 彙整鮮奶週報所有外部資料與資源來源、官方同步檢核、活動公告判斷與降級策略、雙北政策參考及 OSM／庫存限制。
related:
  - ./overview.md
  - ./architecture.md
  - ./privacy.md
---

# 資料來源、同步策略與降級規則

## 1. 臺北市鮮奶週報官方商品清冊

- **官方網頁**：`https://milk.tp.edu.tw/`、`https://milk.tp.edu.tw/page3.html`
- **同步端點**：`https://milk.tp.edu.tw/api/channel-data`（唯讀 GET）
- **內建核對基準**：依據 `2026-12-21` 官方公告核對，內建 **7 大通路、89 筆通路－商品對應、36 種品項**：
  - 7-ELEVEN：9 項
  - OK：10 項
  - 全家：13 項
  - 全聯福利中心：19 項
  - 美廉社Simple Mart：10 項（含正康豆奶 170ml、正康加鈣豆奶 170ml 可兌換 2 瓶）
  - 樂家康超市：14 項
  - 萊爾富：14 項
- **自動同步與完整性檢核**：
  - App 啟動時若尚未同步或距上次成功同步超過 24 小時，自動發送單次唯讀請求；商品頁亦提供手動重新整理。
  - 解析結果須通過通路數、品項數與對應筆數合理性驗證，才會覆蓋本機快取；異常或離線時自動保留上次成功快取或內建核對清冊，避免空白或錯誤清單。

## 2. 官網優惠活動／加碼週自動偵測

- **同步端點**：`https://milk.tp.edu.tw/api/announcements`（唯讀 GET）
- **實測欄位現況**：
  - `/api/channel-data` 僅含通路與商品資料，無活動／加碼欄位。
  - `/api/announcements` 僅含 `id`、`publish_date`、`title`、`file_url`、`original_filename`、`sort_order`、`is_active`、`created_at`、`updated_at`，目前無結構化加碼起訖日或每週瓶數欄位。
- **判斷與安全降級規則**：
  - 若未來官網新增結構化欄位（如 `start_date` / `end_date` / `bottles_per_week`），解析器會自動驗證並於重疊週次生效。
  - 無結構化欄位時，本週每人額度一律維持標準 **1 瓶**，絕不由公告標題臆測或編造額度。
  - 公告標題關鍵字過濾參考三類歷年常見活動：
    - **乳品日加碼**：`加碼`、`加發`、`加贈`、`2瓶`、`兩瓶`、`世界乳品日`、`學校乳品日`、`乳品日`
    - **寒暑假與畢業生續領**：`續領`、`寒暑假`、`全年無休`、`畢業生`
    - **抽獎與學習任務**：`抽獎`、`月月抽`、`週週喝`、`三重奏`、`達標`、`百萬人次`、`全勤`、`酷AI`、`自主學習`、`優惠`、`贈送`、`活動`
  - 僅針對 **近 14 天內新發布之官網公告** 觸發本地自動通知並以 `lastNotifiedPromotionKey` 去重；歷史舊活動僅於設定頁作為「歷年常見活動類型參考（非現行活動）」呈現，絕不視為現行活動。

## 3. 官方圖片與通知音效來源

- **商品圖與通路圖**：取自 `https://milk.tp.edu.tw/storage/products/` 與 `https://milk.tp.edu.tw/storage/channels/`，以 Coil 非同步載入並搭配記憶體與磁碟快取；失敗或離線時商品圖降級為鮮奶瓶占位圖、通路圖降級為文字徽章。
- **通知音效**：`app/src/main/res/raw/milk_cow_moo.mp3` 取自臺北市鮮奶週報官網首頁公開音檔 `https://milk.tp.edu.tw/mp3/index.mp3`（官網頁尾標示「版權所有 © 2025 臺北市政府教育局・製作設計:魔數電腦多媒體」），僅供本地通知提醒使用並於設定頁與 README 標示來源。
- **通知小圖示**：`res/drawable/ic_stat_milk_bottle.xml` 為依本 App 原奶瓶圖示重繪之單色透明底剪影向量圖（非擷取官方圖示）。

## 4. 新北市「鮮奶幸福週－生生喝鮮乳」參考資料

- **資料來源**：
  - 新北市政府福利補助自己查：`https://welfare.ntpc.gov.tw/viewService/show/268437687?actionName=list6&fromOpa=1`
  - 新北市鮮奶幸福週網站：`https://milk.ntpc.edu.tw/`
- **呈現範圍**：於「設定與說明」提供公開資訊摘要（補助對象滿 2 至 15 歲學齡、新北幸福卡／新北兒童卡／數位學生證、每週 1 瓶全年 52 週不中斷、合作超商與超市通路、主辦單位聯絡資訊），並明示實際資格、卡證與品項均以新北市官方公告為準。

## 5. OpenStreetMap 附近門市查詢

- **地理編碼**：Nominatim（備援 Komoot Photon），將使用者手動輸入的地址或地標轉為座標。
- **門市查詢**：主查詢使用 Overpass API（半徑 1.2 公里內 `shop=convenience` / `shop=supermarket` 節點，單次逾時 12–13 秒）；節點忙碌或異常時降級至 Komoot Photon 與 Nominatim 邊界搜尋。
- **快取與規範**：查詢結果本機快取 10 分鐘，所有請求皆附識別用 `User-Agent`；OSM 無地址欄位時誠實顯示「地址未提供」與經緯度，不編造地址。地圖資料版權歸屬 © OpenStreetMap contributors（ODbL）。

## 6. 實驗性即時庫存查詢與降級

- 嚴守「**免登入、不寫死或竊取憑證／Token／`MID_V`、不編造假庫存、不背景輪詢**」原則，並受設定頁「即時庫存查詢（實驗性）」開關與 10 分鐘快取控管：
  - **7-ELEVEN**：OPENPOINT i地圖需會員／裝置簽發之 `MID_V` 換取短期 Token，無公開免登入介面，預設誠實降級。
  - **全家**：社群常見 `MapProductInfo` 屬友善食光即期品庫存，與鮮乳週報地圖不同不可混用，尚無公開驗證免登入規格，預設誠實降級。
  - **萊爾富**：Hi-Life VIP 屬封閉內部介面，無公開免登入端點，預設誠實降級。
  - **OK、全聯福利中心、美廉社Simple Mart、樂家康超市**：固定使用 `NoVerifiedInventoryProvider` 降級。
- 降級時一律顯示「庫存請至通路 App 查詢」並提供開啟對應通路 App／公開官網之按鈕，絕不將未知狀態顯示為 `0` 或「缺貨」。
