package dev.toka.worldedit.command;

import cn.nukkit.Player;
import dev.toka.worldedit.i18n.Messages;
import dev.toka.worldedit.schematic.SchematicService;
import dev.toka.worldedit.session.EditSession;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import dev.toka.worldedit.engine.BlockBuffer;
import cn.nukkit.block.BlockStone;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SchematicCommandTest {
    private final SchematicService schematics = mock(SchematicService.class);
    private final Player player = mock(Player.class);
    private final SchematicCommand command = new SchematicCommand(schematics);

    @Test void anExistingFileIsNotOverwrittenWithoutTheFlag() throws IOException {
        when(schematics.exists("house")).thenReturn(true);
        command.run(player, new EditSession(player), new String[]{"save", "house"});
        verify(player).sendMessage(Messages.chat("schematic.exists", "house"));
        verify(schematics, never()).save(any(), anyString());
    }

    @Test void aMissingFileIsNamedAndNothingIsDeleted() throws IOException {
        command.run(player, new EditSession(player), new String[]{"delete", "nothing"});
        verify(player).sendMessage(Messages.chat("schematic.missing", "nothing"));
        verify(schematics, never()).delete(anyString());
    }

    @Test void loadingReplacesTheClipboardOnlyAfterSuccessfulPreparation() throws Exception {
        when(schematics.exists("house")).thenReturn(true);
        EditSession session = new EditSession(player);
        BlockBuffer previous = new BlockBuffer(); session.clipboard = previous;
        CompletableFuture<BlockBuffer> prepared = new CompletableFuture<>();
        when(schematics.loadClipboard(session,"house")).thenReturn(prepared);
        command.run(player,session,new String[]{"load","house"});
        assertSame(previous,session.clipboard);
        BlockBuffer loaded = new BlockBuffer(); loaded.blocks.add(new BlockStone());
        prepared.complete(loaded);
        assertSame(loaded,session.clipboard);
        verify(player).sendMessage(Messages.chat("schematic.loaded","house",1));
        verify(schematics,never()).load(any(),any(),anyString());
        assertTrue(command.queued(new String[]{"load","house"}));
    }

    @Test void failedLoadKeepsTheClipboard() throws Exception {
        when(schematics.exists("broken")).thenReturn(true);
        EditSession session = new EditSession(player);
        session.clipboard = new BlockBuffer(); BlockBuffer previous = session.clipboard;
        when(schematics.loadClipboard(session,"broken")).thenReturn(CompletableFuture.failedFuture(new IOException("broken")));
        command.run(player,session,new String[]{"load","broken"});
        assertSame(previous,session.clipboard);
    }

    @Test void renameRefreshesFileNameSuggestions() throws Exception {
        when(schematics.exists("old")).thenReturn(true);
        when(schematics.names()).thenReturn(List.of("new"));
        command.run(player,new EditSession(player),new String[]{"rename","old","new"});
        verify(schematics).rename("old","new");
        verify(player).sendMessage(Messages.chat("schematic.renamed","old","new"));
        assertEquals(List.of("new"),command.getCommandParameters("saved")[1].enumData.getValues());
    }

    @Test void renameDoesNotOfferAnOverwriteFlag() throws Exception {
        when(schematics.exists("old")).thenReturn(true);
        doThrow(new java.nio.file.FileAlreadyExistsException("new")).when(schematics).rename("old","new");
        command.run(player,new EditSession(player),new String[]{"rename","old","new"});
        verify(player).sendMessage(Messages.chat("schematic.rename-exists","new"));
    }
}
