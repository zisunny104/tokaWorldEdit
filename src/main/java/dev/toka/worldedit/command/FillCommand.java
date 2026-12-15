package dev.toka.worldedit.command;

import cn.nukkit.Player;
import cn.nukkit.block.BlockAir;
import cn.nukkit.command.data.CommandEnum;
import cn.nukkit.command.data.CommandParamType;
import cn.nukkit.command.data.CommandParameter;
import cn.nukkit.level.Position;
import dev.toka.worldedit.Main;
import dev.toka.worldedit.engine.BlockPattern;
import dev.toka.worldedit.i18n.Messages;
import dev.toka.worldedit.session.EditSession;
import java.util.Locale;

/** //hollow and //overlay: edits that depend on the shape of what is already there. */
public final class FillCommand extends EditCommand {
    public enum Kind {
        HOLLOW, OVERLAY;

        String key() { return name().toLowerCase(Locale.ROOT); }
    }

    private final Kind kind;

    public FillCommand(Kind kind) {
        super("/" + kind.key(), Messages.text("edit." + kind.key() + ".description"), parameters(kind));
        this.kind = kind;
        if (kind == Kind.HOLLOW) {
            commandParameters.put("names", new CommandParameter[]{optionalBlock("block")});
            commandParameters.put("thickness-names", new CommandParameter[]{CommandParameter.newType("thickness", CommandParamType.INT), optionalBlock("block")});
        } else {
            commandParameters.put("names", new CommandParameter[]{blockName("block")});
        }
    }

    private static CommandParameter[] parameters(Kind kind) {
        return kind == Kind.HOLLOW
                ? new CommandParameter[]{CommandParameter.newType("thickness", true, CommandParamType.INT),
                        CommandParameter.newType("block", true, CommandParamType.STRING)}
                : new CommandParameter[]{text("block")};
    }

    private static CommandParameter optionalBlock(String shown) { return CommandParameter.newEnum(shown, true, CommandEnum.ENUM_BLOCK); }

    @Override
    public void run(Player player, EditSession session, String[] args) {
        if (!requireSelection(player, session)) return;
        try {
            var edits = Main.get().getWorldEdits();
            Position first = session.getSelection().getFirst(), second = session.getSelection().getSecond();
            if (kind == Kind.OVERLAY) {
                report(player, session, edits.overlay(session, first, second, BlockPattern.parse(args[0])), done(player));
                return;
            }
            int thickness = 1, next = 0;
            if (args.length > 0 && args[0].matches("[0-9]{1,9}")) { thickness = Integer.parseInt(args[0]); next = 1; }
            BlockPattern pattern = args.length > next ? BlockPattern.parse(args[next]) : BlockPattern.of(new BlockAir());
            report(player, session, edits.hollow(session, first, second, thickness, pattern), done(player));
        } catch (IllegalArgumentException e) {
            player.sendMessage(Messages.chat("command.failed", "/" + getName(), Messages.reason(e)));
        }
    }

    private static java.util.function.IntConsumer done(Player player) {
        return count -> player.sendMessage(Messages.chat("edit.done", count));
    }
}
