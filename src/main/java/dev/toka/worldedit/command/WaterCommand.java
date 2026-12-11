package dev.toka.worldedit.command;

import cn.nukkit.Player;
import dev.toka.worldedit.Main;
import dev.toka.worldedit.i18n.Messages;
import dev.toka.worldedit.session.EditSession;
import java.util.Locale;

/** //waterlog and //drain: the water in the selection, leaving the blocks as they are. */
public final class WaterCommand extends EditCommand {
    public enum Kind { WATERLOG, DRAIN }

    private final Kind kind;

    public WaterCommand(Kind kind) {
        super("/" + kind.name().toLowerCase(Locale.ROOT), Messages.text(kind.name().toLowerCase(Locale.ROOT) + ".description"));
        this.kind = kind;
    }

    @Override
    public void run(Player player, EditSession session, String[] args) {
        if (!requireSelection(player, session)) return;
        var selection = session.getSelection();
        report(player, session, Main.get().getWorldEdits().water(session, selection.getFirst(), selection.getSecond(),
                        kind == Kind.WATERLOG),
                count -> player.sendMessage(Messages.chat(kind.name().toLowerCase(Locale.ROOT) + ".done", count)));
    }
}
