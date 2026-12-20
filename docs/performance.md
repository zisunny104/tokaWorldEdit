# 效能驗證

版本 `1.0.0-SNAPSHOT.5` 改善一般方塊寫入的區塊計數。連續寫入同一區塊時沿用計數狀態，達到更新門檻後停止累加；區塊重送只登記一次。每次刷新後重新計數。

一般更新門檻仍為每區塊 256 格。方塊實體、第二方塊層、復原、取消與工作預算沿用原有流程。

## 重跑基準

使用 Java 21 執行：

```sh
./gradlew benchmarkWrites
```

測試比較本版 `BlockWrites` 與測試程式內保留的前版實作。每個情境先暖機 5 組，再交替順序量測 9 組，每次寫入 1,000,000 格，取中位數。普通更新門檻在計時前填滿。

| 情境 | 耗時 ns／格，前版 → 本版 | 配置 bytes／格，前版 → 本版 |
|---|---|---|
| 同一區塊連續寫入 | 16.87 → 3.00 | 16.00 → 0.00 |
| 64 個區塊交錯寫入 | 18.89 → 8.97 | 63.25 → 23.63 |

量測環境為 Windows、JBR 21.0.11，最大堆積 512 MiB。配置量取自目前執行緒的 `ThreadMXBean`，並非程序總記憶體。

此基準只量測計數與區塊登記。世界寫入使用替代函式，不包含磁碟、區塊刷新與網路傳送，也不是與 WorldEdit 或 FAWE 的整體效能比較。正式伺服器仍需使用相同選區、方塊與觀看人數量測完成時間、TPS、tick 耗時及記憶體。

## 正確性驗證

- Lumi 測試環境：202 項通過，3 項核心專屬測試跳過。
- 現有 PM1E 核心環境：205 項通過，無跳過。
- 新增測試涵蓋多區塊獨立計數、刷新後重設門檻、失敗重試及重送去重。

# Performance verification

Version `1.0.0-SNAPSHOT.5` caches bookkeeping for consecutive writes to the same chunk, stops incrementing at the ordinary-update threshold, and registers each dirty chunk for resend once. Flushing resets the counters.

The threshold remains 256 ordinary updates per chunk. Block entities, secondary layers, undo, cancellation and work budgets retain their existing paths.

Run `./gradlew benchmarkWrites` with Java 21. The benchmark compares the current implementation with the previous implementation retained in the test source. Each scenario uses five warm-up pairs and nine measured pairs of 1,000,000 writes, alternating execution order and reporting medians. Thresholds are filled before timing.

| Scenario | ns/cell, previous → current | allocated bytes/cell, previous → current |
|---|---|---|
| Consecutive writes in one chunk | 16.87 → 3.00 | 16.00 → 0.00 |
| Alternating writes across 64 chunks | 18.89 → 8.97 | 63.25 → 23.63 |

Measured on Windows with JBR 21.0.11 and a 512 MiB maximum heap. Allocation comes from the current thread's `ThreadMXBean`, not total process memory.

Only bookkeeping is timed. The world setter is replaced by a callback; disk access, chunk flushing and network traffic are excluded. These results do not compare overall performance with WorldEdit or FAWE. Live comparisons require matching selections, blocks and viewers while recording completion time, TPS, tick duration and memory.

The Lumi suite passed 202 tests and skipped three core-specific tests. With the existing PM1E core, all 205 passed. New tests cover independent chunk thresholds, reset after flush, failed-write retries and resend deduplication.
