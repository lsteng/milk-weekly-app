---
title: 鮮奶週報知識包索引（OKF）
id: milk-weekly-docs-index
type: index
tags:
  - okf
  - documentation
  - milk-weekly-app
updated: 2026-12-26
summary: 鮮奶週報（milk-weekly-app）Open Knowledge Format 文件索引，涵蓋專案總覽、技術架構、資料來源、發佈與同步流程及隱私權說明。
---

# 鮮奶週報知識包索引（docs/）

本目錄採用 **OKF（Open Knowledge Format，Markdown + YAML frontmatter）** 整理專案核心知識，所有內容皆對應本儲存庫之實際實作。

## 文件清單

| 文件 | 類型 | 說明 |
| --- | --- | --- |
| [overview.md](overview.md) | `overview` | 專案定位、非官方聲明、五大分頁功能、自動提醒與雙北政策參考範圍 |
| [architecture.md](architecture.md) | `architecture` | 技術棧、模組分層、本機資料庫、背景排程與 Firebase 整合方式 |
| [data-sources.md](data-sources.md) | `reference` | 臺北市官網資料與公告同步、圖像與牛叫聲音效來源、新北市參考資訊、OSM 查詢與實驗性庫存降級策略 |
| [release.md](release.md) | `guide` | 建置與單元測試指令、版本號管理、簽章規範、AI Studio 同步 GitHub 與 `google-services.json` 還原檢查 |
| [privacy.md](privacy.md) | `policy` | 資料流向、本機儲存、Firebase Analytics／Crashlytics 與 `ANDROID_ID` 用途、權限與第三方查詢摘要 |

## 相關根目錄文件

- [README.md](../README.md)：專案介紹與公開功能說明
- [CODING_STYLE.md](../CODING_STYLE.md)：程式風格、架構分層與版控規範
- [PRIVACY.md](../PRIVACY.md)：對外完整隱私權政策（供商店與 App 設定頁連結）
- [LICENSE](../LICENSE)：MIT 開源授權條款
