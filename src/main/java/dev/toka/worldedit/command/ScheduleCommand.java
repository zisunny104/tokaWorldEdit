package dev.toka.worldedit.command;

import cn.nukkit.Player;
import cn.nukkit.command.data.CommandParameter;
import cn.nukkit.command.data.CommandParamType;
import cn.nukkit.level.Position;
import dev.toka.worldedit.session.EditSession;
import dev.toka.worldedit.Main;
import dev.toka.worldedit.i18n.Messages;
import java.util.Arrays;

/** Session-only delayed selection edits retain the submitted selection. */
public final class ScheduleCommand extends EditCommand {
    public ScheduleCommand() {
        super("/schedule", Messages.text("work.description.schedule"),
                CommandParameter.newType("seconds", CommandParamType.INT),
                CommandParameter.newEnum("command", new cn.nukkit.command.data.CommandEnum("tokaWorldEditScheduled",
                        new String[]{"set", "walls", "replace", "cut", "smooth", "naturalize"})),
                CommandParameter.newType("arguments", true, CommandParamType.RAWTEXT));
        var seconds = CommandParameter.newType("seconds", CommandParamType.INT);
        commandParameters.put("block", new CommandParameter[]{seconds, choice("command", false, "set", "walls"), blockName("block")});
        commandParameters.put("replace", new CommandParameter[]{seconds, choice("command", false, "replace"),
                blockName("from"), blockName("to")});
        commandParameters.put("smooth", new CommandParameter[]{seconds, choice("command", false, "smooth"),
                CommandParameter.newType("iterations", true, CommandParamType.INT)});
        commandParameters.put("plain", new CommandParameter[]{seconds, choice("command", false, "cut", "naturalize")});
    }

    @Override public void run(Player player, EditSession owner, String[] args) {
        var plugin = Main.get();
        String name = args[1].replaceFirst("^/+", "").toLowerCase(java.util.Locale.ROOT);
        var command = plugin.getServer().getCommandMap().getCommand("/" + name);
        if (!(command instanceof EditCommand edit) || !java.util.Set.of(
                "set", "walls", "replace", "cut", "smooth", "naturalize").contains(name)) {
            player.sendMessage(Messages.chat("work.schedule-command"));
            return;
        }
        String[] arguments = Arrays.copyOfRange(args, 2, args.length);
        Position first = detached(owner.getSelection().getFirst());
        Position second = detached(owner.getSelection().getSecond());
        if (first == null || second == null || first.level != second.level) {
            player.sendMessage(Messages.chat("selection.required"));
            return;
        }
        Position origin = detached(player);
        String label = "//" + name + (arguments.length == 0 ? "" : " " + String.join(" ", arguments));
        long id = plugin.getWorkTracker().delay(owner, label, Integer.parseInt(args[0]),
                () -> owner.getPlayer().isOnline() && owner.getPlayer().hasPermission("we.command")
                        && plugin.getServer().getLevel(origin.level.getId()) == origin.level
                        && plugin.getServer().getLevel(first.level.getId()) == first.level
                        && owner.getPlayer().getLevel() == origin.level,
                () -> withSelection(owner.getSelection(), first, second,
                        () -> edit.execute(owner.getPlayer(), edit.getName(), arguments)));
        player.sendMessage(Messages.chat("work.scheduled", id, args[0], label));
    }
}
