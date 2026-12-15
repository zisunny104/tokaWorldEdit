package dev.toka.worldedit.engine;

import cn.nukkit.block.Block;
import cn.nukkit.block.BlockDoor;
import cn.nukkit.block.BlockStairs;
import cn.nukkit.block.BlockTrapdoor;
import cn.nukkit.nbt.NBTIO;
import cn.nukkit.nbt.tag.CompoundTag;
import cn.nukkit.nbt.tag.ListTag;
import cn.nukkit.nbt.tag.Tag;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/** Rotate directional state using the running core's legacy metadata mappings. */
final class BlockRotation {
    private static final int MAX_PALETTE_BYTES = 16 * 1024 * 1024;
    private static final int[] STAIRS = {2, 3, 1, 0}; // E, W, S, N
    private static final int[] FACING = {0, 1, 5, 4, 2, 3}; // down, up, N, S, W, E
    private static final int[] RAIL = {1, 0, 5, 4, 2, 3, 7, 8, 9, 6};
    private static final Map<String, String> CLOCKWISE = Map.of(
            "north", "east", "east", "south", "south", "west", "west", "north");
    private static BlockRotation cached;

    private record Legacy(int id, int damage) {}
    private record State(int id, String name, Map<String, Object> properties) {}

    private final Map<Legacy, int[]> rotated;
    /** Per block state: the data after mirroring across x (index 0) or z (index 1). */
    private final Map<Legacy, int[]> mirrored;

    /** Per block state: the data after 1, 2 and 3 quarter turns about x (indexes 0-2) or z (indexes 3-5). */
    private final Map<Legacy, int[]> tilted;

    private BlockRotation(Map<Legacy, int[]> rotated) { this(rotated, Map.of(), Map.of()); }

    private BlockRotation(Map<Legacy, int[]> rotated, Map<Legacy, int[]> mirrored, Map<Legacy, int[]> tilted) {
        this.rotated = rotated;
        this.mirrored = mirrored;
        this.tilted = tilted;
    }

    static synchronized BlockRotation load() throws IOException {
        if (cached != null) return cached;
        try (var raw = Block.class.getClassLoader().getResourceAsStream("runtime_block_states.dat")) {
            if (raw == null) return cached = new BlockRotation(Map.of());
            try (var input = new GZIPInputStream(raw)) {
                byte[] palette = input.readNBytes(MAX_PALETTE_BYTES + 1);
                if (palette.length > MAX_PALETTE_BYTES) throw new IOException("Core block palette exceeds size limit");
                // Some Nukkit readers assume a single input read fills the requested string bytes.
                return cached = fromPalette(NBTIO.readTag(new ByteArrayInputStream(palette), ByteOrder.BIG_ENDIAN, false));
            }
        }
    }

    private static BlockRotation fromPalette(Tag root) {
        if (!(root instanceof ListTag<?> list)) return new BlockRotation(Map.of());
        Map<Legacy, State> states = new HashMap<>();
        Map<State, Integer> metadata = new HashMap<>();
        for (Tag tag : list.getAll()) {
            if (!(tag instanceof CompoundTag entry) || !entry.contains("id") || !entry.contains("data")) continue;
            int id = entry.getInt("id");
            int damage = entry.getShort("data");
            Map<String, Object> properties = new HashMap<>();
            entry.getCompound("states").getTags().forEach((name, value) -> properties.put(name, value.parseValue()));
            State state = new State(id, entry.getString("name"), properties);
            Legacy key = new Legacy(id, damage);
            if (entry.getBoolean("stateOverload")) states.putIfAbsent(key, state);
            else states.put(key, state);
        }
        states.forEach((legacy, state) -> metadata.merge(state, legacy.damage(),
                (first, second) -> preferredMetadata(state, first, second)));
        Map<Legacy, int[]> rotations = new HashMap<>();
        states.forEach((legacy, state) -> {
            State next = clockwise(state);
            if (state.equals(next)) return;
            int[] turns = new int[3];
            for (int i = 0; i < turns.length; i++) {
                turns[i] = next.equals(state) ? legacy.damage() : metadata.getOrDefault(next, legacy.damage());
                next = clockwise(next);
            }
            rotations.put(legacy, turns);
        });
        Map<Legacy, int[]> mirrors = new HashMap<>();
        states.forEach((legacy, state) -> {
            State across = mirror(state, 1), along = mirror(state, 2);
            if (state.equals(across) && state.equals(along)) return;
            mirrors.put(legacy, new int[]{state.equals(across) ? legacy.damage() : metadata.getOrDefault(across, legacy.damage()),
                    state.equals(along) ? legacy.damage() : metadata.getOrDefault(along, legacy.damage())});
        });
        Map<Legacy, int[]> tilts = new HashMap<>();
        states.forEach((legacy, state) -> {
            int[] data = new int[6];
            boolean changed = false;
            for (int i = 0; i < data.length; i++) {
                State next = tilt(state, i / 3 + 1, i % 3 + 1);
                data[i] = state.equals(next) ? legacy.damage() : metadata.getOrDefault(next, legacy.damage());
                changed |= data[i] != legacy.damage();
            }
            if (changed) tilts.put(legacy, data);
        });
        return new BlockRotation(rotations, mirrors, tilts);
    }

