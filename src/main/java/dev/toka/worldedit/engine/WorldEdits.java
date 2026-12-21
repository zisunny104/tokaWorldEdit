package dev.toka.worldedit.engine;

import dev.toka.worldedit.session.Selection;
import cn.nukkit.block.Block;
import cn.nukkit.level.*;
import cn.nukkit.math.Vector3;
import dev.toka.worldedit.session.EditSession;
import dev.toka.worldedit.i18n.Messages;
import java.util.concurrent.CompletableFuture;
import java.util.function.*;

/** Existing editing semantics, with bounded server-thread planning and disk-backed recovery. */
public final class WorldEdits {
    private final StreamingClipboard engine;
    private final int limit;
    public WorldEdits(StreamingClipboard engine,int limit){if(limit<1)throw new IllegalArgumentException("editing.max-blocks must be positive");this.engine=engine;this.limit=limit;}
    private long count(SelectionBounds bounds){
        if(bounds.volume().compareTo(java.math.BigInteger.valueOf(limit))>0)throw new IllegalArgumentException(Messages.text("editing.limit",bounds.volume(),limit));
        return bounds.volume().longValueExact();
    }
    private CompletableFuture<Integer> paint(EditSession owner,Level level,SelectionBounds bounds,long scans,IntFunction<Vector3> points,Predicate<Vector3> filter,BlockPattern pattern){
        return paint(owner,level,bounds,scans,points,filter,pattern,new int[1]);
    }
    /** {@code skipped[0]} counts cells whose data the new block does not have. */
    private CompletableFuture<Integer> paint(EditSession owner,Level level,SelectionBounds bounds,long scans,IntFunction<Vector3> points,Predicate<Vector3> filter,BlockPattern pattern,int[] skipped){
        return engine.edit(owner==null?new EditSession(null):owner,level,bounds,scans,limit,new StreamingClipboard.Planner(){
            final java.util.Map<Long,Integer> states=new java.util.HashMap<>();
            @Override public PagedClipboard.Cell cell(int index,PagedClipboard.Palette palette){
                Vector3 point=points.apply(index);if(!filter.test(point))return null;
                int x=point.getFloorX(),y=point.getFloorY(),z=point.getFloorZ();
                Block block=pattern.pick(x,y,z,pattern.keepsData()?level.getBlock(point):null);
                if(block==null){skipped[0]++;return null;}
                int state=states.computeIfAbsent((long)block.getId()<<32|block.getDamage(),key->palette.capture(block.clone()));
                // As when placing by hand: a waterloggable block put into water keeps it.
                Block water=block.getWaterloggingType()==Block.WaterloggingType.NO_WATERLOGGING?null:BlockLayers.heldWater(level,point);
                return new PagedClipboard.Cell(x,y,z,state,null,false,water==null?BlockLayers.EMPTY:palette.captureWorld(water,true));
            }
        },owner!=null);
    }
    /** Refuses a selection over editing.max-blocks before any other work is started on it. */
    public void requireWithinLimit(Position first,Position second){count(SelectionBounds.of(first,second));}
    static Vector3 scanChunkPoint(SelectionBounds bounds, int index) {
        long height = bounds.height();
        long stripeSize = height * bounds.length();
        long nominalX = bounds.minX() + index / stripeSize;
        long chunkX = nominalX & ~15L;
        long firstX = Math.max(bounds.minX(), chunkX);
        long width = Math.min(bounds.maxX(), chunkX + 15) - firstX + 1;
        long inStripe = index - (firstX - bounds.minX()) * stripeSize;
        long nominalZ = bounds.minZ() + inStripe / (width * height);
        long chunkZ = nominalZ & ~15L;
        long firstZ = Math.max(bounds.minZ(), chunkZ);
        long depth = Math.min(bounds.maxZ(), chunkZ + 15) - firstZ + 1;
        long inChunk = inStripe - (firstZ - bounds.minZ()) * width * height;
        return new Vector3(firstX + inChunk % width, bounds.minY() + inChunk / (width * depth),
                firstZ + inChunk / width % depth);
    }

