package dev.toka.worldedit.command;

import dev.toka.worldedit.i18n.Messages;

import cn.nukkit.Player;
import cn.nukkit.math.Vector3;
import dev.toka.worldedit.session.EditSession;
import dev.toka.worldedit.Main;
import dev.toka.worldedit.engine.StackOperation;
import java.util.Locale;
import java.util.Set;
import java.util.HashSet;

public class StackCommand extends EditCommand {
    private final Set<String> busy = new HashSet<>();
    public StackCommand() {
        super("/stack", Messages.text("stack.description"));
        this.commandParameters.clear();
        this.commandParameters.put("default", new cn.nukkit.command.data.CommandParameter[]{
            cn.nukkit.command.data.CommandParameter.newType("count", cn.nukkit.command.data.CommandParamType.INT),
            choice("direction", true, "north", "south", "east", "west", "up", "down"),
            choice("ignoreAir", true, "-a")
        });
        this.commandParameters.put("ignore-air", new cn.nukkit.command.data.CommandParameter[]{
            cn.nukkit.command.data.CommandParameter.newType("count", cn.nukkit.command.data.CommandParamType.INT),
            choice("ignoreAir", false, "-a")
        });
    }

    public static int[] direction(String name, Vector3 look) { return SelectionCommand.direction(name, look); }

    public record Arguments(int count, String direction, boolean skipAir) { }
    public static Arguments parse(String[] args) {
        if(args.length < 1 || args.length > 3) throw new IllegalArgumentException(Messages.text("command.usage", "//stack <count> [direction] [-a]"));
        boolean skipAir = args[args.length-1].equals("-a");
        int positional = args.length - (skipAir ? 1 : 0);
        if(positional < 1 || positional > 2) throw new IllegalArgumentException(Messages.text("command.usage", "//stack <count> [direction] [-a]"));
        String direction = positional == 2 ? args[1] : null;
        direction(direction,new Vector3()); // Reject unknown flags/directions before starting work.
        return new Arguments(Integer.parseInt(args[0]),direction,skipAir);
    }

    @Override public void run(Player p, EditSession data, String[] args) {
        if (args.length < 1 || args.length > 3) {
            p.sendMessage(Messages.chat("stack.usage"));
            return;
        }
        if (!data.hasSelection()) {
            p.sendMessage(Messages.chat("selection.required"));
            return;
        }
        String key = p.getName().toLowerCase(Locale.ROOT);
        if (busy.contains(key)) { p.sendMessage(Messages.chat("stack.busy")); return; }
        try {
            Arguments parsed = parse(args);
            int count = parsed.count();
            int[] direction = direction(parsed.direction(), p.getDirectionVector());
            Main plugin = Main.get();
            StackOperation operation = new StackOperation(data, data.getSelection().getFirst(),
                data.getSelection().getSecond(), count, direction[0], direction[1], direction[2],
                plugin.getConfig().getInt("stack.max-blocks", 100000),
                plugin.getConfig().getInt("stack.blocks-per-tick", 65536), parsed.skipAir(),
                plugin.getWorldTasks()::schedule);
            busy.add(key);
            track(data, operation.start()).whenComplete((changed, error) -> {
                busy.remove(key);
                if (error == null) p.sendMessage(Messages.chat("stack.done", changed));
                else p.sendMessage(Messages.chat("stack.failed", Messages.reason(error)));
            });
        } catch (RuntimeException e) { p.sendMessage(Messages.chat("stack.cannot", Messages.reason(e))); }
    }
}

