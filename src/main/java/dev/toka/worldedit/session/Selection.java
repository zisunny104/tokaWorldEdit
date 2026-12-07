package dev.toka.worldedit.session;

import cn.nukkit.level.Position;

/** Two corners picked by a player; either may still be unset. */
public class Selection {
    private Position first;
    private Position second;

    public Position getFirst() { return first; }
    public Position getSecond() { return second; }
    public void setFirst(Position point) { first = point; }
    public void setSecond(Position point) { second = point; }
    public boolean isComplete() { return first != null && second != null; }
    public void clear() { first = null; second = null; }
}
