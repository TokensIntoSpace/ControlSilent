package dev.mysoft.quiet;

final class Logic {
    static final int[] MIN = {0,15,30,60,120,240,480,720};
    static final int SILENT=0, VIBRATE=1, NORMAL=2;
    static boolean offer(int old, int now, boolean interactive, boolean unlocked, boolean dndOff) {
        return (old==VIBRATE || old==NORMAL) && now==SILENT && interactive && unlocked && dndOff;
    }
    static boolean canRestore(int mode, int previous, boolean dndOff, long due, long now) {
        return due>0 && now>=due && mode==SILENT && (previous==VIBRATE || previous==NORMAL) && dndOff;
    }
    static int slot(float y, float top, float bottom) {
        return Math.round(Motion.position(y, top, bottom));
    }
    static String label(int i) {
        int m=MIN[i];
        return m==0 ? "∞" : m<60 ? m+" мин" : (m/60)+" ч";
    }
}
