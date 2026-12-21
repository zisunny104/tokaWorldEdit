package dev.toka.worldedit.schematic;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.FileAlreadyExistsException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SchematicRenameTest {
    @TempDir Path directory;
    private Schematic one(int id) { return new Schematic((short)1,(short)1,(short)1,new int[]{id},new int[]{0}); }

    @Test void renamePreservesTheFileBytesAndUpdatesTheList() throws Exception {
        SchematicStore store = new SchematicStore(directory.toFile());
        store.save(one(1),"house");
        byte[] before = Files.readAllBytes(directory.resolve("house.schem"));
        store.rename("house","新.house");
        assertFalse(store.exists("house"));
        assertEquals(java.util.List.of("新.house"),store.names());
        assertArrayEquals(before,Files.readAllBytes(directory.resolve("新.house.schem")));
        assertEquals(1,store.load("新.house").blocks()[0]);
    }

    @Test void occupiedDestinationAndInvalidNamesPreserveBothFiles() throws Exception {
        SchematicStore store = new SchematicStore(directory.toFile());
        store.save(one(1),"a"); store.save(one(2),"b");
        assertThrows(FileAlreadyExistsException.class,()->store.rename("a","b"));
        for(String name:new String[]{"../outside","/absolute","a/b",".."})
            assertThrows(java.io.IOException.class,()->store.rename("a",name));
        assertEquals(1,store.load("a").blocks()[0]); assertEquals(2,store.load("b").blocks()[0]);
    }
}
