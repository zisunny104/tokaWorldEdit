package dev.toka.worldedit;

import cn.nukkit.Player;
import cn.nukkit.block.Block;
import cn.nukkit.blockentity.BlockEntity;
import cn.nukkit.blockentity.BlockEntitySpawnable;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.EventPriority;
import cn.nukkit.event.Listener;
import cn.nukkit.event.block.BlockBreakEvent;
import cn.nukkit.event.entity.EntityLevelChangeEvent;
import cn.nukkit.event.player.PlayerInteractEvent;
import cn.nukkit.event.player.PlayerQuitEvent;
import cn.nukkit.event.player.PlayerTeleportEvent;
import cn.nukkit.event.server.DataPacketReceiveEvent;
import cn.nukkit.item.Item;
import cn.nukkit.level.Position;
import cn.nukkit.network.protocol.PlayerActionPacket;
import cn.nukkit.network.protocol.PlayerAuthInputPacket;
import cn.nukkit.network.protocol.UpdateBlockPacket;
import cn.nukkit.network.protocol.types.PlayerActionType;
import cn.nukkit.network.protocol.types.PlayerBlockActionData;
import dev.toka.worldedit.engine.BlockInfo;
import dev.toka.worldedit.engine.ToolBindings;
import dev.toka.worldedit.i18n.Messages;
import dev.toka.worldedit.preview.Previews;
import dev.toka.worldedit.session.EditSession;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Function;

/** The selection wand and the info tool, plus dropping a player's work when they leave the world. */
public class WandListener implements Listener {
    public static final String WAND_NAME = "WorldEdit Wand Axe";
    private static final int WOODEN_AXE = 271;
    // The getter returns a Map on older cores and a List on newer ones, so it cannot be linked directly.
    private static final Method BLOCK_ACTIONS = blockActions();

    private record Point(int x, int y, int z) { }

    private final Function<Player, EditSession> sessions;
    /** Blocks each player has started clicking and that have not been used for a selection yet. */
    private final Map<Player, Set<Point>> clicks = new WeakHashMap<>();

    public WandListener() { this(player -> Main.get().session(player)); }

    WandListener(Function<Player, EditSession> sessions) { this.sessions = Objects.requireNonNull(sessions); }

    private static Method blockActions() {
        try { return PlayerAuthInputPacket.class.getMethod("getBlockActionData"); }
        catch (NoSuchMethodException e) { throw new IllegalStateException("Missing player block action API", e); }
    }

