package dev.toka.worldedit.engine;

import cn.nukkit.block.Block;
import cn.nukkit.block.BlockStone;
import cn.nukkit.level.Level;
import cn.nukkit.math.Vector3;
import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import static org.mockito.Mockito.*;

/** Opt-in bookkeeping microbenchmark. It does not measure world storage or network performance. */
public final class BlockWritesBenchmark {
    private static final int CELLS = 1_000_000;
    private static volatile long sink;
    private static final Block STONE = new BlockStone();
    private static final ThreadMXBean MEMORY = (ThreadMXBean) ManagementFactory.getThreadMXBean();

    @FunctionalInterface interface Writer { void write(Level level, Vector3 target, Block block); }
    record Sample(double nanos, double bytes) { }

    public static void main(String[] args) {
        MEMORY.setThreadAllocatedMemoryEnabled(true);
        for (int chunks : new int[]{1, 64}) {
            for (int i = 0; i < 5; i++) { measure(false, chunks); measure(true, chunks); }
            double[] oldTime = new double[9], newTime = new double[9], oldBytes = new double[9], newBytes = new double[9];
            for (int i = 0; i < 9; i++) {
                Sample first = measure(i % 2 != 0, chunks), second = measure(i % 2 == 0, chunks);
                Sample before = i % 2 == 0 ? first : second, after = i % 2 == 0 ? second : first;
                oldTime[i] = before.nanos; oldBytes[i] = before.bytes;
                newTime[i] = after.nanos; newBytes[i] = after.bytes;
            }
            System.out.printf("chunks=%d cells=%d median ns/cell %.2f -> %.2f; bytes/cell %.2f -> %.2f%n",
                    chunks, CELLS, median(oldTime), median(newTime), median(oldBytes), median(newBytes));
        }
        System.out.println("checksum=" + sink);
    }

    private static double median(double[] values) { Arrays.sort(values); return values[values.length / 2]; }

    private static Sample measure(boolean optimized, int chunks) {
        Level level = mock(Level.class, withSettings().stubOnly());
        long[] calls = {0};
        BlockWrites.Quiet quiet = (l, t, b) -> { calls[0]++; return true; };
        Writer writes = optimized ? new BlockWrites(quiet)::write : new Baseline(quiet)::write;
        Vector3 point = new Vector3();
        // Pre-fill thresholds outside timing, so Mockito is not part of the measured path.
        for (int x = 0; x < chunks; x++) {
            point.x = x * 16;
            for (int n = 0; n < BlockWrites.PER_CHUNK; n++) writes.write(level, point, STONE);
        }
        long thread = Thread.currentThread().threadId();
        long allocated = MEMORY.getThreadAllocatedBytes(thread), start = System.nanoTime();
        for (int n = 0; n < CELLS; n++) {
            point.x = (n & (chunks - 1)) * 16;
            writes.write(level, point, STONE);
        }
        long elapsed = System.nanoTime() - start;
        long bytes = MEMORY.getThreadAllocatedBytes(thread) - allocated;
        if (calls[0] != CELLS) throw new AssertionError("Lost writes: " + calls[0]);
        sink += calls[0];
        return new Sample((double) elapsed / CELLS, (double) bytes / CELLS);
    }

    /** Pre-optimization implementation, kept here only as a comparison reference. */
    private static final class Baseline {
        private final BlockWrites.Quiet quiet;
        private final Map<Long, Integer> counts = new HashMap<>();
        private final Set<Long> resend = new LinkedHashSet<>();
        Baseline(BlockWrites.Quiet quiet) { this.quiet = quiet; }
        void write(Level level, Vector3 target, Block block) {
            long chunk = (long) (target.getFloorX() >> 4) << 32 | (target.getFloorZ() >> 4) & 0xffffffffL;
            if (quiet == null || counts.merge(chunk, 1, Integer::sum) <= BlockWrites.PER_CHUNK)
                level.setBlock(target, block, false, false);
            else if (quiet.set(level, target, block)) resend.add(chunk);
        }
    }
}
