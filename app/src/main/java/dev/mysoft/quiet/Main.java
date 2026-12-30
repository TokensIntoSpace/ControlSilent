package dev.mysoft.quiet;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.content.pm.PackageManager;
import android.provider.Settings;
import android.view.*;
import android.widget.*;

public class Main extends Activity {
    LinearLayout body;
    ScrollView page;
    int accent;
    static final int WHITE=0xfff3eff8, GREY=0xffc9c5d2, TILE=0xff292630;
    final SharedPreferences.OnSharedPreferenceChangeListener changes=(p,k)->{
        if("status".equals(k)||"due".equals(k))page.post(this::render);
        if(TimerNotice.GUIDE.equals(k) && p.getBoolean(k,false))page.post(this::render);
    };
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        accent=getColor(android.R.color.system_accent1_200);
        page=new ScrollView(this);
        page.setOnApplyWindowInsetsListener((v,insets)->{
            Insets nav=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(nav.left,nav.top,nav.right,nav.bottom);return insets;
        });
        body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(23),dp(24),dp(23),dp(32));page.addView(body);
        setContentView(page);
    }
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    TextView label(String text,int size,int color,int before){
        TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(color);
        t.setLineSpacing(dp(2),1);t.setPadding(0,dp(before),0,0);
        body.addView(t,-1,-2);return t;
    }
    Button button(String text,boolean primary,View.OnClickListener click){
        Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setTextSize(16);
        b.setTextColor(primary?0xff231935:WHITE);
        GradientDrawable bg=new GradientDrawable();
        bg.setCornerRadius(dp(primary?32:18));bg.setColor(primary?accent:TILE);
        b.setBackground(bg);b.setPadding(dp(18),dp(14),dp(18),dp(14));
        b.setMinimumHeight(dp(54));
        b.setOnClickListener(click);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin=dp(primary?23:9);
        body.addView(b,lp);return b;
    }
    void permission(String name,boolean granted,String action){
        Button b=button(granted?"✓   "+name:name+"   ↗",false,v->{
            Intent i=new Intent(action);
            if(!Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS.equals(action))
                i.setData(Uri.parse("package:"+getPackageName()));
            try{startActivity(i);}
            catch(ActivityNotFoundException|SecurityException e){startActivity(new Intent(Settings.ACTION_SETTINGS));}
        });
        b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        if(granted)b.setTextColor(accent);
    }
    private boolean needsPermission(){
        return Build.VERSION.SDK_INT>=33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                !=PackageManager.PERMISSION_GRANTED;
    }
    private void requestNotices(){
        if(!needsPermission())return;
        State.prefs(this).edit().putBoolean("noticeAsked",true).apply();
        requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},30);
    }
    private void offerNotices(){
        if(State.enabled(this) && TimerNotice.wanted(this) && needsPermission() && !State.prefs(this).getBoolean("noticeAsked",false))
            requestNotices();
    }
    private void noticeSettings(String action){
        noticeSettings(action,TimerNotice.CHANNEL);
    }
    private void noticeSettings(String action,String channelId){
        Intent intent=new Intent(action).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName());
        if(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS.equals(action))
            intent.putExtra(Settings.EXTRA_CHANNEL_ID,channelId);
        try{startActivity(intent);}
        catch(ActivityNotFoundException|SecurityException e){
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:"+getPackageName())));
        }
    }
    private Switch setting(String name,boolean checked){
        Switch toggle=new Switch(this);
        toggle.setText(name);
        toggle.setTextSize(17);
        toggle.setTextColor(WHITE);
        toggle.setGravity(Gravity.CENTER_VERTICAL);
        toggle.setSwitchPadding(dp(12));
        toggle.setShowText(false);
        toggle.setMinHeight(dp(60));
        toggle.setPadding(dp(18),dp(10),dp(16),dp(10));
        GradientDrawable bg=new GradientDrawable();
        bg.setColor(TILE);
        bg.setCornerRadius(dp(18));
        toggle.setBackground(bg);
        toggle.setChecked(checked);
        int[][] states={{android.R.attr.state_checked},{}};
        toggle.setThumbTintList(new android.content.res.ColorStateList(states,new int[]{accent,GREY}));
        toggle.setTrackTintList(new android.content.res.ColorStateList(states,new int[]{
                getColor(android.R.color.system_accent1_700),0xff615b69}));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin=dp(18);
        body.addView(toggle,lp);
        return toggle;
    }
    private void noticeControl(){
        NotificationManager n=getSystemService(NotificationManager.class);
        NotificationChannel channel=n.getNotificationChannel(TimerNotice.CHANNEL);
        boolean live=Build.VERSION.SDK_INT>=36;
        boolean blocked=channel!=null && channel.getImportance()==NotificationManager.IMPORTANCE_NONE;
        boolean minimized=channel!=null && channel.getImportance()==NotificationManager.IMPORTANCE_MIN;
        boolean granted=TimerNotice.enabled(n) && (!live || (!minimized && TimerNotice.canPromote(n)));
        Switch toggle=setting(live?"Плашка у часов":"Таймер в шторке",TimerNotice.wanted(this));
        TextView hint=label("После смахивания карточка вернётся, пока идёт отсчёт.",14,GREY,6);
        hint.setVisibility(toggle.isChecked()?View.VISIBLE:View.GONE);
        Button access=null;
        if(!granted){
            String action=!n.areNotificationsEnabled() || blocked || minimized
                    ?"Разрешить уведомления   ↗":"Разрешить Live Updates   ↗";
            access=button(action,false,v->{
                if(needsPermission() && (!State.prefs(this).getBoolean("noticeAsked",false) ||
                    shouldShowRequestPermissionRationale(android.Manifest.permission.POST_NOTIFICATIONS))){
                    requestNotices();
                }else if(!n.areNotificationsEnabled() || !live)noticeSettings(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                else if(blocked || minimized)noticeSettings(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS);
                else noticeSettings(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS);
            });
            access.setTextColor(accent);
            access.setVisibility(toggle.isChecked()?View.VISIBLE:View.GONE);
        }
        final Button shortcut=access;
        toggle.setOnCheckedChangeListener((v,on)->{
            TimerNotice.setWanted(this,on);
            if(shortcut!=null)shortcut.setVisibility(on && !granted?View.VISIBLE:View.GONE);
            if(on)offerNotices();
            hint.setVisibility(on?View.VISIBLE:View.GONE);
        });
    }
    private AlertDialog guide;
    private void openServiceSettings(){
        // Never fall back to the app-wide switch when the channel page is missing.
        Intent i=new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName())
                .putExtra(Settings.EXTRA_CHANNEL_ID,TimerNotice.SERVICE_CHANNEL);
        try{startActivity(i);}
        catch(ActivityNotFoundException|SecurityException e){
            Toast.makeText(this,"В уведомлениях ControlSilent отключи только «Фоновая служба».",Toast.LENGTH_LONG).show();
        }
    }
    private void offerServiceGuide(){
        if(!hasWindowFocus() || isFinishing() || isDestroyed() || guide!=null
                || !State.prefs(this).getBoolean(TimerNotice.GUIDE,false)
                || !Monitor.alive || !State.enabled(this) || State.due(this)>0
                || needsPermission())return;
        NotificationManager n=getSystemService(NotificationManager.class);
        NotificationChannel idle=n.getNotificationChannel(TimerNotice.SERVICE_CHANNEL);
        if(idle==null || !n.areNotificationsEnabled())return;
        if(idle.getImportance()==NotificationManager.IMPORTANCE_NONE || idle.hasUserSetImportance()){
            State.prefs(this).edit().remove(TimerNotice.GUIDE).apply();
            return;
        }
        guide=new AlertDialog.Builder(this)
            .setTitle("Скрыть «Служба включена»?")
            .setMessage("На экране «Фоновая служба» выключи верхний переключатель «Включить уведомления». Это не затронет таймер.")
            .setPositiveButton("Открыть настройки",(dialog,which)->openServiceSettings())
            .setNegativeButton("Оставить",null)
            .setOnDismissListener(dialog->guide=null)
            .show();
        State.prefs(this).edit().remove(TimerNotice.GUIDE).apply();
    }
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        if(focused)offerServiceGuide();
    }
    @Override protected void onDestroy(){
        if(guide!=null)guide.dismiss();
        super.onDestroy();
    }
    private void serviceControl(){
        NotificationManager n=getSystemService(NotificationManager.class);
        NotificationChannel idle=n.getNotificationChannel(TimerNotice.SERVICE_CHANNEL);
        if(idle==null || !n.areNotificationsEnabled())return;
        boolean shown=idle.getImportance()!=NotificationManager.IMPORTANCE_NONE;
        Button b=button(shown?"Скрыть уведомление службы   ↗":"Уведомление службы скрыто   ↗",false,
            v->openServiceSettings());
        b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        b.setTextColor(shown?GREY:accent);
        if(shown)label("В разделе «Фоновая служба» выключи верхний переключатель. Таймер продолжит работать.",14,GREY,6);
    }
    private void checkNotices(){
        NotificationManager n=getSystemService(NotificationManager.class);
        int access=TimerNotice.enabled(n)?(TimerNotice.canPromote(n)?2:1):0;
        State.prefs(this).edit().putInt("noticeAccess",access).apply();
    }
    @Override public void onRequestPermissionsResult(int code,String[] names,int[] results){
        super.onRequestPermissionsResult(code,names,results);
        if(code==30){checkNotices();render();}
    }
    void render(){
        body.removeAllViews();
        boolean ready=State.ready(this),enabled=State.enabled(this), running=enabled&&Monitor.alive;
        boolean active=running&&ready;
        label("M Y S O F T     /     0.8.1",12,accent,0);
        TextView title=label("ControlSilent",38,WHITE,8);
        title.setMaxLines(1);
        title.setAutoSizeTextTypeUniformWithConfiguration(18,38,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        long t=State.due(this);
        label(t>0?"Таймер включён":active?"Таймер наготове":ready?"Можно запускать":"Настройка",21,accent,12);
        String status=State.prefs(this).getString("status","");
        if(t>0){
            label(State.prefs(this).getInt("old",2)==1?"Вернётся вибрация":"Вернётся звук звонка",15,GREY,4);
            button("Снять таймер и оставить без звука",false,v->{State.cancel(this,"Без ограничения времени");render();});
        } else if(!status.isEmpty())label(status,14,GREY,6);
        noticeControl();
        label("На разблокированном телефоне нажми кнопку громкости и выбери перечёркнутый звонок. Потяни ползунок вверх и отпусти на нужном сроке. ∞ — без таймера.",16,WHITE,18);
        label("Без выбора ползунок закроется сам. Звук останется выключенным. Если сам включишь звук или вибрацию, таймер отменится.",15,GREY,10);
        if(!State.clear(this))label("Сейчас включён режим «Не беспокоить». Таймер будет доступен после его отключения.",15,accent,12);
        if(active||ready){
            button(active?"Остановить утилиту":"Включить утилиту",true,v->{
                if(active)stopQuiet();
                else if(State.ready(this)){
                    State.prefs(this).edit().putBoolean("on",true).remove("status").commit();
                    try{startForegroundService(new Intent(this,Monitor.class));}
                    catch(RuntimeException ex){stopQuiet();Toast.makeText(this,"Сбой запуска службы",Toast.LENGTH_SHORT).show();}
                }
                offerNotices();
                page.postDelayed(this::render,300);
            });
        } else if(enabled)button("Остановить утилиту",true,v->{stopQuiet();render();});
        label(ready?"Разрешения":"Разреши три действия",19,WHITE,24);
        permission("Поверх других приложений",Settings.canDrawOverlays(this),Settings.ACTION_MANAGE_OVERLAY_PERMISSION);
        permission("Будильники и напоминания",State.exact(this),Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
        permission("Доступ к «Не беспокоить»",State.policy(this),Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS);
        label("В системных списках выбери «ControlSilent». Эти разрешения нужны для ползунка, точного таймера и возврата режима звонка.",14,GREY,14);
        serviceControl();
        label("Фоновая служба следит за сменой режима звонка и запускается после перезагрузки. Остановка утилиты снимает таймер, оставляя текущий режим.",14,GREY,10);
        updateControls();
        offerServiceGuide();
    }

    static final String CHECK_UPDATE="dev.mysoft.quiet.CHECK_UPDATE";
    private boolean checking;
    private Release available;
    private String resultText;
    private Button updateButton;

    private void updateControls(){
        label("Обновления",19,WHITE,24);
        updateButton=button("",false,v->{
            if(available==null)checkForUpdate();
            else {
                try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(available.url())));}
                catch(ActivityNotFoundException|SecurityException ex){
                    Toast.makeText(this,"Не удалось открыть браузер",Toast.LENGTH_LONG).show();
                }
            }
        });
        refreshUpdateButton();
        Switch toggle=setting("Проверять раз в сутки",UpdateJob.enabled(this));
        toggle.setOnClickListener(v->{
            try{
                UpdateJob.enable(this,toggle.isChecked());
                if(toggle.isChecked()){
                    if(needsPermission())requestNotices();
                    else if(!getSystemService(NotificationManager.class).areNotificationsEnabled())
                        noticeSettings(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                }
            }catch(RuntimeException ex){
                toggle.setChecked(UpdateJob.enabled(this));
                Toast.makeText(this,"Проверь настройки фоновых задач и уведомлений",Toast.LENGTH_LONG).show();
            }
        });
        label("Проверка запрашивает номер версии с GitHub. Браузер скачает APK только по нажатию. Установку нужно подтвердить.",14,GREY,10);
        if(CHECK_UPDATE.equals(getIntent().getAction())){
            getIntent().setAction(null);
            page.post(()->page.fullScroll(View.FOCUS_DOWN));
        }
    }
    private void refreshUpdateButton(){
        updateButton.setEnabled(!checking);
        updateButton.setTextColor(available!=null?accent:WHITE);
        updateButton.setText(checking?"Проверяю…":available!=null?"Скачать "+available.version+"   ↗":
                resultText!=null?resultText:"Проверить обновления");
    }
    private void checkForUpdate(){
        if(checking)return;
        checking=true;
        refreshUpdateButton();
        new Thread(()->{
            Release release=null;
            try{release=Release.latest();}catch(java.io.IOException|RuntimeException ignored){}
            final Release result=release;
            runOnUiThread(()->{
                if(isDestroyed()||isFinishing())return;
                checking=false;
                if(result==null)resultText="Нет ответа от GitHub · Повторить";
                else if(result.newerThan(UpdateJob.installed(this)))available=result;
                else resultText="Версия актуальна · Проверить снова";
                refreshUpdateButton();
            });
        },"ControlSilent-manual").start();
    }
    void stopQuiet(){
        State.prefs(this).edit().putBoolean("on",false).commit();
        State.cancel(this,"Утилита выключена");stopService(new Intent(this,Monitor.class));
    }
    @Override protected void onResume(){
        super.onResume();
        State.prefs(this).registerOnSharedPreferenceChangeListener(changes);
        if(!State.ready(this)&&State.due(this)>0)State.reconcile(this);
        checkNotices();
        offerNotices();
        render();
    }
    @Override protected void onPause(){
        State.prefs(this).unregisterOnSharedPreferenceChangeListener(changes);
        super.onPause();
    }
}
