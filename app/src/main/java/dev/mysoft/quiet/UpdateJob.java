package dev.mysoft.quiet;

import android.app.*;
import android.app.job.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import java.io.IOException;
import java.util.concurrent.TimeUnit;

/** Android schedules this only after the user opts in. Independent of ringer monitoring. */
public final class UpdateJob extends JobService {
    private static final int JOB=108, NOTICE=3;
    private static final String CHANNEL="updates";
    private JobParameters current;

    static long installed(Context c) {
        try{return c.getPackageManager().getPackageInfo(c.getPackageName(),0).getLongVersionCode();}
        catch(PackageManager.NameNotFoundException impossible){throw new IllegalStateException(impossible);}
    }
    static boolean enabled(Context c){
        return c.getSystemService(JobScheduler.class).getPendingJob(JOB)!=null;
    }
    static void enable(Context c,boolean on){
        JobScheduler scheduler=c.getSystemService(JobScheduler.class);
        if(!on){
            scheduler.cancel(JOB);
            c.getSystemService(NotificationManager.class).cancel(NOTICE);
            return;
        }
        JobInfo job=new JobInfo.Builder(JOB,new ComponentName(c,UpdateJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(TimeUnit.DAYS.toMillis(1)).setPersisted(true).build();
        if(scheduler.schedule(job)!=JobScheduler.RESULT_SUCCESS)throw new IllegalStateException();
    }

    @Override public boolean onStartJob(JobParameters params){
        current=params;
        Handler main=new Handler(Looper.getMainLooper());
        new Thread(()->{
            Release release=null;
            try{release=Release.latest();}catch(IOException|RuntimeException ignored){}
            final Release result=release;
            main.post(()->{
                if(current!=params)return;
                current=null;
                try{
                    if(result!=null && result.newerThan(installed(this)) && enabled(this))
                        notifyAvailable(result);
                }catch(SecurityException ignored){
                    // The user can revoke notification access at any time.
                }finally{jobFinished(params,false);}
            });
        },"ControlSilent-update").start();
        return true;
    }
    @Override public boolean onStopJob(JobParameters params){
        if(current==params)current=null;
        return false;
    }
    private void notifyAvailable(Release r){
        NotificationManager manager=getSystemService(NotificationManager.class);
        if(!manager.areNotificationsEnabled() || State.prefs(this).getInt("notifiedBuild",0)>=r.code)return;
        manager.createNotificationChannel(new NotificationChannel(CHANNEL,"Обновления",NotificationManager.IMPORTANCE_LOW));
        if(manager.getNotificationChannel(CHANNEL).getImportance()==NotificationManager.IMPORTANCE_NONE)return;
        Intent open=new Intent(this,Main.class).setAction(Main.CHECK_UPDATE);
        PendingIntent tap=PendingIntent.getActivity(this,NOTICE,open,
                PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        manager.notify(NOTICE,new Notification.Builder(this,CHANNEL)
                .setSmallIcon(R.drawable.bell_off)
                .setContentTitle("Доступна ControlSilent "+r.version)
                .setContentText("Нажми, чтобы проверить версию и скачать APK.")
                .setContentIntent(tap).setAutoCancel(true).build());
        State.prefs(this).edit().putInt("notifiedBuild",r.code).apply();
    }
}
