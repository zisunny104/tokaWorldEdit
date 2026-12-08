package dev.toka.worldedit.command;

import cn.nukkit.Player;
import cn.nukkit.block.Block;
import cn.nukkit.block.BlockAir;
import cn.nukkit.command.data.CommandParameter;
import cn.nukkit.level.Position;
import dev.toka.worldedit.Main;
import dev.toka.worldedit.engine.BlockParser;
import dev.toka.worldedit.engine.ClientNames;
import dev.toka.worldedit.engine.WorldEdits;
import dev.toka.worldedit.i18n.Messages;
import dev.toka.worldedit.session.EditSession;
import java.util.Locale;
import java.util.function.IntConsumer;

/** Commands that paint one block type over a selection or a shape. */
public final class BlockCommand extends EditCommand {
    public enum Kind {
        SET(0), WALLS(0), CUT(0), REPLACE(0), CYL(100), HCYL(100), SPHERE(50), HSPHERE(50);

        /** Largest radius of a shape; zero for selection edits. */
        final int maxRadius;

        Kind(int maxRadius) { this.maxRadius = maxRadius; }

        CommandParameter[] parameters() {
            return switch (this) {
                case CUT -> new CommandParameter[0];
                case SET, WALLS -> new CommandParameter[]{text("block")};
                case REPLACE -> new CommandParameter[]{text("from"), text("to")};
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
        switch (kind) {
            case SET, WALLS -> commandParameters.put("names", new CommandParameter[]{blockName("block")});
            case REPLACE -> {
                commandParameters.put("names", new CommandParameter[]{blockName("from"), blockName("to")});
                commandParameters.put("from-name", new CommandParameter[]{blockName("from"), text("to")});
                commandParameters.put("to-name", new CommandParameter[]{text("from"), blockName("to")});
            }
            case CYL, HCYL, SPHERE, HSPHERE ->
                    commandParameters.put("names", new CommandParameter[]{blockName("block"), number("radius")});
            case CUT -> { }
        }
    }

    @Override
    public void run(Player player, EditSession session, String[] args) {
        if (kind.maxRadius > 0) shape(player, session, args);
        else if (requireSelection(player, session)) region(player, session, args);
    }

    private void region(Player player, EditSession session, String[] args) {
        WorldEdits edits = Main.get().getWorldEdits();
        Position first = session.getSelection().getFirst(), second = session.getSelection().getSecond();
        if (kind == Kind.CUT) {
            report(player, session, edits.set(session, first, second, new BlockAir()), done(player));
            return;
        }
        Block block = BlockParser.parse(args[0], player);
        if (block == null) return;
        if (kind == Kind.REPLACE) {
            Block target = BlockParser.parse(args[1], player);
            if (target == null) return;
            report(player, session, edits.replace(session, first, second, block, target),
                    count -> ClientNames.sendBlocks(player, block, target,
                            (from, to) -> Messages.chat("edit.replaced", count, from, to)));
        } else if (kind == Kind.SET) {
            report(player, session, edits.set(session, first, second, block),
                    count -> ClientNames.sendBlock(player, block, name -> Messages.chat("edit.set", count, name)));
        } else {
            report(player, session, edits.walls(session, first, second, block), done(player));
        }
    }

    private void shape(Player player, EditSession session, String[] args) {
        Block block = BlockParser.parse(args[0], player);
        if (block == null) return;
        int radius;
        try { radius = Integer.parseInt(args[1]); }
        catch (NumberFormatException e) { radius = 0; }
        if (radius < 1 || radius > kind.maxRadius) {
            player.sendMessage(Messages.chat("edit.radius", kind.maxRadius));
            return;
        }
        boolean sphere = kind == Kind.SPHERE || kind == Kind.HSPHERE;
        boolean hollow = kind == Kind.HCYL || kind == Kind.HSPHERE;
        report(player, session, Main.get().getWorldEdits().geometry(session, session.stance().at(), radius, block, sphere, hollow),
                done(player));
    }

    private static IntConsumer done(Player player) {
        return count -> player.sendMessage(Messages.chat("edit.done", count));
    }
}
