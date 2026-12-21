package dev.toka.worldedit.schematic;

import java.time.Instant;
import java.util.List;
import java.util.Arrays;
import java.nio.file.StandardCopyOption;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Path;
import dev.toka.worldedit.i18n.Messages;
import cn.nukkit.nbt.NBTIO;
import cn.nukkit.nbt.tag.CompoundTag;
import cn.nukkit.nbt.tag.IntTag;
import cn.nukkit.nbt.tag.ListTag;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Gzipped NBT files named {@code <name>.schem} in one folder. */
public class SchematicStore {
    /** Letters, digits, '_' and '-', with single dots between parts: never a path. */
    private static final Pattern NAME = Pattern.compile("[\\p{L}\\p{N}_\\-]+(\\.[\\p{L}\\p{N}_\\-]+)*");
    private final File folder;

    public SchematicStore(File folder) {
        this.folder = folder;
        folder.mkdirs();
    }

    private File file(String name) throws IOException {
        if (name == null || !NAME.matcher(name).matches()) throw new IOException(Messages.text("schematic.invalid-name", name));
        return new File(folder, name + ".schem");
    }

    public void save(Schematic schematic, String name) throws IOException {
        CompoundTag root = new CompoundTag()
                .putShort("Width", schematic.width())
                .putShort("Height", schematic.height())
                .putShort("Length", schematic.length())
                .putIntArray("BlockIds", schematic.blocks())
                .putIntArray("BlockData", schematic.data());
        if (schematic.secondaryIds() != null) {
            root.putIntArray("SecondaryBlockIds", schematic.secondaryIds());
            root.putIntArray("SecondaryBlockData", schematic.secondaryData());
        }
        ListTag<CompoundTag> entities = new ListTag<>("BlockEntities");
        new TreeMap<>(schematic.blockEntities()).forEach((index, tag) ->
                entities.add(new CompoundTag().putInt("Index", index).putCompound("Data", tag.clone())));
        root.putList(entities);
        Path target = file(name).toPath();
        // Written beside the target and renamed, so a failure keeps the previous file.
        Path draft = Files.createTempFile(folder.toPath(), "schem-", ".tmp");
        try {
            try (OutputStream out = new GZIPOutputStream(Files.newOutputStream(draft))) {
                NBTIO.write(root, out);
            }
            try { Files.move(draft, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException e) { Files.move(draft, target, StandardCopyOption.REPLACE_EXISTING); }
        } finally {
            Files.deleteIfExists(draft);
        }
    }

    public boolean exists(String name) throws IOException { return file(name).isFile(); }

    public boolean delete(String name) throws IOException { return Files.deleteIfExists(file(name).toPath()); }

    public void rename(String name, String replacement) throws IOException {
        Files.move(file(name).toPath(), file(replacement).toPath());
    }

    public record Info(int width, int height, int length, long blocks, int blockEntities, long bytes, Instant saved) { }

    /** {@code blocks} leaves air out. */
    public Info info(String name) throws IOException {
        Schematic schematic = load(name);
        Path file = file(name).toPath();
        return new Info(schematic.width(), schematic.height(), schematic.length(),
                Arrays.stream(schematic.blocks()).filter(id -> id != 0).count(), schematic.blockEntities().size(),
                Files.size(file), Files.getLastModifiedTime(file).toInstant());
    }

    /** Names of the saved files, sorted. */
    public List<String> names() {
        String[] files = folder.list((directory, file) -> file.endsWith(".schem"));
        if (files == null) return List.of();
        return Arrays.stream(files).map(file -> file.substring(0, file.length() - ".schem".length()))
                .filter(name -> NAME.matcher(name).matches()).sorted().toList();
    }

    public Schematic load(String name) throws IOException {
        CompoundTag root;
        try (InputStream in = new GZIPInputStream(Files.newInputStream(file(name).toPath()))) {
            root = NBTIO.read(in);
        }
        requirePair(root, "BlockIds", "BlockData");
        requirePair(root, "SecondaryBlockIds", "SecondaryBlockData");
        try {
            boolean layered = root.contains("SecondaryBlockIds");
            return new Schematic((short) root.getShort("Width"), (short) root.getShort("Height"), (short) root.getShort("Length"),
                    values(root, "BlockIds", "Blocks"), values(root, "BlockData", "Data"), entities(root),
                    layered ? root.getIntArray("SecondaryBlockIds") : null,
                    layered ? root.getIntArray("SecondaryBlockData") : null);
        } catch (IllegalArgumentException | ArithmeticException e) {
            throw new IOException(Messages.text("error.schematic-invalid", name), e);
        }
    }

    private static void requirePair(CompoundTag root, String first, String second) throws IOException {
        if (root.contains(first) != root.contains(second)) throw new IOException(Messages.text("error.schematic-invalid", first + "/" + second));
    }

    /** Older files stored unsigned bytes. */
    private static int[] values(CompoundTag root, String key, String byteKey) {
        if (root.contains(key)) return root.getIntArray(key);
        byte[] bytes = root.getByteArray(byteKey);
        int[] result = new int[bytes.length];
        for (int i = 0; i < bytes.length; i++) result[i] = Byte.toUnsignedInt(bytes[i]);
        return result;
    }

    private static Map<Integer, CompoundTag> entities(CompoundTag root) {
        Map<Integer, CompoundTag> result = new HashMap<>();
        if (!root.contains("BlockEntities")) return result;
        if (!(root.get("BlockEntities") instanceof ListTag<?> list)) throw new IllegalArgumentException("Block entities are not a list");
        for (Object element : list.getAll()) {
            if (!(element instanceof CompoundTag entry) || !(entry.get("Index") instanceof IntTag)
                    || !(entry.get("Data") instanceof CompoundTag tag))
                throw new IllegalArgumentException("Malformed block entity entry");
            if (result.put(entry.getInt("Index"), tag) != null) throw new IllegalArgumentException("Repeated block entity index");
        }
        return result;
    }
}
