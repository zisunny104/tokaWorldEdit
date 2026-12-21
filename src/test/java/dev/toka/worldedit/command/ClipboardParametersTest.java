package dev.toka.worldedit.command;

import cn.nukkit.Player;
import cn.nukkit.level.Level;
import cn.nukkit.math.Vector3;
import dev.toka.worldedit.engine.BlockBuffer;
import dev.toka.worldedit.session.EditSession;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ClipboardParametersTest {
    @Test void pasteAcceptsExistingFlagsAndOriginalPositionCombinations() {
        for (String flags : new String[]{"", "-a", "-s", "-as", "-sa", "-o", "-ao", "-os", "-aso", "-soa"})
            assertTrue(ClipboardCommand.validPasteFlags(flags), flags);
        for (String flags : new String[]{"-", "-aa", "-oo", "-asoo", "-x", "o", "-A", "-a -o"})
            assertFalse(ClipboardCommand.validPasteFlags(flags), flags);
    }

    @Test void originalPositionUsesCapturedCoordinatesInTheCurrentWorld() {
        Player player = mock(Player.class);
        Level world = mock(Level.class);
        when(player.getLevel()).thenReturn(world);
        player.x = 100; player.y = 80; player.z = 200;
        EditSession session = new EditSession(player);
        session.clipboard = new BlockBuffer();
        Vector3 origin = new Vector3(-10.5, 70.9, 30.1);
        session.clipboard.setOrigin(origin);
        origin.x = 999;
        session.clipboard.origin().x = 888;
        var at = ClipboardCommand.pastePosition(session, true);
        assertEquals(-11, at.getFloorX()); assertEquals(70, at.getFloorY()); assertEquals(30, at.getFloorZ());
        assertSame(world, at.level);
        assertEquals(100, ClipboardCommand.pastePosition(session, false).getFloorX());
    }

    @Test void loadedFilesWithoutAnOriginRejectOnlyTheOriginalPositionFlag() {
        Player player = mock(Player.class);
        when(player.getLevel()).thenReturn(mock(Level.class));
        EditSession session = new EditSession(player);
        session.clipboard = new BlockBuffer();
        assertNotNull(ClipboardCommand.pastePosition(session, false));
        assertThrows(IllegalArgumentException.class, () -> ClipboardCommand.pastePosition(session, true));
    }
}
