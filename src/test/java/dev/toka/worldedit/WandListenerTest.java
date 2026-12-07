package dev.toka.worldedit;

import dev.toka.worldedit.session.EditSession;
import cn.nukkit.Player;
import cn.nukkit.block.Block;
import cn.nukkit.blockentity.BlockEntitySpawnable;
import cn.nukkit.event.block.BlockBreakEvent;
import cn.nukkit.event.player.PlayerInteractEvent;
import cn.nukkit.item.Item;
import cn.nukkit.level.Level;
import cn.nukkit.level.Location;
import cn.nukkit.math.BlockFace;
import cn.nukkit.network.protocol.UpdateBlockPacket;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import dev.toka.worldedit.session.Selection;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WandListenerTest {
    @Test void leavingCancelsScheduledAndActiveWorkBeforeAReconnect() {
        Player actor=mock(Player.class);EditSession owner=new EditSession(actor);
        var ticks=new java.util.ArrayDeque<Runnable>();
        var plugin=mock(Main.class);
        try(var tracker=new dev.toka.worldedit.engine.WorkTracker(ticks::add,(p,message)->{},5,System::nanoTime);
            var singleton=mockStatic(Main.class)) {
            singleton.when(Main::get).thenReturn(plugin);when(plugin.getWorkTracker()).thenReturn(tracker);
            tracker.delay(owner,"//cut",60,()->true,()->fail("Cancelled schedule executed"));
            var quit=mock(cn.nukkit.event.player.PlayerQuitEvent.class);when(quit.getPlayer()).thenReturn(actor);
            new WandListener(p->owner).onQuit(quit);
            assertTrue(owner.getWorkProgress().cancellationRequested());assertTrue(tracker.status(owner,false).isEmpty());
        }
    }
    private Player player;
    private Item wand;
    private Block block;
    private Level level;
    private EditSession data;
    private Selection selection;
    private WandListener listener;

    @BeforeEach void prepare() {
        player = mock(Player.class);
        when(player.hasPermission("we.command")).thenReturn(true);
        wand = mock(Item.class);
        when(wand.getId()).thenReturn(271);
        when(wand.getCustomName()).thenReturn("WorldEdit Wand Axe");
        block = mock(Block.class);
        level = mock(Level.class);
        when(block.getLevel()).thenReturn(level);
        when(block.getLocation()).thenReturn(new Location(2, 70, 4, level));
        when(block.getFloorX()).thenReturn(2);
        when(block.getFloorY()).thenReturn(70);
        when(block.getFloorZ()).thenReturn(4);
        data = mock(EditSession.class);
        selection = new Selection();
        when(data.getSelection()).thenReturn(selection);
        listener = new WandListener(p -> data);
    }

    private PlayerInteractEvent click(PlayerInteractEvent.Action action) {
        return new PlayerInteractEvent(player, wand, block, BlockFace.UP, action);
    }

    @Test void laterBreakPacketCannotReplaceTheClickedPosition() {
        PlayerInteractEvent click = click(PlayerInteractEvent.Action.LEFT_CLICK_BLOCK);
        listener.onInteract(click);
        assertTrue(click.isCancelled());
        assertEquals(2, selection.getSecond().getFloorX());
        var selected = selection.getSecond();
        BlockBreakEvent later = mock(BlockBreakEvent.class);
        when(later.getPlayer()).thenReturn(player);
        when(later.getItem()).thenReturn(wand);
        listener.onBlockBreak(later);
        verify(later).setCancelled(true);

        assertSame(selected, selection.getSecond());
        verify(player, times(1)).sendMessage(anyString());
    }

    @Test void rightClickKeepsTheExistingFirstPositionMapping() {
        PlayerInteractEvent event = click(PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK);
        listener.onInteract(event);
        assertTrue(event.isCancelled());
        assertEquals(2, selection.getFirst().getFloorX());
        assertNull(selection.getSecond());
        verify(player, never()).getInventory();
    }

    @Test void leftClickRestoresThePredictedBlockAndItsBlockEntity() {
        BlockEntitySpawnable entity = mock(BlockEntitySpawnable.class);
        when(level.getBlockEntity(block)).thenReturn(entity);
        listener.onInteract(click(PlayerInteractEvent.Action.LEFT_CLICK_BLOCK));
        verify(level).sendBlocks(eq(player), any(Block[].class), eq(UpdateBlockPacket.FLAG_ALL_PRIORITY));
        verify(entity).spawnTo(player);
        assertEquals(2, selection.getSecond().getFloorX());
    }

    @Test void unavailableSelectionDataStillCancelsTheInteractionAndBreak() {
        listener = new WandListener(p -> null);
        PlayerInteractEvent event = click(PlayerInteractEvent.Action.LEFT_CLICK_BLOCK);
        listener.onInteract(event);
        assertTrue(event.isCancelled());
        assertNull(selection.getSecond());
        BlockBreakEvent broken = mock(BlockBreakEvent.class);
        when(broken.getPlayer()).thenReturn(player);
        when(broken.getItem()).thenReturn(wand);
        listener.onBlockBreak(broken);
        verify(broken).setCancelled(true);
    }

    @Test void dataFailureCannotAllowTheWandToStartBreaking() {
        listener = new WandListener(p -> { throw new IllegalStateException("missing data"); });
        PlayerInteractEvent event = click(PlayerInteractEvent.Action.LEFT_CLICK_BLOCK);
        listener.onInteract(event);
        assertTrue(event.isCancelled());
        assertNull(selection.getSecond());
    }

    @Test void airClicksDoNotWriteOrCancelASelection() {
        PlayerInteractEvent event = click(PlayerInteractEvent.Action.LEFT_CLICK_AIR);
        listener.onInteract(event);
        assertFalse(event.isCancelled());
        verifyNoInteractions(data);
    }

    @Test void ordinaryAxesAndPlayersWithoutPermissionAreUnaffected() {
        when(wand.getCustomName()).thenReturn("");
        PlayerInteractEvent ordinary = click(PlayerInteractEvent.Action.LEFT_CLICK_BLOCK);
        listener.onInteract(ordinary);
        assertFalse(ordinary.isCancelled());
        when(wand.getCustomName()).thenReturn("WorldEdit Wand Axe");
        when(player.hasPermission("we.command")).thenReturn(false);
        PlayerInteractEvent denied = click(PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK);
        listener.onInteract(denied);
        assertFalse(denied.isCancelled());
        assertNull(selection.getFirst());assertNull(selection.getSecond());
    }

    private void input(cn.nukkit.network.protocol.types.PlayerActionType action, int x) {
        var inventory = mock(cn.nukkit.inventory.PlayerInventory.class);
        when(player.getInventory()).thenReturn(inventory);
        when(inventory.getItemInHand()).thenReturn(wand);
        var packet = mock(cn.nukkit.network.protocol.PlayerAuthInputPacket.class);
        var data = new cn.nukkit.network.protocol.types.PlayerBlockActionData(action,
                new cn.nukkit.math.BlockVector3(x, 70, 4), 1);
        stubActions(packet,java.util.List.of(data));
        listener.onPacket(new cn.nukkit.event.server.DataPacketReceiveEvent(player, packet));
    }

    private static void stubActions(cn.nukkit.network.protocol.PlayerAuthInputPacket packet,java.util.List<?> actions){
        try{
            var getter=cn.nukkit.network.protocol.PlayerAuthInputPacket.class.getMethod("getBlockActionData");
            Object payload=java.util.Map.class.isAssignableFrom(getter.getReturnType())?
                (actions.isEmpty()?java.util.Map.of():java.util.Map.of("action",actions.get(0))):actions;
            getter.invoke(doReturn(payload).when(packet));
        }catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }

    @Test void ordinaryMovementAndUnrelatedActionsDoNotEraseAnExplicitStart(){
        input(cn.nukkit.network.protocol.types.PlayerActionType.START_DESTROY_BLOCK,2);
        var movement=mock(cn.nukkit.network.protocol.PlayerAuthInputPacket.class);stubActions(movement,java.util.List.of());
        listener.onPacket(new cn.nukkit.event.server.DataPacketReceiveEvent(player,movement));
        var jump=new cn.nukkit.network.protocol.PlayerActionPacket();jump.action=8;
        listener.onPacket(new cn.nukkit.event.server.DataPacketReceiveEvent(player,jump));
        listener.onInteract(click(PlayerInteractEvent.Action.LEFT_CLICK_BLOCK));
        assertNotNull(selection.getSecond());assertEquals(2,selection.getSecond().getFloorX());
        when(block.getFloorX()).thenReturn(3);when(block.getLocation()).thenReturn(new Location(3,70,4,level));
        listener.onInteract(click(PlayerInteractEvent.Action.LEFT_CLICK_BLOCK));
        assertEquals(2,selection.getSecond().getFloorX());verify(player,times(1)).sendMessage(anyString());
    }
    @Test void supportsBothActionCollectionsWithoutDiscardingRepeatedStartTypes(){
        var a=new cn.nukkit.network.protocol.types.PlayerBlockActionData(cn.nukkit.network.protocol.types.PlayerActionType.START_DESTROY_BLOCK,new cn.nukkit.math.BlockVector3(1,70,4),1);
        var b=new cn.nukkit.network.protocol.types.PlayerBlockActionData(cn.nukkit.network.protocol.types.PlayerActionType.START_DESTROY_BLOCK,new cn.nukkit.math.BlockVector3(2,70,4),1);
        var values=new java.util.ArrayList<>();WandListener.actionValues(java.util.List.of(a,b)).forEach(values::add);
        assertEquals(java.util.List.of(a,b),values);values.clear();
        WandListener.actionValues(java.util.Map.of("start",a)).forEach(values::add);assertEquals(java.util.List.of(a),values);
    }

    @Test void authInputStartCanOnlySelectOnceAndContinueCannotSelectBehindIt() {
        input(cn.nukkit.network.protocol.types.PlayerActionType.START_DESTROY_BLOCK, 2);
        listener.onInteract(click(PlayerInteractEvent.Action.LEFT_CLICK_BLOCK));
        var original = selection.getSecond();
        listener.onInteract(click(PlayerInteractEvent.Action.LEFT_CLICK_BLOCK));
        assertSame(original, selection.getSecond());
        when(block.getFloorX()).thenReturn(3);
        when(block.getLocation()).thenReturn(new Location(3, 70, 4, level));
        input(cn.nukkit.network.protocol.types.PlayerActionType.CONTINUE_DESTROY_BLOCK, 3);
        PlayerInteractEvent continued = click(PlayerInteractEvent.Action.LEFT_CLICK_BLOCK);
        listener.onInteract(continued);
        assertTrue(continued.isCancelled());
        assertSame(original, selection.getSecond());
        verify(player, times(1)).sendMessage(anyString());
        // A separate explicit start is allowed immediately, without a time-based cooldown.
        input(cn.nukkit.network.protocol.types.PlayerActionType.START_DESTROY_BLOCK, 3);
        listener.onInteract(click(PlayerInteractEvent.Action.LEFT_CLICK_BLOCK));
        assertEquals(3, selection.getSecond().getFloorX());
        verify(player, times(2)).sendMessage(anyString());
    }

    @Test void repeatedSamePointDoesNotSpamMessagesOnEitherButton() {
        listener.onInteract(click(PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK));
        var first = selection.getFirst();
        listener.onInteract(click(PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK));
        assertSame(first, selection.getFirst());
        listener.onInteract(click(PlayerInteractEvent.Action.LEFT_CLICK_BLOCK));
        var second = selection.getSecond();
        listener.onInteract(click(PlayerInteractEvent.Action.LEFT_CLICK_BLOCK));
        assertSame(second, selection.getSecond());
        verify(player, times(2)).sendMessage(anyString());
    }

    @Test void predictedDestructionCannotSelectEvenWhenTargetChanges() {
        input(cn.nukkit.network.protocol.types.PlayerActionType.PREDICT_DESTROY_BLOCK, 2);
        listener.onInteract(click(PlayerInteractEvent.Action.LEFT_CLICK_BLOCK));
        assertNull(selection.getSecond());
        verify(player, never()).sendMessage(anyString());
        verify(level).sendBlocks(eq(player), any(Block[].class), eq(UpdateBlockPacket.FLAG_ALL_PRIORITY));
    }
    @Test void infoBindingReadsRightClickedBlockWithoutSelectingOrModifyingIt() {
        EditSession actual=new EditSession(player);actual.getTools().bind(wand,dev.toka.worldedit.engine.ToolBindings.Mode.INFO);
        listener=new WandListener(p->actual);
        var click=click(PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK);listener.onInteract(click);
        assertTrue(click.isCancelled());assertNull(actual.getSelection().getFirst());assertNull(actual.getSelection().getSecond());
        verify(player).sendMessage(anyString());verify(level,never()).setBlock(any(cn.nukkit.math.Vector3.class),any(Block.class));
        var left=click(PlayerInteractEvent.Action.LEFT_CLICK_BLOCK);listener.onInteract(left);assertTrue(left.isCancelled());
        assertNull(actual.getSelection().getSecond());verify(player,times(1)).sendMessage(anyString());
        var broken=mock(BlockBreakEvent.class);when(broken.getPlayer()).thenReturn(player);when(broken.getItem()).thenReturn(wand);
        listener.onBlockBreak(broken);verify(broken).setCancelled(true);
    }
    @Test void noneDisablesTheWandUntilItIsRestored() {
        EditSession actual=new EditSession(player);actual.getTools().bind(wand,dev.toka.worldedit.engine.ToolBindings.Mode.NONE);
        listener=new WandListener(p->actual);var disabled=click(PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK);
        listener.onInteract(disabled);assertFalse(disabled.isCancelled());assertNull(actual.getSelection().getFirst());
        actual.getTools().restoreWand(wand);var restored=click(PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK);
        listener.onInteract(restored);assertTrue(restored.isCancelled());assertNotNull(actual.getSelection().getFirst());
    }
}
