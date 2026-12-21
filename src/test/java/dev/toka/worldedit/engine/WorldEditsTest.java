package dev.toka.worldedit.engine;

import dev.toka.worldedit.session.Selection;
import cn.nukkit.Player;
import cn.nukkit.block.*;
import cn.nukkit.level.*;
import cn.nukkit.math.Vector3;
import cn.nukkit.blockentity.BlockEntity;
import cn.nukkit.nbt.tag.CompoundTag;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import dev.toka.worldedit.session.EditSession;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WorldEditsTest {
    @TempDir Path directory;
    final Level level=mock(Level.class,withSettings().stubOnly());
    final Map<String,Block> world=new HashMap<>();
    final Queue<Runnable> ticks=new ArrayDeque<>();
    final EditSession owner=new EditSession(mock(Player.class));
    final Thread server=Thread.currentThread();
    StreamingClipboard engine;WorldEdits edits;int writes,failAt=Integer.MAX_VALUE;
    String key(Vector3 v){return v.getFloorX()+","+v.getFloorY()+","+v.getFloorZ();}
    @BeforeEach void setup(){
        engine=new StreamingClipboard(new StreamingClipboard.Settings(directory,10000,2,2,8192,0,10000000,0,TimeUnit.MILLISECONDS.toNanos(3),4,10,128),ticks::add,ignored->true);
        edits=new WorldEdits(engine,10000);
        when(level.getMinBlockY()).thenReturn(-64);when(level.getMaxBlockY()).thenReturn(319);when(level.getChunkPlayers(anyInt(),anyInt())).thenReturn(Map.of());
        when(level.getBlock(any(Vector3.class))).thenAnswer(call->{
            assertSame(server,Thread.currentThread());Vector3 point=call.getArgument(0);
            Block block=world.getOrDefault(key(point),new BlockAir()).clone();block.setComponents(point.x,point.y,point.z);block.level=level;return block;
        });
        when(level.getBlockEntity(any(Vector3.class))).thenAnswer(call->{assertSame(server,Thread.currentThread());return null;});
        when(level.setBlock(any(Vector3.class),any(Block.class),anyBoolean(),eq(false))).thenAnswer(call->{
            assertSame(server,Thread.currentThread());if(++writes==failAt)throw new IllegalStateException("injected failure");
            Vector3 point=call.getArgument(0);Block block=((Block)call.getArgument(1)).clone();block.setComponents(point.x,point.y,point.z);block.level=level;world.put(key(point),block);return true;
        });
    }
    @AfterEach void close()throws Exception{engine.close();engine.termination().get(10,TimeUnit.SECONDS);}
    int finish(CompletableFuture<Integer> future)throws Exception{
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(20);int turns=0;
        while(!future.isDone()){assertTrue(System.nanoTime()<deadline);Runnable task=ticks.poll();assertNotNull(task);task.run();if(++turns%20==0)Thread.sleep(1);}
        return future.join();
    }
    Position at(int x,int y,int z){return new Position(x,y,z,level);}
    int id(int x,int z){return world.getOrDefault(x+",70,"+z,new BlockAir()).getId();}

    @Test void pagedCopyCanRestoreItsOriginalCoordinatesAndUndo()throws Exception{
        world.put("5,70,8",new BlockStone());
        BlockBuffer copy=new BlockBuffer();
        assertEquals(1,finish(engine.copy(owner,at(5,70,8),at(5,70,8),new Vector3(7,71,10),copy)));
        world.put("5,70,8",new BlockDirt());
        var origin=copy.origin();
        assertEquals(1,finish(engine.paste(owner,at(origin.getFloorX(),origin.getFloorY(),origin.getFloorZ()),copy,false)));
        assertEquals(1,id(5,8));
        assertEquals(1,finish(engine.undo(owner,0)));assertEquals(3,id(5,8));
    }

    @Test void pagedCopyPasteAndUndoPreserveWaterMetadataAndClearDryDestinations() throws Exception {
        Map<String, Block> extra = new HashMap<>();
        Class<?> layerType;
        Object waterLayer;
        try {
            layerType = Class.forName("cn.nukkit.block.BlockLayer");
            waterLayer = layerType.getField("WATERLOGGED").get(null);
            Level.class.getMethod("setBlock", Vector3.class, layerType, Block.class, boolean.class, boolean.class);
            Level.class.getMethod("getBlock", Vector3.class, layerType, boolean.class);
        } catch (ReflectiveOperationException numericApi) {
            layerType = int.class;
            waterLayer = 1;
        }
        var setter = Level.class.getMethod("setBlock", Vector3.class, layerType, Block.class, boolean.class, boolean.class);
        var getter = Level.class.getMethod("getBlock", Vector3.class, layerType, boolean.class);
        var readStub = doAnswer(call -> {
            assertSame(server, Thread.currentThread());
            return extra.getOrDefault(key(call.getArgument(0)), new BlockAir());
        }).when(level);
        getter.invoke(readStub, any(Vector3.class), layerType == int.class ? eq(1) : eq(waterLayer), eq(true));
        var stub = doAnswer(call -> {
            assertSame(server, Thread.currentThread());
            extra.put(key(call.getArgument(0)), call.getArgument(2));
            return true;
        }).when(level);
        setter.invoke(stub, any(Vector3.class), layerType == int.class ? eq(1) : eq(waterLayer),
                any(Block.class), eq(true), eq(false));

        world.put("0,70,0", new BlockSlabBlackstone());
        world.put("1,70,0", new BlockSlabBlackstone());
        extra.put("0,70,0", new BlockWater(3));
        extra.put("11,70,0", new BlockWater(1));
        BlockBuffer copy = new BlockBuffer();
        assertEquals(2, finish(engine.copy(owner, at(0,70,0), at(1,70,0), new Vector3(0,70,0), copy)));
        assertEquals(70,copy.origin().getFloorY());
        assertEquals(2, finish(engine.paste(owner, at(10,70,0), copy, false)));
        assertEquals(3, extra.get("10,70,0").getDamage());
        assertEquals(0, extra.get("11,70,0").getId());
        assertEquals(2, finish(engine.undo(owner,0)));
        assertEquals(0, extra.get("10,70,0").getId());
        assertEquals(1, extra.get("11,70,0").getDamage());

        BlockBuffer classic = new BlockBuffer();
        assertEquals(2, finish(ClipboardOperation.copy(owner, at(0,70,0), at(1,70,0),
                new Vector3(0,70,0), classic, 10, 2, ticks::add)));
        assertEquals(2, finish(ClipboardOperation.paste(owner, at(10,70,0), classic, false, 10, 2, ticks::add)));
        assertEquals(3, extra.get("10,70,0").getDamage());
        assertEquals(0, extra.get("11,70,0").getId());
        assertEquals(2, finish(ClipboardOperation.undo(owner, 0, 2, ticks::add)));
        assertEquals(1, extra.get("11,70,0").getDamage());
        assertEquals(2, finish(ClipboardOperation.redo(owner, 0, 2, ticks::add)));
        assertEquals(3, extra.get("10,70,0").getDamage());
        assertEquals(0, extra.get("11,70,0").getId());
        assertEquals(2, finish(ClipboardOperation.undo(owner, 0, 2, ticks::add)));

        assertEquals(2, finish(new StackOperation(owner, at(0,70,0), at(1,70,0), 1,
                1, 0, 0, 10, 2, ticks::add).start()));
        assertEquals(3, extra.get("2,70,0").getDamage());
        assertEquals(2, finish(ClipboardOperation.undo(owner, 0, 2, ticks::add)));
        assertEquals(0, extra.get("2,70,0").getId());
    }

    @Test void undoAndRedoKeepSeparateHistoryUntilANewEdit() throws Exception {
        world.put("0,70,0", new BlockStone());
        assertEquals(1, finish(edits.set(owner, at(0,70,0), at(0,70,0), new BlockAir())));
        assertEquals(1, finish(engine.undo(owner, 0)));
        assertEquals(BlockID.STONE, id(0,0));
        assertEquals(1, finish(engine.redo(owner, 0)));
        assertEquals(BlockID.AIR, id(0,0));
        assertEquals(1, finish(engine.undo(owner, 0)));
        assertFalse(owner.redoSteps.isEmpty());
        assertEquals(1, finish(edits.set(owner, at(1,70,0), at(1,70,0), new BlockStone())));
        assertTrue(owner.redoSteps.isEmpty());
    }

    @Test void setSnapshotsArgumentsAndUndoRestoresEveryDestination()throws Exception{
        Position first=at(0,70,0),second=at(2,70,0);world.put("1,70,0",new BlockDirt());
        var work=edits.set(owner,first,second,new BlockStone());assertEquals(0,writes);first.setComponents(100,100,100);
        assertEquals(3,finish(work));for(int x=0;x<=2;x++)assertEquals(1,id(x,0));
        assertEquals(3,finish(engine.undo(owner,0)));assertEquals(0,id(0,0));assertEquals(3,id(1,0));assertEquals(0,id(2,0));
    }
    @Test void replacingLightBlocksMatchesEveryBrightness()throws Exception{
        world.put("0,70,0",new BlockLightBlock(7));world.put("1,70,0",new BlockDirt());
        assertEquals(1,finish(edits.replace(owner,at(0,70,0),at(1,70,0),new BlockLightBlock(),new BlockStone())));
        assertEquals(1,id(0,0));assertEquals(3,id(1,0));
    }
    @Test void replaceHonorsMetadataAndLeavesOtherBlocksAlone()throws Exception{
        world.put("0,70,0",new BlockDirt(1));world.put("1,70,0",new BlockDirt());world.put("2,70,0",new BlockLightBlock());
        assertEquals(1,finish(edits.replace(owner,at(0,70,0),at(2,70,0),new BlockDirt(1),new BlockStone())));
        assertEquals(1,id(0,0));assertEquals(3,id(1,0));assertInstanceOf(BlockLightBlock.class,world.get("2,70,0"));
        assertEquals(1,finish(engine.undo(owner,0)));assertEquals(1,world.get("0,70,0").getDamage());assertInstanceOf(BlockLightBlock.class,world.get("2,70,0"));
    }
    @Test void wallsAvoidDuplicateCornersAndHandleThinSelections()throws Exception{
        assertEquals(16,finish(edits.walls(owner,at(0,70,0),at(2,71,2),new BlockStone())));assertEquals(0,id(1,1));
        assertEquals(16,finish(engine.undo(owner,0)));
        assertEquals(6,finish(edits.walls(owner,at(0,70,0),at(0,71,2),new BlockStone())));assertEquals(6,finish(engine.undo(owner,0)));
        assertEquals(2,finish(edits.walls(owner,at(0,70,0),at(0,71,0),new BlockStone())));
    }
    @Test void cylinderHeightExtendsUpwardsAndUndoRestoresEveryLayer()throws Exception{
        assertEquals(15,finish(edits.geometry(owner,at(0,70,0),1,3,BlockPattern.of(new BlockStone()),false,false)));
        for(int y=70;y<=72;y++)assertEquals(1,world.get("0,"+y+",0").getId());
        assertEquals(15,finish(engine.undo(owner,0)));
        for(int y=70;y<=72;y++)assertEquals(0,world.get("0,"+y+",0").getId());
    }
    @Test void negativeHeightCreatesAHollowCylinderDownwards()throws Exception{
        assertEquals(12,finish(edits.geometry(owner,at(0,70,0),1,-3,BlockPattern.of(new BlockStone()),false,true)));
        for(int y=68;y<=70;y++){
            assertEquals(1,world.get("1,"+y+",0").getId());
            assertFalse(world.containsKey("0,"+y+",0"));
        }
        assertEquals(12,finish(engine.undo(owner,0)));
    }
    @Test void invalidCylinderHeightsFailBeforeWriting(){
        for(int height:new int[]{0,Integer.MAX_VALUE,Integer.MIN_VALUE})
            assertThrows(RuntimeException.class,()->edits.geometry(owner,at(0,70,0),1,height,BlockPattern.of(new BlockStone()),false,false));
        assertThrows(IllegalArgumentException.class,()->edits.geometry(owner,at(0,319,0),1,2,BlockPattern.of(new BlockStone()),false,false));
        assertThrows(IllegalArgumentException.class,()->edits.geometry(owner,at(0,-64,0),1,-2,BlockPattern.of(new BlockStone()),false,true));
        assertEquals(0,writes);
    }
    @Test void geometryKeepsLegacyDiskAndSphereShapes()throws Exception{
        assertEquals(5,finish(edits.geometry(owner,at(0,70,0),1,new BlockStone(),false,false)));assertEquals(5,finish(engine.undo(owner,0)));
        assertEquals(4,finish(edits.geometry(owner,at(0,70,0),1,new BlockStone(),false,true)));assertEquals(0,id(0,0));assertEquals(4,finish(engine.undo(owner,0)));
        assertEquals(7,finish(edits.geometry(owner,at(0,70,0),1,new BlockStone(),true,false)));assertEquals(7,finish(engine.undo(owner,0)));
        assertEquals(6,finish(edits.geometry(owner,at(0,70,0),1,new BlockStone(),true,true)));assertEquals(0,id(0,0));
    }
    /** Stubs the secondary block layer on whichever API the core has. */
    Map<String,Block> waterLayer()throws Exception{
        Map<String,Block> extra=new HashMap<>();
        Class<?> layerType;Object water;
        try{
            layerType=Class.forName("cn.nukkit.block.BlockLayer");water=layerType.getField("WATERLOGGED").get(null);
            Level.class.getMethod("getBlock",Vector3.class,layerType,boolean.class);
        }catch(ReflectiveOperationException numericApi){layerType=int.class;water=1;}
        var getter=Level.class.getMethod("getBlock",Vector3.class,layerType,boolean.class);
        var setter=Level.class.getMethod("setBlock",Vector3.class,layerType,Block.class,boolean.class,boolean.class);
        getter.invoke(doAnswer(call->extra.getOrDefault(key(call.getArgument(0)),new BlockAir()).clone()).when(level),
                any(Vector3.class),layerType==int.class?eq(1):eq(water),eq(true));
        setter.invoke(doAnswer(call->{extra.put(key(call.getArgument(0)),call.getArgument(2));return true;}).when(level),
                any(Vector3.class),layerType==int.class?eq(1):eq(water),any(Block.class),eq(true),eq(false));
        return extra;
    }
    boolean wet(Map<String,Block> extra,int x){var block=extra.get(x+",70,0");return block!=null && block.getId()!=0;}

    @Test void waterloggableBlocksKeepTheWaterTheyArePlacedIn()throws Exception{
        var extra=waterLayer();
        world.put("0,70,0",new BlockSlabStone());extra.put("0,70,0",new BlockWaterStill());
        world.put("1,70,0",new BlockWaterStill());
        world.put("2,70,0",new BlockWater(3));
        finish(edits.set(owner,at(0,70,0),at(2,70,0),new BlockSlabStone()));
        assertTrue(wet(extra,0));assertTrue(wet(extra,1));assertFalse(wet(extra,2));
        finish(edits.set(owner,at(0,70,0),at(2,70,0),new BlockStone()));
        assertFalse(wet(extra,0));assertFalse(wet(extra,1));
        finish(engine.undo(owner,1));
        assertTrue(wet(extra,0));assertTrue(wet(extra,1));
    }
    @Test void waterlogAndDrainChangeOnlyTheWater()throws Exception{
        BlockResolutionTest.initializeBlocks();
        var extra=waterLayer();
        world.put("0,70,0",new BlockSlabStone());world.put("1,70,0",new BlockStone());world.put("2,70,0",new BlockWater(3));
        assertEquals(1,finish(edits.water(owner,at(0,70,0),at(2,70,0),true)));
        assertTrue(wet(extra,0));assertFalse(wet(extra,1));assertEquals(8,id(2,0));
        int[] held=new int[1];
        var count=BlockCount.start(owner,at(0,70,0),at(2,70,0),100,8,BlockMask.parse("water")::matches,true,held,ticks::add);
        while(!count.isDone())ticks.remove().run();
        assertEquals(2,count.join().stream().mapToInt(BlockCount.Total::count).sum());assertEquals(1,held[0]);
        assertEquals(2,finish(edits.water(owner,at(0,70,0),at(2,70,0),false)));
        assertFalse(wet(extra,0));assertEquals(44,id(0,0));assertEquals(0,id(2,0));
        finish(engine.undo(owner,1));
        assertTrue(wet(extra,0));assertEquals(8,id(2,0));
    }
    @Test void waterNamesStillAndFlowingUnlessALevelIsGiven()throws Exception{
        BlockResolutionTest.initializeBlocks();
        assertTrue(BlockMask.parse("water").matches(new BlockWater(5)));
        assertTrue(BlockMask.parse("water").matches(new BlockWaterStill()));
        assertTrue(BlockMask.parse("still_water").matches(new BlockWater()));
        assertFalse(BlockMask.parse("water:0").matches(new BlockWater(5)));
        assertFalse(BlockMask.parse("water").matches(new BlockStone()));
    }
    @Test void hollowKeepsTheShellAndOverlayCoversEachColumn()throws Exception{
        for(int x=0;x<5;x++)for(int y=70;y<75;y++)for(int z=0;z<5;z++)world.put(x+","+y+","+z,new BlockStone());
        assertEquals(27,finish(edits.hollow(owner,at(0,70,0),at(4,74,4),1,BlockPattern.of(new BlockAir()))));
        assertTrue(world.get("2,72,2")==null || world.get("2,72,2").getId()==0);assertEquals(1,world.get("0,72,2").getId());assertEquals(1,world.get("2,70,2").getId());
        assertThrows(IllegalArgumentException.class,()->edits.hollow(owner,at(0,70,0),at(1,71,1),1,BlockPattern.of(new BlockAir())));
        world.clear();
        world.put("0,70,0",new BlockStone());world.put("1,71,0",new BlockStone());world.put("2,73,0",new BlockStone());
        assertEquals(2,finish(edits.overlay(owner,at(0,70,0),at(2,73,0),BlockPattern.of(new BlockDirt()))));
        assertEquals(3,world.get("0,71,0").getId());assertEquals(3,world.get("1,72,0").getId());assertNull(world.get("2,74,0"));
    }
    @Test void facesCoverEveryOuterCellOnce()throws Exception{
        int[][] sizes={{1,1,1},{2,5,2},{5,1,5},{5,5,5},{3,2,4},{1,4,6}};
        for(int[] size:sizes){
            world.clear();
            int expected=size[0]*size[1]*size[2]-Math.max(0,size[0]-2)*Math.max(0,size[1]-2)*Math.max(0,size[2]-2);
            assertEquals(expected,finish(edits.faces(owner,at(0,70,0),at(size[0]-1,70+size[1]-1,size[2]-1),BlockPattern.of(new BlockStone()))),Arrays.toString(size));
            assertEquals(expected,world.values().stream().filter(block->block.getId()==1).count(),Arrays.toString(size));
        }
    }
    @Test void movingOverItselfCarriesAirAndIsOneUndoStep()throws Exception{
        world.put("0,70,0",new BlockStone());world.put("2,70,0",new BlockDirt());world.put("3,70,0",new BlockGlass());
        finish(edits.move(owner,at(0,70,0),at(2,70,0),1,0,0,false));
        assertEquals(0,id(0,0));assertEquals(1,id(1,0));assertEquals(0,id(2,0));assertEquals(3,id(3,0));
        assertEquals(1,owner.undoSteps.size());finish(engine.undo(owner,0));
        assertEquals(1,id(0,0));assertEquals(0,id(1,0));assertEquals(3,id(2,0));assertEquals(20,id(3,0));
    }
    @Test void movingWithoutAirKeepsWhatItPassesOver()throws Exception{
        world.put("0,70,0",new BlockStone());world.put("4,70,0",new BlockGlass());
        finish(edits.move(owner,at(0,70,0),at(1,70,0),3,0,0,true));
        assertEquals(0,id(0,0));assertEquals(1,id(3,0));assertEquals(20,id(4,0));
        assertThrows(Exception.class,()->finish(edits.move(owner,at(3,70,0),at(3,70,0),0,400,0,true)));
        assertEquals(1,id(3,0));
    }
    @Test void mixedPatternsStayInsideTheirBlocksAndUndo()throws Exception{
        var pattern=BlockPattern.parse("50%stone,50%dirt");
        assertEquals(200,finish(edits.set(owner,at(0,70,0),at(199,70,0),pattern)));
        long stone=world.values().stream().filter(block->block.getId()==1).count();
        assertTrue(stone>50 && stone<150,"stone="+stone);
        assertEquals(200,world.values().stream().filter(block->block.getId()==1 || block.getId()==3).count());
        finish(engine.undo(owner,0));assertEquals(0,id(0,0));
        for(String bad:new String[]{"","stone,","0%stone","nothing_here","stone:*,dirt"})
            assertThrows(IllegalArgumentException.class,()->BlockPattern.parse(bad),bad);
    }
    @Test void masksTakeListsAndAnyData()throws Exception{
        world.put("0,70,0",new BlockDirt(1));world.put("1,70,0",new BlockDirt());world.put("2,70,0",new BlockStone());world.put("3,70,0",new BlockGlass());
        assertEquals(3,finish(edits.replace(owner,at(0,70,0),at(3,70,0),BlockMask.parse("3:*,stone"),BlockPattern.of(new BlockGlass()),new int[1])));
        for(int x=0;x<4;x++)assertEquals(20,id(x,0));
    }
    @Test void countingChangesNothingAndOrdersByAmount()throws Exception{
        world.put("0,70,0",new BlockStone());world.put("1,70,0",new BlockStone());world.put("2,70,0",new BlockDirt());
        var work=BlockCount.start(owner,at(0,70,0),at(3,70,0),100,2,block->true,ticks::add);
        while(!work.isDone())ticks.remove().run();
        var totals=work.join();
        assertEquals(1,totals.get(0).block().getId());assertEquals(2,totals.get(0).count());
        assertEquals(4,totals.stream().mapToInt(BlockCount.Total::count).sum());
        assertEquals(1,totals.stream().filter(total->total.block().getId()==3).findFirst().orElseThrow().count());
        assertEquals(0,writes);
    }
    @Test void cutKeepsTheContentInTheClipboardAndSeveralStepsUndoTogether()throws Exception{
        var plugin=mock(dev.toka.worldedit.Main.class);var config=mock(cn.nukkit.utils.Config.class);
        when(config.getBoolean(anyString(),anyBoolean())).thenAnswer(call->call.getArgument(1));
        when(config.getInt(anyString(),anyInt())).thenAnswer(call->call.getArgument(1));
        when(plugin.getConfig()).thenReturn(config);when(plugin.getStreamingClipboard()).thenReturn(engine);when(plugin.getWorldEdits()).thenReturn(edits);
        Player player=mock(Player.class);when(player.getLevel()).thenReturn(level);
        var session=new EditSession(player);
        session.getSelection().setFirst(at(0,70,0));session.getSelection().setSecond(at(1,70,0));
        world.put("0,70,0",new BlockStone());world.put("1,70,0",new BlockDirt());
        try(var singleton=mockStatic(dev.toka.worldedit.Main.class)){
            singleton.when(dev.toka.worldedit.Main::get).thenReturn(plugin);
            new dev.toka.worldedit.command.BlockCommand(dev.toka.worldedit.command.BlockCommand.Kind.CUT).run(player,session,new String[0]);
            drain(()->session.undoSteps.size()==1 && id(1,0)==0);
            assertEquals(0,id(0,0));assertEquals(2,session.clipboard.size());
            finish(edits.set(session,at(0,70,0),at(1,70,0),new BlockGlass()));
            var replayed=EditApi.replay(session,false,5);
            drain(replayed::isDone);
            assertEquals(2,replayed.join().steps());assertEquals(4,replayed.join().blocks());
            assertEquals(1,id(0,0));assertEquals(3,id(1,0));
        }
    }
    private void drain(java.util.function.BooleanSupplier done)throws Exception{
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(20);
        while(!done.getAsBoolean() || !ticks.isEmpty()){
            assertTrue(System.nanoTime()<deadline);Runnable task=ticks.poll();
            if(task!=null)task.run();Thread.sleep(1);
        }
    }
    @Test void clearingHistoryForgetsOnlyThatOwner()throws Exception{
        var other=new EditSession(mock(Player.class),owner.getUndoHistory());
        finish(edits.set(owner,at(0,70,0),at(0,70,0),new BlockStone()));
        finish(edits.set(owner,at(1,70,0),at(1,70,0),new BlockStone()));
        finish(edits.set(other,at(2,70,0),at(2,70,0),new BlockStone()));
        assertEquals(2,owner.getUndoHistory().clear(owner));
        assertTrue(owner.undoSteps.isEmpty());assertEquals(1,other.undoSteps.size());
    }
    @Test void rotationCapturesAllSourcesBeforeClearingOverlapsAndRestoresOutsideDestination()throws Exception{
        world.put("1,70,0",new BlockStone());world.put("0,70,1",new BlockDirt());world.put("-1,70,0",new BlockGlass());
        Selection selected=new Selection();selected.setFirst(at(0,70,0));selected.setSecond(at(1,70,1));
        var work=edits.rotate(owner,at(0,70,0),selected,90);selected.setFirst(at(500,70,500));
        assertEquals(2,finish(work));assertEquals(1,id(0,1));assertEquals(3,id(-1,0));assertEquals(0,id(1,0));
        assertEquals(4,finish(engine.undo(owner,0)));assertEquals(1,id(1,0));assertEquals(3,id(0,1));assertEquals(20,id(-1,0));
    }
    @Test void partialRotationKeepsRecoveryForClearedAndWrittenCells()throws Exception{
        world.put("1,70,0",new BlockStone());world.put("0,70,1",new BlockDirt());world.put("-1,70,0",new BlockGlass());
        Selection selected=new Selection();selected.setFirst(at(0,70,0));selected.setSecond(at(1,70,1));failAt=3;
        var work=edits.rotate(owner,at(0,70,0),selected,90);assertThrows(CompletionException.class,()->finish(work));
        assertEquals(1,owner.undoSteps.size());failAt=Integer.MAX_VALUE;finish(engine.undo(owner,0));
        assertEquals(1,id(1,0));assertEquals(3,id(0,1));assertEquals(20,id(-1,0));
    }
    @Test void rotationTurnsFacingAndUndoRestoresNativeMetadata() throws Exception {
        Block stairs = new BlockStairsWood();
        stairs.setDamage(4);
        world.put("1,70,0", stairs);
        Selection selected = new Selection();
        selected.setFirst(at(1,70,0));
        selected.setSecond(at(1,70,0));

        assertEquals(1, finish(edits.rotate(owner, at(0,70,0), selected, 90)));
        assertEquals(6, world.get("0,70,1").getDamage());
        assertEquals(2, finish(engine.undo(owner,0)));
        assertEquals(4, world.get("1,70,0").getDamage());
        assertEquals(0, id(0,1));
    }
    @Test void tippingOverMovesBlocksAboutTheChosenLineAndTurnsStairsUpsideDown()throws Exception{
        BlockResolutionTest.initializeBlocks();
        world.put("0,71,0",new BlockStone());
        Block stairs=new BlockStairsWood();stairs.setDamage(0);world.put("0,70,0",stairs);
        Selection selected=new Selection();selected.setFirst(at(0,70,0));selected.setSecond(at(0,71,0));
        assertEquals(2,finish(edits.tilt(owner,at(0,70,0),selected,1,1)));
        assertEquals(1,world.get("0,70,1").getId());
        assertEquals(stairs.getId(),world.get("0,70,0").getId());
        finish(engine.undo(owner,0));
        assertEquals(1,world.get("0,71,0").getId());
        assertEquals(2,finish(edits.tilt(owner,at(0,70,0),selected,2,2)));
        assertEquals(1,world.get("0,69,0").getId());
        assertEquals(5,world.get("0,70,0").getDamage()); // upside down, east turned to west
        assertThrows(IllegalArgumentException.class,()->edits.tilt(owner,at(0,70,0),selected,3,1));
    }
    @Test void flipMirrorsPositionsAndFacingAndCanBeUndone()throws Exception{
        BlockResolutionTest.initializeBlocks();
        Block stairs=new BlockStairsWood();stairs.setDamage(0); // faces east
        world.put("0,70,0",stairs);world.put("2,70,0",new BlockDirt());world.put("1,70,0",new BlockStone());
        Selection selected=new Selection();selected.setFirst(at(0,70,0));selected.setSecond(at(2,70,0));
        assertEquals(3,finish(edits.flip(owner,selected,1)));
        assertEquals(3,world.get("0,70,0").getId());assertEquals(1,world.get("1,70,0").getId());
        assertEquals(stairs.getId(),world.get("2,70,0").getId());assertEquals(1,world.get("2,70,0").getDamage());
        finish(engine.undo(owner,0));
        assertEquals(stairs.getId(),world.get("0,70,0").getId());assertEquals(0,world.get("0,70,0").getDamage());
        assertEquals(3,world.get("2,70,0").getId());
        assertEquals(1,finish(edits.flip(owner,selected,2))>0?1:0);
        assertEquals(0,world.get("0,70,0").getDamage()); // east stays east when mirrored north-south
    }
    @Test void boundsLimitsAndShutdownDoNotLeaveBackgroundWorldWrites()throws Exception{
        assertThrows(IllegalArgumentException.class,()->edits.set(owner,at(0,70,0),at(100,100,100),new BlockStone()));
        assertThrows(IllegalArgumentException.class,()->edits.geometry(owner,at(0,319,0),2,new BlockStone(),true,false));
        var work=edits.set(owner,at(0,70,0),at(99,70,0),new BlockStone());engine.close();
        var failure=assertThrows(CompletionException.class,work::join);assertInstanceOf(CancellationException.class,failure.getCause());
        while(!ticks.isEmpty())ticks.remove().run();assertEquals(0,writes);
    }

    @Test void shutdownAfterPartialEditStopsAllRemainingWrites()throws Exception{
        var work=edits.set(owner,at(0,70,0),at(19,70,0),new BlockStone());
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(20);
        while(writes==0){assertTrue(System.nanoTime()<deadline);ticks.remove().run();Thread.sleep(1);}
        int before=writes;assertTrue(before<20);assertEquals(1,owner.undoSteps.size());
        engine.close();assertTrue(work.isCompletedExceptionally());
        while(!ticks.isEmpty())ticks.remove().run();assertEquals(before,writes);
    }

    @Test void ownerlessCompatibilityWallsCanBeRepeatedWithoutRetainedHistory()throws Exception{
        assertEquals(2,finish(edits.walls(null,at(0,70,0),at(0,71,0),new BlockStone())));
        assertEquals(2,finish(edits.walls(null,at(0,70,0),at(0,71,0),new BlockDirt())));
        assertTrue(owner.undoSteps.isEmpty());assertEquals(3,id(0,0));
    }

    @Test void cancelPartialEditStopsWritesAndPreservesUndo()throws Exception{
        var work=edits.set(owner,at(0,70,0),at(19,70,0),new BlockStone());
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(20);
        while(writes==0){assertTrue(System.nanoTime()<deadline);ticks.remove().run();Thread.sleep(1);}
        int before=writes;
        owner.getWorkProgress().requestCancellation();
        assertThrows(CompletionException.class,()->finish(work));assertEquals(before,writes);
        owner.getWorkProgress().resetCancellation();
        assertEquals(before,finish(engine.undo(owner,0)));
        for(int x=0;x<20;x++)assertEquals(0,id(x,0));
    }

    @Test void queuedCancellationDoesNotWaitForTheEarlierJob() {
        var first=edits.set(owner,at(0,70,0),at(19,70,0),new BlockStone());
        var other=new EditSession(mock(Player.class));
        var second=edits.set(other,at(30,70,0),at(39,70,0),new BlockStone());
        other.getWorkProgress().requestCancellation();ticks.remove().run();
        assertTrue(second.isCompletedExceptionally());assertFalse(first.isDone());assertEquals(0,writes);
    }

    @Test void rotationMovesSignNbtAndUndoRestoresOriginalText()throws Exception{
        Map<String,BlockEntity> tiles=new HashMap<>();
        java.util.function.Function<CompoundTag,BlockEntity> tile=tag->{
            var entity=mock(cn.nukkit.blockentity.BlockEntitySpawnable.class);entity.namedTag=tag.clone();
            when(entity.isBlockEntityValid()).thenReturn(true);
            doAnswer(call->{tiles.remove(key(new Vector3(tag.getInt("x"),tag.getInt("y"),tag.getInt("z"))));return null;}).when(entity).close();
            return entity;
        };
        var tag=new CompoundTag().putString("id","Sign").putInt("x",1).putInt("y",70).putInt("z",0).putString("Text","告示牌\n第二行");
        world.put("1,70,0",new BlockSignPost());tiles.put("1,70,0",tile.apply(tag));
        when(level.getBlockEntity(any(Vector3.class))).thenAnswer(call->{assertSame(server,Thread.currentThread());return tiles.get(key(call.getArgument(0)));});
        try(var factory=mockStatic(BlockEntity.class)){
            factory.when(()->BlockEntity.createBlockEntity(anyString(),nullable(cn.nukkit.level.format.FullChunk.class),any(CompoundTag.class))).thenAnswer(call->{
                assertSame(server,Thread.currentThread());CompoundTag data=call.getArgument(2);var created=tile.apply(data);
                tiles.put(key(new Vector3(data.getInt("x"),data.getInt("y"),data.getInt("z"))),created);return created;
            });
            Selection selected=new Selection();selected.setFirst(at(1,70,0));selected.setSecond(at(1,70,0));
            assertEquals(1,finish(edits.rotate(owner,at(0,70,0),selected,90)));
            assertFalse(tiles.containsKey("1,70,0"));assertEquals("告示牌\n第二行",tiles.get("0,70,1").namedTag.getString("Text"));
            assertEquals(1,tiles.get("0,70,1").namedTag.getInt("z"));
            assertEquals(2,finish(engine.undo(owner,0)));assertFalse(tiles.containsKey("0,70,1"));
            assertEquals("告示牌\n第二行",tiles.get("1,70,0").namedTag.getString("Text"));
        }
    }
}
