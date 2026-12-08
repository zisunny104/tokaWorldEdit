package dev.toka.worldedit.command;

import cn.nukkit.Player;
import dev.toka.worldedit.Main;
import dev.toka.worldedit.i18n.Messages;
import dev.toka.worldedit.session.EditSession;
import java.util.Locale;

/** Frees the caller's clipboard or undo history. */
public final class ClearCommand extends EditCommand {
    public enum Kind { CLEARCLIPBOARD, CLEARHISTORY }

    private final Kind kind;

    public ClearCommand(Kind kind) {
        super("/" + kind.name().toLowerCase(Locale.ROOT), Messages.text(kind.name().toLowerCase(Locale.ROOT) + ".description"));
        this.kind = kind;
    }

    @Override
    public void run(Player player, EditSession session, String[] args) {
        var tracker = Main.get().getWorkTracker();
        // Running and queued work may still be reading what would be freed.
        if (tracker != null && (tracker.busy(session) || tracker.hasQueued(session))) {
            player.sendMessage(Messages.chat("work.busy"));
            return;
        }
        if (kind == Kind.CLEARHISTORY) {
            player.sendMessage(Messages.chat("clearhistory.done", session.getUndoHistory().clear(session)));
            return;
        }
        var engine = Main.get().getStreamingClipboard();
        if (engine != null && session.clipboard != null) engine.release(session.clipboard);
        session.clipboard = null;
        player.sendMessage(Messages.chat("clearclipboard.done"));
    }
}
