package dev.toka.worldedit.command;

import cn.nukkit.Player;
import cn.nukkit.command.data.CommandEnum;
import cn.nukkit.command.data.CommandParamType;
import cn.nukkit.command.data.CommandParameter;
import cn.nukkit.level.Position;
import dev.toka.worldedit.Main;
import dev.toka.worldedit.i18n.Messages;
import dev.toka.worldedit.schematic.SchematicService;
import dev.toka.worldedit.session.EditSession;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** //schem save|paste|delete|list */
public final class SchematicCommand extends EditCommand {
    private static final int PER_PAGE = 10;
    private final SchematicService schematics;
    private List<String> suggested;

    public SchematicCommand(SchematicService schematics) {
        super("/schem", Messages.text("schematic.description"));
        this.schematics = schematics;
        setAliases(new String[]{"/schematic"});
        suggest();
    }

    @Override
    public String syntax() { return "//schem save <name> [-f] | paste <name> | delete <name> | list [page]"; }

    @Override
    protected boolean queued(String[] args) {
        return args.length > 0 && (args[0].equalsIgnoreCase("save") || args[0].equalsIgnoreCase("paste"));
    }

    /**
     * Rebuilds the Tab suggestions when the saved files change. Names with capitals are left out
     * because the client cannot take them in a list; they can still be typed.
     */
    private boolean suggest() {
        List<String> names = schematics.names().stream().filter(name -> name.equals(name.toLowerCase(Locale.ROOT))).toList();
        if (names.equals(suggested)) return false;
        suggested = names;
        Map<String, CommandParameter[]> overloads = new HashMap<>();
        overloads.put("default", new CommandParameter[]{choice("action", false, "save", "paste", "delete", "list"),
                CommandParameter.newType("name", true, CommandParamType.STRING), choice("overwrite", true, "-f")});
        if (!names.isEmpty()) {
            overloads.put("saved", new CommandParameter[]{choice("action", false, "paste", "delete"),
                    CommandParameter.newEnum("name", new CommandEnum("tokaWeSchematics", names.toArray(String[]::new)))});
        }
        commandParameters = overloads;
        return true;
    }

    private void refresh() {
        if (!suggest()) return;
        Main plugin = Main.get();
        if (plugin != null) plugin.getServer().getOnlinePlayers().values().forEach(Player::sendCommandData);
    }

    @Override
    public void run(Player player, EditSession session, String[] args) {
        String action = args[0].toLowerCase(Locale.ROOT);
        if (action.equals("list") && args.length <= 2) {
            list(player, args.length == 2 ? Integer.parseInt(args[1]) : 1);
            return;
        }
        boolean force = action.equals("save") && args.length == 3 && args[2].equals("-f");
        boolean known = action.equals("save") || action.equals("paste") || action.equals("delete");
        if (!known || args.length != (force ? 3 : 2)) {
            player.sendMessage(Messages.chat("command.usage", syntax()));
            return;
        }
        String name = args[1];
        try {
            boolean exists = schematics.exists(name);
            if (action.equals("save")) {
                if (exists && !force) player.sendMessage(Messages.chat("schematic.exists", name));
                else if (requireSelection(player, session)) save(player, session, name);
            } else if (!exists) {
                player.sendMessage(Messages.chat("schematic.missing", name));
            } else if (action.equals("delete")) {
                schematics.delete(name);
                refresh();
                player.sendMessage(Messages.chat("schematic.deleted", name));
            } else {
                paste(player, session, name);
            }
        } catch (IOException e) {
            failed(player, name, e);
        }
    }

    private void save(Player player, EditSession session, String name) {
        player.sendMessage(Messages.chat("schematic.saving"));
        track(session, schematics.save(session, name)).whenComplete((ignored, error) -> {
            if (error != null) {
                failed(player, name, error);
                return;
            }
            refresh();
            player.sendMessage(Messages.chat("schematic.saved", name));
        });
    }

    private void paste(Player player, EditSession session, String name) {
        Position at = session.stance().at();
        Position here = new Position(at.getFloorX(), at.getFloorY(), at.getFloorZ(), at.level);
        player.sendMessage(Messages.chat("schematic.loading"));
        track(session, schematics.load(session, here, name)).whenComplete((placed, error) -> {
            if (error == null) player.sendMessage(Messages.chat("schematic.pasted", name, placed));
            else failed(player, name, error);
        });
    }

    private void list(Player player, int page) {
        refresh();
        List<String> names = schematics.names();
        if (names.isEmpty()) {
            player.sendMessage(Messages.chat("schematic.none"));
            return;
        }
        int pages = (names.size() + PER_PAGE - 1) / PER_PAGE;
        int shown = Math.min(Math.max(page, 1), pages);
        player.sendMessage(Messages.chat("schematic.list", shown, pages, names.size()));
        names.stream().skip((long) (shown - 1) * PER_PAGE).limit(PER_PAGE).forEach(player::sendMessage);
    }

    private void failed(Player player, String name, Throwable error) {
        Main plugin = Main.get();
        if (plugin != null) plugin.getLogger().warning("Schematic " + name + " failed", error);
        player.sendMessage(Messages.chat("command.failed", "//schem", Messages.reason(error)));
    }
}
