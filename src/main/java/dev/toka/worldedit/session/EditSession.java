package dev.toka.worldedit.session;

import cn.nukkit.Player;
import dev.toka.worldedit.engine.BlockBuffer;
import dev.toka.worldedit.engine.ToolBindings;
import dev.toka.worldedit.engine.UndoHistory;
import dev.toka.worldedit.engine.WorkProgress;
import java.util.ArrayList;
import java.util.Objects;

/** Everything one player keeps between commands. */
public class EditSession {
    private Player player;
    private final Selection selection = new Selection();
    private final ToolBindings tools = new ToolBindings();
    private final WorkProgress workProgress = new WorkProgress();
    private final UndoHistory undoHistory;
    public BlockBuffer clipboard;
    public final ArrayList<BlockBuffer> undoSteps = new ArrayList<>();
    public final ArrayList<BlockBuffer> redoSteps = new ArrayList<>();

    public EditSession(Player player) {
        this(player, new UndoHistory(10, 100000, BlockBuffer::close));
    }

    public EditSession(Player player, UndoHistory undoHistory) {
        this.player = player;
        this.undoHistory = undoHistory;
    }

    /** Players reconnect with a new object; the session stays. */
    public void attach(Player current) { player = Objects.requireNonNull(current); }

    public Player getPlayer() { return player; }
    public Selection getSelection() { return selection; }
    public ToolBindings getTools() { return tools; }
    public WorkProgress getWorkProgress() { return workProgress; }
    public UndoHistory getUndoHistory() { return undoHistory; }
    public ArrayList<BlockBuffer> getUndoSteps() { return undoSteps; }
    public ArrayList<BlockBuffer> getRedoSteps() { return redoSteps; }
    public boolean hasSelection() { return getSelection().isComplete(); }
    public void addUndoBlocks(BlockBuffer step) { undoHistory.add(this, step); }
}
