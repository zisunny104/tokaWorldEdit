package dev.toka.worldedit.schematic;

import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SchematicNameTest {
    @TempDir Path folder;
    private final Schematic one = new Schematic((short) 1, (short) 1, (short) 1, new int[]{1}, new int[]{0});

    @Test void namesCannotLeaveTheFolder() {
        var store = new SchematicStore(folder.resolve("data").toFile());
        for (String name : new String[]{"../x", "..", "a/b", "a\b", ".hidden", "", "C:x"}) {
            assertThrows(IOException.class, () -> store.save(one, name), name);
            assertThrows(IOException.class, () -> store.load(name), name);
        }
    }

    @Test void savedFilesAreListedAndDeletedAndOverwritingLeavesNoDraft() throws IOException {
        var store = new SchematicStore(folder.toFile());
        store.save(one, "b");
        store.save(one, "a");
        store.save(one, "a");
        assertEquals(java.util.List.of("a", "b"), store.names());
        assertTrue(store.exists("a"));
        assertTrue(store.delete("a"));
        assertFalse(store.delete("a"));
        assertFalse(store.exists("a"));
        try (var files = java.nio.file.Files.list(folder)) { assertEquals(1, files.count()); }
    }

    @Test void ordinaryNamesRoundTrip() throws IOException {
        var store = new SchematicStore(folder.toFile());
        for (String name : new String[]{"house", "station-2", "v1.2", "車站_A"}) {
            store.save(one, name);
            assertEquals(1, store.load(name).blocks()[0], name);
        }
    }
}
