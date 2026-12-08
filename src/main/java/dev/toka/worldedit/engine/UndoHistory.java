package dev.toka.worldedit.engine;

import dev.toka.worldedit.session.EditSession;
import java.util.*;
import java.util.function.Consumer;

/** Main-thread retention policy. Active recovery records stay pinned until their edit ends. */
public final class UndoHistory implements AutoCloseable {
    private record Entry(EditSession owner,BlockBuffer data){}
    private final int maxSteps;
    private final long maxMemoryBlocks;
    private final Consumer<BlockBuffer> release;
    private final List<Entry> entries=new ArrayList<>();
    private final Set<BlockBuffer> pinned=Collections.newSetFromMap(new IdentityHashMap<>());
    private boolean closed;
    public UndoHistory(int maxSteps,long maxMemoryBlocks,Consumer<BlockBuffer> release){
        if(maxSteps<1 || maxMemoryBlocks<1)throw new IllegalArgumentException("Invalid history limits");
        this.maxSteps=maxSteps;this.maxMemoryBlocks=maxMemoryBlocks;this.release=release;
    }
    public void checkMemoryRecord(long count){
        if(count>maxMemoryBlocks)throw new IllegalArgumentException("Recovery needs "+count+" in-memory blocks; history.max-memory-blocks="+maxMemoryBlocks);
    }
    public void add(EditSession owner,BlockBuffer data){
        for (BlockBuffer redo : List.copyOf(owner.redoSteps)) {
            remove(new Entry(owner, redo));
        }
        add(owner, data, false);
    }

    void replayed(EditSession owner, BlockBuffer source, BlockBuffer inverse, boolean redo) {
        if (source.paged == null) remove(new Entry(owner, source));
        else {
            owner.undoSteps.remove(source);
            owner.redoSteps.remove(source);
            sweep(); // The streaming engine releases its source after the reader closes.
        }
        if (inverse != null) add(owner, inverse, !redo);
        completed(owner);
    }

    /** Forgets the owner's finished steps and returns how many there were. */
    public int clear(EditSession owner){
        sweep();
        int removed=0;
        for(Entry entry:List.copyOf(entries))if(entry.owner==owner && !pinned.contains(entry.data)){remove(entry);removed++;}
        return removed;
    }

    private void add(EditSession owner, BlockBuffer data, boolean redo) {
        if(closed)throw new IllegalStateException("Undo history is closed");
        sweep();(redo ? owner.redoSteps : owner.undoSteps).add(data);entries.add(new Entry(owner,data));pinned.add(data);trim(data);
    }
    public void completed(EditSession owner){
        BlockBuffer newest=null;
        for(Entry entry:entries)if(entry.owner==owner){pinned.remove(entry.data);newest=entry.data;}
        sweep();trim(newest);
    }
    private void sweep(){entries.removeIf(entry->{boolean removed=!entry.owner.undoSteps.contains(entry.data) && !entry.owner.redoSteps.contains(entry.data);if(removed)pinned.remove(entry.data);return removed;});}
    private long memory(){long count=0;for(Entry entry:entries)if(entry.data.paged==null)count+=entry.data.blocks.size();return count;}
    private void remove(Entry entry){entries.remove(entry);entry.owner.undoSteps.remove(entry.data);entry.owner.redoSteps.remove(entry.data);pinned.remove(entry.data);release.accept(entry.data);}
    private void trim(BlockBuffer newest){
        for(Entry entry:List.copyOf(entries))if(entry.owner.undoSteps.size()+entry.owner.redoSteps.size()>maxSteps && !pinned.contains(entry.data) && entry.data!=newest)remove(entry);
        while(memory()>maxMemoryBlocks){
            Entry oldest=entries.stream().filter(entry->entry.data.paged==null && entry.data!=newest && !pinned.contains(entry.data)).findFirst().orElse(null);
            if(oldest==null)break; // Temporary excess is bounded by admitted jobs; never discard a live recovery record.
            remove(oldest);
        }
    }
    @Override public void close(){
        if(closed)return;closed=true;
        for(Entry entry:List.copyOf(entries))remove(entry);
    }
}
