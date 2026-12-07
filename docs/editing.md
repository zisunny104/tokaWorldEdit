# 編輯指南

[回首頁](../README.md) · [English](#english)

指令與參數總表見[首頁](../README.md#指令一覽)，本頁說明使用上的細節。遊戲內輸入時會出現參數提示。

## 指定方塊

| 寫法 | 範例 |
|---|---|
| 名稱 | `stone` |
| 完整識別名稱 | `minecraft:stone` |
| 數字 ID | `1` |
| ID 或名稱加附加值 | `5:2` |

可用的方塊以伺服器核心支援的為準。不支援的方塊會被拒絕，不會用其他方塊代替。不確定名稱時，用[查詢工具](terrain.md#查詢工具)點一下方塊。

## 選區

選區是由兩個角落定義的長方體，會以只有你看得到的外框標示。選取斧是木斧：右鍵設定第一點，左鍵設定第二點。

調整選區的指令只改變選區，不會動到任何方塊。

| 項目 | 說明 |
|---|---|
| 方向 | `north`、`south`、`east`、`west`、`up`、`down`；省略時採用視線的主要方向 |
| `//contract` 的方向 | 是收縮前進的方向。`//contract 2 up` 是把底面往上收 |
| `-h`、`-v` | `//outset`、`//inset` 只做水平或只做垂直 |
| 拒絕條件 | 會讓選區消失或超出世界高度 |

## 形狀

以你的位置為中心，不需要選區。圓與圓環是一層厚。半徑有上限，超過時會告訴你目前的範圍。

## 剪貼簿

- `//copy` 記住選區與你的相對位置，`//paste` 依相同的相對位置貼在你身邊。
- 複製包含空氣，可以重複貼上。複製失敗時保留原本的剪貼簿。
- `//cut` 只清空選區，要保留內容請先 `//copy`。
- `//rotate` 轉動的是**選區內的方塊**（以你為中心），不是剪貼簿。有方向的方塊會一起轉；非直角時朝向取最接近的直角。

### 保留哪些內容

| 內容 | `//copy` `//paste` | `//stack` | Schematic |
|---|---|---|---|
| 方塊與附加值 | ✔ | ✔ | ✔ |
| 第二方塊層（例如含水） | ✔ | ✔ | ✔ |
| 方塊實體（告示牌文字、容器內容、雙箱） | ✔ | ✔ | ✔ |
| 生物等實體 | ✘ | ✘ | ✘ |

雙箱的兩半都在範圍內才會重新配對。

## 復原與重做

- 每位玩家保留的步數有上限，新的編輯會清除可重做的紀錄。
- 編輯中途失敗或被取消時，已經改到的部分仍可復原。
- 紀錄只在伺服器這次執行期間有效，重啟或重新載入插件後不能再復原。

## Schematic 檔案

- 存在插件資料夾，副檔名 `.schem`。
- 名稱可用各國文字、數字、`_`、`-`，中間可以有點號；不能包含路徑。
- 貼上時以你所在的方塊為最低角落，檔案中的空氣不覆蓋世界。
- 這是本插件自己的格式（壓縮 NBT），**不是** Sponge 或 FAWE 的 `.schem`。
- 方塊 ID 依核心而定，請在相容的核心上載入。

## 工作排隊

- 大型編輯進行中會定期回報階段、數量與已花時間。
- 上一個工作還在跑時，新的編輯指令會排隊，並沿用下指令當下的選區。
- `//schedule` 可延後 `set`、`walls`、`replace`、`cut`、`smooth`、`naturalize`。
- `//cancel` 取消排隊與排程，並要求目前工作停止。
- 離線或切換世界也會取消。

---

# English

[Home](../README.md#english)

The full command table is on the [home page](../README.md#commands); this page covers the details. The game suggests arguments as you type.

## Naming blocks

| Form | Example |
|---|---|
| Name | `stone` |
| Full identifier | `minecraft:stone` |
| Numeric ID | `1` |
| ID or name with data value | `5:2` |

The server core decides which blocks exist. Unsupported blocks are rejected, never substituted. If unsure of a name, inspect the block with the [query tool](terrain.md#query-tool).

## Selections

A selection is a box between two corners, marked by an outline only you can see. The wand is a wooden axe: right click sets corner 1, left click corner 2.

Resizing commands change the selection only, never the world.

| Item | Meaning |
|---|---|
| Directions | `north`, `south`, `east`, `west`, `up`, `down`; without one, your main viewing direction |
| `//contract` direction | The way the shrinking face moves. `//contract 2 up` raises the bottom face |
| `-h`, `-v` | `//outset` and `//inset` horizontally or vertically only |
| Rejected | Changes that empty the selection or leave the world height |

## Shapes

Centred on you; no selection needed. Circles and rings are one block thick. The radius is limited, and the command tells you the allowed range.

## Clipboard

- `//copy` remembers where the selection is relative to you; `//paste` uses the same offset.
- Copies include air and can be pasted repeatedly. A failed copy keeps the previous clipboard.
- `//cut` only empties the selection; `//copy` first to keep the content.
- `//rotate` turns **the selected blocks** around you, not the clipboard. Directional blocks turn too; off right angles, facing snaps to the nearest quarter turn.

### What is kept

| Content | `//copy` `//paste` | `//stack` | Schematic |
|---|---|---|---|
| Blocks and data values | ✔ | ✔ | ✔ |
| Secondary layer (such as waterlogging) | ✔ | ✔ | ✔ |
| Block entities (sign text, containers, double chests) | ✔ | ✔ | ✔ |
| Mobs and other entities | ✘ | ✘ | ✘ |

Double chests are paired again when both halves are included.

## Undo and redo

- Each player keeps a limited number of steps. A new edit discards what could be redone.
- An edit that fails or is cancelled half way can still be undone.
- History lasts for the current server run only; it is gone after a restart or plugin reload.

## Schematic files

- Stored in the plugin folder with the `.schem` extension.
- Names may use letters of any language, digits, `_`, `-` and inner dots. Paths are rejected.
- Pasting puts the lowest corner at your block; air in the file leaves the world as is.
- This is the plugin's own compressed NBT format, **not** Sponge or FAWE `.schem`.
- Block IDs depend on the core, so load files on a compatible one.

## Job queue

- Large edits report their stage, counts and elapsed time while running.
- If your previous job is still running, a new edit is queued with the selection you had when you typed it.
- `//schedule` can delay `set`, `walls`, `replace`, `cut`, `smooth` and `naturalize`.
- `//cancel` drops queued and scheduled work and asks the current job to stop.
- Leaving the server or changing worlds cancels too.
