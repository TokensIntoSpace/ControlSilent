package dev.mysoft.quiet;

/** Compact remaining time and the next instant at which its text changes. */
final class Countdown {
    static final long MINUTE=60000L;
    final String chip;
    final long delay;
    Countdown(long left){
        if(left<=0){
            chip=null;
            delay=0;
            return;
        }
        // Count started minutes, so the initial selection stays visible for a minute.
        long minutes=1+(left-1)/MINUTE;
        if(minutes<=30){
            chip=minutes+"м";
            delay=left-(minutes-1)*MINUTE;
        }else{
            long hours=Math.max(1,minutes/60);
            chip=hours+"ч";
            long next=hours==1?30:hours*60-1;
            delay=left-next*MINUTE;
        }
    }
}
