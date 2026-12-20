package net.quantum.armor;

/** Rising-edge double-crouch recognizer; holding crouch cannot retrigger it. */
public final class GestureToggle {
    public static final long WINDOW=15;
    /** Minimum ticks between two toggles even for very short clips. */
    public static final long MIN_COOLDOWN=10;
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
    /** 0.1.2: a new toggle is accepted only once the previous transition has finished
     * (no spamming the special clip back and forth). */
    public static boolean canToggle(boolean hasPrevious, long sinceLastToggle, int durationTicks){
        if(!hasPrevious||sinceLastToggle<0)return true;
        return sinceLastToggle>=Math.max(MIN_COOLDOWN,durationTicks);
    }
}
