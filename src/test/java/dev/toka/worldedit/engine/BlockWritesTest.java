package dev.toka.worldedit.engine;

import cn.nukkit.Player;
import cn.nukkit.block.Block;
import cn.nukkit.block.BlockStone;
import cn.nukkit.level.Level;
import cn.nukkit.math.Vector3;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BlockWritesTest {
    private final Level level = mock(Level.class);
    private final Player viewer = mock(Player.class);
    private final Block stone = new BlockStone();
    private int quiet;

    @Test void fewChangesKeepOrdinaryUpdates() {
        BlockWrites writes = new BlockWrites((l, t, b) -> { quiet++; return true; });
        for (int i = 0; i < BlockWrites.PER_CHUNK; i++) writes.write(level, new Vector3(0, i, 0), stone);
        writes.flush(level);
        verify(level, times(BlockWrites.PER_CHUNK)).setBlock(any(Vector3.class), eq(stone), eq(false), eq(false));
        verify(level, never()).requestChunk(anyInt(), anyInt(), any());
        assertEquals(0, quiet);
    }

    @Test void largeChangeResendsItsChunkOnce() {
        when(level.getChunkPlayers(-1, 2)).thenReturn(Map.of(1, viewer));
        BlockWrites writes = new BlockWrites((l, t, b) -> { quiet++; return true; });
        for (int i = 0; i < BlockWrites.PER_CHUNK + 100; i++) writes.write(level, new Vector3(-5, i, 40), stone);
        writes.flush(level);
        writes.flush(level);
        assertEquals(100, quiet);
        verify(level, times(1)).requestChunk(-1, 2, viewer);
    }

    @Test void coreWithoutQuietWritesNeverResends() {
        BlockWrites writes = new BlockWrites(null);
        for (int i = 0; i < 1000; i++) writes.write(level, new Vector3(0, 0, 0), stone);
        writes.flush(level);
        verify(level, times(1000)).setBlock(any(Vector3.class), eq(stone), eq(false), eq(false));
        verify(level, never()).requestChunk(anyInt(), anyInt(), any());
    }

    @Test void alternatingChunksKeepIndependentThresholds() {
        BlockWrites writes = new BlockWrites((l, t, b) -> { quiet++; return true; });
        for (int i = 0; i < BlockWrites.PER_CHUNK; i++) {
            writes.write(level, new Vector3(-1, 0, 0), stone);
            writes.write(level, new Vector3(16, 0, 0), stone);
        }
        writes.write(level, new Vector3(-1, 0, 0), stone);
        assertEquals(1, quiet);
        verify(level, times(BlockWrites.PER_CHUNK * 2)).setBlock(any(Vector3.class), eq(stone), eq(false), eq(false));
        when(level.getChunkPlayers(-1, 0)).thenReturn(Map.of(1, viewer));
        writes.flush(level);
        verify(level).requestChunk(-1, 0, viewer);
        verify(level, never()).getChunkPlayers(1, 0);
    }

    @Test void flushRestartsThresholdEvenForTheLastChunk() {
        when(level.getChunkPlayers(0, 0)).thenReturn(Map.of());
        BlockWrites writes = new BlockWrites((l, t, b) -> { quiet++; return true; });
        Vector3 target = new Vector3();
        for (int i = 0; i < BlockWrites.PER_CHUNK + 1; i++) writes.write(level, target, stone);
        writes.flush(level);
        for (int i = 0; i < BlockWrites.PER_CHUNK; i++) writes.write(level, target, stone);
        assertEquals(1, quiet);
        verify(level, times(BlockWrites.PER_CHUNK * 2)).setBlock(any(Vector3.class), eq(stone), eq(false), eq(false));
    }

    @Test void failedQuietWriteCanBeRetriedAndOnlySuccessNeedsResend() {
        BlockWrites writes = new BlockWrites((l, t, b) -> ++quiet > 1);
        Vector3 target = new Vector3();
        for (int i = 0; i < BlockWrites.PER_CHUNK + 1; i++) writes.write(level, target, stone);
        verify(level, never()).getChunkPlayers(anyInt(), anyInt());
        writes.write(level, target, stone);
        when(level.getChunkPlayers(0, 0)).thenReturn(Map.of(1, viewer));
        writes.flush(level);
        assertEquals(2, quiet);
        verify(level).requestChunk(0, 0, viewer);
    }

    @Test void failedQuietWritesDoNotResendChunks() {
        BlockWrites writes = new BlockWrites((l, t, b) -> false);
        for (int i = 0; i < BlockWrites.PER_CHUNK + 100; i++) writes.write(level, new Vector3(), stone);
        writes.flush(level);
        verify(level, never()).getChunkPlayers(anyInt(), anyInt());
    }
}
