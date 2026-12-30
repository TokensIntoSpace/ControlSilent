package dev.mysoft.quiet;
import android.content.*;

public class Events extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i){
        if(!State.enabled(c))return;
        if(TimerNotice.DISMISS.equals(i.getAction())){
            long due=i.getLongExtra("due",0);
            if(due>System.currentTimeMillis() && due==State.due(c) && TimerNotice.wanted(c))
                State.prefs(c).edit().putLong(TimerNotice.HIDDEN,due).apply();
            return;
        }
        if(State.EXPIRE.equals(i.getAction())){
            State.finishTimer(c);
            return;
        }
        if(Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())||Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())){
            State.reconcile(c);
            if(State.ready(c))try{
                c.startForegroundService(new Intent(c,Monitor.class));
            } catch(IllegalStateException | SecurityException ex){
                State.prefs(c).edit().putBoolean("on",false).apply();
                State.cancel(c,"Запусти утилиту заново.");
            }
        }
    }
}
