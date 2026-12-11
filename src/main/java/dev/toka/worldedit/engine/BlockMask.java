package dev.toka.worldedit.engine;

import cn.nukkit.block.Block;
import cn.nukkit.block.BlockLightBlock;
import dev.toka.worldedit.i18n.Messages;
import java.util.ArrayList;
import java.util.List;

/** Which blocks an edit or a count looks for: a comma list of blocks; {@code name:*} means any data. */
public final class BlockMask {
    private record Entry(int id, int data) { }

    /** Data value of an entry that stands for a whole liquid: still, flowing and every level. */
    private static final int LIQUID = -2;

    private final List<Entry> entries;
    private final Block single;

    private BlockMask(List<Entry> entries, Block single) {
        this.entries = entries;
        this.single = single;
    }

    public static BlockMask of(Block block) {
        return new BlockMask(List.of(new Entry(block.getId(), block.getDamage())), block.clone());
    }

    public static BlockMask parse(String input) {
        List<Entry> entries = new ArrayList<>();
        Block single = null;
        String[] names = input.split(",", -1);
        for (String name : names) {
            boolean anyData = name.endsWith(":*");
            Block block = BlockParser.parse(anyData ? name.substring(0, name.length() - 2) : name, null);
            if (block == null) throw new IllegalArgumentException(Messages.text("block.unknown", name));
            boolean plain = !anyData && !name.matches(".*:[0-9]+");
            int data = anyData ? -1 : block.getDamage();
            if ((anyData || plain) && liquid(block.getId()) != 0) data = LIQUID;
            entries.add(new Entry(block.getId(), data));
            if (names.length == 1 && !anyData) single = block;
        }
        return new BlockMask(List.copyOf(entries), single);
    }

    /** The block of a mask naming exactly one block state, otherwise null. */
    public Block single() { return single; }

    private static int liquid(int id) {
        if (id == Block.WATER || id == Block.STILL_WATER) return Block.WATER;
        return id == Block.LAVA || id == Block.STILL_LAVA ? Block.LAVA : 0;
    }

    /** Whether water in general was asked for, which includes water held inside other blocks. */
    public boolean wantsWater() {
        return entries.stream().anyMatch(entry -> entry.data == LIQUID && liquid(entry.id) == Block.WATER);
    }

    public boolean matches(Block actual) {
        for (Entry entry : entries) {
            if (entry.data == LIQUID && liquid(actual.getId()) == liquid(entry.id)) return true;
            // A light block's data is its brightness, so naming the block matches every level.
            if (entry.id == actual.getId()
                    && (entry.data < 0 || entry.data == actual.getDamage() || actual instanceof BlockLightBlock)) return true;
        }
        return false;
    }
}
