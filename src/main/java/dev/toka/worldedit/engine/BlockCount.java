package dev.toka.worldedit.engine;

import cn.nukkit.block.Block;
import cn.nukkit.level.Position;
import dev.toka.worldedit.i18n.Messages;
import dev.toka.worldedit.session.EditSession;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Reads a selection over several ticks and totals the blocks in it. Changes nothing. */
public final class BlockCount implements Runnable {
    public record Total(Block block, int count) { }

    private final EditSession owner;
    private final cn.nukkit.level.Level level;
    private final SelectionBounds bounds;
    private final int total, batch;
    private final Predicate<Block> wanted;
    private final Consumer<Runnable> schedule;
    private final Map<Long, int[]> counts = new HashMap<>();
    private final Map<Long, Block> examples = new HashMap<>();
    private final CompletableFuture<List<Total>> result = new CompletableFuture<>();
    private int next;

    private BlockCount(EditSession owner, Position first, Position second, int limit, int batch, Predicate<Block> wanted,
                       Consumer<Runnable> schedule) {
        this.owner = owner;
        this.level = first.level;
        this.bounds = SelectionBounds.of(first, second);
        if (bounds.volume().compareTo(java.math.BigInteger.valueOf(limit)) > 0)
            throw new IllegalArgumentException(Messages.text("editing.limit", bounds.volume(), limit));
        this.total = bounds.volume().intValueExact();
        this.batch = batch;
        this.wanted = wanted;
        this.schedule = schedule;
    }

    /** Totals of the wanted blocks, the most common first. */
    public static CompletableFuture<List<Total>> start(EditSession owner, Position first, Position second, int limit, int batch,
                                                       Predicate<Block> wanted, Consumer<Runnable> schedule) {
        BlockCount work = new BlockCount(owner, first, second, limit, Math.max(1, batch), wanted, schedule);
        schedule.accept(work);
        return WorldTasks.track(work.result);
    }

    @Override
    public void run() {
        if (result.isDone()) return;
        try {
            owner.getWorkProgress().checkCancellation();
            long deadline = TickBudget.deadline("clipboard.tick-millis");
            int budget = batch;
            do {
                Block block = level.getBlock(WorldEdits.scanChunkPoint(bounds, next++));
                if (wanted.test(block)) {
                    long key = (long) block.getId() << 32 | block.getDamage();
                    counts.computeIfAbsent(key, ignored -> new int[1])[0]++;
                    examples.computeIfAbsent(key, ignored -> block.clone());
                }
            } while (next < total && --budget > 0 && System.nanoTime() < deadline);
            owner.getWorkProgress().report("work.phase.count", next, total);
            if (next < total) schedule.accept(this);
            else result.complete(counts.entrySet().stream()
                    .map(entry -> new Total(examples.get(entry.getKey()), entry.getValue()[0]))
                    .sorted(Comparator.comparingInt(Total::count).reversed()).toList());
        } catch (RuntimeException | LinkageError e) {
            result.completeExceptionally(e);
        }
    }
}
