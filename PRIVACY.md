# 隱私權政策（PRIVACY）

最後更新：2026-12-22

「鮮奶週報」（`milk-weekly-app`）是一款重視隱私的民間開源 Android 工具，以下誠實說明本 App 如何處理您的資料：

## 1. 不收集個人資料與免登入

- 本 App 不需要註冊、登入或綁定任何帳號。
- 本 App 不包含任何廣告 SDK、使用行為分析追蹤（Analytics）或第三方資料仲介程式。
- 開發者不維護任何後端伺服器，亦不會收集、儲存或出售您的任何個人資料。

## 2. 本機資料儲存

- 您在 App 內建立的孩子名稱與備註、本週兌換標記、兌換歷史紀錄、加碼週設定及提醒時間，全數以 Android 本機儲存空間（Room 資料庫與 DataStore Preferences）保存於您的裝置上。
- 刪除 App 或清除 App 資料即可完全移除上述本機紀錄。

## 3. 定位權限使用方式

- 定位權限（`ACCESS_COARSE_LOCATION`、`ACCESS_FINE_LOCATION`）為選用權限，僅在您於「附近門市」頁面主動點擊「目前定位」時，於裝置前景單次讀取目前座標。
- 本 App 不會申請背景定位權限，亦不會在背景持續追蹤您的位置。
- 您可隨時拒絕定位權限，並改以手動輸入地址或地標的方式查詢附近門市。

## 4. 第三方服務查詢說明（OpenStreetMap）

- 當您主動使用「附近門市」功能時（本機結果快取 10 分鐘，不於背景自動抓取）：
  - 若您輸入地址或地標，App 會將該筆**查詢文字**傳送至 **OpenStreetMap Nominatim**（備援 **Komoot Photon**）以轉換為座標。
  - 取得座標後（無論來自您輸入的地址或當次裝置定位），App 會優先將該組**查詢座標**傳送至 **OpenStreetMap Overpass API**（`overpass-api.de`、`overpass.private.coffee`）查詢周邊便利商店與超市節點；若 Overpass 節點忙碌或逾時，將改以 **Komoot Photon**（`photon.komoot.io`）或 **Nominatim** 邊界搜尋作為公開免金鑰備援。
- 上述查詢僅為取得附近門市資料之必要傳送，不附帶孩子名單、兌換紀錄或任何帳號識別資訊。相關服務之隱私條款請參考 OpenStreetMap Foundation 與 Komoot Photon 之隱私政策。
- 此外，App 於啟動（距上次成功同步超過 24 小時）或您手動點選商品頁「更新資料」時，會向臺北市鮮奶週報官方網站（`https://milk.tp.edu.tw`）發送唯讀請求以更新公開通路商品清冊並載入官方商品縮圖（本機快取保存），此過程不傳送任何個人資料或帳號識別資訊。

## 5. 本地通知權限

- 通知權限（Android 13 以上之 `POST_NOTIFICATIONS`）僅在您於「設定」開啟週五／六／日本地提醒時請求。
- 提醒檢查與通知發送完全於本機裝置執行，不透過任何雲端推播服務。

## 6. 外部連結

- 當您點選「官方網站」、「官方品項頁」或各通路庫存查詢網站時，將由您裝置上的瀏覽器或對應通路 App 開啟外部網頁，後續資料處理依各外部網站或通路之隱私政策為準。

## 7. 聯絡方式

如有隱私權相關問題，請聯絡 `reson.teng@gmail.com`，或透過 GitHub 專案 Issues：https://github.com/lsteng/milk-weekly-app/issues
