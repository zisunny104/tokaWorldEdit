package dev.toka.worldedit.engine;

import cn.nukkit.level.Position;
import cn.nukkit.math.Vector3;
import dev.toka.worldedit.Main;
import dev.toka.worldedit.session.EditSession;
import java.util.concurrent.CompletableFuture;

/** Sends clipboard work to the paged or the in-memory pipeline. */
public final class EditApi {
    private EditApi() { }

    private static int batch(Main plugin) {
        return plugin.getConfig().getInt("clipboard.blocks-per-tick", TickBudget.DEFAULT_BLOCKS);
    }

    public static CompletableFuture<Integer> copy(EditSession owner, Position first, Position second, Vector3 origin, BlockBuffer output) {
        Main plugin = Main.get();
        if (plugin.getConfig().getBoolean("clipboard.streaming.enabled", true))
            return plugin.getStreamingClipboard().copy(owner, first, second, origin, output);
        return ClipboardOperation.copy(owner, first, second, origin, output,
                plugin.getConfig().getInt("clipboard.max-blocks", 100000), batch(plugin), plugin.getWorldTasks()::schedule);
    }

    public static CompletableFuture<Integer> paste(EditSession owner, Position center, BlockBuffer source, boolean skipAir) {
        Main plugin = Main.get();
        if (source.paged != null) return plugin.getStreamingClipboard().paste(owner, center, source, skipAir);
        return ClipboardOperation.paste(owner, center, source, skipAir,
                plugin.getConfig().getInt("clipboard.max-blocks", 100000), batch(plugin), plugin.getWorldTasks()::schedule);
    }

    public record Replayed(int steps, int blocks) { }

    /** Up to {@code times} steps, one after another; stops when none are left. */
    public static CompletableFuture<Replayed> replay(EditSession owner, boolean redo, int times) {
        CompletableFuture<Replayed> done = CompletableFuture.completedFuture(new Replayed(0, 0));
        for (int step = 0; step < times; step++) {
            done = done.thenCompose(before -> {
                owner.getWorkProgress().checkCancellation();
                if ((redo ? owner.redoSteps : owner.undoSteps).isEmpty()) return CompletableFuture.completedFuture(before);
                return replay(owner, redo).thenApply(blocks -> new Replayed(before.steps() + 1, before.blocks() + blocks));
            });
        }
        return done;
    }

    /** Reverts the latest step, or re-applies the latest reverted one. */
    public static CompletableFuture<Integer> replay(EditSession owner, boolean redo) {
        Main plugin = Main.get();
        var steps = redo ? owner.redoSteps : owner.undoSteps;
        int latest = steps.size() - 1;
        if (latest >= 0 && steps.get(latest).paged != null)
            return redo ? plugin.getStreamingClipboard().redo(owner, latest) : plugin.getStreamingClipboard().undo(owner, latest);
        return redo ? ClipboardOperation.redo(owner, latest, batch(plugin), plugin.getWorldTasks()::schedule)
                : ClipboardOperation.undo(owner, latest, batch(plugin), plugin.getWorldTasks()::schedule);
    }
}
