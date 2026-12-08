package dev.toka.worldedit.command;

import cn.nukkit.Player;
import cn.nukkit.command.data.CommandParameter;
import cn.nukkit.command.data.CommandParamType;
import dev.toka.worldedit.session.EditSession;
import dev.toka.worldedit.Main;
import dev.toka.worldedit.engine.SurfaceOperation;
import java.util.*;

public final class GreenCommand extends SurfaceCommand {
    public GreenCommand(){
        super("green","green",false);setAliases(new String[]{"/green"});
        var radius=CommandParameter.newType("radius",true,CommandParamType.FLOAT);
        var height=CommandParameter.newType("height",true,CommandParamType.INT);
        var force=choice("coarse",false,"-f");
        commandParameters.put("default",new CommandParameter[]{radius,height,choice("coarse",true,"-f")});
        commandParameters.put("force",new CommandParameter[]{force,radius,height});
        commandParameters.put("radius-force",new CommandParameter[]{CommandParameter.newType("radius",CommandParamType.FLOAT),force,height});
    }
    public record Arguments(double radius,int height,boolean coarse){}
    public static Arguments parse(String[] args,double defaultRadius,int defaultHeight){
        List<String> numbers=new ArrayList<>();boolean coarse=false;
        for(String arg:args){if(arg.equals("-f")){if(coarse)throw new IllegalArgumentException(dev.toka.worldedit.i18n.Messages.text("error.duplicate-flag"));coarse=true;}else numbers.add(arg);}
        if(numbers.size()>2 || args.length>3)throw new IllegalArgumentException(dev.toka.worldedit.i18n.Messages.text("command.usage","/green [radius] [height] [-f]"));
        double radius=numbers.isEmpty()?defaultRadius:Double.parseDouble(numbers.get(0));
        int height=numbers.size()<2?defaultHeight:Integer.parseInt(numbers.get(1));
        if(!Double.isFinite(radius) || radius<1 || height<1)throw new IllegalArgumentException(dev.toka.worldedit.i18n.Messages.text("error.green-range"));
        return new Arguments(radius,height,coarse);
    }
    @Override SurfaceOperation operation(Player player,EditSession data,String[] args,Main plugin){
        var center=player.getPosition();var level=center.getLevel();
        var a=parse(args,plugin.getConfig().getDouble("surface.default-radius",10),Math.toIntExact((long)level.getMaxBlockY()-level.getMinBlockY()+1));
        return SurfaceOperation.green(data,center,a.radius(),a.height(),a.coarse(),plugin.getConfig().getInt("surface.max-radius",128),
            plugin.getConfig().getInt("surface.max-blocks",100000),plugin.getConfig().getInt("surface.max-checks",1000000),
            plugin.getConfig().getInt("surface.blocks-per-tick",65536),plugin.getWorldTasks()::schedule);
    }
}
