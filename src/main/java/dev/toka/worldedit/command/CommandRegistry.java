package dev.toka.worldedit.command;

import dev.toka.worldedit.schematic.SchematicService;
import java.util.ArrayList;
import java.util.List;

public final class CommandRegistry {
    private CommandRegistry() { }

    public static List<EditCommand> create(SchematicService schematics) {
        HelpCommand help = new HelpCommand();
        List<EditCommand> commands = new ArrayList<>();
        commands.add(help);
        for (var action : SelectCommand.Action.values()) commands.add(new SelectCommand(action));
        for (var kind : BlockCommand.Kind.values()) commands.add(new BlockCommand(kind));
        for (var kind : FillCommand.Kind.values()) commands.add(new FillCommand(kind));
        for (var kind : ClipboardCommand.Kind.values()) commands.add(new ClipboardCommand(kind));
        for (var kind : SelectionCommand.Kind.values()) commands.add(new SelectionCommand(kind));
        for (var mode : WorkCommand.Mode.values()) commands.add(new WorkCommand(mode));
        for (var kind : QueryCommand.Kind.values()) commands.add(new QueryCommand(kind));
        for (var kind : ClearCommand.Kind.values()) commands.add(new ClearCommand(kind));
        commands.add(new MoveCommand());
        for (var kind : WaterCommand.Kind.values()) commands.add(new WaterCommand(kind));
        commands.addAll(List.of(new ToolCommand(), new StackCommand(), new SmoothCommand(), new GreenCommand(),
                new NaturalizeCommand(), new SchematicCommand(schematics), new ScheduleCommand()));
        commands.forEach(command -> command.setUsage(command.syntax()));
        help.list(commands);
        return List.copyOf(commands);
    }
}
