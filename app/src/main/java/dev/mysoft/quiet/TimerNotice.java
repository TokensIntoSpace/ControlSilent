package dev.mysoft.quiet;

import android.app.*;
import android.content.*;
import android.os.*;

final class TimerNotice {
    static final String CHANNEL="timer";
    static final String SERVICE_CHANNEL="monitor";
    static final String GUIDE="offerServiceGuide";
    static final String SHOW="showChip";
    static final int TIMER_ID=1, SERVICE_ID=2;
    static boolean wanted(Context c){
        return State.prefs(c).getBoolean(SHOW,true);
    }
    static void setWanted(Context c,boolean value){
        SharedPreferences.Editor editor=State.prefs(c).edit().putBoolean(SHOW,value);
        if(value)editor.remove(HIDDEN);
        editor.apply();
    }
    static boolean hidden(Context c,long due){
        return due>0 && State.prefs(c).getLong(HIDDEN,0)==due;
    }
    static final String DISMISS="dev.mysoft.quiet.HIDE_COUNTDOWN";
    static final String HIDDEN="hiddenDue";
    // Public Notification.EXTRA_REQUEST_PROMOTED_ONGOING, also usable with compileSdk 36.
    static final String PROMOTE="android.requestPromotedOngoing";

    static void createChannel(NotificationManager manager){
        NotificationChannel ch=new NotificationChannel(CHANNEL,"Состояние таймера",NotificationManager.IMPORTANCE_LOW);
        ch.setShowBadge(false);
        manager.createNotificationChannel(ch);
        NotificationChannel idle=new NotificationChannel(SERVICE_CHANNEL,"Фоновая служба",NotificationManager.IMPORTANCE_LOW);
        idle.setDescription("Когда плашка таймера не отображается");
        idle.setShowBadge(false);
        idle.setSound(null,null);
        idle.enableVibration(false);
        manager.createNotificationChannel(idle);
    }
    static boolean enabled(NotificationManager n){
        if(!n.areNotificationsEnabled())return false;
        NotificationChannel channel=n.getNotificationChannel(CHANNEL);
        return channel==null || channel.getImportance()!=NotificationManager.IMPORTANCE_NONE;
    }
    static boolean canPromote(NotificationManager n){
        if(Build.VERSION.SDK_INT<36)return false;
        try{return n.canPostPromotedNotifications();}
        catch(SecurityException e){return false;}
    }
    static Notification build(Context c,long due,String chip,boolean promote){
        PendingIntent open=PendingIntent.getActivity(c,0,new Intent(c,Main.class),PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b=new Notification.Builder(c,chip==null?SERVICE_CHANNEL:CHANNEL)
            .setSmallIcon(chip==null?R.drawable.clock:R.drawable.bell_off).setContentTitle("ControlSilent")
            .setShowWhen(false).setOngoing(chip!=null).setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(open);
        if(chip==null)return b.setContentText("Служба включена").build();
        // SystemUI ticks this chronometer locally. The status chip keeps its own short text.
        b.setContentText("Без звука")
            .setWhen(due).setShowWhen(true)
            .setUsesChronometer(true).setChronometerCountDown(true);
        Intent dismissed=new Intent(c,Events.class).setAction(DISMISS)
            .setData(android.net.Uri.parse("quiet:timer/"+due)).putExtra("due",due);
        b.setDeleteIntent(PendingIntent.getBroadcast(c,2,dismissed,PendingIntent.FLAG_IMMUTABLE));
        if(Build.VERSION.SDK_INT>=36 && promote){
            b.setShortCriticalText(chip);
            Bundle extras=new Bundle();
            extras.putBoolean(PROMOTE,true);
            b.addExtras(extras);
        }
        Notification result=b.build();
        // The initial Android 16 framework used the older colorized FGS format.
        // Only try it on that release if the modern notification failed its check.
        if(promote && Build.VERSION.SDK_INT==36
                && !result.hasPromotableCharacteristics()){
            Notification legacy=b.setColorized(true).build();
            if(legacy.hasPromotableCharacteristics())result=legacy;
        }
        return result;
    }
}
