# 隱私權政策（PRIVACY）

最後更新：2026-12-23

「鮮奶週報」（`milk-weekly-app`）是一款重視隱私的民間開源 Android 工具，以下誠實說明本 App 如何處理您的資料：

## 1. 免登入與不含廣告

- 本 App 不需要註冊、登入或綁定任何帳號。
- 本 App 不包含任何廣告 SDK 或跨 App 廣告投放／第三方資料仲介程式。
- 開發者不自行架設或維護任何後端伺服器，亦不會出售您的資料。

## 2. 本機資料儲存

- 您在 App 內建立的孩子名稱與備註、本週兌換標記、兌換歷史紀錄、加碼週設定及提醒時間，全數以 Android 本機儲存空間（Room 資料庫與 DataStore Preferences）保存於您的裝置上，不會上傳至開發者伺服器或第三方服務。
- 刪除 App 或清除 App 資料即可完全移除上述本機紀錄。

## 3. 使用分析與當機回報（Firebase Analytics 與 Firebase Crashlytics）

- 為瞭解 App 基本使用狀況並協助排查閃退問題、提升穩定性，本 App 整合了 Google 提供的 **Firebase Analytics** 與 **Firebase Crashlytics**：
  - **Firebase Analytics**：僅啟用 SDK 預設之基本使用統計與裝置資訊（未埋設任何自訂事件，亦不會傳送孩子名稱或兌換內容）。
  - **Firebase Crashlytics**：於 App 發生閃退或非預期異常時，傳送當機堆疊追蹤與裝置／系統診斷資訊，以協助除錯。
  - **裝置識別碼（Android ID）**：App 啟動時會讀取裝置之 `Settings.Secure.ANDROID_ID`，透過 `setUserId` 設定至 Firebase Analytics 與 Firebase Crashlytics，僅用於關聯同一裝置之診斷與當機回報，不與孩子資料或兌換紀錄結合，亦不用於廣告追蹤。
- 上述診斷與分析資料係傳送至 Google Firebase 服務處理，詳細處理方式請參閱 [Firebase 隱私權與安全性說明](https://firebase.google.com/support/privacy) 與 [Google 隱私權政策](https://policies.google.com/privacy)。

## 4. 定位權限使用方式

- 定位權限（`ACCESS_COARSE_LOCATION`、`ACCESS_FINE_LOCATION`）為選用權限，僅在您於「附近門市」頁面主動點擊「目前定位」時，於裝置前景單次讀取目前座標。
- 本 App 不會申請背景定位權限，亦不會在背景持續追蹤您的位置。
- 您可隨時拒絕定位權限，並改以手動輸入地址或地標的方式查詢附近門市。

## 5. 第三方服務查詢說明（OpenStreetMap 與官方網站）

- 當您主動使用「附近門市」功能時（本機結果快取 10 分鐘，不於背景自動抓取）：
  - 若您輸入地址或地標，App 會將該筆**查詢文字**傳送至 **OpenStreetMap Nominatim**（備援 **Komoot Photon**）以轉換為座標。
  - 取得座標後（無論來自您輸入的地址或當次裝置定位），App 會優先將該組**查詢座標**傳送至 **OpenStreetMap Overpass API**（`overpass-api.de`、`overpass.private.coffee`）查詢周邊便利商店與超市節點；若 Overpass 節點忙碌或逾時，將改以 **Komoot Photon**（`photon.komoot.io`）或 **Nominatim** 邊界搜尋作為公開免金鑰備援。
- 上述查詢僅為取得附近門市資料之必要傳送，不附帶孩子名單、兌換紀錄或任何帳號識別資訊。相關服務之隱私條款請參考 OpenStreetMap Foundation 與 Komoot Photon 之隱私政策。
- 此外，App 於啟動（距上次成功同步超過 24 小時）或您手動點選商品頁「更新資料」時，會向臺北市鮮奶週報官方網站（`https://milk.tp.edu.tw`）發送唯讀請求以更新公開通路商品清冊並載入官方商品與通路縮圖（本機快取保存），此過程不傳送任何個人資料或帳號識別資訊。

## 6. 本地通知權限

- 通知權限（Android 13 以上之 `POST_NOTIFICATIONS`）僅在您於「設定」開啟週五／六／日本地提醒時請求。
- 提醒檢查與通知發送完全於本機裝置執行，不透過任何雲端推播服務。

## 7. 外部連結

- 當您點選「官方網站」、「官方品項頁」或各通路庫存查詢網站時，將由您裝置上的瀏覽器或對應通路 App 開啟外部網頁，後續資料處理依各外部網站或通路之隱私政策為準。

## 8. 聯絡方式

如有隱私權相關問題，請聯絡 `reson.teng@gmail.com`，或透過 GitHub 專案 Issues：https://github.com/lsteng/milk-weekly-app/issues