    /** The data after turning the block over; axis 1 turns about x, axis 2 about z, in quarter turns. */
    int tilt(Block block, int axis, int quarters) {
        int damage = block.getDamage();
        if (block instanceof BlockStairs || block instanceof BlockTrapdoor) {
            if (quarters != 2) return damage;
            int facing = damage & 3; // E, W, S, N
            if (axis == 1 && facing >= 2 || axis == 2 && facing < 2) facing ^= 1;
            return (damage & ~3) | facing | ((damage & 4) ^ 4);
        }
        int[] choices = tilted.get(new Legacy(block.getId(), damage));
        return choices == null ? damage : choices[(axis - 1) * 3 + quarters - 1];
    }

    /** Only what is certain: pillar direction and the up/down and facing of a half turn; the rest stays. */
    private static State tilt(State state, int axis, int quarters) {
        Map<String, Object> properties = new HashMap<>(state.properties());
        state.properties().forEach((key, property) -> {
            if (property instanceof String value) {
                String result = value;
                if (key.equals("pillar_axis")) {
                    if ((quarters & 1) == 1) result = axis == 1 ? (value.equals("y") ? "z" : value.equals("z") ? "y" : value)
                            : (value.equals("y") ? "x" : value.equals("x") ? "y" : value);
                } else if (quarters == 2 && (key.equals("minecraft:cardinal_direction") || key.equals("minecraft:facing_direction"))) {
                    result = mirrorSide(value, axis == 1 ? 2 : 1);
                }
                if (!value.equals(result)) properties.put(key, result);
            } else if (property instanceof Integer value && quarters == 2) {
                int result = switch (key) {
                    case "upside_down_bit" -> value ^ 1;
                    case "weirdo_direction" -> axis == 1 && value >= 2 && value < 4 || axis == 2 && value < 2 ? value ^ 1 : value;
                    case "facing_direction" -> value < 2 || axis == 1 && (value == 2 || value == 3) || axis == 2 && (value == 4 || value == 5) ? value ^ 1 : value;
                    default -> value;
                };
                if (value != result) properties.put(key, result);
            }
        });
        return new State(state.id(), state.name(), properties);
    }

    /** The data of the block as seen in a mirror; axis 1 swaps east and west, axis 2 swaps north and south. */
    int mirror(Block block, int axis) {
        int damage = block.getDamage();
        if (block instanceof BlockStairs || block instanceof BlockTrapdoor) {
            int facing = damage & 3; // E, W, S, N
            if (axis == 1 && facing < 2 || axis == 2 && facing >= 2) facing ^= 1;
            return (damage & ~3) | facing;
        }
        if (block instanceof BlockDoor) {
            if ((damage & 8) != 0) return damage ^ 1; // The hinge moves to the other side.
            int facing = damage & 3; // E, S, W, N
            if (axis == 1 ? (facing & 1) == 0 : (facing & 1) == 1) facing ^= 2;
            return (damage & ~3) | facing;
        }
        int[] choices = mirrored.get(new Legacy(block.getId(), damage));
        return choices == null ? damage : choices[axis - 1];
    }

    private static State mirror(State state, int axis) {
        Map<String, Object> properties = new HashMap<>(state.properties());
        boolean door = state.name().endsWith("_door");
        state.properties().forEach((key, property) -> {
            if (property instanceof Integer value) {
                int result = switch (key) {
                    case "direction" -> door ? (axis == 1 ? (value & 1) == 0 : (value & 1) == 1) ? value ^ 2 : value
                            : (axis == 1 ? (value & 1) == 1 : (value & 1) == 0) ? value ^ 2 : value;
                    case "weirdo_direction" -> axis == 1 && value < 2 || axis == 2 && value >= 2 && value < 4 ? value ^ 1 : value;
                    case "facing_direction" -> axis == 1 && (value == 4 || value == 5) || axis == 2 && (value == 2 || value == 3) ? value ^ 1 : value;
                    case "ground_sign_direction" -> axis == 1 ? (16 - value) & 15 : (8 - value) & 15;
                    case "rail_direction" -> mirrorRail(value, axis);
                    case "vine_direction_bits" -> swapBits(value, axis == 1 ? 2 : 1, axis == 1 ? 8 : 4);
                    case "multi_face_direction_bits" -> axis == 1 ? swapBits(value, 16, 32) : swapBits(value, 4, 8);
                    case "door_hinge_bit" -> Integer.valueOf(1).equals(state.properties().get("upper_block_bit")) ? value ^ 1 : value;
                    default -> value;
                };
                if (value != result) properties.put(key, result);
            } else if (property instanceof String value) {
                String result = switch (key) {
                    case "minecraft:cardinal_direction", "minecraft:facing_direction", "torch_facing_direction" -> mirrorSide(value, axis);
                    case "lever_direction", "orientation" -> mirrorOrientation(value, axis);
                    default -> value;
                };
                if (!value.equals(result)) properties.put(key, result);
            }
        });
        return new State(state.id(), state.name(), properties);
    }

