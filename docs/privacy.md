---
title: 隱私權與資料處理架構摘要
id: milk-weekly-privacy
type: policy
tags:
  - privacy
  - firebase-analytics
  - firebase-crashlytics
  - permissions
  - local-first
updated: 2026-12-26
summary: 彙整鮮奶週報的資料流向、本機儲存範圍、Firebase Analytics／Crashlytics 與 Android ID 用途、權限使用原則，並對齊根目錄 PRIVACY.md。
related:
  - ../PRIVACY.md
  - ./data-sources.md
  - ./architecture.md
---

# 隱私權與資料處理架構摘要

> 對外完整隱私權政策請參閱根目錄 [PRIVACY.md](../PRIVACY.md)（Google Play 商店與 App「設定」頁連結之正式政策文件）。本頁為 OKF 知識包之技術對照摘要。

## 1. 核心隱私原則

- **免登入、無帳號系統**：不要求註冊、登入或綁定任何個人帳號。
- **無廣告與資料仲介**：未整合任何廣告 SDK，不出售使用者資料，亦無自建後端伺服器。
- **本機優先（Local-First）**：孩子名單、備註、本週兌換標記、兌換歷史紀錄、提醒時間與偏好設定全數存於裝置本機（Room + DataStore Preferences），刪除 App 或清除資料即完全移除。

## 2. Firebase Analytics 與 Firebase Crashlytics

- **Firebase Analytics**：僅啟用 SDK 預設基本使用統計與裝置資訊，**未埋設任何自訂事件**，絕不上傳孩子姓名、備註或兌換品項紀錄。
- **Firebase Crashlytics**：於 App 發生閃退或異常時傳送堆疊追蹤與裝置診斷資訊以協助排錯。
- **裝置識別碼（`ANDROID_ID`）**：App 於 `MainActivity.onCreate` 讀取裝置原始 `Settings.Secure.ANDROID_ID`，透過 `setUserId` 設定至 Firebase Analytics 與 Firebase Crashlytics，僅供關聯同一裝置之穩定性與當機診斷，不與孩子或兌換資料結合，亦不用於廣告追蹤。

## 3. 權限使用與最小權限原則

| Android 權限 | 類型 | 實際用途與限制 |
| --- | --- | --- |
| `INTERNET` | 安裝時一般權限 | 同步官網公開清冊與公告、載入官方圖片、使用者主動查詢附近門市與實驗性庫存、Firebase 診斷回報 |
| `ACCESS_COARSE_LOCATION` / `ACCESS_FINE_LOCATION` | 選用執行期權限 | 僅於「附近門市」主動點選「目前定位」時前景單次取得座標；**不申請背景定位**，拒絕後仍可手動輸入地址搜尋 |
| `POST_NOTIFICATIONS` | 執行期權限（Android 13+） | 僅於「設定」開啟週末本地提醒或官網加碼週自動提醒時請求；通知皆於裝置本地產生 |
| `RECEIVE_BOOT_COMPLETED` | 安裝時一般權限 | 裝置重開機後，依本機偏好恢復使用者已開啟之 `AlarmManager` 本地提醒排程 |

## 4. 外部唯讀網路請求邊界

- **臺北市鮮奶週報官網（`milk.tp.edu.tw`）**：唯讀請求公開商品清冊（`/api/channel-data`）、公開公告（`/api/announcements`）與公開商品／通路圖片，不傳送任何個人資料或帳號資訊。
- **OpenStreetMap（Overpass / Photon / Nominatim）**：僅於使用者主動開啟附近門市查詢或手動輸入地址搜尋時，傳送查詢文字或當次查詢座標（本機快取 10 分鐘，不於背景自動追蹤）。
- **外部連結**：點選官網、新北市鮮奶幸福週專頁、隱私權政策、地圖導航或通路 App 時，交由系統瀏覽器或對應 App 開啟。

## 5. 聯絡窗口

- 電子郵件：`reson.teng@gmail.com`
- GitHub Issues：`https://github.com/lsteng/milk-weekly-app/issues`
