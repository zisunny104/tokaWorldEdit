package dev.toka.worldedit.command;

import cn.nukkit.command.data.CommandParameter;
import cn.nukkit.Player;
import dev.toka.worldedit.session.EditSession;
import dev.toka.worldedit.i18n.Messages;
import dev.toka.worldedit.engine.ToolBindings;

public final class ToolCommand extends EditCommand {
    public ToolCommand() {
        super("tool",Messages.text("tool.description"));
        setAliases(new String[]{"/tool"});
        commandParameters.put("default", new CommandParameter[]{choice("mode", false, "info", "none")});
    }
    @Override public void run(Player player, EditSession data, String[] args) {
        if(args.length != 1 || !(args[0].equalsIgnoreCase("info") || args[0].equalsIgnoreCase("none"))) {
            player.sendMessage(Messages.chat("command.usage",syntax())); return;
        }
        var item=player.getInventory().getItemInHand();
        if(item == null || item.getId()==0) { player.sendMessage(Messages.chat("tool.hold-item")); return; }
        boolean info=args[0].equalsIgnoreCase("info");
        data.getTools().bind(item,info ? ToolBindings.Mode.INFO : ToolBindings.Mode.NONE);
        dev.toka.worldedit.engine.ClientNames.sendItem(player, item,
                name -> Messages.chat(info ? "tool.info.bound" : "tool.none", name));
    }
}
