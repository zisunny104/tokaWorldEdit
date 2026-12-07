package dev.toka.worldedit;

import cn.nukkit.Player;
import cn.nukkit.plugin.PluginBase;
import dev.toka.worldedit.command.CommandRegistry;
import dev.toka.worldedit.engine.ClientNames;
import dev.toka.worldedit.engine.StreamingClipboard;
import dev.toka.worldedit.engine.TickBudget;
import dev.toka.worldedit.engine.UndoHistory;
import dev.toka.worldedit.engine.WorkTracker;
import dev.toka.worldedit.engine.WorldEdits;
import dev.toka.worldedit.engine.WorldTasks;
import dev.toka.worldedit.i18n.Messages;
import dev.toka.worldedit.preview.BoundingBoxes;
import dev.toka.worldedit.schematic.SchematicService;
import dev.toka.worldedit.schematic.SchematicStore;
import dev.toka.worldedit.session.EditSession;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public class Main extends PluginBase {
    /** Data folder of the plugin this one replaces; only its saved schematics are taken over. */
    private static final String PREVIOUS_FOLDER = "SWorldEdit";
    private static Main instance;

    private final Map<String, EditSession> sessions = new HashMap<>();
    private BoundingBoxes boundingBoxes;
    private StreamingClipboard streamingClipboard;
    private WorkTracker workTracker;
    private WorldTasks worldTasks;
    private UndoHistory undoHistory;
    private WorldEdits worldEdits;

    public static Main get() { return instance; }
    public BoundingBoxes getBoundingBoxes() { return boundingBoxes; }
    public StreamingClipboard getStreamingClipboard() { return streamingClipboard; }
    public WorkTracker getWorkTracker() { return workTracker; }
    public WorldTasks getWorldTasks() { return worldTasks; }
    public UndoHistory getUndoHistory() { return undoHistory; }
    public WorldEdits getWorldEdits() { return worldEdits; }

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        Messages.configure(getDataFolder().toPath(), getConfig().getString("language", "en_US"),
                message -> getLogger().warning(message));
        ClientNames.configure(getFile().toPath(), message -> getLogger().warning(message));
        takeOverSchematics(getDataFolder().toPath().resolveSibling(PREVIOUS_FOLDER), getDataFolder().toPath());

        worldTasks = new WorldTasks(task -> getServer().getScheduler().scheduleDelayedTask(this, task, 1));
        workTracker = new WorkTracker(worldTasks::schedule,
                (owner, message) -> {
                    Player player = owner.getPlayer();
                    if (player != null && player.isOnline()) player.sendMessage(message);
                },
                getConfig().getInt("progress.interval-seconds", 5), getConfig().getInt("editing.max-jobs", 4), System::nanoTime);
        streamingClipboard = new StreamingClipboard(streamingSettings(), worldTasks::schedule,
                level -> getServer().getLevel(level.getId()) == level);
        undoHistory = new UndoHistory(historySteps(), getConfig().getLong("history.max-memory-blocks", 100000),
                streamingClipboard::release);
        worldEdits = new WorldEdits(streamingClipboard, getConfig().getInt("editing.max-blocks", 50000000));
        boundingBoxes = new BoundingBoxes(this);

        getServer().getPluginManager().registerEvents(new WandListener(), this);
        var schematics = new SchematicService(new SchematicStore(getDataFolder()));
        for (var command : CommandRegistry.create(schematics)) {
            if (!getServer().getCommandMap().register("worldedit", command)) {
                getLogger().warning("Command /" + command.getName() + " conflicts with another plugin; fallback: /worldedit:" + command.getName());
            }
        }
    }

    private int historySteps() {
        return getConfig().getInt("history.max-steps", getConfig().getInt("clipboard.streaming.max-history", 10));
    }

    private StreamingClipboard.Settings streamingSettings() {
        var config = getConfig();
        return new StreamingClipboard.Settings(
                getDataFolder().toPath().resolve("clipboard-cache"),
                config.getInt("clipboard.streaming.max-blocks", 50000000),
                config.getInt("clipboard.blocks-per-tick", TickBudget.DEFAULT_BLOCKS),
                config.getInt("clipboard.streaming.page-cells", 2048),
                config.getInt("clipboard.streaming.max-states", 8192),
                config.getLong("clipboard.streaming.memory-bytes", 1048576),
                config.getLong("clipboard.streaming.disk-bytes", 1073741824),
                config.getLong("clipboard.streaming.reserve-bytes", 536870912),
                TimeUnit.MILLISECONDS.toNanos(config.getInt("clipboard.streaming.tick-millis", TickBudget.DEFAULT_MILLIS)),
                config.getInt("clipboard.streaming.max-jobs", 4),
                historySteps(),
                config.getInt("clipboard.streaming.max-stores", 128));
    }

    /** Copies, never moves: the old folder stays usable for a rollback. */
    private void takeOverSchematics(Path previous, Path current) {
        if (!Files.isDirectory(previous)) return;
        int copied = 0;
        try (DirectoryStream<Path> files = Files.newDirectoryStream(previous, "*.schem")) {
            Files.createDirectories(current);
            for (Path file : files) {
                Path target = current.resolve(file.getFileName().toString());
                if (Files.exists(target)) continue;
                Files.copy(file, target);
                copied++;
            }
        } catch (IOException e) {
            getLogger().warning("Cannot copy schematics from " + previous, e);
        }
        if (copied > 0) getLogger().info("Copied " + copied + " schematics from " + previous);
    }

    @Override
    public void onDisable() {
        if (workTracker != null) workTracker.close();
        if (worldTasks != null) worldTasks.close();
        if (undoHistory != null) undoHistory.close();
        if (streamingClipboard != null) streamingClipboard.close();
        if (boundingBoxes != null) boundingBoxes.close();
        sessions.clear();
    }

    public EditSession session(Player player) {
        EditSession session = sessions.computeIfAbsent(player.getName().toLowerCase(Locale.ROOT),
                name -> new EditSession(player, undoHistory));
        session.attach(player);
        return session;
    }
}
