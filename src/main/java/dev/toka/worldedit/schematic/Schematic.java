package dev.toka.worldedit.schematic;

import cn.nukkit.nbt.tag.CompoundTag;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * A validated box of blocks, indexed x fastest, then z, then y. Secondary arrays are both
 * present or both null; a secondary id of -1 means that layer was not recorded.
 */
public record Schematic(short width, short height, short length, int[] blocks, int[] data,
                        Map<Integer, CompoundTag> blockEntities, int[] secondaryIds, int[] secondaryData) {
    public Schematic {
        int volume = volume(width, height, length);
        if (blocks.length != volume || data.length != volume)
            throw new IllegalArgumentException("Block arrays do not match the dimensions");
        for (int i = 0; i < volume; i++) {
            if (blocks[i] < 0 || data[i] < 0 || data[i] > 0xffff)
                throw new IllegalArgumentException("Bad block id or metadata at index " + i);
        }
        if ((secondaryIds == null) != (secondaryData == null))
            throw new IllegalArgumentException("Only one secondary layer array is present");
        if (secondaryIds != null) {
            if (secondaryIds.length != volume || secondaryData.length != volume)
                throw new IllegalArgumentException("Secondary arrays do not match the dimensions");
            for (int i = 0; i < volume; i++) {
                int id = secondaryIds[i], meta = secondaryData[i];
                if (id < -1 || meta < 0 || meta > 0xffff || id <= 0 && meta != 0)
                    throw new IllegalArgumentException("Bad secondary block at index " + i);
            }
        }
        Map<Integer, CompoundTag> tags = new HashMap<>();
        for (var entry : blockEntities.entrySet()) {
            Integer index = entry.getKey();
            CompoundTag tag = entry.getValue();
            if (index == null || index < 0 || index >= volume || tag == null || blocks[index] == 0 || tag.getString("id").isEmpty())
                throw new IllegalArgumentException("Bad block entity at index " + index);
            tags.put(index, tag.clone());
        }
        blockEntities = Collections.unmodifiableMap(tags);
    }

    public Schematic(short width, short height, short length, int[] blocks, int[] data) {
        this(width, height, length, blocks, data, Map.of(), null, null);
    }

    public Schematic(short width, short height, short length, int[] blocks, int[] data, Map<Integer, CompoundTag> blockEntities) {
        this(width, height, length, blocks, data, blockEntities, null, null);
    }

    public static int volume(int width, int height, int length) {
        for (int side : new int[]{width, height, length}) {
            if (side < 1 || side > Short.MAX_VALUE) throw new IllegalArgumentException("Bad schematic size " + side);
        }
        return Math.multiplyExact(Math.multiplyExact(width, height), length);
    }
}
