package dev.toka.worldedit.command;

import cn.nukkit.Player;
import dev.toka.worldedit.session.EditSession;
import dev.toka.worldedit.Main;
import dev.toka.worldedit.i18n.Messages;

public final class WorkCommand extends EditCommand {
    public enum Mode { CANCEL, STATUS, QUEUE }
    private final Mode mode;

    public WorkCommand(Mode mode) {
        super("/" + mode.name().toLowerCase(java.util.Locale.ROOT),
                Messages.text("work.description." + mode.name().toLowerCase(java.util.Locale.ROOT)));
        this.mode = mode;
    }

    @Override public void run(Player player, EditSession owner, String[] args) {
        var tracker = Main.get().getWorkTracker();
        if (mode == Mode.CANCEL) {
            player.sendMessage(Messages.chat(tracker.cancel(owner) ? "work.cancel-requested" : "work.empty"));
            return;
        }
        boolean everyone = mode == Mode.QUEUE && player.hasPermission("we.queue.others");
        var lines = tracker.status(owner, everyone);
        if (lines.isEmpty()) player.sendMessage(Messages.chat("work.empty"));
        else lines.forEach(line -> player.sendMessage(Messages.prefixed(line)));
    }
}