    static Iterable<?> actionValues(Object actions) {
        if (actions instanceof Map<?, ?> map) return map.values();
        return actions instanceof Iterable<?> values ? values : List.of();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPacket(DataPacketReceiveEvent event) {
        var packet = event.getPacket();
        if (!(packet instanceof PlayerAuthInputPacket) && !(packet instanceof PlayerActionPacket)) return;
        Player player = event.getPlayer();
        var inventory = player.getInventory();
        if (inventory == null || !player.hasPermission("we.command") || !isWand(inventory.getItemInHand())) {
            clicks.remove(player);
            return;
        }
        Set<Point> started = packet instanceof PlayerAuthInputPacket input ? started(input) : started((PlayerActionPacket) packet);
        // The core may repeat interactions for one click and for a held button; each start counts once.
        if (started != null) clicks.put(player, started);
    }

    /** Null when the packet says nothing about breaking, which must keep a pending click. */
    private static Set<Point> started(PlayerAuthInputPacket packet) {
        Iterable<?> actions;
        try { actions = actionValues(BLOCK_ACTIONS.invoke(packet)); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException("Cannot read player block actions", e); }
        Set<Point> result = null;
        for (Object value : actions) {
            if (!(value instanceof PlayerBlockActionData action)) continue;
            if (result == null) result = new HashSet<>();
            if (action.getAction() == PlayerActionType.START_DESTROY_BLOCK) {
                var at = action.getPosition();
                result.add(new Point(at.x, at.y, at.z));
            }
        }
        return result;
    }

    private static Set<Point> started(PlayerActionPacket packet) {
        if (packet.action == PlayerActionPacket.ACTION_START_BREAK) {
            return new HashSet<>(List.of(new Point(packet.x, packet.y, packet.z)));
        }
        // Abort, stop and the continue/predict actions end the current click.
        boolean ends = packet.action == PlayerActionPacket.ACTION_ABORT_BREAK || packet.action == PlayerActionPacket.ACTION_STOP_BREAK
                || packet.action == 18 || packet.action == 26 || packet.action == 27;
        return ends ? new HashSet<>() : null;
    }

    /** Without any observed input packet, every left click counts. */
    private boolean firstUseOfClick(Player player, Block block) {
        Set<Point> started = clicks.get(player);
        return started == null || started.remove(new Point(block.getFloorX(), block.getFloorY(), block.getFloorZ()));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (Previews.isMarker(player, event.getBlock())) {
            event.setCancelled(true);
            return;
        }
        if (!player.hasPermission("we.command")) return;
        boolean wand = isWand(event.getItem());
        ToolBindings.Mode mode;
        try {
            mode = mode(sessions.apply(player), event.getItem(), wand);
        } catch (RuntimeException e) {
            if (!wand) return;
            mode = ToolBindings.Mode.SELECTION;
        }
        // Only interactions pick points; a tool must never break the block, even late.
        if (mode != ToolBindings.Mode.NONE) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (Previews.isMarker(player, event.getBlock())) {
            event.setCancelled(true);
            return;
        }
        boolean left = event.getAction() == PlayerInteractEvent.Action.LEFT_CLICK_BLOCK;
        if (!left && event.getAction() != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) return;
        if (!player.hasPermission("we.command")) return;
        boolean wand = isWand(event.getItem());
        boolean wasCancelled = event.isCancelled();
        if (wand) event.setCancelled(true); // Stays cancelled if anything below fails.
        try {
            EditSession session = sessions.apply(player);
            ToolBindings.Mode mode = mode(session, event.getItem(), wand);
            if (mode == ToolBindings.Mode.NONE) {
                if (wand) event.setCancelled(wasCancelled);
                return;
            }
            event.setCancelled(true);
            Block block = event.getBlock();
            if (block == null || block.getLevel() == null) return;
            if (left) restore(player, block);
            if (mode == ToolBindings.Mode.INFO) {
                if (!left) BlockInfo.send(player, block);
            } else if (session != null && session.getSelection() != null && (!left || firstUseOfClick(player, block))) {
                select(player, session, block, !left);
            }
        } catch (RuntimeException e) {
            Main plugin = Main.get();
            if (plugin != null) plugin.getLogger().error("Selection tool failed", e);
        }
    }

    private static ToolBindings.Mode mode(EditSession session, Item item, boolean wand) {
        if (session == null || session.getTools() == null) return wand ? ToolBindings.Mode.SELECTION : ToolBindings.Mode.NONE;
        return session.getTools().mode(item, wand);
    }

    /** A cancelled start-break can leave a hole predicted by the client: send the block again. */
    private static void restore(Player player, Block block) {
        block.getLevel().sendBlocks(player, new Block[]{block}, UpdateBlockPacket.FLAG_ALL_PRIORITY);
        BlockEntity entity = block.getLevel().getBlockEntity(block);
        if (entity instanceof BlockEntitySpawnable spawnable) spawnable.spawnTo(player);
    }

    /** Left click sets the first corner, right click the second. */
    private static void select(Player player, EditSession session, Block block, boolean second) {
        var selection = session.getSelection();
        Position current = second ? selection.getSecond() : selection.getFirst();
        if (current != null && current.level == block.getLevel() && current.getFloorX() == block.getFloorX()
                && current.getFloorY() == block.getFloorY() && current.getFloorZ() == block.getFloorZ()) return;
        if (second) selection.setSecond(block.getLocation().clone());
        else selection.setFirst(block.getLocation().clone());
        Previews.selection(player, selection);
        player.sendMessage(Messages.text(second ? "select.second" : "select.first",
                block.getFloorX(), block.getFloorY(), block.getFloorZ()));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        leave(event.getPlayer());
        EditSession session = sessions.apply(event.getPlayer());
        if (session != null && session.getTools() != null) session.getTools().clear();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (event.getFrom().getLevel() != event.getTo().getLevel()) leave(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLevelChange(EntityLevelChangeEvent event) {
        if (event.getEntity() instanceof Player player && event.getOrigin() != event.getTarget()) leave(player);
    }

    private void leave(Player player) {
        clicks.remove(player);
        Previews.clear(player);
        EditSession session = sessions.apply(player);
        if (session == null) return;
        session.getWorkProgress().requestCancellation();
        Main plugin = Main.get();
        if (plugin != null && plugin.getWorkTracker() != null) plugin.getWorkTracker().cancel(session);
    }

    private static boolean isWand(Item item) {
        return item != null && item.getId() == WOODEN_AXE && WAND_NAME.equals(item.getCustomName());
    }
}