    public CompletableFuture<Integer> set(EditSession owner,Position first,Position second,Block value){
        return set(owner,first,second,BlockPattern.of(value));
    }
    public CompletableFuture<Integer> set(EditSession owner,Position first,Position second,BlockPattern pattern){
        var bounds=SelectionBounds.of(first,second);
        return paint(owner,first.level,bounds,count(bounds),index->scanChunkPoint(bounds,index),point->true,pattern);
    }
    public CompletableFuture<Integer> replace(EditSession owner,Position first,Position second,Block from,Block to){
        return replace(owner,first,second,from==null?null:BlockMask.of(from),BlockPattern.of(to),new int[1]);
    }
    /** A null mask replaces everything. */
    public CompletableFuture<Integer> replace(EditSession owner,Position first,Position second,BlockMask from,BlockPattern to,int[] skipped){
        var bounds=SelectionBounds.of(first,second);Level level=first.level;
        return paint(owner,level,bounds,count(bounds),index->scanChunkPoint(bounds,index),
                point->from==null || from.matches(level.getBlock(point)),to,skipped);
    }
    public CompletableFuture<Integer> walls(EditSession owner,Position first,Position second,Block value){
        return box(owner,first,second,BlockPattern.of(value),false);
    }
    public CompletableFuture<Integer> walls(EditSession owner,Position first,Position second,BlockPattern pattern){
        return box(owner,first,second,pattern,false);
    }
    /** Walls, floor and ceiling. */
    public CompletableFuture<Integer> faces(EditSession owner,Position first,Position second,BlockPattern pattern){
        return box(owner,first,second,pattern,true);
    }
    private CompletableFuture<Integer> box(EditSession owner,Position first,Position second,BlockPattern pattern,boolean lids){
        var bounds=SelectionBounds.of(first,second);long w=bounds.width(),l=bounds.length();
        long perimeter=w==1?l:l==1?w:2*w+2*l-4;
        long sides=Math.multiplyExact(perimeter,bounds.height());
        long interior=lids?Math.max(0,w-2)*Math.max(0,l-2):0;
        long scans=Math.addExact(sides,interior*(bounds.height()>1?2:1));
        return paint(owner,first.level,bounds,scans,index->{
            if(index>=sides){
                long lid=index-sides,cell=lid%interior;
                return new Vector3(bounds.minX()+1+cell%(w-2),lid<interior?bounds.minY():bounds.maxY(),bounds.minZ()+1+cell/(w-2));
            }
            long offset=index%perimeter;int y=Math.toIntExact(bounds.minY()+index/perimeter),x,z;
            if(w==1){x=bounds.minX();z=Math.toIntExact(bounds.minZ()+offset);}
            else if(l==1){x=Math.toIntExact(bounds.minX()+offset);z=bounds.minZ();}
            else if(offset<w){x=Math.toIntExact(bounds.minX()+offset);z=bounds.minZ();}
            else if((offset-=w)<w){x=Math.toIntExact(bounds.minX()+offset);z=bounds.maxZ();}
            else if((offset-=w)<l-2){x=bounds.minX();z=Math.toIntExact(bounds.minZ()+1+offset);}
            else{x=bounds.maxX();z=Math.toIntExact(bounds.minZ()+1+offset-(l-2));}
            return new Vector3(x,y,z);
        },point->true,pattern);
    }
    /** Clears (or fills) the inside of the selection, leaving a shell {@code thickness} blocks thick. */
    public CompletableFuture<Integer> hollow(EditSession owner,Position first,Position second,int thickness,BlockPattern pattern){
        if(thickness<1)throw new IllegalArgumentException(Messages.text("edit.hollow.thickness"));
        var b=SelectionBounds.of(first,second);long t=thickness;
        if(b.width()<=2*t || b.height()<=2*t || b.length()<=2*t)throw new IllegalArgumentException(Messages.text("edit.hollow.small"));
        int n=thickness;
        return set(owner,new Position(b.minX()+n,b.minY()+n,b.minZ()+n,first.level),new Position(b.maxX()-n,b.maxY()-n,b.maxZ()-n,first.level),pattern);
    }
    /** Puts the pattern on top of the highest block of every column of the selection, inside it. */
    public CompletableFuture<Integer> overlay(EditSession owner,Position first,Position second,BlockPattern pattern){
        var bounds=SelectionBounds.of(first,second);Level level=first.level;
        count(bounds);
        long w=bounds.width();
        return paint(owner,level,bounds,w*bounds.length(),index->{
            int x=Math.toIntExact(bounds.minX()+index%w),z=Math.toIntExact(bounds.minZ()+index/w);
            int y=bounds.maxY();
            while(y>=bounds.minY() && level.getBlock(new Vector3(x,y,z)).getId()==0)y--;
            return new Vector3(x,y<bounds.minY()?bounds.minY()-1:y+1,z);
        },point->point.getFloorY()>=bounds.minY() && point.getFloorY()<=bounds.maxY(),pattern);
    }
    /** Adds water to every selected block that can hold it, or takes all water out of the selection. */
    public CompletableFuture<Integer> water(EditSession owner,Position first,Position second,boolean fill){
        var bounds=SelectionBounds.of(first,second);
        count(bounds);
        return engine.water(owner,first.level,bounds,fill,limit);
    }
    /** Moves the selected blocks; the cells they leave become air. */
    public CompletableFuture<Integer> move(EditSession owner,Position first,Position second,int dx,int dy,int dz,boolean skipAir){
        var bounds=SelectionBounds.of(first,second);
        return engine.move(owner,first.level,bounds,dx,dy,dz,!skipAir,limit);
    }
    public CompletableFuture<Integer> geometry(EditSession owner,Position center,int radius,Block value,boolean sphere,boolean hollow){
        return geometry(owner,center,radius,BlockPattern.of(value),sphere,hollow);
    }
    public CompletableFuture<Integer> geometry(EditSession owner,Position center,int radius,BlockPattern pattern,boolean sphere,boolean hollow){
        return geometry(owner,center,radius,1,pattern,sphere,hollow);
    }
    public CompletableFuture<Integer> geometry(EditSession owner,Position center,int radius,int height,BlockPattern pattern,boolean sphere,boolean hollow){
        if(radius<1)throw new IllegalArgumentException("Radius must be positive");
        if(height==0 || sphere && height!=1)throw new IllegalArgumentException("Invalid shape height");
        int x=center.getFloorX(),y=center.getFloorY(),z=center.getFloorZ();
        int end=sphere?y:Math.toIntExact((long)y+height-(height>0?1:-1));
        var bounds=new SelectionBounds(Math.subtractExact(x,radius),sphere?Math.subtractExact(y,radius):Math.min(y,end),Math.subtractExact(z,radius),
                Math.addExact(x,radius),sphere?Math.addExact(y,radius):Math.max(y,end),Math.addExact(z,radius));
        long outer=(long)radius*radius,inner=(long)(radius-1)*(radius-1);
        return paint(owner,center.level,bounds,count(bounds),index->StreamingClipboard.scanPoint(bounds,index),point->{
            long dx=(long)point.getFloorX()-x,dy=(long)point.getFloorY()-y,dz=(long)point.getFloorZ()-z;
            long squared=dx*dx+(sphere?dy*dy:0)+dz*dz;
            return squared<=outer && (!hollow || squared>inner);
        },pattern);
    }
    /** Turns the selected blocks over about a line through the centre point: axis 1 is x, axis 2 is z. */
    public CompletableFuture<Integer> tilt(EditSession owner,Position center,Selection selection,int axis,int quarters){
        var bounds=SelectionBounds.of(selection.getFirst(),selection.getSecond());
        if(center.level!=selection.getFirst().level)throw new IllegalArgumentException(Messages.text("error.same-world"));
        if((axis!=1 && axis!=2) || quarters<1 || quarters>3)throw new IllegalArgumentException("Rotation must be 90, 180 or 270 degrees about x or z");
        return engine.tilt(owner,center.level,bounds,center.getFloorX(),center.getFloorY(),center.getFloorZ(),axis,quarters,limit);
    }
    /** Mirrors the selected blocks inside the selection; {@code axis} 1 swaps east and west, 2 swaps north and south. */
    public CompletableFuture<Integer> flip(EditSession owner,Selection selection,int axis){
        var bounds=SelectionBounds.of(selection.getFirst(),selection.getSecond());
        if(axis!=1 && axis!=2)throw new IllegalArgumentException("Unknown mirror axis");
        return engine.flip(owner,selection.getFirst().level,bounds,axis,limit);
    }
    public CompletableFuture<Integer> rotate(EditSession owner,Position center,Selection selection,int degrees){
        var bounds=SelectionBounds.of(selection.getFirst(),selection.getSecond());
        if(center.level!=selection.getFirst().level)throw new IllegalArgumentException(Messages.text("error.same-world"));
        if(degrees<0 || degrees>360)throw new IllegalArgumentException("Rotation must be between 0 and 360 degrees");
        return engine.rotate(owner,center.level,bounds,center.getFloorX(),center.getFloorZ(),degrees%360,limit);
    }
}
