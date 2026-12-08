package dev.toka.worldedit.command;

import cn.nukkit.Player;
import cn.nukkit.command.data.CommandParameter;
import cn.nukkit.command.data.CommandParamType;
import dev.toka.worldedit.session.EditSession;
import dev.toka.worldedit.Main;
import dev.toka.worldedit.i18n.Messages;
import dev.toka.worldedit.engine.SmoothOperation;
import java.util.*;

public final class SmoothCommand extends EditCommand {
    private final Set<UUID> busy=new HashSet<>();
    public SmoothCommand(){
        super("/smooth",Messages.text("smooth.description"));
        commandParameters.put("default",new CommandParameter[]{CommandParameter.newType("iterations",true,CommandParamType.INT)});
    }
    @Override public void run(Player player,EditSession data,String[] args){
        if(!data.hasSelection()){player.sendMessage(Messages.chat("selection.required"));return;}
        UUID id=player.getUniqueId();
        if(busy.contains(id)){player.sendMessage(Messages.chat("smooth.busy"));return;}
        try {
            if(args.length>1)throw new IllegalArgumentException(Messages.text("command.usage","//smooth [iterations]"));
            int iterations=args.length==0?1:Integer.parseInt(args[0]);
            Main plugin=Main.get();
            List<Integer> configured=plugin.getConfig().getIntegerList("smooth.terrain-ids");
            Set<Integer> terrain=new HashSet<>(configured.isEmpty()?List.of(1,2,3,12,13,24,48,80,82,110,159,172):configured);
            SmoothOperation work=new SmoothOperation(data,data.getSelection().getFirst(),data.getSelection().getSecond(),iterations,
                plugin.getConfig().getInt("smooth.max-iterations",10),plugin.getConfig().getInt("smooth.max-blocks",100000),
                plugin.getConfig().getInt("smooth.blocks-per-tick",65536),terrain,
                plugin.getConfig().getBoolean("smooth.underwater",true),plugin.getConfig().getInt("smooth.tick-millis",10),
                plugin.getWorldTasks()::schedule);
            busy.add(id);
            track(data, work.start()).whenComplete((count,error)->{
                busy.remove(id);
                player.sendMessage(error==null?Messages.chat("smooth.success",count):Messages.chat("smooth.failed",Messages.reason(error)));
            });
        }catch(RuntimeException e){player.sendMessage(Messages.chat("smooth.failed",Messages.reason(e)));}
    }
}
