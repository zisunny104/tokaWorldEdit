package dev.toka.worldedit.command;

import cn.nukkit.Player;
import cn.nukkit.command.data.CommandEnum;
import cn.nukkit.command.data.CommandParamType;
import cn.nukkit.command.data.CommandParameter;
import dev.toka.worldedit.i18n.Messages;
import dev.toka.worldedit.session.EditSession;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Pages generated from the registered commands the player may use, and the details of one command. */
public final class HelpCommand extends EditCommand {
    private static final int PER_PAGE = 8;
    private List<EditCommand> listed = List.of();

    public HelpCommand() {
        super("/help", Messages.text("help.description"), CommandParameter.newType("page", true, CommandParamType.INT));
    }

    void list(List<EditCommand> commands) {
        listed = List.copyOf(commands);
        String[] names = listed.stream().map(command -> bare(command.getName())).distinct().sorted().toArray(String[]::new);
        commandParameters.put("command", new CommandParameter[]{
                CommandParameter.newEnum("command", new CommandEnum("tokaWeHelp", names))});
    }

    @Override
    public String syntax() { return "//help [page|command]"; }

    private static String bare(String label) { return label.replaceFirst("^/+", "").toLowerCase(Locale.ROOT); }

    @Override
    public void run(Player player, EditSession session, String[] args) {
        List<EditCommand> usable = listed.stream().filter(command -> command.testPermissionSilent(player)).toList();
        int pages = Math.max(1, (usable.size() + PER_PAGE - 1) / PER_PAGE);
        int page = 1;
        if (args.length > 0) {
            if (!args[0].matches("-?[0-9]{1,6}")) {
                describe(player, usable, bare(args[0]));
                return;
            }
            page = Integer.parseInt(args[0]);
        }
        if (page < 1 || page > pages) {
            player.sendMessage(Messages.chat("help.pages", pages));
            return;
        }
        player.sendMessage(Messages.chat("help.header", page, pages));
        usable.stream().skip((long) (page - 1) * PER_PAGE).limit(PER_PAGE)
                .forEach(command -> player.sendMessage(command.syntax() + " — " + command.getDescription()));
    }

    private void describe(Player player, List<EditCommand> usable, String wanted) {
        var found = usable.stream().filter(command -> Stream.concat(Stream.of(command.getName()), Arrays.stream(command.getAliases()))
                .anyMatch(label -> bare(label).equals(wanted))).findFirst();
        if (found.isEmpty()) {
            player.sendMessage(Messages.chat("help.unknown", wanted));
            return;
        }
        EditCommand command = found.get();
        player.sendMessage(Messages.chat("help.command", command.syntax(), command.getDescription()));
        if (command.getAliases().length > 0) {
            player.sendMessage(Messages.text("help.aliases",
                    Arrays.stream(command.getAliases()).map(alias -> "/" + alias).collect(Collectors.joining(" "))));
        }
    }
}
