# tokaWorldEdit

Nukkit 的方塊編輯插件。與 EngineHub 的 WorldEdit 沒有隸屬關係。

## 功能

- 選取：`//wand`、`//pos1`、`//pos2`、`//size`、`//expand`、`//contract`、`//shift`、`//outset`、`//inset`、`//desel`
- 編輯：`//set`、`//replace`、`//walls`、`//cut`、`//cyl`、`//hcyl`、`//sphere`、`//hsphere`、`//stack`
- 剪貼簿：`//copy`、`//paste [-a]`、`//rotate y <角度>`、`//undo`、`//redo`、`//schem save|paste <名稱>`
- 地形：`//smooth`、`//naturalize`、`/green`
- 工作管理：`//status`、`//queue`、`//cancel`、`//schedule`
- 查詢工具：`/tool info|none`；`//help` 列出全部指令

權限：`we.command`（使用指令）、`we.queue.others`（查看所有人的工作），預設僅 OP。

## 執行方式

- 世界的讀寫都在伺服器主執行緒分批進行，壓縮與磁碟讀寫在背景。
- 每 tick 的時間預算是主要的速度限制（`*.tick-millis`）；`blocks-per-tick` 只是上限。
  TPS 低於 `performance.busy-tps` 時改用 `performance.busy-tick-millis`。
- 單一區塊的改動超過 256 格後不再逐格送封包，改為整區塊重送。
- 動世界之前先記完復原資料；中途失敗或取消時，已改的部分可以 `//undo`。
- 支援方塊實體 NBT、雙箱配對與第二方塊層。復原紀錄不會跨重啟保留。

設定與預設值見 `config.yml`。語言：`en_US`、`zh_TW`，可在 `lang/` 覆寫。

## 從 SWorldEdit 換過來

指令與權限相同。第一次啟動時，會把 `plugins/SWorldEdit` 裡的 `.schem` 檔複製過來（原檔保留）。
舊的 `config.yml` 與語言檔不會沿用。兩個插件不要同時安裝。

## 建置

需要 JDK 21。

```
./gradlew build
```

## 授權與致謝

[GPL-3.0](LICENSE)。

- `/green` 與 `//naturalize` 的行為參照 [FastAsyncWorldEdit](https://github.com/IntellectualSites/FastAsyncWorldEdit)
  （GPL-3.0），並改寫為 Nukkit 的分批流程；`//smooth` 的高度圖濾波也對照過其做法。
- 選區預覽取自 [BoundingBoxAPI](https://github.com/zisunny104/BoundingBoxAPI)。
