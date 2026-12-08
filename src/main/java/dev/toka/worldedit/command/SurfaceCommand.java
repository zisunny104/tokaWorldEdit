package dev.toka.worldedit.command;

import cn.nukkit.Player;
import dev.toka.worldedit.session.EditSession;
import dev.toka.worldedit.Main;
import dev.toka.worldedit.i18n.Messages;
import dev.toka.worldedit.engine.SurfaceOperation;
import java.util.*;

abstract class SurfaceCommand extends EditCommand {
    private final Set<UUID> busy=new HashSet<>();
    private final String kind;
    private final boolean selectionRequired;
    SurfaceCommand(String name,String kind,boolean selectionRequired){super(name,Messages.text(kind+".description"));this.kind=kind;this.selectionRequired=selectionRequired;}
    abstract SurfaceOperation operation(Player player,EditSession data,String[] args,Main plugin);
    @Override public final void run(Player player,EditSession data,String[] args){
        if(selectionRequired && !data.hasSelection()){
            player.sendMessage(Messages.chat("selection.required"));return;
        }
        UUID id=player.getUniqueId();
        if(busy.contains(id)){player.sendMessage(Messages.chat("surface.busy"));return;}
        try{
            SurfaceOperation work=operation(player,data,args,Main.get());
            busy.add(id);
            track(data, work.start()).whenComplete((count,error)->{
                busy.remove(id);
                player.sendMessage(error==null?Messages.chat(kind+".success",count):Messages.chat("surface.failed",Messages.reason(error)));
            });
        }catch(RuntimeException e){player.sendMessage(Messages.chat("surface.failed",Messages.reason(e)));}
    }
}
