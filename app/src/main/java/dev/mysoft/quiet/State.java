package dev.mysoft.quiet;

import android.app.*;
import android.content.*;
import android.media.AudioManager;
import android.provider.Settings;

final class State {
    static final String EXPIRE="dev.mysoft.quiet.EXPIRE";
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("quiet",0);}
    static long due(Context c){return prefs(c).getLong("due",0);}
    static boolean enabled(Context c){return prefs(c).getBoolean("on",false);}
    static int mode(Context c){return c.getSystemService(AudioManager.class).getRingerMode();}
    static boolean policy(Context c){return c.getSystemService(NotificationManager.class).isNotificationPolicyAccessGranted();}
    static boolean clear(Context c){return c.getSystemService(NotificationManager.class).getCurrentInterruptionFilter()==NotificationManager.INTERRUPTION_FILTER_ALL;}
    static boolean exact(Context c){return c.getSystemService(AlarmManager.class).canScheduleExactAlarms();}
    static boolean ready(Context c){return exact(c)&&policy(c)&&Settings.canDrawOverlays(c);}
    static PendingIntent alarm(Context c){
        return PendingIntent.getBroadcast(c,1,new Intent(c,Events.class).setAction(EXPIRE),PendingIntent.FLAG_IMMUTABLE);
    }
    static void cancel(Context c,String msg){
        c.getSystemService(AlarmManager.class).cancel(alarm(c));
        prefs(c).edit().remove("due").remove("old").remove(TimerNotice.HIDDEN).putString("status",msg).commit();
    }
    static boolean schedule(Context c,long t,int old){
        if(!enabled(c)||!ready(c)||mode(c)!=Logic.SILENT||!clear(c)) return false;
        try {
            c.getSystemService(AlarmManager.class).setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,t,alarm(c));
            if(prefs(c).edit().putLong("due",t).putInt("old",old).remove("status").commit()) return true;
        } catch(SecurityException ignored){}
        cancel(c,"Не удалось поставить таймер. Проверь разрешения.");
        return false;
    }
    static void finishTimer(Context c){
        long t=due(c);
        int old=prefs(c).getInt("old",-1);
        long now=System.currentTimeMillis();
        if(t<=0||t>now)return;
        if(!enabled(c)||!policy(c)||!Logic.canRestore(mode(c),old,clear(c),t,now)){
            cancel(c,"Таймер завершён. Режим не менялся.");
            return;
        }
        cancel(c,"Проверь режим звонка.");
        try{
            AudioManager a=c.getSystemService(AudioManager.class);
            if(a.getRingerMode()!=Logic.SILENT||!clear(c))return;
            a.setRingerMode(old);
            prefs(c).edit().putString("status",a.getRingerMode()==old ?
                (old==Logic.NORMAL?"Звук возвращён":"Вибрация возвращена") : "Android не вернул прежний режим.").apply();
        }catch(SecurityException ignored){}
    }
    static void reconcile(Context c){
        long t=due(c);
        if(t==0)return;
        if(!enabled(c)||!ready(c)||mode(c)!=Logic.SILENT||!clear(c)){
            cancel(c,"Таймер отменён. Режим не менялся.");
        } else if(t<=System.currentTimeMillis()) finishTimer(c);
        else schedule(c,t,prefs(c).getInt("old",Logic.NORMAL));
    }
}
