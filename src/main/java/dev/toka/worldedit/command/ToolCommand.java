package dev.toka.worldedit.command;

import cn.nukkit.Player;
import dev.toka.worldedit.session.EditSession;
import dev.toka.worldedit.i18n.Messages;
import dev.toka.worldedit.engine.ToolBindings;

public final class ToolCommand extends EditCommand {
    public ToolCommand() {
        super("tool",Messages.text("tool.description"));
        setAliases(new String[]{"/tool"});
    }
    @Override public void run(Player player, EditSession data, String[] args) {
        if(args.length != 1 || !(args[0].equalsIgnoreCase("info") || args[0].equalsIgnoreCase("none"))) {
            player.sendMessage(Messages.text("command.usage",syntax())); return;
        }
        var item=player.getInventory().getItemInHand();
        if(item == null || item.getId()==0) { player.sendMessage(Messages.text("tool.hold-item")); return; }
        boolean info=args[0].equalsIgnoreCase("info");
        data.getTools().bind(item,info ? ToolBindings.Mode.INFO : ToolBindings.Mode.NONE);
        dev.toka.worldedit.engine.ClientNames.sendItem(player, item,
                name -> Messages.text(info ? "tool.info.bound" : "tool.none", name));
    }
}
