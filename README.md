# tokaWorldEdit

Nukkit 伺服器的方塊編輯插件：選取一塊範圍，然後填滿、替換、複製、旋轉、整地，需要時復原。

[English](#english)

以 Nukkit 版的 WorldEdit 操作方式為核心，參考 SWorldEdit 與 FastAsyncWorldEdit，著重在：

| 重點 | 做法 |
|---|---|
| 效能 | 以時間為單位分配每 tick 的工作量，伺服器忙碌時自動讓出；大量改動整區塊重送 |
| 可復原性 | 先記復原資料再改世界，中途失敗或取消也能復原；大型紀錄暫存到磁碟 |
| 方塊完整性 | 保留第二方塊層與方塊實體資料，貼上與堆疊後更新柵欄等相連方塊 |

## 需求

| 項目 | 內容 |
|---|---|
| 伺服器 | Nukkit 系核心 |
| Java | 版本見 `build.gradle.kts` |
| 前置插件 | 無（選區外框已內建，不需另裝 BoundingBoxAPI） |
| 其他函式庫 | 無 |

編譯時使用 Lumi 的 API。不同分支的核心 API 可能有差異，換用其他核心請先在測試環境確認。

## 快速上手

1. 輸入 `//wand` 取得選取工具。
2. 左鍵點一個角落的方塊，再右鍵點對角的方塊。
3. 輸入 `//set stone`，範圍內就會換成石頭。
4. 不滿意就輸入 `//undo`。

## 說明文件

| 文件 | 內容 |
|---|---|
| [編輯指南](docs/editing.md) | 方塊寫法、選區、形狀、剪貼簿、復原、Schematic、工作排隊 |
| [地形與查詢工具](docs/terrain.md) | 抹平、鋪地層、綠化、方塊查詢 |
| [管理與設定](docs/admin.md) | 安裝、權限、設定、語言、運作方式與限制、建置 |

## 指令一覽

`<>` 必填，`[]` 選填。指令限遊戲內玩家使用。

### 說明與選區

| 指令 | 別名 | 作用 |
|---|---|---|
| `//help [頁碼\|指令]` | | 列出可用指令，或查單一指令 |
| `//wand` | | 取得選取斧 |
| `//pos1` | `//1` | 以目前位置為第一點 |
| `//pos2` | `//2` | 以目前位置為第二點 |
| `//hpos1` `//hpos2` | | 以看著的方塊為第一、二點 |
| `//desel` | `//deselect` `//sel` `//;` | 清除選區 |
| `//size [-c]` | | 選區資訊；`-c` 看剪貼簿 |
| `//count <方塊>` | | 清點選區內的指定方塊 |
| `//distr` | | 列出選區內的方塊組成 |
| `//expand <數量> [反向數量] [方向]` | | 擴張選區 |
| `//expand vert` | | 擴張到完整高度 |
| `//contract <數量> [反向數量] [方向]` | | 收縮選區 |
| `//shift <數量> [方向]` | | 平移選區 |
| `//outset <數量> [-h\|-v]` | | 各面外擴 |
| `//inset <數量> [-h\|-v]` | | 各面內縮 |

### 編輯

| 指令 | 別名 | 作用 |
|---|---|---|
| `//set <方塊>` | | 填滿選區 |
| `//replace <原方塊> <新方塊>` | | 替換符合的方塊 |
| `//walls <方塊>` | `//wall` | 建四周的牆 |
| `//faces <方塊>` | `//outline` | 建選區的六個面 |
| `//cut` | | 複製到剪貼簿後清空選區 |
| `//waterlog` | | 讓選區內可含水的方塊含水 |
| `//drain` | | 抽掉選區內的水，保留方塊 |
| `//move <格數> [方向] [-a] [-s]` | | 移動選區內的方塊 |
| `//stack <次數> [方向] [-a]` | | 重複排列選區 |
| `//hollow [厚度] [方塊]` | | 挖空內部，保留外殼；預設清成空氣 |
| `//overlay <方塊>` | | 在選區內每一直行最高的方塊上方鋪一層 |
| `//cyl <方塊> <半徑> [高度]` | | 實心圓柱，預設高度一格 |
| `//hcyl <方塊> <半徑> [高度]` | | 空心圓柱，預設高度一格 |
| `//sphere <方塊> <半徑>` | | 實心球 |
| `//hsphere <方塊> <半徑>` | | 空心球殼 |

### 剪貼簿、復原與檔案

| 指令 | 別名 | 作用 |
|---|---|---|
| `//copy` | | 複製選區 |
| `//paste [-a\|-s\|-o\|-as\|-ao\|-so\|-aso]` | | 貼上；`-a` 略過空氣，`-s` 選取貼上的範圍，`-o` 使用原位置 |
| `//rotate <y\|x\|z> <角度>` | | 旋轉選區內的方塊；y 水平轉，x、z 翻倒（90 的倍數） |
| `//flip [direction]` | | Mirror the selected blocks; defaults to the way you face |
| `//flip [方向]` | | 鏡射選區內的方塊，預設為你面對的方向 |
| `//undo [步數]` | | 復原 |
| `//redo [步數]` | | 重做 |
| `//clearclipboard` | | 清除自己的剪貼簿 |
| `//clearhistory` | | 清除自己的復原紀錄 |
| `//schem save <名稱> [-f]` | `//schematic` | 把選區存檔；`-f` 覆蓋同名檔 |
| `//schem load <名稱>` | `//schematic` | 載入剪貼簿 |
| `//schem paste <名稱>` | `//schematic` | 貼上檔案 |
| `//schem rename <舊名稱> <新名稱>` | `//schematic` | 重新命名檔案，不覆蓋同名檔 |
| `//schem list [頁碼]` | `//schematic` | 列出檔案 |
| `//schem info <名稱>` | `//schematic` | 查看尺寸與內容量 |
| `//schem delete <名稱>` | `//schematic` | 刪除檔案 |

### 地形與查詢

| 指令 | 別名 | 作用 |
|---|---|---|
| `//smooth [次數]` | | 抹平地表 |
| `//naturalize` | | 鋪成草、土、石地層 |
| `/green [半徑] [高度] [-f]` | `//green` | 泥土變草地 |
| `/tool info\|none` | `//tool` | 方塊查詢工具 |

### 工作管理

| 指令 | 作用 |
|---|---|
| `//status` | 查看自己的工作 |
| `//queue` | 查看佇列 |
| `//cancel` | 取消工作與排程 |
| `//schedule <秒數> <指令> [參數]` | 延後執行 |

## 安裝

把 jar 放進伺服器的 `plugins/` 後重啟。詳見[管理與設定](docs/admin.md)。

## 授權與致謝

以 [GNU General Public License v3.0](LICENSE) 授權。本專案與 EngineHub 的 WorldEdit 沒有隸屬關係。

- 本插件的功能設計參考 [SWorldEdit](https://github.com/SocialMoods/SWorldEdit)（SocialMoods）與 FastAsyncWorldEdit。
- `/green` 與 `//naturalize` 的行為參照 [FastAsyncWorldEdit](https://github.com/IntellectualSites/FastAsyncWorldEdit)（GPL-3.0）並改寫為 Nukkit 的分批流程；`//smooth` 的高度圖濾波與選區調整的語意也對照過它。
- 選區外框取自 [BoundingBoxAPI](https://github.com/zisunny104/BoundingBoxAPI)。
- 指令命名沿用 [WorldEdit](https://github.com/EngineHub/WorldEdit)（EngineHub）使用者熟悉的慣例。
- `client-names.properties` 的方塊與物品名稱鍵值取自 Minecraft 的語言檔，權利屬於 Mojang，不在本專案授權範圍內。

Copyright © 2026 zisunny104。Minecraft 是 Mojang／Microsoft 的商標，本專案與其無關。

---

# English

A block editing plugin for Nukkit servers: select a box, then fill, replace, copy, rotate or reshape it, and undo when needed.

It centres on the familiar WorldEdit way of working on Nukkit, drawing on SWorldEdit and FastAsyncWorldEdit, with a focus on:

| Focus | How |
|---|---|
| Performance | Work is budgeted by time per tick and backs off when the server is busy; heavily edited chunks are resent whole |
| Recoverability | Undo data is recorded before the world changes, so failed or cancelled edits can be reverted; large records go to disk |
| Block integrity | The secondary layer and block entity data are kept; connected blocks such as fences are updated after pasting and stacking |

## Requirements

| Item | Needed |
|---|---|
| Server | A Nukkit-family core |
| Java | See `build.gradle.kts` for the version |
| Plugin dependencies | None (the selection outline is built in; BoundingBoxAPI is not required) |
| Other libraries | None |

The plugin is compiled against the Lumi API. Forks differ, so test on a copy of your server before using another core.

## Quick start

1. Run `//wand` to get the selection tool.
2. Left click one corner block, then right click the opposite one.
3. Run `//set stone` to fill the box with stone.
4. Run `//undo` if you changed your mind.

## Documentation

| Page | Covers |
|---|---|
| [Editing guide](docs/editing.md#english) | Block names, selections, shapes, clipboard, undo, schematics, job queue |
| [Terrain and query tools](docs/terrain.md#english) | Smoothing, layering, greening, block inspection |
| [Administration](docs/admin.md#english) | Install, permissions, configuration, languages, behaviour and limits, build |

## Commands

`<>` required, `[]` optional. Commands are for players in game.

### Help and selection

| Command | Aliases | Effect |
|---|---|---|
| `//help [page\|command]` | | List commands, or describe one |
| `//wand` | | Get the selection axe |
| `//pos1` | `//1` | Corner 1 at your position |
| `//pos2` | `//2` | Corner 2 at your position |
| `//hpos1` `//hpos2` | | Corner 1 or 2 at the block you look at |
| `//desel` | `//deselect` `//sel` `//;` | Clear the selection |
| `//size [-c]` | | Selection info; `-c` for the clipboard |
| `//count <block>` | | Count a block in the selection |
| `//distr` | | List what the selection is made of |
| `//expand <amount> [reverse-amount] [direction]` | | Grow the selection |
| `//expand vert` | | Grow to full height |
| `//contract <amount> [reverse-amount] [direction]` | | Shrink the selection |
| `//shift <amount> [direction]` | | Move the selection |
| `//outset <amount> [-h\|-v]` | | Grow every side |
| `//inset <amount> [-h\|-v]` | | Shrink every side |

### Editing

| Command | Aliases | Effect |
|---|---|---|
| `//set <block>` | | Fill the selection |
| `//replace <from> <to>` | | Replace matching blocks |
| `//walls <block>` | `//wall` | Build the surrounding walls |
| `//faces <block>` | `//outline` | Walls, floor and ceiling |
| `//cut` | | Copy to the clipboard, then empty |
| `//waterlog` | | Fill selected blocks that can hold water |
| `//drain` | | Remove water from the selection, keeping blocks |
| `//move <count> [direction] [-a] [-s]` | | Move the selected blocks |
| `//stack <count> [direction] [-a]` | | Repeat the selection |
| `//hollow [thickness] [block]` | | Empty the inside, keeping a shell; air by default |
| `//overlay <block>` | | Put a layer on top of the highest block of each column |
| `//cyl <block> <radius> [height]` | | Solid cylinder; height defaults to one block |
| `//hcyl <block> <radius> [height]` | | Hollow cylinder; height defaults to one block |
| `//sphere <block> <radius>` | | Solid ball |
| `//hsphere <block> <radius>` | | Hollow shell |

### Clipboard, undo and files

| Command | Aliases | Effect |
|---|---|---|
| `//copy` | | Copy the selection |
| `//paste [-a\|-s\|-o\|-as\|-ao\|-so\|-aso]` | | Paste; `-a` skips air, `-s` selects the pasted area, `-o` uses the original position |
| `//rotate <y\|x\|z> <angle>` | | Rotate the selected blocks; y turns flat, x and z tip them over (multiples of 90) |
| `//undo [steps]` | | Undo |
| `//redo [steps]` | | Redo |
| `//clearclipboard` | | Empty your clipboard |
| `//clearhistory` | | Forget your undo history |
| `//schem save <name> [-f]` | `//schematic` | Save the selection; `-f` overwrites |
| `//schem load <name>` | `//schematic` | Load into the clipboard |
| `//schem paste <name>` | `//schematic` | Paste a file |
| `//schem rename <old-name> <new-name>` | `//schematic` | Rename a file without overwriting |
| `//schem list [page]` | `//schematic` | List files |
| `//schem info <name>` | `//schematic` | Size and content of a file |
| `//schem delete <name>` | `//schematic` | Delete a file |

### Terrain and inspection

| Command | Aliases | Effect |
|---|---|---|
| `//smooth [iterations]` | | Smooth the surface |
| `//naturalize` | | Grass, dirt and stone layers |
| `/green [radius] [height] [-f]` | `//green` | Turn dirt into grass |
| `/tool info\|none` | `//tool` | Block query tool |

### Job management

| Command | Effect |
|---|---|
| `//status` | Show your work |
| `//queue` | Show the queue |
| `//cancel` | Cancel work and schedules |
| `//schedule <seconds> <command> [arguments]` | Run later |

## Install

Put the jar into the server's `plugins/` folder and restart. See [Administration](docs/admin.md#english).

## License and credits

Licensed under the [GNU General Public License v3.0](LICENSE). Not affiliated with EngineHub's WorldEdit.

- The feature design draws on [SWorldEdit](https://github.com/SocialMoods/SWorldEdit) by SocialMoods and on FastAsyncWorldEdit.
- `/green` and `//naturalize` follow the behaviour of [FastAsyncWorldEdit](https://github.com/IntellectualSites/FastAsyncWorldEdit) (GPL-3.0), adapted to Nukkit's batched placement. The height-map filter of `//smooth` and the selection resizing semantics were also checked against it.
- The selection outline comes from [BoundingBoxAPI](https://github.com/zisunny104/BoundingBoxAPI).
- Command names follow the conventions familiar from [WorldEdit](https://github.com/EngineHub/WorldEdit) by EngineHub.
- The block and item name keys in `client-names.properties` come from Minecraft's language file. They belong to Mojang and are not covered by this project's license.

Copyright © 2026 zisunny104. Minecraft is a trademark of Mojang / Microsoft; this project is not affiliated with them.
