package dev.toka.worldedit.schematic;

import java.util.List;
import dev.toka.worldedit.i18n.Messages;
import cn.nukkit.block.Block;
import cn.nukkit.level.Position;
import cn.nukkit.nbt.tag.CompoundTag;
import dev.toka.worldedit.Main;
import dev.toka.worldedit.engine.BlockBuffer;
import dev.toka.worldedit.engine.ClipboardOperation;
import dev.toka.worldedit.engine.TickBudget;
import dev.toka.worldedit.engine.WorldTasks;
import dev.toka.worldedit.session.EditSession;
import java.io.IOException;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;

/** Moves schematics between the world and the store: world work on ticks, files in the background. */
public class SchematicService {
    private final SchematicStore store;
    private final int limit, batch;
    private final Consumer<Runnable> schedule;

    public SchematicService(SchematicStore store) {
        this(store, Main.get().getConfig().getInt("clipboard.max-blocks", 100000),
                Main.get().getConfig().getInt("clipboard.blocks-per-tick", TickBudget.DEFAULT_BLOCKS),
                Main.get().getWorldTasks()::schedule);
    }

    public SchematicService(SchematicStore store, int limit, int batch, Consumer<Runnable> schedule) {
        this.store = store;
        this.limit = limit;
        this.batch = batch;
        this.schedule = schedule;
    }

    public boolean exists(String name) throws IOException { return store.exists(name); }

    /** Read in the background. */
    public CompletableFuture<SchematicStore.Info> info(String name) {
        return WorldTasks.track(CompletableFuture.supplyAsync(() -> {
            try { return store.info(name); }
            catch (IOException e) { throw new CompletionException(e); }
        }));
    }

    public boolean delete(String name) throws IOException { return store.delete(name); }

    public void rename(String name, String replacement) throws IOException { store.rename(name, replacement); }

    public List<String> names() { return store.names(); }

    public CompletableFuture<Void> save(EditSession session, String name) {
        try {
            Position a = session.getSelection().getFirst(), b = session.getSelection().getSecond();
            int minX = Math.min(a.getFloorX(), b.getFloorX()), minY = Math.min(a.getFloorY(), b.getFloorY()),
                    minZ = Math.min(a.getFloorZ(), b.getFloorZ());
            int width = Math.toIntExact(Math.abs((long) a.getFloorX() - b.getFloorX()) + 1);
            int height = Math.toIntExact(Math.abs((long) a.getFloorY() - b.getFloorY()) + 1);
            int length = Math.toIntExact(Math.abs((long) a.getFloorZ() - b.getFloorZ()) + 1);
            Schematic.volume(width, height, length);
            BlockBuffer captured = new BlockBuffer();
            var capture = ClipboardOperation.copy(session, a, b, new Position(minX, minY, minZ, a.level), captured, limit, batch, schedule);
            return WorldTasks.track(capture.thenCompose(count -> CompletableFuture.runAsync(() -> {
                session.getWorkProgress().report("work.phase.file-write", 0, 0);
                write(captured, count, (short) width, (short) height, (short) length, name);
            })));
        } catch (RuntimeException e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    private void write(BlockBuffer captured, int count, short width, short height, short length, String name) {
        int[] ids = new int[count], data = new int[count], secondaryIds = new int[count], secondaryData = new int[count];
        for (int i = 0; i < count; i++) {
            ids[i] = captured.blocks.get(i).getId();
            data[i] = captured.blocks.get(i).getDamage();
            Block secondary = captured.secondary(i);
            secondaryIds[i] = secondary == null ? -1 : secondary.getId();
            secondaryData[i] = secondary == null ? 0 : secondary.getDamage();
        }
        try {
            store.save(new Schematic(width, height, length, ids, data, captured.blockEntities, secondaryIds, secondaryData), name);
        } catch (IOException e) {
            throw new CompletionException(e);
        }
    }

    /** Pastes with the lowest corner at {@code corner}; air in the file leaves the world as it is. */
    public CompletableFuture<Integer> load(EditSession session, Position corner, String name) {
        Position destination = new Position(corner.getFloorX(), corner.getFloorY(), corner.getFloorZ(), corner.level);
        return WorldTasks.track(loadClipboard(session, name).thenCompose(buffer ->
                ClipboardOperation.paste(session, destination, buffer, true, limit, batch, schedule)));
    }

    /** Fully prepares a detached buffer before the caller replaces the current clipboard. */
    public CompletableFuture<BlockBuffer> loadClipboard(EditSession session, String name) {
        session.getWorkProgress().report("work.phase.file-read", 0, 0);
        return WorldTasks.track(CompletableFuture.supplyAsync(() -> {
            try { return store.load(name); }
            catch (IOException e) { throw new CompletionException(e); }
        }).thenCompose(schematic -> {
            Preparation preparation = new Preparation(session, schematic);
            try { schedule.accept(preparation); }
            catch (RuntimeException e) { preparation.result.completeExceptionally(e); }
            return WorldTasks.track(preparation.result);
        }));
    }

    /** Builds detached blocks and tags over several ticks without changing the world. */
    private final class Preparation implements Runnable {
        final CompletableFuture<BlockBuffer> result = new CompletableFuture<>();
        private final EditSession session;
        private final Schematic source;
        private final BlockBuffer buffer = new BlockBuffer();
        private final Iterator<Map.Entry<Integer, CompoundTag>> tags;
        private int next;

        Preparation(EditSession session, Schematic source) {
            this.session = session;
            this.source = source;
            this.tags = source.blockEntities().entrySet().iterator();
        }

        @Override
        public void run() {
            if (result.isDone()) return;
            try {
                var progress = session.getWorkProgress();
                progress.checkCancellation();
                int total = source.blocks().length;
                if (batch < 1 || total > limit) throw new IllegalArgumentException(Messages.text("error.block-limit", limit));
                long deadline = TickBudget.deadline("clipboard.tick-millis");
                int budget = batch;
                progress.report("work.phase.prepare-schematic", next, total);
                while (next < total && budget-- > 0 && System.nanoTime() < deadline) add(next++);
                while (next == total && tags.hasNext() && budget-- > 0 && System.nanoTime() < deadline) {
                    var entry = tags.next();
                    buffer.blockEntities.put(entry.getKey(), entry.getValue().clone());
                }
                if (next == total) progress.report("work.phase.prepare-tags", buffer.blockEntities.size(), source.blockEntities().size());
                if (next < total || tags.hasNext()) {
                    schedule.accept(this);
                    return;
                }
                result.complete(buffer);
            } catch (RuntimeException | LinkageError e) {
                result.completeExceptionally(e);
            }
        }

        private void add(int index) {
            Block block = supported(source.blocks()[index], source.data()[index]);
            block.setComponents(index % source.width(), index / source.width() / source.length(), index / source.width() % source.length());
            buffer.blocks.add(block);
            if (source.secondaryIds() != null && source.secondaryIds()[index] >= 0)
                buffer.setSecondary(index, supported(source.secondaryIds()[index], source.secondaryData()[index]));
        }
    }

    private static Block supported(int id, int meta) {
        Block block = Block.get(id, meta);
        if (block.getId() != id || block.getDamage() != meta || block.getClass().getSimpleName().equals("BlockUnknown"))
            throw new IllegalArgumentException(Messages.text("error.schematic-block", id + ":" + meta));
        return block;
    }
}