    private static int mirrorRail(int shape, int axis) {
        return switch (shape) {
            case 2 -> axis == 1 ? 3 : 2;
            case 3 -> axis == 1 ? 2 : 3;
            case 4 -> axis == 2 ? 5 : 4;
            case 5 -> axis == 2 ? 4 : 5;
            case 6 -> axis == 1 ? 7 : 9;
            case 7 -> axis == 1 ? 6 : 8;
            case 8 -> axis == 1 ? 9 : 7;
            case 9 -> axis == 1 ? 8 : 6;
            default -> shape;
        };
    }

    private static int swapBits(int value, int first, int second) {
        boolean a = (value & first) != 0, b = (value & second) != 0;
        return a == b ? value : value ^ first ^ second;
    }

    private static String mirrorSide(String value, int axis) {
        if (axis == 1) return value.equals("east") ? "west" : value.equals("west") ? "east" : value;
        return value.equals("north") ? "south" : value.equals("south") ? "north" : value;
    }

    private static String mirrorOrientation(String value, int axis) {
        if (value.endsWith("_east_west") || value.endsWith("_north_south")) return value; // An axis, not a side.
        String[] parts = value.split("_");
        for (int i = 0; i < parts.length; i++) parts[i] = mirrorSide(parts[i], axis);
        return String.join("_", parts);
    }

    int damage(Block block, int turns) {
        int damage = block.getDamage();
        if (turns == 0) return damage;
        // The core also generates corner bits for stairs outside the shipped palette.
        if (block instanceof BlockStairs || block instanceof BlockTrapdoor) {
            int facing = damage & 3;
            for (int i = 0; i < turns; i++) facing = STAIRS[facing];
            return (damage & ~3) | facing;
        }
        // A legacy door stores the hinge in the upper half and the facing in the lower half.
        if (block instanceof BlockDoor) {
            return (damage & 8) == 0 ? (damage & ~3) | ((damage + turns) & 3) : damage;
        }
        int[] choices = rotated.get(new Legacy(block.getId(), damage));
        return choices == null ? damage : choices[turns - 1];
    }

    private static int preferredMetadata(State state, int first, int second) {
        // Several unused metadata values alias north on chests and furnaces.
        // Prefer the actual legacy face index when the palette has that mapping.
        Object direction = state.properties().get("minecraft:cardinal_direction");
        int face = direction instanceof String value ? switch (value) {
            case "north" -> 2;
            case "south" -> 3;
            case "west" -> 4;
            case "east" -> 5;
            default -> -1;
        } : -1;
        if (first == face || second == face) return face;
        return Math.min(first, second);
    }

    private static State clockwise(State state) {
        Map<String, Object> properties = new HashMap<>(state.properties());
        state.properties().forEach((key, property) -> {
            if (property instanceof Integer value) {
                int rotatedValue = switch (key) {
                    case "direction", "coral_direction" -> (value + 1) & 3;
                    case "weirdo_direction" -> lookup(STAIRS, value);
                    case "facing_direction" -> lookup(FACING, value);
                    case "ground_sign_direction" -> (value + 4) & 15;
                    case "rail_direction" -> lookup(RAIL, value);
                    case "vine_direction_bits" -> ((value << 1) | (value >> 3)) & 15;
                    case "multi_face_direction_bits" -> rotateFaces(value);
                    case "coral_fan_direction" -> value ^ 1;
                    default -> value;
                };
                if (value != rotatedValue) properties.put(key, rotatedValue);
            } else if (property instanceof String value) {
                String rotatedValue = switch (key) {
                    case "minecraft:cardinal_direction", "minecraft:facing_direction",
                         "torch_facing_direction" -> CLOCKWISE.getOrDefault(value, value);
                    case "pillar_axis", "portal_axis" -> value.equals("x") ? "z" : value.equals("z") ? "x" : value;
                    case "lever_direction", "orientation" -> rotateOrientation(value);
                    default -> value;
                };
                if (!value.equals(rotatedValue)) properties.put(key, rotatedValue);
            }
        });
        return new State(state.id(), state.name(), properties);
    }

    private static int lookup(int[] values, int index) {
        return index >= 0 && index < values.length ? values[index] : index;
    }

    private static int rotateFaces(int bits) {
        int result = bits & ~0x3c;
        for (int face = 2; face < FACING.length; face++) {
            if ((bits & (1 << face)) != 0) result |= 1 << FACING[face];
        }
        return result;
    }

    private static String rotateOrientation(String value) {
        if (value.endsWith("_east_west")) return value.replace("_east_west", "_north_south");
        if (value.endsWith("_north_south")) return value.replace("_north_south", "_east_west");
        String[] parts = value.split("_");
        for (int i = 0; i < parts.length; i++) parts[i] = CLOCKWISE.getOrDefault(parts[i], parts[i]);
        return String.join("_", parts);
    }
}
