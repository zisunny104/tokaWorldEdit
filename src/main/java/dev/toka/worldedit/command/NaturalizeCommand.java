package dev.toka.worldedit.command;

import cn.nukkit.Player;
import dev.toka.worldedit.session.EditSession;
import dev.toka.worldedit.Main;
import dev.toka.worldedit.engine.SurfaceOperation;

public final class NaturalizeCommand extends SurfaceCommand {
    public NaturalizeCommand(){super("/naturalize","naturalize",true);}
    @Override SurfaceOperation operation(Player player,EditSession data,String[] args,Main plugin){
        if(args.length!=0)throw new IllegalArgumentException(dev.toka.worldedit.i18n.Messages.text("command.usage","//naturalize"));
        return SurfaceOperation.naturalize(data,data.getSelection().getFirst(),data.getSelection().getSecond(),
            plugin.getConfig().getInt("surface.max-blocks",100000),plugin.getConfig().getInt("surface.max-checks",1000000),
            plugin.getConfig().getInt("surface.blocks-per-tick",65536),plugin.getWorldTasks()::schedule);
    }
}
