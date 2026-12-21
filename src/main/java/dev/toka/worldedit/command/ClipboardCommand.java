package dev.toka.worldedit.command;

import dev.toka.worldedit.preview.Previews;
import dev.toka.worldedit.engine.SelectionBounds;
import cn.nukkit.command.data.CommandParamType;
import cn.nukkit.Player;
import cn.nukkit.command.data.CommandParameter;
import cn.nukkit.level.Position;
import dev.toka.worldedit.Main;
import dev.toka.worldedit.engine.BlockBuffer;
import dev.toka.worldedit.engine.EditApi;
import dev.toka.worldedit.i18n.Messages;
import dev.toka.worldedit.session.EditSession;
import java.util.Locale;

/** Copy, paste, rotate and history. */
public final class ClipboardCommand extends EditCommand {
    public enum Kind {
        COPY, PASTE, ROTATE, FLIP, UNDO, REDO;

        CommandParameter[] parameters() {
            return switch (this) {
                case PASTE -> new CommandParameter[]{choice("flags", true, "-a", "-s", "-as", "-o", "-ao", "-so", "-aso")};
                case UNDO, REDO -> new CommandParameter[]{CommandParameter.newType("steps", true, CommandParamType.INT)};
                case ROTATE -> new CommandParameter[]{choice("axis", false, "x", "y", "z"), number("degrees")};
                case FLIP -> new CommandParameter[]{choice("direction", true, "x", "z", "north", "south", "east", "west")};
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
            commandParameters.put("quarters", new CommandParameter[]{choice("axis", false, "x", "y", "z"),
                    choice("quarter", false, "90", "180", "270")});
        }
    }

    @Override
    public void run(Player player, EditSession session, String[] args) {
        switch (kind) {
            case COPY -> copy(player, session);
            case PASTE -> paste(player, session, args);
            case ROTATE -> rotate(player, session, args);
            case FLIP -> flip(player, session, args);
            case UNDO, REDO -> replay(player, session, args);
        }
    }

    private void copy(Player player, EditSession session) {
        if (!requireSelection(player, session)) return;
        BlockBuffer copied = new BlockBuffer();
        var selection = session.getSelection();
        report(player, session, EditApi.copy(session, selection.getFirst(), selection.getSecond(),
                session.stance().at(), copied), count -> {
            keep(session, copied);
            player.sendMessage(Messages.chat("clipboard.copied", count));
        });
    }

    /** Makes the buffer the session's clipboard and frees the one it replaces. */
    static void keep(EditSession session, BlockBuffer copied) {
        BlockBuffer previous = session.clipboard;
        session.clipboard = copied;
        Main plugin = Main.get();
        var engine = plugin == null ? null : plugin.getStreamingClipboard();
        if (engine != null) engine.release(previous);
    }

    private void paste(Player player, EditSession session, String[] args) {
        String flags = args.length == 0 ? "" : args[0];
        if (!validPasteFlags(flags)) {
            player.sendMessage(Messages.chat("command.usage", syntax()));
            return;
        }
        if (session.clipboard == null || session.clipboard.isEmpty()) {
            player.sendMessage(Messages.chat("clipboard.empty"));
            return;
        }
        Position here = pastePosition(session, flags.contains("o"));
        SelectionBounds target = flags.contains("s") ? SelectionCommand.clipboard(session) : null;
        report(player, session, EditApi.paste(session, here, session.clipboard, flags.contains("a")), count -> {
            player.sendMessage(Messages.chat("clipboard.pasted", count));
            if (target == null) return;
            var selection = session.getSelection();
            int x = here.getFloorX(), y = here.getFloorY(), z = here.getFloorZ();
            selection.setFirst(new Position(target.minX() + x, target.minY() + y, target.minZ() + z, here.level));
            selection.setSecond(new Position(target.maxX() + x, target.maxY() + y, target.maxZ() + z, here.level));
            Previews.selection(player, selection);
        });
    }

    static boolean validPasteFlags(String flags) {
        return flags.isEmpty() || flags.matches("-[aso]{1,3}") && flags.substring(1).chars().distinct().count() == flags.length() - 1;
    }

    static Position pastePosition(EditSession session, boolean original) {
        Position here = session.stance().at();
        if (!original) return here;
        var origin = session.clipboard.origin();
        if (origin == null) throw new IllegalArgumentException(Messages.text("clipboard.no-origin"));
        return new Position(origin.x, origin.y, origin.z, here.level);
    }

    private void flip(Player player, EditSession session, String[] args) {
        int axis;
        if (args.length == 0) {
            var look = session.stance().look();
            axis = Math.abs(look.x) > Math.abs(look.z) ? 1 : 2;
        } else {
            axis = switch (args[0].toLowerCase(Locale.ROOT)) {
                case "x", "east", "west", "e", "w" -> 1;
                case "z", "north", "south", "n", "s" -> 2;
                default -> 0;
            };
        }
        if (axis == 0) {
            player.sendMessage(Messages.chat("clipboard.flip.usage"));
            return;
        }
        if (!requireSelection(player, session)) return;
        int shown = axis;
        report(player, session, Main.get().getWorldEdits().flip(session, session.getSelection(), axis),
                count -> player.sendMessage(Messages.chat("clipboard.flipped", count, Messages.text(shown == 1 ? "clipboard.flip.x" : "clipboard.flip.z"))));
    }

    private void rotate(Player player, EditSession session, String[] args) {
        int degrees;
        try { degrees = Integer.parseInt(args[1]); }
        catch (NumberFormatException e) { degrees = -1; }
        String axis = args[0].toLowerCase(Locale.ROOT);
        boolean upright = axis.equals("y");
        if (!upright && !axis.equals("x") && !axis.equals("z") || degrees < 0 || degrees > 360 || !upright && degrees % 90 != 0) {
            player.sendMessage(Messages.chat("clipboard.rotate.usage"));
            return;
        }
        if (!requireSelection(player, session)) return;
        Position center = session.stance().at();
        if (!upright) {
            int quarters = degrees / 90 % 4, shown = degrees % 360;
            if (quarters == 0) {
                player.sendMessage(Messages.chat("clipboard.rotated", 0, shown));
                return;
            }
            report(player, session, Main.get().getWorldEdits().tilt(session, center, session.getSelection(), axis.equals("x") ? 1 : 2, quarters),
                    count -> player.sendMessage(Messages.chat("clipboard.tilted", count, axis, shown)));
            return;
        }
        int turn = degrees % 360;
        report(player, session, Main.get().getWorldEdits().rotate(session, center, session.getSelection(), turn),
                count -> player.sendMessage(Messages.chat("clipboard.rotated", count, turn)));
    }

    private void replay(Player player, EditSession session, String[] args) {
        boolean redo = kind == Kind.REDO;
        int times = args.length == 0 ? 1 : Integer.parseInt(args[0]);
        if (times < 1) {
            player.sendMessage(Messages.chat("command.usage", syntax()));
            return;
        }
        if ((redo ? session.redoSteps : session.undoSteps).isEmpty()) {
            player.sendMessage(Messages.chat(redo ? "redo.empty" : "undo.empty"));
            return;
        }
        track(session, EditApi.replay(session, redo, times)).whenComplete((done, error) -> {
            if (error != null) player.sendMessage(Messages.chat("command.failed", "/" + getName(), Messages.reason(error)));
            else if (times == 1) player.sendMessage(Messages.chat(redo ? "redo.done" : "undo.done", done.blocks()));
            else player.sendMessage(Messages.chat(redo ? "redo.done-steps" : "undo.done-steps", done.steps(), done.blocks()));
        });
    }
}
