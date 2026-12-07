package dev.toka.worldedit.preview;

import cn.nukkit.Player;
import cn.nukkit.level.Level;
import cn.nukkit.math.Vector3;
import dev.toka.worldedit.Main;
import dev.toka.worldedit.session.Selection;

/** Isolates optional presentation failures from successful world edits. */
public final class Previews {
    public static final String SELECTION="tokaworldedit:selection",PASTE="tokaworldedit:paste";
    private Previews() { }
    public record Bounds(int minX,int minY,int minZ,int maxX,int maxY,int maxZ) {
        public static Bounds include(Bounds old,Vector3 point) {
            int x=point.getFloorX(),y=point.getFloorY(),z=point.getFloorZ();
            return old==null?new Bounds(x,y,z,x,y,z):new Bounds(Math.min(old.minX,x),Math.min(old.minY,y),Math.min(old.minZ,z),Math.max(old.maxX,x),Math.max(old.maxY,y),Math.max(old.maxZ,z));
        }
    }
    private static void run(java.util.function.Consumer<Main> work) {
        var plugin=Main.get();if(plugin==null || plugin.getBoundingBoxes()==null)return;
        try { work.accept(plugin); }
        catch(RuntimeException | LinkageError error) { plugin.getLogger().warning("Bounding-box preview unavailable: "+error.getMessage()); }
    }
    public static void selection(Player player,Selection selection) {
        run(plugin->{
            if(selection==null || selection.getFirst()==null || selection.getSecond()==null ||
                    selection.getFirst().level!=selection.getSecond().level ||
                    !plugin.getConfig().getBoolean("bounding-boxes.selection-enabled",true)) {
                plugin.getBoundingBoxes().clearBox(player,SELECTION);return;
            }
            var a=selection.getFirst();var b=selection.getSecond();
            plugin.getBoundingBoxes().clearBox(player,SELECTION);
            plugin.getBoundingBoxes().showBox(player,a.level,a.getFloorX(),a.getFloorY(),a.getFloorZ(),b.getFloorX(),b.getFloorY(),b.getFloorZ(),SELECTION,
                    Math.max(0,plugin.getConfig().getInt("bounding-boxes.selection-seconds",0)));
        });
    }
    public static void pasted(Player player,Level level,Bounds bounds) {
        run(plugin->{
            plugin.getBoundingBoxes().clearBox(player,PASTE);
            int seconds=plugin.getConfig().getInt("bounding-boxes.paste-seconds",10);
            if(bounds!=null && seconds>0 && plugin.getConfig().getBoolean("bounding-boxes.paste-enabled",true))
                plugin.getBoundingBoxes().showBox(player,level,bounds.minX,bounds.minY,bounds.minZ,bounds.maxX,bounds.maxY,bounds.maxZ,PASTE,seconds);
        });
    }
    public static void clearPaste(Player player) { run(plugin->plugin.getBoundingBoxes().clearBox(player,PASTE)); }
    public static void clear(Player player) { run(plugin->plugin.getBoundingBoxes().clearAllBoxes(player)); }
    public static boolean isMarker(Player player,Vector3 position) {
        var plugin=Main.get();return plugin!=null && plugin.getBoundingBoxes()!=null && plugin.getBoundingBoxes().isMarker(player,position);
    }
}
