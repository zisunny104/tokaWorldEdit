package dev.toka.worldedit.command;

import cn.nukkit.Player;
import cn.nukkit.level.Level;
import cn.nukkit.level.Position;
import dev.toka.worldedit.session.EditSession;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class QueuedStanceTest {
    private final Level level = mock(Level.class), elsewhere = mock(Level.class);
    private final Player player = mock(Player.class);

    @Test void queuedWorkActsFromWhereItWasTypedAndThenFollowsThePlayerAgain() {
        when(player.getLevel()).thenReturn(level);
        player.x = 5;
        var session = new EditSession(player);
        var typed = session.stance();
        player.x = 50;
        session.withStance(typed, () -> assertEquals(5, session.stance().at().x));
        assertEquals(50, session.stance().at().x);
    }

    @Test void aSelectionInAnotherWorldIsNotEdited() {
        when(player.getLevel()).thenReturn(level);
        var session = new EditSession(player);
        session.getSelection().setFirst(new Position(0, 70, 0, elsewhere));
        session.getSelection().setSecond(new Position(1, 70, 1, elsewhere));
        assertFalse(EditCommand.requireSelection(player, session));
        session.getSelection().setFirst(new Position(0, 70, 0, level));
        session.getSelection().setSecond(new Position(1, 70, 1, level));
        assertTrue(EditCommand.requireSelection(player, session));
    }
}
