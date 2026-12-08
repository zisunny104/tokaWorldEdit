package dev.toka.worldedit.command;

import cn.nukkit.Player;
import dev.toka.worldedit.i18n.Messages;
import dev.toka.worldedit.schematic.SchematicService;
import dev.toka.worldedit.session.EditSession;
import java.io.IOException;
import org.junit.jupiter.api.Test;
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
}
