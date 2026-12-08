package dev.toka.worldedit.command;

import dev.toka.worldedit.Main;
import cn.nukkit.level.Position;
import cn.nukkit.Player;
import cn.nukkit.item.Item;
import dev.toka.worldedit.WandListener;
import dev.toka.worldedit.i18n.Messages;
import dev.toka.worldedit.preview.Previews;
import dev.toka.worldedit.session.EditSession;
import java.util.Locale;

/** Picking and clearing the selection by command. */
public final class SelectCommand extends EditCommand {
    public enum Action {
        POS1("/pos1", "/1"), POS2("/pos2", "/2"), DESEL("/desel", "/;", "/sel", "/deselect"), WAND("/wand"), HPOS1("/hpos1"), HPOS2("/hpos2");

        final String name;
        final String[] aliases;

        Action(String name, String... aliases) { this.name = name; this.aliases = aliases; }
    }

    private final Action action;

    public SelectCommand(Action action) {
        super(action.name, Messages.text("select." + action.name().toLowerCase(Locale.ROOT) + ".description"));
        this.action = action;
        setAliases(action.aliases);
    }

    @Override
    public void run(Player player, EditSession session, String[] args) {
        var selection = session.getSelection();
        switch (action) {
            case POS1, POS2 -> {
                if (action == Action.POS1) selection.setFirst(player.getPosition().clone());
                else selection.setSecond(player.getPosition().clone());
                Previews.selection(player, selection);
                player.sendMessage(Messages.chat(action == Action.POS1 ? "select.first" : "select.second",
                        player.getFloorX(), player.getFloorY(), player.getFloorZ()));
            }
            case HPOS1, HPOS2 -> {
                var plugin = Main.get();
                int reach = plugin == null ? 120 : plugin.getConfig().getInt("selection.target-distance", 120);
                var target = player.getTargetBlock(reach);
                if (target == null || target.getId() == 0) {
                    player.sendMessage(Messages.chat("select.no-target"));
                    return;
                }
                var corner = new Position(target.getFloorX(), target.getFloorY(), target.getFloorZ(), player.getLevel());
                if (action == Action.HPOS1) selection.setFirst(corner);
                else selection.setSecond(corner);
                Previews.selection(player, selection);
                player.sendMessage(Messages.chat(action == Action.HPOS1 ? "select.first" : "select.second",
                        corner.getFloorX(), corner.getFloorY(), corner.getFloorZ()));
            }
            case DESEL -> {
                selection.clear();
                Previews.selection(player, selection);
                player.sendMessage(Messages.chat("select.cleared"));
            }
            case WAND -> {
                Item axe = Item.get(271);
                axe.setCustomName(WandListener.WAND_NAME);
                session.getTools().restoreWand(axe);
                var inventory = player.getInventory();
                if (inventory.getItemInHand().getId() == Item.AIR) {
                    inventory.setItemInHand(axe);
                    inventory.sendHeldItem(player);
                } else if (inventory.canAddItem(axe)) {
                    inventory.addItem(axe);
                    player.sendMessage(Messages.chat("select.wand-stored"));
                } else {
                    player.sendMessage(Messages.chat("select.wand-full"));
                    return;
                }
                player.sendMessage(Messages.chat("select.wand-given"));
            }
        }
    }
}
