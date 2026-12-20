package net.quantum.armor;

/** Rising-edge double-crouch recognizer; holding crouch cannot retrigger it. */
public final class GestureToggle {
    public static final long WINDOW=15;
    private boolean previous, primed;
    private long first;
    public boolean tick(boolean down, long now) {
        boolean rising=down&&!previous; previous=down;
        if(primed&&now-first>WINDOW)primed=false;
        if(!rising)return false;
        if(primed&&now>first&&now-first<=WINDOW){primed=false;return true;}
        primed=true;first=now;return false;
    }
    public static double progress(double from, boolean deployed, double elapsedTicks, double durationTicks){
        double f=Math.max(0,Math.min(1,from));
        double move=Math.max(0,elapsedTicks)/Math.max(1,durationTicks);
        return deployed?Math.min(1,f+move):Math.max(0,f-move);
    }
}
