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

### 混合與條件寫法

| 寫法 | 用在 | 意義 |
|---|---|---|
| `50%stone,30%andesite,20%gravel` | 填入的方塊 | 依比例隨機混合；不寫比例時每種權重 1 |
| `oak_stairs:*`（目標） | `//replace` 的新方塊 | 沿用被換掉方塊的附加值，保留樓梯、半磚的方向 |
| `stone,dirt` | `//replace` 的原方塊、`//count` | 任一種符合 |
| `wool:*` | `//replace` 的原方塊、`//count` | 任何附加值 |

沒寫 `:*` 時，附加值必須完全相同（光源方塊例外，指定它就包含所有亮度）。新方塊沒有對應狀態的格子保持原樣，並告知數量。

可用的方塊以伺服器核心支援的為準。不支援的方塊會被拒絕，不會用其他方塊代替。不確定名稱時，用[查詢工具](terrain.md#查詢工具)點一下方塊。

## 選區

選區是由兩個角落定義的長方體，會以只有你看得到的外框標示。選取斧是木斧：左鍵設定第一點，右鍵設定第二點。

調整選區的指令只改變選區，不會動到任何方塊。

`//hpos1`、`//hpos2` 以準心看著的方塊為角落，距離有上限。編輯指令要求選區在你目前的世界。

| 項目 | 說明 |
|---|---|
| 方向 | `north`、`south`、`east`、`west`、`up`、`down`，可只打第一個字母；省略時採用視線的主要方向 |
| `//contract` 的方向 | 是收縮前進的方向。`//contract 2 up` 是把底面往上收 |
| `-h`、`-v` | `//outset`、`//inset` 只做水平或只做垂直 |
| 拒絕條件 | 會讓選區消失或超出世界高度 |

## 形狀

以你的位置為中心，不需要選區。`//cyl`、`//hcyl` 的高度預設為一格；正數向上延伸，負數向下延伸，均包含所在的一層。高度不能為零或超出世界範圍。半徑有上限，超過時會告訴你目前的範圍。

例如 `//cyl stone 5 3` 建立半徑 5、高度 3 的實心圓柱；`//hcyl stone 5 -3` 向下建立三層圓環。

## 剪貼簿

- `//copy` 記住選區與你的相對位置，`//paste` 依相同的相對位置貼在你身邊。
- 複製包含空氣，可以重複貼上。複製失敗時保留原本的剪貼簿。
- `//cut` 先複製到剪貼簿（取代原本的內容），再清空選區。
- `//paste -s` 貼上後把選區設為貼上的範圍。
- `//paste -o` 使用複製時的座標，在目前世界貼上。可合併為 `-ao`、`-so`、`-aso`；`-a` 略過空氣，`-s` 選取貼上的範圍。
- `//move` 移動後原位置變空氣；`-a` 不搬空氣，經過處的方塊保留；`-s` 讓選區跟著移動。
- `//flip [x|z|north|south|east|west]` 以選區自己的中線鏡射選區內的方塊，位置不變；不寫方向就依你面對的方向。有方向的方塊（樓梯、門、告示牌、軌道等）會一起鏡射，沒有對應的方塊保持原樣。
- `//hollow [厚度] [方塊]` 把選區內縮「厚度」格的內部清成空氣（或填指定方塊），外殼保留；第一個參數若是純數字就當厚度。
- `//overlay <方塊>` 在選區內每一直行最高的非空氣方塊上面放一層，已經頂到選區上緣的直行不放。
- `//rotate x|z <90|180|270>` 把選區內的方塊以你所在位置的東西向（x）或南北向（z）線翻倒：x 讓上方朝南，z 讓上方朝西。原木等有軸向的方塊會跟著換軸，樓梯與活板門翻 180 度會上下顛倒；其他有方向的方塊在翻倒時**保持原樣**。
- `//rotate` 轉動的是**選區內的方塊**（以你為中心），不是剪貼簿。有方向的方塊會一起轉；非直角時朝向取最接近的直角。

### 保留哪些內容

| 內容 | `//copy` `//paste` | `//stack` | Schematic |
|---|---|---|---|
| 方塊與附加值 | ✔ | ✔ | ✔ |
| 第二方塊層（例如含水） | ✔ | ✔ | ✔ |
| 方塊實體（告示牌文字、容器內容、雙箱） | ✔ | ✔ | ✔ |
| 生物等實體 | ✘ | ✘ | ✘ |

雙箱的兩半都在範圍內才會重新配對。

### 水與含水方塊

- `//set`、`//replace`、`//walls`、`//faces` 與形狀指令：新方塊可含水，且原位置有水（含水或水源）時，保留為含水方塊；其他方塊與空氣會一併清掉水。
- `//waterlog` 讓選區內可含水的方塊含水，其他方塊不動。
- `//drain` 抽掉選區內的水與流水，含水方塊變乾，方塊本身保留。範圍外的水之後仍可能流回來。
- `//replace`、`//count` 的 `water`（`lava` 亦同）包含水源、流水與各種深度；指定附加值（如 `water:0`）才只符合該值。
- `//count water` 會一併計算含水方塊；`//distr` 另外列出含水方塊數。

## 復原與重做

- 每位玩家保留的步數有上限，新的編輯會清除可重做的紀錄。
- 編輯中途失敗或被取消時，已經改到的部分仍可復原。
- `//undo 3`、`//redo 3` 一次處理多步，步數不足時做到沒有為止。
- `//clearhistory` 丟掉自己的紀錄，`//clearclipboard` 清空剪貼簿。有工作在進行時不能清。
- 紀錄只在伺服器這次執行期間有效，重啟或重新載入插件後不能再復原。

## Schematic 檔案

- 存在插件資料夾，副檔名 `.schem`。
- 同名檔案要加 `-f` 才會覆蓋。`//schem list`、`info`、`delete` 用來查看與刪除；刪除後無法復原。
- `//schem load <名稱>` 載入剪貼簿，最低角落設為貼上基準點；成功後才取代原剪貼簿，不改變世界或復原紀錄。檔案沒有原始座標，不能使用 `//paste -o`。
- `//schem rename <舊名稱> <新名稱>` 重新命名檔案，保留內容，不覆蓋同名檔。
- Tab 清單只列出小寫名稱，含大寫的名稱要自己輸入。
- 單一檔案的方塊上限是 `clipboard.max-blocks`，比剪貼簿的上限小。
- 名稱可用各國文字、數字、`_`、`-`，中間可以有點號；不能包含路徑。
- `//schem paste` 以你所在的方塊為最低角落，檔案中的空氣不覆蓋世界。載入剪貼簿後使用 `//paste` 則包含空氣，可加 `-a` 略過。
- 這是本插件自己的格式（壓縮 NBT），**不是** Sponge 或 FAWE 的 `.schem`。
- 方塊 ID 依核心而定，請在相容的核心上載入。

## 工作排隊

- 大型編輯進行中會定期回報階段、數量與已花時間。
- 上一個工作還在跑時，新的指令會排隊，並沿用下指令當下的選區、站的位置與面向。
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

### Mixes and masks

| Form | Used for | Meaning |
|---|---|---|
| `50%stone,30%andesite,20%gravel` | Blocks to place | Random mix by weight; without a number each weighs 1 |
| `oak_stairs:*` (target) | New block of `//replace` | Keeps the data of the replaced block, so stairs and slabs keep facing |
| `stone,dirt` | Old block of `//replace`, `//count` | Any of them |
| `wool:*` | Old block of `//replace`, `//count` | Any data value |

Without `:*` the data value must be equal (light blocks excepted: naming them covers every brightness). Cells whose state the new block lacks are left alone and counted.

The server core decides which blocks exist. Unsupported blocks are rejected, never substituted. If unsure of a name, inspect the block with the [query tool](terrain.md#query-tool).

## Selections

A selection is a box between two corners, marked by an outline only you can see. The wand is a wooden axe: left click sets corner 1, right click corner 2.

Resizing commands change the selection only, never the world.

`//hpos1` and `//hpos2` take the block in your crosshair, up to a maximum distance. Editing commands require the selection to be in your current world.

| Item | Meaning |
|---|---|
| Directions | `north`, `south`, `east`, `west`, `up`, `down`, or their first letter; without one, your main viewing direction |
| `//contract` direction | The way the shrinking face moves. `//contract 2 up` raises the bottom face |
| `-h`, `-v` | `//outset` and `//inset` horizontally or vertically only |
| Rejected | Changes that empty the selection or leave the world height |

## Shapes

Centred on you; no selection needed. `//cyl` and `//hcyl` default to one block of height. Positive heights extend upwards and negative heights extend downwards, including the starting layer. Zero and heights outside the world are rejected. The radius is limited, and the command tells you the allowed range.

For example, `//cyl stone 5 3` creates a solid cylinder of radius 5 and height 3; `//hcyl stone 5 -3` creates three rings extending downwards.

## Clipboard

- `//copy` remembers where the selection is relative to you; `//paste` uses the same offset.
- Copies include air and can be pasted repeatedly. A failed copy keeps the previous clipboard.
- `//cut` copies to the clipboard (replacing its content), then empties the selection.
- `//paste -s` selects the pasted area.
- `//paste -o` uses the coordinates captured when copying, in the current world. Combine flags as `-ao`, `-so` or `-aso`; `-a` skips air and `-s` selects the pasted area.
- `//move` leaves air behind; `-a` does not carry air, so blocks it passes over stay; `-s` moves the selection too.
- `//flip [x|z|north|south|east|west]` mirrors the selected blocks across the selection's own centre line, so they stay in place; without a direction it follows the way you face. Directional blocks (stairs, doors, signs, rails and so on) are mirrored too; blocks with no mapping stay as they are.
- `//hollow [thickness] [block]` empties the inside of the selection (or fills it with the block), keeping a shell of that thickness; a plain number as the first argument is the thickness.
- `//overlay <block>` places a layer on top of the highest non-air block of each column in the selection; a column already reaching the top gets nothing.
- `//rotate x|z <90|180|270>` tips the selected blocks over a line through your position running east-west (x) or north-south (z): x sends the top towards the south, z towards the west. Pillars such as logs change axis, and stairs and trapdoors turn upside down on a half turn; other directional blocks **stay as they are** when tipped.
- `//rotate` turns **the selected blocks** around you, not the clipboard. Directional blocks turn too; off right angles, facing snaps to the nearest quarter turn.

### What is kept

| Content | `//copy` `//paste` | `//stack` | Schematic |
|---|---|---|---|
| Blocks and data values | ✔ | ✔ | ✔ |
| Secondary layer (such as waterlogging) | ✔ | ✔ | ✔ |
| Block entities (sign text, containers, double chests) | ✔ | ✔ | ✔ |
| Mobs and other entities | ✘ | ✘ | ✘ |

Double chests are paired again when both halves are included.

### Water and waterlogged blocks

- `//set`, `//replace`, `//walls`, `//faces` and the shapes: a new block that can hold water keeps the water that was there (waterlogged or a source). Other blocks and air clear it.
- `//waterlog` adds water to the selected blocks that can hold it and leaves the rest.
- `//drain` removes water and flowing water from the selection and dries waterlogged blocks, keeping the blocks. Water outside the selection may still flow back later.
- In `//replace` and `//count`, `water` (and `lava`) means source, flowing and every depth; give a data value such as `water:0` to match only that.
- `//count water` includes waterlogged blocks; `//distr` lists their number.

## Undo and redo

- Each player keeps a limited number of steps. A new edit discards what could be redone.
- An edit that fails or is cancelled half way can still be undone.
- `//undo 3` and `//redo 3` do several steps, stopping when none are left.
- `//clearhistory` drops your history and `//clearclipboard` empties the clipboard, not while work is running.
- History lasts for the current server run only; it is gone after a restart or plugin reload.

## Schematic files

- Stored in the plugin folder with the `.schem` extension.
- Overwriting needs `-f`. `//schem list`, `info` and `delete` inspect and remove files; deleting cannot be undone.
- `//schem load <name>` loads into the clipboard with its lowest corner at the paste anchor. It replaces the clipboard only on success, without changing the world or undo history. Files have no original coordinates and cannot use `//paste -o`.
- `//schem rename <old-name> <new-name>` renames a file without changing its contents or overwriting another file.
- Tab lists lower-case names only; type names with capitals yourself.
- A file holds at most `clipboard.max-blocks`, less than the clipboard limit.
- Names may use letters of any language, digits, `_`, `-` and inner dots. Paths are rejected.
- `//schem paste` puts the lowest corner at your block and skips air. After loading into the clipboard, `//paste` includes air; add `-a` to skip it.
- This is the plugin's own compressed NBT format, **not** Sponge or FAWE `.schem`.
- Block IDs depend on the core, so load files on a compatible one.

## Job queue

- Large edits report their stage, counts and elapsed time while running.
- If your previous job is still running, a new command is queued with the selection, position and facing you had when you typed it.
- `//schedule` can delay `set`, `walls`, `replace`, `cut`, `smooth` and `naturalize`.
- `//cancel` drops queued and scheduled work and asks the current job to stop.
- Leaving the server or changing worlds cancels too.
