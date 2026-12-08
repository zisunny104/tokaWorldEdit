package dev.toka.worldedit.command;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MoveCommandTest {
    @Test void countComesFirstAndTheRestInAnyOrder() {
        assertEquals(new MoveCommand.Arguments(3, null, false, false), MoveCommand.parse(new String[]{"3"}));
        assertEquals(new MoveCommand.Arguments(2, "up", true, true), MoveCommand.parse(new String[]{"2", "-s", "up", "-a"}));
        assertEquals(new MoveCommand.Arguments(1, null, true, true), MoveCommand.parse(new String[]{"1", "-as"}));
        for (String[] bad : new String[][]{{"0"}, {"-1"}, {"x"}, {"2", "up", "down"}})
            assertThrows(IllegalArgumentException.class, () -> MoveCommand.parse(bad));
    }
}
