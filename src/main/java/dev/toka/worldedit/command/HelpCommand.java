package dev.toka.worldedit.command;

import cn.nukkit.Player;
import cn.nukkit.command.data.CommandParamType;
import cn.nukkit.command.data.CommandParameter;
import dev.toka.worldedit.i18n.Messages;
import dev.toka.worldedit.session.EditSession;
import java.util.List;

/** Pages generated from the registered commands the player may use. */
public final class HelpCommand extends EditCommand {
    private static final int PER_PAGE = 8;
    private List<EditCommand> listed = List.of();

    public HelpCommand() {
        super("/help", Messages.text("help.description"), CommandParameter.newType("page", true, CommandParamType.INT));
    }

    void list(List<EditCommand> commands) { listed = List.copyOf(commands); }

    @Override
    public void run(Player player, EditSession session, String[] args) {
        List<EditCommand> usable = listed.stream().filter(command -> command.testPermissionSilent(player)).toList();
        int pages = Math.max(1, (usable.size() + PER_PAGE - 1) / PER_PAGE);
        int page;
        try { page = args.length == 0 ? 1 : Integer.parseInt(args[0]); }
        catch (NumberFormatException e) { page = 0; }
        if (page < 1 || page > pages) {
            player.sendMessage(Messages.chat("help.pages", pages));
            return;
        }
        player.sendMessage(Messages.chat("help.header", page, pages));
        usable.stream().skip((long) (page - 1) * PER_PAGE).limit(PER_PAGE)
                .forEach(command -> player.sendMessage(command.syntax() + " — " + command.getDescription()));
    }
}
