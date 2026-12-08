package dev.toka.worldedit.command;

import cn.nukkit.Player;
import cn.nukkit.command.data.CommandParameter;
import cn.nukkit.level.Position;
import dev.toka.worldedit.Main;
import dev.toka.worldedit.i18n.Messages;
import dev.toka.worldedit.preview.Previews;
import dev.toka.worldedit.session.EditSession;

/** //move count [direction] [-a] [-s]: -a leaves the air behind, -s takes the selection along. */
public final class MoveCommand extends EditCommand {
    private static final String[] DIRECTIONS = {"north", "south", "east", "west", "up", "down"};

    public MoveCommand() {
        super("/move", Messages.text("move.description"), number("count"),
                choice("direction", true, DIRECTIONS), choice("flags", true, "-a", "-s", "-as"));
        commandParameters.put("flags", new CommandParameter[]{number("count"), choice("flags", false, "-a", "-s", "-as")});
    }

    record Arguments(int count, String direction, boolean skipAir, boolean selectMoved) { }

    static Arguments parse(String[] args) {
        int count = Integer.parseInt(args[0]);
        if (count < 1) throw new IllegalArgumentException(Messages.text("error.amount"));
        String direction = null, flags = "";
        for (int index = 1; index < args.length; index++) {
            if (args[index].matches("-a|-s|-as|-sa")) flags += args[index];
            else if (direction == null) direction = args[index];
            else throw new IllegalArgumentException(Messages.text("error.arguments"));
        }
        return new Arguments(count, direction, flags.contains("a"), flags.contains("s"));
    }

    @Override
    public void run(Player player, EditSession session, String[] args) {
        if (!requireSelection(player, session)) return;
        Arguments wanted = parse(args);
        int[] step = SelectionCommand.direction(wanted.direction(), session.stance().look());
        int dx = Math.multiplyExact(step[0], wanted.count()), dy = Math.multiplyExact(step[1], wanted.count()),
                dz = Math.multiplyExact(step[2], wanted.count());
        Position first = detached(session.getSelection().getFirst()), second = detached(session.getSelection().getSecond());
        report(player, session, Main.get().getWorldEdits().move(session, first, second, dx, dy, dz, wanted.skipAir()), count -> {
            player.sendMessage(Messages.chat("move.done", wanted.count()));
            if (!wanted.selectMoved()) return;
            var selection = session.getSelection();
            selection.setFirst(new Position(first.x + dx, first.y + dy, first.z + dz, first.level));
            selection.setSecond(new Position(second.x + dx, second.y + dy, second.z + dz, second.level));
            Previews.selection(player, selection);
        });
    }
}
