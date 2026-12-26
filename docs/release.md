---
title: 建置、同步與發佈檢核指南
id: milk-weekly-release
type: guide
tags:
  - release
  - gradle
  - github-sync
  - google-services
  - signing
updated: 2026-12-26
summary: 整理本專案之 Gradle 建置與測試指令、版本號與簽章原則、AI Studio 同步 GitHub 時 google-services.json 的檢查與還原流程，以及商店素材與 README 維護規範。
related:
  - ./architecture.md
  - ../CODING_STYLE.md
---

# 建置、同步與發佈檢核指南

## 1. 常用建置與測試指令

於專案根目錄執行（使用 Gradle Wrapper，勿在正常排錯時隨意執行 `clean`）：

```bash
# 編譯 Debug APK
./gradlew :app:assembleDebug --console=plain

# 執行全部本機單元測試（含 Robolectric）
./gradlew :app:testDebugUnitTest --console=plain
```

## 2. 版本號與建置設定原則

- 版本號僅維護於 `app/build.gradle.kts` 之 `defaultConfig`（`versionCode` 與 `versionName`）。
- 準備新發佈版本時，同一次發佈只遞增一次 `versionCode`（+1）與對應的 `versionName`；單純修補或純文件更新不隨意遞增版本號。
- **`README.md` 不寫版本號與 Play 商店審查狀態**，避免文件與實際發佈狀態不同步。
- 保留 `app/build.gradle.kts` 內原有之 `signingConfigs`（`release` 與 `debugConfig`）、`buildTypes` 簽章指派，以及專案根目錄 `debug.keystore.base64`，切勿刪除或改寫。
- `release` 簽章依賴環境變數 `KEYSTORE_PATH`、`STORE_PASSWORD`、`KEY_PASSWORD`；任何金鑰檔（`*.jks`、`.env`、`debug.keystore`、`local.properties`）一律不不進版控，CI 由 Secret 注入。

## 3. `app/google-services.json` 與 AI Studio 同步 GitHub 注意事項

- 本專案整合 Firebase Analytics 與 Crashlytics，**`app/google-services.json` 必須納入 Git 版本控制**，且不得加入 `.gitignore`。
- **已知行為警示**：透過 Google AI Studio 的 **Sync to GitHub** 面板推送變更時，平台內建機密過濾機制可能將 `app/google-services.json` 顯示為 `Deleted` 並從 GitHub 儲存庫移除。
- **每次同步 GitHub 後的必要檢核**：
  1. 檢查 GitHub 遠端儲存庫與本機工作區中 `app/google-services.json` 是否存在且內容完整（對應 `applicationId = "com.milkweekly.app"`）。
  2. 若推送清單將該檔刪除，**立即從 GitHub 先前提交紀錄或原始檢查點還原完整原檔**（嚴禁以範例檔、空檔或編造內容替代）。
  3. 還原後重新執行 `./gradlew :app:assembleDebug :app:testDebugUnitTest` 確認 `processDebugGoogleServices` 任務正常通過。

## 4. 商店上架素材管理

- Google Play 上架用截圖、Feature Graphic、宣傳圖檔及 `store-assets/` 等資產**一律不提交至 Git 儲存庫**，僅於本地或 Play Console 獨立管理，保持開源儲存庫精簡乾淨。

## 5. 發佈前檢核清單

- [ ] `./gradlew :app:assembleDebug :app:testDebugUnitTest --console=plain` 全數通過。
- [ ] `app/google-services.json` 存在、內容完整且未被 `.gitignore` 忽略。
- [ ] 無 `store-assets/`、`.env`、`*.jks`、`local.properties` 等不應入版控檔案。
- [ ] `PRIVACY.md` 與 `README.md` 與實際權限、資料流、Firebase 揭露一致，且 `README.md` 未寫入版本號或審查狀態。
- [ ] 確認是否需更新 `app/build.gradle.kts` 的 `versionCode`／`versionName`（依實際發佈決策，不自動送審）。
