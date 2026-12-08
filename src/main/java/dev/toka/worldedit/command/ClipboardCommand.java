package dev.toka.worldedit.command;

import cn.nukkit.Player;
import cn.nukkit.command.data.CommandParameter;
import cn.nukkit.level.Position;
import cn.nukkit.math.Vector3;
import dev.toka.worldedit.Main;
import dev.toka.worldedit.engine.BlockBuffer;
import dev.toka.worldedit.engine.EditApi;
import dev.toka.worldedit.i18n.Messages;
import dev.toka.worldedit.session.EditSession;
import java.util.Locale;

/** Copy, paste, rotate and history. */
public final class ClipboardCommand extends EditCommand {
    public enum Kind {
        COPY, PASTE, ROTATE, UNDO, REDO;

        CommandParameter[] parameters() {
            return switch (this) {
                case PASTE -> new CommandParameter[]{choice("ignoreAir", true, "-a")};
                case ROTATE -> new CommandParameter[]{choice("axis", false, "y"), number("degrees")};
                default -> new CommandParameter[0];
            };
        }

        String key() { return name().toLowerCase(Locale.ROOT); }
    }

    private final Kind kind;

    public ClipboardCommand(Kind kind) {
        super("/" + kind.key(), Messages.text("clipboard." + kind.key() + ".description"), kind.parameters());
        this.kind = kind;
        if (kind == Kind.ROTATE) {
            commandParameters.put("quarters", new CommandParameter[]{choice("axis", false, "y"),
                    choice("quarter", false, "90", "180", "270")});
        }
    }

    @Override
    public void run(Player player, EditSession session, String[] args) {
        switch (kind) {
            case COPY -> copy(player, session);
            case PASTE -> paste(player, session, args);
            case ROTATE -> rotate(player, session, args);
            case UNDO, REDO -> replay(player, session);
        }
    }

    private void copy(Player player, EditSession session) {
        if (!requireSelection(player, session)) return;
        BlockBuffer copied = new BlockBuffer();
        var selection = session.getSelection();
        report(player, session, EditApi.copy(session, selection.getFirst(), selection.getSecond(),
                new Vector3(player.x, player.y, player.z), copied), count -> {
            BlockBuffer previous = session.clipboard;
            session.clipboard = copied;
            var engine = Main.get().getStreamingClipboard();
            if (engine != null) engine.release(previous);
            player.sendMessage(Messages.chat("clipboard.copied", count));
        });
    }

    private void paste(Player player, EditSession session, String[] args) {
        if (args.length == 1 && !args[0].equals("-a")) {
            player.sendMessage(Messages.chat("command.usage", syntax()));
            return;
        }
        if (session.clipboard == null || session.clipboard.isEmpty()) {
            player.sendMessage(Messages.chat("clipboard.empty"));
            return;
        }
        Position here = new Position(player.x, player.y, player.z, player.getLevel());
        report(player, session, EditApi.paste(session, here, session.clipboard, args.length == 1),
                count -> player.sendMessage(Messages.chat("clipboard.pasted", count)));
    }

    private void rotate(Player player, EditSession session, String[] args) {
        int degrees;
        try { degrees = Integer.parseInt(args[1]); }
        catch (NumberFormatException e) { degrees = -1; }
        if (!args[0].equalsIgnoreCase("y") || degrees < 0 || degrees > 360) {
            player.sendMessage(Messages.chat("clipboard.rotate.usage"));
            return;
        }
        if (!requireSelection(player, session)) return;
        Position center = new Position(player.x, player.y, player.z, player.getLevel());
        int turn = degrees % 360;
        report(player, session, Main.get().getWorldEdits().rotate(session, center, session.getSelection(), turn),
                count -> player.sendMessage(Messages.chat("clipboard.rotated", count, turn)));
    }

    private void replay(Player player, EditSession session) {
        boolean redo = kind == Kind.REDO;
        if ((redo ? session.redoSteps : session.undoSteps).isEmpty()) {
            player.sendMessage(Messages.chat(redo ? "redo.empty" : "undo.empty"));
            return;
        }
        report(player, session, EditApi.replay(session, redo),
                count -> player.sendMessage(Messages.chat(redo ? "redo.done" : "undo.done", count)));
    }
}
