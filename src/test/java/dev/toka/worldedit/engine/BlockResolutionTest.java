package dev.toka.worldedit.engine;

import cn.nukkit.block.Block;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BlockResolutionTest {
    @BeforeAll static void initializeBlocks() throws Exception { try { Block.class.getMethod("init").invoke(null); } catch (NoSuchMethodException ignored) { Object registry = Class.forName("cn.nukkit.registry.Registries").getField("BLOCK").get(null); registry.getClass().getMethod("init").invoke(registry); } }
    @Test void namespacedAndLegacyNamesAgree() {
        assertEquals(1, BlockParser.parse("minecraft:stone", null).getId());
        assertEquals(1, BlockParser.parse("STONE", null).getId());
        assertEquals(0, BlockParser.parse("minecraft:air", null).getId());
        assertEquals(0, BlockParser.parse("air", null).getId());
    }
    @Test void newerRegisteredBlocksUseCoreIds() {
        for (String name : new String[]{"cherry_planks", "copper_bulb"}) {
            Block block = BlockParser.parse("minecraft:" + name, null);
            assertNotNull(block, name);
            assertTrue(block.getId() > 255, name);
        }
    }
    @Test void preservesExplicitMetadata() {
        Block raw = Block.get(5, 2);
        Block parsed = BlockParser.parse("5:2", null);
        if (raw.getDamage() != 2 || raw.getClass().getSimpleName().equals("BlockUnknown")) {
            assertNull(parsed); // Flattened cores cannot represent this legacy variant.
        } else {
            assertNotNull(parsed);
            assertEquals(2, parsed.getDamage());
            assertEquals(2, BlockParser.parse("minecraft:planks:2", null).getDamage());
        }
    }
    @Test void invalidInputsDoNotBecomeAirOrDisableResolution() {
        for (String input : new String[]{"", "minecraft:missing_block", "-1", "1:-1", "1:65536", "2147483647", "stone:bad", "other:stone"}) {
            assertNull(BlockParser.parse(input, null), input);
        }
        assertNotNull(BlockParser.parse("minecraft:stone", null));
    }
}



