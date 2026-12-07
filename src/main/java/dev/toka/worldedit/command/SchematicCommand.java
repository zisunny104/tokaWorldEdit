package dev.toka.worldedit.command;

import cn.nukkit.Player;
import cn.nukkit.command.data.CommandParameter;
import cn.nukkit.level.Position;
import dev.toka.worldedit.Main;
import dev.toka.worldedit.i18n.Messages;
import dev.toka.worldedit.schematic.SchematicService;
import dev.toka.worldedit.session.EditSession;
import java.util.Locale;

/** //schem save|paste name */
public final class SchematicCommand extends EditCommand {
    private final SchematicService schematics;

    public SchematicCommand(SchematicService schematics) {
        super("/schem", Messages.text("schematic.description"),
                CommandParameter.newEnum("action", new String[]{"save", "paste"}), text("name"));
        this.schematics = schematics;
        setAliases(new String[]{"/schematic"});
    }

    @Override
    public void run(Player player, EditSession session, String[] args) {
        String name = args[1];
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "save" -> {
                if (!requireSelection(player, session)) return;
                player.sendMessage(Messages.text("schematic.saving"));
                track(session, schematics.save(session, name)).whenComplete((ignored, error) -> {
                    if (error == null) player.sendMessage(Messages.text("schematic.saved", name));
                    else failed(player, name, error);
                });
            }
            case "paste" -> {
                Position here = new Position(player.getFloorX(), player.getFloorY(), player.getFloorZ(), player.getLevel());
                player.sendMessage(Messages.text("schematic.loading"));
                track(session, schematics.load(session, here, name)).whenComplete((placed, error) -> {
                    if (error == null) player.sendMessage(Messages.text("schematic.pasted", name, placed));
                    else failed(player, name, error);
                });
            }
            default -> player.sendMessage(Messages.text("command.usage", syntax()));
        }
    }

    private void failed(Player player, String name, Throwable error) {
        Main plugin = Main.get();
        if (plugin != null) plugin.getLogger().warning("Schematic " + name + " failed", error);
        player.sendMessage(Messages.text("command.failed", "//schem", error.getMessage()));
    }
}
