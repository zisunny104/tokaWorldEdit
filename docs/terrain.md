# 地形與查詢工具

[回首頁](../README.md) · [English](#english)

| 指令 | 範圍 | 用途 |
|---|---|---|
| `//smooth [次數]` | 選區 | 抹平地表高度 |
| `//naturalize` | 選區 | 鋪成草、土、石地層 |
| `/green [半徑] [高度] [-f]` | 玩家周圍 | 泥土變草地 |
| `/tool info\|none` | 點到的方塊 | 查詢方塊資訊 |

## `//smooth`

把選區內的地表高度抹平，次數越多越平緩。請把地面與上方足夠的空間一起選進去。

- 只有設定裡列出的地形方塊會被當成地表。
- 草、花、薄雪等地表覆蓋物會跟著地面移動。
- 建築、樹幹、岩漿、方塊實體所在的直行會跳過。用石頭或泥土蓋的建築仍會被當成地形，選取時請留意。
- 可設定是否處理水下地形；若會讓不同水位相連，整個操作會在改動前中止。

## `//naturalize`

把選區的每一直行整理成草地、泥土、石頭的地層。只改一般的草地、泥土與石頭，礦物和其他方塊保持原樣。地表超出選區上緣的直行會跳過。

## `/green`

把你附近露天的泥土變成草地。`-f` 連粗泥一起處理。被屋頂或水蓋住的泥土不會改變。

## 查詢工具

手持任一物品，輸入 `/tool info`，之後右鍵點方塊即可看到座標、名稱、ID、狀態、發光等級與是否有方塊實體。

`/tool none` 停用手上這種物品的功能。拿選取斧綁定查詢工具後，用 `//wand` 恢復選取功能。綁定在你離線後清除。

---

# English

[Home](../README.md#english)

| Command | Area | Purpose |
|---|---|---|
| `//smooth [iterations]` | Selection | Smooth surface height |
| `//naturalize` | Selection | Grass, dirt and stone layers |
| `/green [radius] [height] [-f]` | Around the player | Turn dirt into grass |
| `/tool info\|none` | Clicked block | Inspect a block |

## `//smooth`

Levels the surface height inside the selection; more iterations give gentler slopes. Select the ground together with enough space above it.

- Only block types listed in the configuration count as ground.
- Surface cover such as grass, flowers and thin snow moves with the ground.
- Columns with buildings, trunks, lava or block entities are skipped. Structures built from stone or dirt still count as terrain, so select with care.
- Underwater ground can be included. If smoothing would join different water levels, the operation stops before changing anything.

## `//naturalize`

Rebuilds each selected column as grass, dirt and stone layers. Only ordinary grass, dirt and stone change; ores and other blocks stay. Columns whose ground continues above the selection are skipped.

## `/green`

Turns exposed dirt around you into grass. `-f` includes coarse dirt. Dirt under a roof or water stays.

## Query tool

Hold any item, run `/tool info`, then right click a block to see its position, name, ID, state, light level and whether it has a block entity.

`/tool none` disables the held item type. If you bound the wand to the query tool, `//wand` restores selecting. Bindings are cleared when you leave.
