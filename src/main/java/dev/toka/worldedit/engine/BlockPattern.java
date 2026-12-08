package dev.toka.worldedit.engine;

import cn.nukkit.block.Block;
import dev.toka.worldedit.i18n.Messages;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;

/**
 * What an edit places: one block, a weighted mix such as {@code 50%stone,50%dirt}, or {@code name:*},
 * which keeps the data of the block being replaced (the facing of stairs, for instance).
 */
public final class BlockPattern {
    private static final int MAX_ENTRIES = 16, MAX_WEIGHT = 10000;
    private static final Pattern WEIGHTED = Pattern.compile("([0-9]{1,5})%(.+)");

    private final List<Block> blocks;
    private final int[] upTo;
    private final boolean keepData;
    private final long seed = ThreadLocalRandom.current().nextLong();

    private BlockPattern(List<Block> blocks, int[] upTo, boolean keepData) {
        this.blocks = blocks;
        this.upTo = upTo;
        this.keepData = keepData;
    }

    public static BlockPattern of(Block block) { return new BlockPattern(List.of(block.clone()), new int[]{1}, false); }

    public static BlockPattern parse(String input) {
        String[] entries = input.split(",", -1);
        if (entries.length > MAX_ENTRIES) throw invalid(input);
        List<Block> blocks = new ArrayList<>();
        int[] upTo = new int[entries.length];
        int total = 0;
        boolean keepData = false;
        for (int index = 0; index < entries.length; index++) {
            String name = entries[index];
            int weight = 1;
            var weighted = WEIGHTED.matcher(name);
            if (weighted.matches()) {
                weight = Integer.parseInt(weighted.group(1));
                name = weighted.group(2);
            }
            if (name.endsWith(":*")) {
                if (entries.length > 1) throw invalid(input);
                name = name.substring(0, name.length() - 2);
                keepData = true;
            }
            total += weight;
            if (weight < 1 || total > MAX_WEIGHT) throw invalid(input);
            Block block = BlockParser.parse(name, null);
            if (block == null) throw new IllegalArgumentException(Messages.text("block.unknown", name));
            blocks.add(block);
            upTo[index] = total;
        }
        return new BlockPattern(List.copyOf(blocks), upTo, keepData);
    }

    private static IllegalArgumentException invalid(String input) {
        return new IllegalArgumentException(Messages.text("pattern.invalid", input));
    }

    /** The only block of a plain pattern, otherwise null. */
    public Block single() { return blocks.size() == 1 && !keepData ? blocks.get(0) : null; }

    public boolean keepsData() { return keepData; }

    /**
     * The block for a position. A position always gets the same answer within one command.
     * Null when the data of {@code actual} does not exist for the new block: the cell is then left alone.
     */
    Block pick(int x, int y, int z, Block actual) {
        if (keepData) return BlockParser.withData(blocks.get(0).getId(), actual.getDamage());
        if (blocks.size() == 1) return blocks.get(0);
        long mixed = seed ^ x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L;
        mixed = (mixed ^ mixed >>> 30) * 0xBF58476D1CE4E5B9L;
        mixed = (mixed ^ mixed >>> 27) * 0x94D049BB133111EBL;
        int roll = (int) Math.floorMod(mixed ^ mixed >>> 31, (long) upTo[upTo.length - 1]);
        int index = 0;
        while (roll >= upTo[index]) index++;
        return blocks.get(index);
    }
}
