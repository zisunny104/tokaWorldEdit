package dev.toka.worldedit.engine;

import cn.nukkit.Player;
import cn.nukkit.block.*;
import cn.nukkit.level.*;
import cn.nukkit.math.Vector3;
import org.junit.jupiter.api.Test;
import dev.toka.worldedit.session.EditSession;
import dev.toka.worldedit.schematic.Schematic;
import dev.toka.worldedit.schematic.SchematicStore;
import dev.toka.worldedit.schematic.SchematicService;
import java.util.concurrent.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SchematicPreparationTest {
    @Test void loadingClipboardPreservesTagsLayersAndYieldsWithoutWorldAccess()throws Exception{
        var repository=mock(SchematicStore.class);
        var tag=new cn.nukkit.nbt.tag.CompoundTag().putString("id","Chest").putString("CustomName","Storage");
        when(repository.load("test")).thenReturn(new Schematic((short)2,(short)1,(short)1,new int[]{54,1},new int[2],
                Map.of(0,tag),new int[]{-1,8},new int[]{0,3}));
        var player=mock(Player.class);var owner=new EditSession(player);var previous=new BlockBuffer();owner.clipboard=previous;
        var queue=new LinkedBlockingQueue<Runnable>();
        var service=new SchematicService(repository,100,1,queue::add);
        try(var factory=mockStatic(Block.class)){
            factory.when(()->Block.get(54,0)).thenAnswer(call->new BlockChest());
            factory.when(()->Block.get(1,0)).thenAnswer(call->new BlockStone());
            factory.when(()->Block.get(8,3)).thenAnswer(call->new BlockWater(3));
            var future=service.loadClipboard(owner,"test");
            Runnable first=queue.poll(5,TimeUnit.SECONDS);assertNotNull(first);first.run();assertFalse(future.isDone());
            int guard=100;
            while(!future.isDone()){assertTrue(guard-->0);Runnable next=queue.poll(5,TimeUnit.SECONDS);assertNotNull(next);next.run();}
            BlockBuffer loaded=future.join();assertEquals(2,loaded.size());assertNull(loaded.origin());
            assertEquals(1,loaded.blocks.get(1).getFloorX());assertEquals(3,loaded.secondary(1).getDamage());
            assertEquals("Storage",loaded.blockEntities.get(0).getString("CustomName"));
            assertSame(previous,owner.clipboard);assertTrue(owner.undoSteps.isEmpty());
            verifyNoInteractions(player);
        }
    }
    @Test void cancelledClipboardPreparationKeepsTheCurrentClipboard()throws Exception{
        var repository=mock(SchematicStore.class);
        when(repository.load("test")).thenReturn(new Schematic((short)2,(short)1,(short)1,new int[]{1,1},new int[2]));
        var owner=new EditSession(mock(Player.class));owner.clipboard=new BlockBuffer();var previous=owner.clipboard;
        var queue=new LinkedBlockingQueue<Runnable>();var service=new SchematicService(repository,100,1,queue::add);
        var future=service.loadClipboard(owner,"test");
        Runnable first=queue.poll(5,TimeUnit.SECONDS);assertNotNull(first);owner.getWorkProgress().requestCancellation();first.run();
        assertTrue(future.isCompletedExceptionally());assertSame(previous,owner.clipboard);
    }
    @Test void unsupportedBlocksAndOversizedFilesDoNotReplaceTheClipboard()throws Exception{
        var repository=mock(SchematicStore.class);
        when(repository.load("test")).thenReturn(new Schematic((short)2,(short)1,(short)1,new int[]{1,1},new int[2]));
        var owner=new EditSession(mock(Player.class));owner.clipboard=new BlockBuffer();var previous=owner.clipboard;
        for(int limit:new int[]{1,100}){
            var queue=new LinkedBlockingQueue<Runnable>();var service=new SchematicService(repository,limit,2,queue::add);
            try(var factory=mockStatic(Block.class)){
                factory.when(()->Block.get(1,0)).thenAnswer(call->new BlockAir());
                var future=service.loadClipboard(owner,"test");
                Runnable first=queue.poll(5,TimeUnit.SECONDS);assertNotNull(first);first.run();
                assertTrue(future.isCompletedExceptionally());assertSame(previous,owner.clipboard);assertTrue(owner.undoSteps.isEmpty());
            }
        }
    }
    @Test void nativeBlockPreparationYieldsBeforeWorldWrites()throws Exception{
        var repository=mock(SchematicStore.class);int[] ids=new int[8];Arrays.fill(ids,1);
        when(repository.load("test")).thenReturn(new Schematic((short)8,(short)1,(short)1,ids,new int[8]));
        var level=mock(Level.class);var owner=new EditSession(mock(Player.class));
        var queue=new LinkedBlockingQueue<Runnable>();
        when(level.getMinBlockY()).thenReturn(-64);when(level.getMaxBlockY()).thenReturn(319);
        when(level.getBlock(any(Vector3.class))).thenAnswer(call->new BlockAir());
        when(level.setBlock(any(Vector3.class),any(Block.class),eq(true),eq(false))).thenReturn(true);
        var service=new SchematicService(repository,100,2,queue::add);
        try(var factory=mockStatic(Block.class)){
            factory.when(()->Block.get(1,0)).thenAnswer(call->new BlockStone());
            var future=service.load(owner,new Position(0,70,0,level),"test");
            Runnable first=queue.poll(5,TimeUnit.SECONDS);assertNotNull(first);first.run();
            assertFalse(future.isDone());verify(level,never()).setBlock(any(Vector3.class),any(Block.class),anyBoolean(),anyBoolean());
            int guard=1000;
            while(!future.isDone()){assertTrue(guard-->0);Runnable next=queue.poll(1,TimeUnit.SECONDS);assertNotNull(next);next.run();}
            assertEquals(8,future.join());verify(level,times(8)).setBlock(any(Vector3.class),any(Block.class),eq(true),eq(false));
        }
    }
}
