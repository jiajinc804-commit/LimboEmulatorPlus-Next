# Limbo Emulator Plus Next

**Limbo Emulator Plus Next** 是全新架構設計的新世代 Android 多架構 PC 模擬器專案（基於 **Kotlin + Jetpack Compose + Material 3 + QEMU**），目標取代舊版 Java/XML/SDK 29 架構的 [LimboEmulatorPlus](https://github.com/jiajinc804-commit/LimboEmulatorPlus)。

> **目前階段**：Phase 1 MVP（完整 UI/UX、Room 資料庫、DataStore 設定、SAF 儲存整合、全架構 QEMU 指令產生器、QMP 協定層、預覽用 `SimulatedQemuEngine`、`native/` 16KB Page Size 骨架）。

## ✨ 核心特色

- **現代化 Android 架構**：`compileSdk 36` / `targetSdk 36` / `minSdk 26`、AGP `8.11.1`、Kotlin `2.1.21`、集中式 Version Catalog（零 `jcenter()`）、完整 Scoped Storage / SAF 支援、Android 15/16 **16KB Page Size** 封裝與連結器設定就緒。
- **全新 Material 3 UI/UX**：深淺色主題 + Material You 動態配色、虛擬機卡片庫、搜尋與架構篩選、一鍵建立範本、VM 設定精靈、繁體中文 / 簡體中文 / 英文介面字串。
- **全客體架構支援**：`x86`、`x86_64`、`ARM`、`ARM64`、`PowerPC`、`PPC64`、`SPARC`、`SPARC64`。
- **儲存與快照管理**：QCOW2 建立/調整大小計畫器（`qemu-img`）、相容舊版 `QemuPartitionedQcow2` 分區範本（1–512 GB）、SAF 永久 URI 授權、快照記錄與 QMP 連動。
- **操控體驗強化**：觸控板/直觸滑鼠模式切換、可調透明度浮動快捷按鍵列（含 sticky `CTRL`/`ALT`/`SHIFT`）、虛擬 D-Pad、手把映射檢視、QMP Monitor 與即時 Console Log。
- **下載中心與自動更新**：精選合法開源系統映像檔（FreeDOS、Alpine Linux、Tiny Core、Debian ARM64 等）官方來源、一鍵套用 VM 範本、內建 GitHub Releases 更新檢查。

## 📦 模組結構

```text
LimboEmulatorPlus-Next/
├── app/                   # Android App (com.limbo.emu.plus.next), Compose + Material 3 UI
├── core/
│   ├── model/             # 純 Kotlin 領域模型 (GuestArch, MachineConfig, VmPresets, ControlProfile)
│   ├── data/              # Room DB, DAOs, DataStore 設定, JSON 匯入/匯出, 下載目錄與更新檢查
│   └── qemu-engine/       # QEMU 9.x/10.x CLI 建構器, QMP JSON-RPC, Qcow2Planner, Engine 介面
├── native/                # NDK / CMake 骨架 (-Wl,-z,max-page-size=16384)
└── docs/                  # 架構設計、Native 編譯遷移指南與路線圖
```

## 🚀 快速開始

```bash
# 編譯 Debug APK
./gradlew assembleDebug

# 執行所有單元測試
./gradlew testDebugUnitTest test
```

## 📚 文件

- [架構設計 (ARCHITECTURE.md)](docs/ARCHITECTURE.md)
- [QEMU Native 編譯與 16KB 遷移指南 (QEMU_NATIVE_MIGRATION.md)](docs/QEMU_NATIVE_MIGRATION.md)
- [開發路線圖 (ROADMAP.md)](docs/ROADMAP.md)

## 授權

本專案遵循 [GNU General Public License v2.0](LICENSE)，與上游 Limbo Emulator 及 QEMU 保持相容。
