package dev.toka.worldedit.command;

import cn.nukkit.Player;
import cn.nukkit.command.data.CommandParameter;
import dev.toka.worldedit.Main;
import dev.toka.worldedit.engine.BlockCount;
import dev.toka.worldedit.engine.BlockMask;
import dev.toka.worldedit.engine.ClientNames;
import dev.toka.worldedit.engine.TickBudget;
import dev.toka.worldedit.i18n.Messages;
import dev.toka.worldedit.session.EditSession;
import java.util.List;
import java.util.Locale;

/** //count and //distr: what the selection holds. */
public final class QueryCommand extends EditCommand {
    public enum Kind { COUNT, DISTR }

    private static final int SHOWN = 10;
    private final Kind kind;

    public QueryCommand(Kind kind) {
        super("/" + kind.name().toLowerCase(Locale.ROOT), Messages.text(kind.name().toLowerCase(Locale.ROOT) + ".description"),
                kind == Kind.COUNT ? new CommandParameter[]{text("block")} : new CommandParameter[0]);
        this.kind = kind;
        if (kind == Kind.COUNT) commandParameters.put("names", new CommandParameter[]{blockName("block")});
    }

    @Override
    public void run(Player player, EditSession session, String[] args) {
        if (!requireSelection(player, session)) return;
        BlockMask mask = kind == Kind.COUNT ? BlockMask.parse(args[0]) : null;
        Main plugin = Main.get();
        var selection = session.getSelection();
        int[] waterlogged = new int[1];
        var work = BlockCount.start(session, selection.getFirst(), selection.getSecond(),
                plugin.getConfig().getInt("editing.max-blocks", 50000000),
                plugin.getConfig().getInt("clipboard.blocks-per-tick", TickBudget.DEFAULT_BLOCKS),
                block -> mask == null || mask.matches(block), mask != null && mask.wantsWater(), waterlogged,
                plugin.getWorldTasks()::schedule);
        track(session, work).whenComplete((totals, error) -> {
            if (error != null) player.sendMessage(Messages.chat("command.failed", "/" + getName(), Messages.reason(error)));
            else show(player, totals, waterlogged[0]);
        });
    }

    private void show(Player player, List<BlockCount.Total> totals, int waterlogged) {
        long all = totals.stream().mapToLong(BlockCount.Total::count).sum();
        if (kind == Kind.COUNT) {
            player.sendMessage(Messages.chat("count.done", all));
            return;
        }
        player.sendMessage(Messages.chat("distr.header", all, totals.size()));
        for (BlockCount.Total total : totals.subList(0, Math.min(SHOWN, totals.size()))) {
            var block = total.block();
            ClientNames.sendBlock(player, block, name -> Messages.text("distr.line", total.count(),
                    String.format(Locale.ROOT, "%.1f", 100.0 * total.count() / all), name, block.getId() + ":" + block.getDamage()));
        }
        if (totals.size() > SHOWN) {
            player.sendMessage(Messages.text("distr.others",
                    totals.subList(SHOWN, totals.size()).stream().mapToLong(BlockCount.Total::count).sum()));
        }
        if (waterlogged > 0) player.sendMessage(Messages.text("distr.waterlogged", waterlogged));
    }
}
