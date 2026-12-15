package dev.toka.worldedit.command;

import cn.nukkit.command.data.CommandEnum;
import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.command.data.CommandParamType;
import cn.nukkit.command.data.CommandParameter;
import cn.nukkit.level.Level;
import cn.nukkit.level.Position;
import dev.toka.worldedit.Main;
import dev.toka.worldedit.i18n.Messages;
import dev.toka.worldedit.session.EditSession;
import dev.toka.worldedit.session.Selection;
import java.util.Arrays;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.IntConsumer;

/** Permission and argument checks, queueing behind running work, and result reporting. */
public abstract class EditCommand extends Command {
    /** Commands that wait in the queue while the player's earlier work is running. */
    private static final Set<String> QUEUED = Set.of("/copy", "/paste", "/undo", "/redo", "/cut", "/set", "/replace", "/walls",
            "/rotate", "/cyl", "/hcyl", "/sphere", "/hsphere", "/smooth", "/stack", "green", "/naturalize", "/schem",
            "/faces", "/move", "/count", "/distr", "/waterlog", "/drain", "/hollow", "/overlay", "/flip");

    protected EditCommand(String name, String description, CommandParameter... parameters) {
        super(name, description);
        setPermission("we.command");
        commandParameters.clear();
        commandParameters.put("default", parameters);
    }

    protected static CommandParameter text(String name) { return CommandParameter.newType(name, CommandParamType.STRING); }
    protected static CommandParameter number(String name) { return CommandParameter.newType(name, CommandParamType.INT); }

    /** A fixed list of words. The name carries the values, so no other plugin's list can replace it on the client. */
    protected static CommandParameter choice(String shown, boolean optional, String... values) {
        return CommandParameter.newEnum(shown, optional, new CommandEnum("tokaWe_" + shown + "_" + String.join("_", values), values));
    }

    /** Block names as Tab suggestions; typed ids such as stone:1 go through the plain text overload. */
    protected static CommandParameter blockName(String shown) { return CommandParameter.newEnum(shown, CommandEnum.ENUM_BLOCK); }

    public abstract void run(Player player, EditSession session, String[] args);

    public boolean longRunning() { return QUEUED.contains(getName()); }

    /** Whether this particular call is editing work that waits its turn. */
    protected boolean queued(String[] args) { return longRunning(); }

    @Override
    public boolean execute(CommandSender sender, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Messages.text("command.in-game-only"));
            return false;
        }
        if (!player.hasPermission("we.command")) {
            player.sendMessage(Messages.chat("command.no-permission"));
            return false;
        }
        if (!accepts(args.length)) {
            sender.sendMessage(Messages.chat("command.usage", syntax()));
            return false;
        }
        try {
            EditSession session = Main.get().session(player);
            if (!queued(args)) run(player, session, args);
            else if (mustWait(session)) queue(player, session, args);
            else start(player, session, args);
        } catch (RuntimeException e) {
            player.sendMessage(Messages.chat("command.failed", "/" + getName(), Messages.reason(e)));
        }
        return true;
    }

    private boolean accepts(int given) {
        CommandParameter[] parameters = commandParameters.get("default");
        long required = Arrays.stream(parameters).filter(parameter -> !parameter.optional).count();
        if (given < required) return false;
        CommandParameter last = parameters.length == 0 ? null : parameters[parameters.length - 1];
        boolean freeTail = last != null && last.type == CommandParamType.RAWTEXT && last.enumData == null;
        return freeTail || given <= parameters.length;
    }

    private static boolean mustWait(EditSession session) {
        var tracker = Main.get().getWorkTracker();
        return tracker != null && (tracker.busy(session) || tracker.full() || tracker.hasQueued(session));
    }

    private void start(Player player, EditSession session, String[] args) {
        session.getWorkProgress().resetCancellation();
        session.getWorkProgress().report("work.phase.running", 0, 0);
        run(player, session, args);
    }

    /** Remembers the selection and world as they are now, and runs with them later. */
    private void queue(Player player, EditSession session, String[] args) {
        Selection selection = session.getSelection();
        Position first = detached(selection.getFirst()), second = detached(selection.getSecond());
        Level world = player.getLevel();
        String[] saved = args.clone();
        EditSession.Stance stance = session.stance();
        String label = "/" + getName() + (args.length == 0 ? "" : " " + String.join(" ", args));
        long id = Main.get().getWorkTracker().enqueue(session, label,
                () -> player.isOnline() && player.hasPermission("we.command") && player.getLevel() == world && loaded(world)
                        && (first == null || loaded(first.level)) && (second == null || loaded(second.level)),
                () -> session.withStance(stance, () -> withSelection(selection, first, second, () -> start(player, session, saved))));
        player.sendMessage(Messages.chat("work.queued-command", id, label));
    }

    static void withSelection(Selection selection, Position first, Position second, Runnable action) {
        Position oldFirst = selection.getFirst(), oldSecond = selection.getSecond();
        selection.setFirst(first);
        selection.setSecond(second);
        try { action.run(); }
        finally { selection.setFirst(oldFirst); selection.setSecond(oldSecond); }
    }

    static Position detached(Position point) {
        return point == null ? null : new Position(point.x, point.y, point.z, point.level);
    }

    private static boolean loaded(Level level) {
        return level != null && Main.get().getServer().getLevel(level.getId()) == level;
    }

    /** Tells the player and returns false when a corner is missing. */
    protected static boolean requireSelection(Player player, EditSession session) {
        if (!session.hasSelection()) {
            player.sendMessage(Messages.chat("selection.required"));
            return false;
        }
        Selection selection = session.getSelection();
        Level world = player.getLevel();
        if (selection.getFirst().level == world && selection.getSecond().level == world) return true;
        player.sendMessage(Messages.chat("selection.other-world"));
        return false;
    }

    public String syntax() {
        StringBuilder usage = new StringBuilder("/").append(getName());
        for (CommandParameter parameter : commandParameters.get("default")) {
            String shown = parameter.enumData == null ? parameter.name : String.join("|", parameter.enumData.getValues());
            usage.append(parameter.optional ? " [" : " <").append(shown).append(parameter.optional ? ']' : '>');
        }
        return usage.toString();
    }

    protected <T> CompletableFuture<T> track(EditSession session, CompletableFuture<T> work) {
        Main plugin = Main.get();
        return plugin == null || plugin.getWorkTracker() == null ? work : plugin.getWorkTracker().watch(session, "/" + getName(), work);
    }

    /** Tracks a block-counting edit and reports its outcome once. */
    protected void report(Player player, EditSession session, CompletableFuture<Integer> work, IntConsumer done) {
        track(session, work).whenComplete((count, error) -> {
            if (error == null) done.accept(count);
            else player.sendMessage(Messages.chat("command.failed", "/" + getName(), Messages.reason(error)));
        });
    }
}
