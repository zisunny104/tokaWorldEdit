# 管理與設定

[回首頁](../README.md) · [English](#english)

## 安裝

把 jar 放進伺服器的 `plugins/` 後重啟，不需要其他前置插件。

## 權限

| 節點 | 內容 | 預設 |
|---|---|---|
| `we.command` | 使用所有編輯指令與工具 | OP |
| `we.queue.others` | 查看其他玩家的工作 | OP |

## 設定

第一次啟動會產生 `config.yml`，預設值與說明以該檔為準。修改後重啟伺服器。

| 區段 | 內容 |
|---|---|
| `language` | 訊息語言 |
| `performance` | 伺服器忙碌時（TPS 偏低）縮小每 tick 的工作時間 |
| `editing` | 單次編輯的方塊上限、同時進行的工作數 |
| `selection` | `//hpos1`、`//hpos2` 的最遠距離 |
| `history` | 每人保留的復原步數、記憶體中紀錄的上限 |
| `clipboard`、`clipboard.streaming` | 複製貼上與分頁暫存的上限、磁碟空間保留量、每 tick 工作量 |
| `stack`、`smooth`、`surface` | 各工具自己的上限與工作量 |
| `bounding-boxes` | 選區與貼上外框的顯示 |
| `progress` | 進度回報間隔 |

### 速度調整

| 設定 | 意義 |
|---|---|
| `tick-millis` | 每個 tick 可用的時間，是主要的速度限制 |
| `blocks-per-tick` | 每個 tick 的格數上限 |

調高時間會讓編輯更快，但伺服器負擔也更重。各工具的上限彼此獨立，提高其中一個不會影響其他的。

## 語言

內建 `en_US` 與 `zh_TW`。`config.yml` 的 `language` 預設是 `auto`，跟隨伺服器核心的語言（`nukkit.yml` 的 `settings.language`）：繁體中文（`cht`）用 `zh_TW`，沒有對應語言檔時用英文。要固定語言就直接填 `en_US` 或 `zh_TW`。

### 修改文字

| 檔案（在插件資料夾內） | 用途 |
|---|---|
| `lang/default/<語系>.yml` | 內建文字的參考副本，每次啟動重寫，不要改這裡 |
| `lang/<語系>.yml` | 你自己建立，只寫要改的那幾行；其餘沿用內建文字，插件更新後也會跟著更新 |

新增其他語言就建立 `lang/<語系>.yml`，沒寫到的項目以英文顯示。`${0}`、`${1}` 是代入值，翻譯時請保留。

聊天訊息的前綴是語言檔的 `prefix`（繁中預設 `§7[世界編輯]§r `，英文 `§7[WE]§r `）。要改名或換顏色就在 `lang/<語系>.yml` 寫一行；寫成空字串就不顯示。

方塊與物品名稱會盡量依每位玩家的遊戲語言顯示。

## 運作方式與限制

- 世界的讀寫在伺服器主執行緒分批進行，壓縮與磁碟讀寫在背景。
- 動世界之前，先記完整的復原資料。
- 大量改動的區塊會整塊重送給附近玩家，所以畫面可能分段更新。
- 方塊實體資料無法還原時，會改放一個乾淨可用的版本並記錄警告；連乾淨版本都無法建立時，操作失敗。
- 單一次核心呼叫無法中斷，極端情況仍可能讓某個 tick 超過預算。
- `clipboard-cache/` 是暫存資料夾。
- 編輯進行中請勿重新載入插件。

## 建置

使用專案內的 Gradle Wrapper，所需的 Java 版本見 `build.gradle.kts`：

```
./gradlew build
```

產物在 `build/libs/`。

---

# English

[Home](../README.md#english)

## Install

Put the jar into the server's `plugins/` folder and restart. No other plugin is required.

## Permissions

| Node | Allows | Default |
|---|---|---|
| `we.command` | All editing commands and tools | OP |
| `we.queue.others` | Seeing other players' work | OP |

## Configuration

`config.yml` is created on first start and is the reference for defaults. Restart the server after changing it.

| Section | Controls |
|---|---|
| `language` | Message language |
| `performance` | Smaller per-tick time while the server is behind (low TPS) |
| `editing` | Block limit of one edit, number of concurrent jobs |
| `selection` | Reach of `//hpos1` and `//hpos2` |
| `history` | Undo steps per player, limit of records kept in memory |
| `clipboard`, `clipboard.streaming` | Copy and paste limits, paged storage, reserved disk space, per-tick work |
| `stack`, `smooth`, `surface` | Limits and per-tick work of each tool |
| `bounding-boxes` | Selection and paste outlines |
| `progress` | Progress report interval |

### Speed

| Setting | Meaning |
|---|---|
| `tick-millis` | Time an edit may use in each tick; the effective limit |
| `blocks-per-tick` | Cap on blocks per tick |

More time means faster edits and a busier server. Each tool has its own limits; raising one does not change the others.

## Languages

`en_US` and `zh_TW` are included. `language` in `config.yml` defaults to `auto`, which follows the server core (`settings.language` in `nukkit.yml`): Traditional Chinese (`cht`) uses `zh_TW`, and English is used when there is no matching file. Name `en_US` or `zh_TW` to fix the language.

### Changing texts

| File (in the plugin folder) | Purpose |
|---|---|
| `lang/default/<locale>.yml` | Reference copy of the bundled texts, rewritten on every start; do not edit |
| `lang/<locale>.yml` | Created by you with only the lines you change; everything else follows the bundled texts, including future updates |

To add a language, create `lang/<locale>.yml`; entries it lacks fall back to English. Keep `${0}`, `${1}` and so on when translating.

The chat prefix is the `prefix` entry (`§7[WE]§r ` in English, `§7[世界編輯]§r ` in Traditional Chinese). Put your own line in `lang/<locale>.yml` to rename or recolour it, or an empty string to hide it.

Block and item names follow each player's game language where possible.

## Behaviour and limits

- The world is read and written in batches on the server thread; compression and disk access run in the background.
- Recovery data is recorded completely before the world changes.
- Heavily edited chunks are resent whole to nearby players, so the view may update in steps.
- If block entity data cannot be restored, a clean working one is placed and a warning logged; if even that fails, the operation fails.
- A single core call cannot be interrupted, so an extreme case can still overrun a tick.
- `clipboard-cache/` holds temporary data.
- Do not reload the plugin during an edit.

## Build

Use the bundled Gradle Wrapper; `build.gradle.kts` states the required Java version:

```
./gradlew build
```

The jar is written to `build/libs/`.
