package dev.mysoft.quiet;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.hardware.input.InputManager;
import android.media.AudioManager;
import android.os.*;
import android.view.*;
import android.view.accessibility.AccessibilityManager;
import android.widget.Toast;

public class Monitor extends Service {
    static boolean alive;
    private int last;
    private WindowManager wm;
    private Slider slider;
    private final Handler h=new Handler(Looper.getMainLooper());
    private final Runnable close=this::hide;
    private int foregroundId;
    // Android keeps the existing foreground service alive after a swipe on Pixel.
    // Don't turn that swipe into a new "service running" notification.
    private boolean cardSwiped;
    // One quiet restore per dismissal, after SystemUI has completed the swipe.
    // Keep the same notification ID, channel, timer deadline and system preferences.
    private static final int RESTORE_DELAY_MS=600;
    private long pendingDue;
    private final Runnable restoreCard=()->{
        long due=pendingDue;
        pendingDue=0;
        if(!alive || due<=System.currentTimeMillis() || State.due(this)!=due
                || !TimerNotice.hidden(this,due) || !TimerNotice.wanted(this)
                || !State.enabled(this) || !State.ready(this) || State.mode(this)!=Logic.SILENT
                || !State.clear(this) || !TimerNotice.enabled(getSystemService(NotificationManager.class)))return;
        // The preference listener publishes the active card with its original end time.
        State.prefs(this).edit().remove(TimerNotice.HIDDEN).apply();
    };
    private void cancelRestore(){
        h.removeCallbacks(restoreCard);
        pendingDue=0;
    }
    private final Runnable tick=()->refreshNotice(false);
    private final Runnable resumeNotice=()->{
        if(State.due(this)>0 && TimerNotice.wanted(this))refreshNotice(false);
    };
    private final SharedPreferences.OnSharedPreferenceChangeListener watch=(p,k)->{
        if(!alive)return;
        if("due".equals(k)||TimerNotice.HIDDEN.equals(k)||"noticeAccess".equals(k)||TimerNotice.SHOW.equals(k)){
            h.removeCallbacks(tick);
            h.post(tick);
        }
    };
    private final BroadcastReceiver listener=new BroadcastReceiver(){
        public void onReceive(Context c,Intent i){
            if(Intent.ACTION_SCREEN_OFF.equals(i.getAction())){
                h.removeCallbacks(resumeNotice);
                removeSlider();
                return;
            }
            if(Intent.ACTION_SCREEN_ON.equals(i.getAction()) || Intent.ACTION_USER_PRESENT.equals(i.getAction())
                    || Intent.ACTION_TIME_CHANGED.equals(i.getAction())){
                h.removeCallbacks(resumeNotice);
                if(State.due(c)>0)h.postDelayed(resumeNotice,250);
                return;
            }
            if(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED.equals(i.getAction())){
                if(!State.clear(c)){
                    hide();
                    if(State.due(c)>0)State.cancel(c,"Таймер отменён при включении «Не беспокоить».");
                }
                return;
            }
            int mode=State.mode(c);
            int previous=last;
            last=mode;
            if(previous==mode)return;
            hide();
            if(State.due(c)>0)State.cancel(c,"Таймер отменён при смене режима.");
            if(Logic.offer(previous,mode,getSystemService(PowerManager.class).isInteractive(),
                    !getSystemService(KeyguardManager.class).isKeyguardLocked(),State.clear(c)) && State.ready(c)){
                show(previous);
            }
        }
    };
    private void refreshNotice(boolean starting){
        h.removeCallbacks(tick);
        NotificationManager n=getSystemService(NotificationManager.class);
        long due=State.due(this);
        Countdown value=new Countdown(due-System.currentTimeMillis());
        boolean swiped=TimerNotice.hidden(this,due);
        boolean visible=value.chip!=null && TimerNotice.wanted(this)
                && !swiped && TimerNotice.enabled(n);
        if(!swiped || due!=pendingDue || !TimerNotice.wanted(this))cancelRestore();
        if(!starting && swiped && foregroundId==TimerNotice.TIMER_ID){
            cardSwiped=true;
            if(pendingDue==0 && value.chip!=null && TimerNotice.wanted(this) && TimerNotice.enabled(n)){
                pendingDue=due;
                h.postDelayed(restoreCard,RESTORE_DELAY_MS);
            }
        }
        if(!starting && cardSwiped && !visible)return;
        int id=visible?TimerNotice.TIMER_ID:TimerNotice.SERVICE_ID;
        // Changing the foreground ID retires the previous card. Never post a
        // background-service card alongside the Live Update.
        if(!visible && !starting && foregroundId==id)return;
        boolean promote=visible && TimerNotice.canPromote(n);
        Notification notice=TimerNotice.build(this,due,visible?value.chip:null,promote);
        if(starting || foregroundId!=id || cardSwiped){
            startForeground(id,notice);
            foregroundId=id;
            cardSwiped=false;
        }else n.notify(id,notice);
        if(visible)h.postDelayed(tick,value.delay);
    }
    @Override public void onCreate(){
        super.onCreate();
        wm=getSystemService(WindowManager.class);
        NotificationManager manager=getSystemService(NotificationManager.class);
        boolean newChannel=manager.getNotificationChannel(TimerNotice.SERVICE_CHANNEL)==null;
        TimerNotice.createChannel(manager);
        State.reconcile(this);
        last=State.mode(this);
        // Recover a running countdown hidden in 0.6 or interrupted mid-swipe.
        if(TimerNotice.wanted(this) && TimerNotice.hidden(this,State.due(this)))
            State.prefs(this).edit().remove(TimerNotice.HIDDEN).apply();
        refreshNotice(true);
        IntentFilter f=new IntentFilter(AudioManager.RINGER_MODE_CHANGED_ACTION);
        f.addAction(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_USER_PRESENT);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED);
        if(Build.VERSION.SDK_INT>=33)registerReceiver(listener,f,Context.RECEIVER_EXPORTED);
        else registerReceiver(listener,f);
        State.prefs(this).registerOnSharedPreferenceChangeListener(watch);
        alive=true;
        // First foreground post may raise an unused channel's importance.
        // Offer the channel shortcut only once, after starting the service.
        if(newChannel && foregroundId==TimerNotice.SERVICE_ID)
            State.prefs(this).edit().putBoolean(TimerNotice.GUIDE,true).apply();
    }
    @Override public int onStartCommand(Intent i,int flags,int id){
        if(!State.enabled(this)||!State.ready(this)){stopSelf();return START_NOT_STICKY;}
        return START_STICKY;
    }
    // SystemUI owns its window. Ask it to show the unchanged media level after
    // ACTION_OUTSIDE, and renew its own timeout only during a live touch gesture.
    private long lastVolumeRequest;
    private final Runnable renewVolume=this::keepVolumeVisible;
    int panelTimeout(){
        return getSystemService(AccessibilityManager.class).getRecommendedTimeoutMillis(
                3000,AccessibilityManager.FLAG_CONTENT_CONTROLS);
    }
    boolean requestVolume(){
        AudioManager audio=getSystemService(AudioManager.class);
        try{
            if(audio.getMode()!=AudioManager.MODE_NORMAL || audio.isVolumeFixed()
                    || audio.getRingerMode()!=AudioManager.RINGER_MODE_SILENT
                    || !getSystemService(PowerManager.class).isInteractive()
                    || getSystemService(KeyguardManager.class).isKeyguardLocked())return false;
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,AudioManager.ADJUST_SAME,AudioManager.FLAG_SHOW_UI);
            return true;
        }catch(SecurityException|IllegalStateException ex){return false;}
    }
    void beginDrag(Slider source){
        if(source!=slider)return;
        h.removeCallbacks(renewVolume);
        lastVolumeRequest=0;
        dismissIn(0);
        h.postDelayed(renewVolume,48);
    }
    private void keepVolumeVisible(){
        if(slider==null || !requestVolume())return;
        lastVolumeRequest=SystemClock.uptimeMillis();
        h.postDelayed(renewVolume,1800);
    }
    void finishDrag(Slider source,boolean cancelled){
        if(source!=slider)return;
        h.removeCallbacks(renewVolume);
        if(cancelled){
            dismissIn(1400);
            return;
        }
        // A short tap can end before the first delayed request.
        if(lastVolumeRequest==0 && requestVolume())lastVolumeRequest=SystemClock.uptimeMillis();
        int ms=lastVolumeRequest==0?1400:
                Math.max(900,panelTimeout()-(int)(SystemClock.uptimeMillis()-lastVolumeRequest));
        dismissIn(ms);
    }
    private void hide(){
        h.removeCallbacks(renewVolume);
        h.removeCallbacks(close);
        Slider current=slider;
        if(current!=null)current.exit(()->{if(slider==current)removeSlider();});
    }
    private void detach(View v){
        try{wm.removeViewImmediate(v);}catch(IllegalArgumentException ignored){}
    }
    private void removeSlider(){
        h.removeCallbacks(renewVolume);
        h.removeCallbacks(close);
        Slider current=slider;
        slider=null;
        if(current!=null){
            current.dispose();
            detach(current.bubble);
            detach(current);
        }
    }
    void outside(Slider source){
        if(source==slider)hide();
    }
    void dismissIn(int ms){
        h.removeCallbacks(close);
        if(ms>0)h.postDelayed(close,ms);
    }
    void choose(int slot,int old){
        if(slot==0){
            State.cancel(this,"Без ограничения времени");
        }else if(!State.schedule(this,System.currentTimeMillis()+Logic.MIN[slot]*60000L,old)){
            Toast.makeText(this,"Таймер не запущен",Toast.LENGTH_SHORT).show();
            hide();
            return;
        }
    }
    private WindowManager.LayoutParams params(int width,int height,int x,int y,int flags){
        WindowManager.LayoutParams p=new WindowManager.LayoutParams(width,height,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL|
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED|flags, PixelFormat.TRANSLUCENT);
        p.gravity=Gravity.RIGHT|Gravity.CENTER_VERTICAL;
        p.x=x;
        p.y=y;
        p.windowAnimations=0;
        return p;
    }
    private void show(int old){
        removeSlider();
        float d=getResources().getDisplayMetrics().density;
        WindowMetrics metrics=wm.getCurrentWindowMetrics();
        Rect bounds=metrics.getBounds();
        Insets bars=metrics.getWindowInsets().getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
        int usable=bounds.height()-bars.top-bars.bottom;
        int width=bounds.width()-bars.left-bars.right;
        int height=Math.min(Math.round(290*d),usable-Math.round(16*d));
        int track=Math.round(60*d), label=Math.round(116*d);
        if(height<158*d || width<track+label+16*d)return;
        // Align the timer with the media track, leaving the system bar itself free.
        int x=Math.min(Math.round(84*d),width-track-label-Math.round(8*d));
        int y=bounds.height()>bounds.width()?Math.min(Math.round(bounds.height()*.034f),
                (usable-height)/2):0;
        WindowManager.LayoutParams bar=params(track,height,x,y,
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH);
        WindowManager.LayoutParams hint=params(label,height,x+track,y,
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        // Respect Android's pass-through limit even in the transparent area of the hint.
        hint.alpha=Math.min(.8f,getSystemService(InputManager.class).getMaximumObscuringOpacityForTouch());
        slider=new Slider(this,old);
        try{
            wm.addView(slider,bar);
            wm.addView(slider.bubble,hint);
            slider.enter();
            dismissIn(panelTimeout());
        }catch(RuntimeException ex){
            removeSlider();
            State.prefs(this).edit().putString("status","Android не показал ползунок. Проверь разрешения.").apply();
        }
    }
    @Override public void onDestroy(){
        alive=false;
        cancelRestore();
        h.removeCallbacks(resumeNotice);
        h.removeCallbacks(tick);
        removeSlider();
        unregisterReceiver(listener);
        State.prefs(this).unregisterOnSharedPreferenceChangeListener(watch);
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent i){return null;}
}
