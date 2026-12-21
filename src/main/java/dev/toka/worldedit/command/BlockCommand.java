package dev.toka.worldedit.command;

import cn.nukkit.Player;
import cn.nukkit.block.BlockAir;
import cn.nukkit.command.data.CommandParameter;
import cn.nukkit.level.Position;
import dev.toka.worldedit.Main;
import dev.toka.worldedit.engine.BlockBuffer;
import dev.toka.worldedit.engine.BlockMask;
import dev.toka.worldedit.engine.BlockPattern;
import dev.toka.worldedit.engine.EditApi;
import dev.toka.worldedit.engine.ClientNames;
import dev.toka.worldedit.engine.WorldEdits;
import dev.toka.worldedit.i18n.Messages;
import dev.toka.worldedit.session.EditSession;
import java.util.Locale;
import java.util.function.IntConsumer;

/** Commands that paint one block type over a selection or a shape. */
public final class BlockCommand extends EditCommand {
    public enum Kind {
        SET(0), WALLS(0), FACES(0), CUT(0), REPLACE(0), CYL(100), HCYL(100), SPHERE(50), HSPHERE(50);

        /** Largest radius of a shape; zero for selection edits. */
        final int maxRadius;

        Kind(int maxRadius) { this.maxRadius = maxRadius; }

        CommandParameter[] parameters() {
            return switch (this) {
                case CUT -> new CommandParameter[0];
                case SET, WALLS, FACES -> new CommandParameter[]{text("block")};
                case REPLACE -> new CommandParameter[]{text("from"), text("to")};
                case CYL, HCYL -> new CommandParameter[]{text("block"), number("radius"),
                        CommandParameter.newType("height", true, cn.nukkit.command.data.CommandParamType.INT)};
                default -> new CommandParameter[]{text("block"), number("radius")};
            };
        }

        String key() { return name().toLowerCase(Locale.ROOT); }
    }

    private final Kind kind;

    public BlockCommand(Kind kind) {
        super("/" + kind.key(), Messages.text("edit." + kind.key() + ".description"), kind.parameters());
        this.kind = kind;
        if (kind == Kind.WALLS) setAliases(new String[]{"/wall"});
        if (kind == Kind.FACES) setAliases(new String[]{"/outline"});
        switch (kind) {
            case SET, WALLS, FACES -> commandParameters.put("names", new CommandParameter[]{blockName("block")});
            case REPLACE -> {
                commandParameters.put("names", new CommandParameter[]{blockName("from"), blockName("to")});
                commandParameters.put("from-name", new CommandParameter[]{blockName("from"), text("to")});
                commandParameters.put("to-name", new CommandParameter[]{text("from"), blockName("to")});
            }
            case SPHERE, HSPHERE ->
                    commandParameters.put("names", new CommandParameter[]{blockName("block"), number("radius")});
            case CYL, HCYL -> commandParameters.put("names", new CommandParameter[]{blockName("block"), number("radius"),
                    CommandParameter.newType("height", true, cn.nukkit.command.data.CommandParamType.INT)});
            case CUT -> { }
        }
    }

    @Override
    public void run(Player player, EditSession session, String[] args) {
        try {
            if (kind.maxRadius > 0) shape(player, session, args);
            else if (requireSelection(player, session)) region(player, session, args);
        } catch (IllegalArgumentException e) {
            player.sendMessage(Messages.chat("command.failed", "/" + getName(), Messages.reason(e)));
        }
    }

    private void region(Player player, EditSession session, String[] args) {
        WorldEdits edits = Main.get().getWorldEdits();
        Position first = session.getSelection().getFirst(), second = session.getSelection().getSecond();
        if (kind == Kind.CUT) {
            cut(player, session, edits, first, second);
        } else if (kind == Kind.REPLACE) {
            BlockMask from = BlockMask.parse(args[0]);
            BlockPattern to = BlockPattern.parse(args[1]);
            int[] skipped = new int[1];
            report(player, session, edits.replace(session, first, second, from, to, skipped), count -> {
                if (from.single() != null && to.single() != null) {
                    ClientNames.sendBlocks(player, from.single(), to.single(),
                            (before, after) -> Messages.chat("edit.replaced", count, before, after));
                } else {
                    player.sendMessage(Messages.chat("edit.done", count));
                }
                if (skipped[0] > 0) player.sendMessage(Messages.chat("edit.replaced-skipped", skipped[0]));
            });
        } else if (kind == Kind.SET) {
            BlockPattern pattern = BlockPattern.parse(args[0]);
            report(player, session, edits.set(session, first, second, pattern), count -> {
                if (pattern.single() == null) player.sendMessage(Messages.chat("edit.done", count));
                else ClientNames.sendBlock(player, pattern.single(), name -> Messages.chat("edit.set", count, name));
            });
        } else {
            BlockPattern pattern = BlockPattern.parse(args[0]);
            report(player, session, kind == Kind.FACES ? edits.faces(session, first, second, pattern)
                    : edits.walls(session, first, second, pattern), done(player));
        }
    }

    /** Copies the selection to the clipboard, then empties it. */
    private void cut(Player player, EditSession session, WorldEdits edits, Position first, Position second) {
        edits.requireWithinLimit(first, second);
        BlockBuffer copied = new BlockBuffer();
        report(player, session, EditApi.copy(session, first, second, session.stance().at(), copied).thenCompose(count -> {
            ClipboardCommand.keep(session, copied);
            return edits.set(session, first, second, new BlockAir());
        }), count -> player.sendMessage(Messages.chat("edit.cut", count)));
    }

    private void shape(Player player, EditSession session, String[] args) {
        BlockPattern pattern = BlockPattern.parse(args[0]);
        int radius;
        try { radius = Integer.parseInt(args[1]); }
        catch (NumberFormatException e) { radius = 0; }
        if (radius < 1 || radius > kind.maxRadius) {
            player.sendMessage(Messages.chat("edit.radius", kind.maxRadius));
            return;
        }
        boolean sphere = kind == Kind.SPHERE || kind == Kind.HSPHERE;
        boolean hollow = kind == Kind.HCYL || kind == Kind.HSPHERE;
        int height = args.length > 2 ? Integer.parseInt(args[2]) : 1;
        if (height == 0) {
            player.sendMessage(Messages.chat("command.usage", syntax()));
            return;
        }
        report(player, session, Main.get().getWorldEdits().geometry(session, session.stance().at(), radius, height, pattern, sphere, hollow),
                done(player));
    }

    private static IntConsumer done(Player player) {
        return count -> player.sendMessage(Messages.chat("edit.done", count));
    }
}
