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
import android.content.res.ColorStateList;
import static dev.mysoft.quiet.Artwork.*;

public class Main extends Activity {

    static final String[] TITLES={"Инструкция","Уведомления","Разрешения","Обновления","Таймер"};
    static final int TIMER=4;
    Artwork colors;
    Home home;
    FrameLayout root;
    LinearLayout body;
    BottomSheet sheet;
    boolean resumed;
    private int section=-1;
    private Insets bars=Insets.NONE;
    private Runnable removeBack;
    private final Runnable redraw=this::render;
    final SharedPreferences.OnSharedPreferenceChangeListener changes=(p,k)->{
        if("status".equals(k)||"due".equals(k)||"on".equals(k)||TimerNotice.GUIDE.equals(k)){
            root.removeCallbacks(redraw);root.post(redraw);
        }
    };
    private final BroadcastReceiver clockChanges=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent intent){render();}
    };
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        colors=new Artwork(this);
        Window window=getWindow();
        window.setDecorFitsSystemWindows(false);
        window.setNavigationBarContrastEnforced(false);
        int light=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        root=new FrameLayout(this);
        home=new Home(this);
        root.addView(home,-1,-1);
        root.setOnApplyWindowInsetsListener((v,insets)->{
            bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            home.insets(bars);fitSheet();return insets;
        });
        root.addOnLayoutChangeListener((v,l,t,r,bottom,ol,ot,or,ob)->{if(r-l!=or-ol)fitSheet();});
        setContentView(root);
        if(window.getInsetsController()!=null)window.getInsetsController().setSystemBarsAppearance(colors.dark?0:light,light);
        int target=b==null?-1:b.getInt("section",-1);
        if(CHECK_UPDATE.equals(getIntent().getAction())){target=UPDATE;getIntent().setAction(null);}
        if(target>=0 && target<TITLES.length)open(target);
    }
    private void fitSheet(){
        if(sheet!=null)sheet.insets(bars,root.getWidth()>0?root.getWidth():getResources().getDisplayMetrics().widthPixels);
    }
    @Override protected void onSaveInstanceState(Bundle state){
        state.putInt("section",section);super.onSaveInstanceState(state);
    }
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private void attach(View view,int margin){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(margin);body.addView(view,lp);
    }
    TextView label(String text,int size,int color,int before){
        TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(color);
        t.setLineSpacing(dp(2),1);t.setIncludeFontPadding(false);attach(t,before);return t;
    }
    Button button(String text,boolean primary,View.OnClickListener click){
        Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setTextSize(16);b.setLetterSpacing(0);
        b.setStateListAnimator(null);
        b.setTextColor(primary?colors.onPrimary:colors.text);
        b.setBackground(Home.ripple(primary?colors.primary:colors.row,primary?colors.onPrimary:colors.primary,dp(primary?60:19)));
        b.setPadding(dp(16),dp(13),dp(16),dp(13));b.setMinHeight(dp(54));
        b.setOnClickListener(click);attach(b,primary?22:9);return b;
    }
    void open(int index){
        if(sheet!=null)return;
        section=index;
        sheet=new BottomSheet(this,colors,this::detachSheet);
        body=sheet.body;
        home.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        sheet.setAccessibilityPaneTitle(TITLES[index]);
        root.addView(sheet,-1,-1);fitSheet();fillSheet();
        if(Build.VERSION.SDK_INT>=33)removeBack=Back.attach(this,sheet);
    }
    private static class Back {
        static Runnable attach(Main main,BottomSheet sheet){
            android.window.OnBackInvokedCallback back=sheet::close;
            android.window.OnBackInvokedDispatcher dispatcher=main.getOnBackInvokedDispatcher();
            dispatcher.registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,back);
            return ()->dispatcher.unregisterOnBackInvokedCallback(back);
        }
    }
    private void detachSheet(){
        if(sheet==null)return;
        if(removeBack!=null){removeBack.run();removeBack=null;}
        root.removeView(sheet);
        home.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        sheet=null;body=null;chipPreview=null;updateButton=null;section=-1;
        if(resumed)offerServiceGuide();
    }
    @Override public void onBackPressed(){if(sheet!=null)sheet.close();else super.onBackPressed();}
    private void fillSheet(){
        body.removeAllViews();chipPreview=null;
        View grip=new View(this);GradientDrawable handle=new GradientDrawable();
        handle.setColor(mix(colors.sheet,colors.secondary,.7f));handle.setCornerRadius(dp(4));grip.setBackground(handle);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(36),dp(4));lp.gravity=Gravity.CENTER_HORIZONTAL;
        body.addView(grip,lp);
        TextView title=label(TITLES[section],28,colors.text,18);
        title.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        title.setAccessibilityHeading(true);title.setPadding(dp(2),0,0,dp(9));
        switch(section){
            case BOOK:
                step("1","Нажми кнопку громкости","Разблокируй телефон и выбери перечёркнутый звонок.");
                step("2","Выбери длительность","Потяни соседний ползунок вверх и отпусти. Знак ∞ оставит без звука до ручного переключения.");
                step("3","Дождись конца отсчёта","Вернётся прежний режим звонка. Если включить звук или вибрацию вручную, отсчёт отменится.");
                label("Чтобы снять таймер, нажми на отсчёт под приветствием.",14,colors.secondary,15);
                break;
            case BELL:noticeControl();serviceControl();break;
            case SHIELD:
                permission("Поверх других приложений","Для показа ползунка",Settings.canDrawOverlays(this),Settings.ACTION_MANAGE_OVERLAY_PERMISSION);
                permission("Будильники и напоминания","Для точного отсчёта",State.exact(this),Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
                permission("Доступ к «Не беспокоить»","Для возврата звука",State.policy(this),Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS);
                if(!State.ready(this))label("В системных списках выбери ControlSilent и разреши доступ.",14,colors.secondary,14);
                if(State.enabled(this) && !State.ready(this))button("Остановить утилиту",false,v->{stopQuiet();sheet.close();});
                break;
            case UPDATE:updateControls();break;
            case TIMER:
                label(State.prefs(this).getInt("old",2)==1?"После отсчёта вернётся вибрация.":"После отсчёта вернётся звук звонка.",16,colors.secondary,5);
                button("Снять таймер и оставить без звука",false,v->{
                    if(State.due(this)>0)State.cancel(this,"Без ограничения времени");
                    sheet.close();
                });
                break;
        }
        if(section==SHIELD && State.ready(this)&&!State.enabled(this))
            button("Включить утилиту",true,v->{sheet.close();togglePower();});
        else button("Готово",true,v->sheet.close());
    }
    private LinearLayout card(){
        LinearLayout card=new LinearLayout(this);card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(Home.ripple(colors.row,colors.primary,dp(20)));
        card.setPadding(dp(16),dp(15),dp(16),dp(15));attach(card,9);return card;
    }
    private LinearLayout caption(LinearLayout card,String title,String description){
        LinearLayout col=new LinearLayout(this);col.setOrientation(LinearLayout.VERTICAL);
        card.addView(col,new LinearLayout.LayoutParams(0,-2,1));
        TextView name=new TextView(this);name.setText(title);name.setTextSize(17);name.setTextColor(colors.text);
        name.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));col.addView(name);
        if(description!=null){
            TextView hint=new TextView(this);hint.setText(description);hint.setTextSize(14);hint.setTextColor(colors.secondary);
            hint.setPadding(0,dp(3),0,0);col.addView(hint);
        }
        return col;
    }
    private void step(String number,String name,String hint){
        LinearLayout line=card();
        TextView index=new TextView(this);index.setText(number);index.setTextColor(colors.onPrimary);
        index.setTextSize(16);index.setGravity(Gravity.CENTER);index.setBackground(Home.ripple(colors.primary,colors.primary,dp(30)));
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(dp(31),dp(31));
        params.rightMargin=dp(12);params.gravity=Gravity.TOP;line.addView(index,params);caption(line,name,hint);
    }
    private void mark(LinearLayout parent,int icon){
        ImageView v=new ImageView(this);
        v.setImageDrawable(new Mark(icon,colors.primary,dp(22)));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(24),dp(24));p.leftMargin=dp(10);parent.addView(v,p);
    }
    private void permission(String name,String hint,boolean granted,String action){
        LinearLayout card=card();caption(card,name,granted?"Разрешено":hint);mark(card,granted?CHECK:GO);
        card.setOnClickListener(v->{
            Intent i=new Intent(action);
            if(!Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS.equals(action))
                i.setData(Uri.parse("package:"+getPackageName()));
            try{startActivity(i);}
            catch(ActivityNotFoundException|SecurityException e){startActivity(new Intent(Settings.ACTION_SETTINGS));}
        });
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

    private TextView chipPreview;
    private Switch setting(String name,boolean checked,boolean preview){
        LinearLayout line=card();
        LinearLayout col=caption(line,name,null);
        if(preview){
            TextView chip=new TextView(this);chipPreview=chip;
            String value=new Countdown(State.due(this)-System.currentTimeMillis()).chip;
            chip.setText(value==null?"3ч":value);chip.setTextSize(14);
            chip.setTextColor(colors.onPrimary);chip.setTypeface(Typeface.DEFAULT_BOLD);
            chip.setBackground(Home.ripple(colors.primary,colors.onPrimary,dp(30)));
            chip.setCompoundDrawablesWithIntrinsicBounds(new Mark(MUTED,colors.onPrimary,dp(16)),null,null,null);
            chip.setCompoundDrawablePadding(dp(5));chip.setPadding(dp(8),dp(2),dp(10),dp(2));
            chip.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);p.topMargin=dp(6);col.addView(chip,p);
        }
        Switch toggle=new Switch(this);
        toggle.setShowText(false);toggle.setContentDescription(name);toggle.setChecked(checked);
        toggle.setSwitchMinWidth(dp(52));toggle.setMinHeight(dp(48));toggle.setThumbTextPadding(0);
        int[][] states={{android.R.attr.state_checked},{}};
        GradientDrawable track=new GradientDrawable();track.setSize(dp(52),dp(32));track.setCornerRadius(dp(16));
        GradientDrawable thumb=new GradientDrawable();thumb.setSize(dp(24),dp(24));thumb.setShape(GradientDrawable.OVAL);
        toggle.setTrackDrawable(track);
        toggle.setThumbDrawable(new android.graphics.drawable.InsetDrawable(thumb,dp(4)));
        toggle.setThumbTintList(new ColorStateList(states,new int[]{colors.onPrimary,colors.secondary}));
        toggle.setTrackTintList(new ColorStateList(states,new int[]{colors.primary,mix(colors.row,colors.secondary,.30f)}));
        line.addView(toggle);line.setOnClickListener(v->toggle.performClick());
        line.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return toggle;
    }
    private void noticeControl(){
        NotificationManager n=getSystemService(NotificationManager.class);
        NotificationChannel channel=n.getNotificationChannel(TimerNotice.CHANNEL);
        boolean live=Build.VERSION.SDK_INT>=36;
        boolean blocked=channel!=null && channel.getImportance()==NotificationManager.IMPORTANCE_NONE;
        boolean minimized=channel!=null && channel.getImportance()==NotificationManager.IMPORTANCE_MIN;
        boolean granted=TimerNotice.enabled(n) && (!live || (!minimized && TimerNotice.canPromote(n)));
        Switch toggle=setting(live?"Плашка у часов":"Таймер в шторке",TimerNotice.wanted(this),live);
        TextView hint=chipPreview;
        if(hint!=null)hint.setVisibility(toggle.isChecked()?View.VISIBLE:View.GONE);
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
            access.setTextColor(colors.primary);
            access.setVisibility(toggle.isChecked()?View.VISIBLE:View.GONE);
        }
        final Button shortcut=access;
        toggle.setOnCheckedChangeListener((v,on)->{
            TimerNotice.setWanted(this,on);
            if(shortcut!=null)shortcut.setVisibility(on && !granted?View.VISIBLE:View.GONE);
            if(on)offerNotices();
            if(hint!=null)hint.setVisibility(on?View.VISIBLE:View.GONE);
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
        if(!hasWindowFocus() || isFinishing() || isDestroyed() || guide!=null || sheet!=null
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
        detachSheet();
        super.onDestroy();
    }

    private void serviceControl(){
        NotificationManager n=getSystemService(NotificationManager.class);
        NotificationChannel idle=n.getNotificationChannel(TimerNotice.SERVICE_CHANNEL);
        boolean shown=idle!=null && n.areNotificationsEnabled() && idle.getImportance()!=NotificationManager.IMPORTANCE_NONE;
        LinearLayout row=card();
        caption(row,"Фоновая служба",idle==null?"Доступно после запуска":shown?"Уведомление включено":"Уведомление скрыто");
        if(idle!=null){
            mark(row,GO);row.setOnClickListener(v->openServiceSettings());
        }
        if(shown)label("Чтобы скрыть «Служба включена», выключи верхний переключатель в этом разделе Android.",14,colors.secondary,12);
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

    private void startQuiet(){
        State.prefs(this).edit().putBoolean("on",true).remove("status").commit();
        try{startForegroundService(new Intent(this,Monitor.class));}
        catch(RuntimeException ex){stopQuiet();Toast.makeText(this,"Сбой запуска службы",Toast.LENGTH_SHORT).show();return;}
        offerNotices();root.postDelayed(redraw,300);root.postDelayed(redraw,1200);
    }
    void togglePower(){
        if(State.enabled(this) && Monitor.alive && State.ready(this)){
            if(State.due(this)>0){
                new AlertDialog.Builder(this).setTitle("Выключить ControlSilent?")
                    .setMessage("Таймер отменится. Телефон останется без звука.")
                    .setNegativeButton("Назад",null).setPositiveButton("Выключить",(d,w)->stopQuiet()).show();
            }else stopQuiet();
        }else if(!State.ready(this))open(SHIELD);
        else startQuiet();
    }
    void render(){
        if(!resumed || isFinishing() || isDestroyed())return;
        home.refresh();
        if(sheet!=null){
            if(section==TIMER && State.due(this)<=0)sheet.close();
            else fillSheet();
        }
        offerServiceGuide();
    }
    static final String CHECK_UPDATE="dev.mysoft.quiet.CHECK_UPDATE";
    private boolean checking;
    private Release available;
    private String resultText;
    private Button updateButton;

    private void updateControls(){
        String version="0.9.0";
        try{version=getPackageManager().getPackageInfo(getPackageName(),0).versionName;}
        catch(PackageManager.NameNotFoundException ignored){}
        label("ControlSilent  ·  "+version,16,colors.secondary,0);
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
        Switch toggle=setting("Проверять раз в сутки",UpdateJob.enabled(this),false);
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
        label("Проверка через GitHub. Скачивание и установка — по нажатию.",14,colors.secondary,12);
        button("Исходный код на GitHub   ↗",false,v->{
            try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/TokensIntoSpace/ControlSilent")));}
            catch(ActivityNotFoundException ex){Toast.makeText(this,"Не найден браузер",Toast.LENGTH_SHORT).show();}
        });
    }
    private void refreshUpdateButton(){
        if(updateButton==null)return;
        updateButton.setEnabled(!checking);
        updateButton.setTextColor(available!=null?colors.primary:colors.text);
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
        super.onResume();resumed=true;
        State.prefs(this).registerOnSharedPreferenceChangeListener(changes);
        IntentFilter filter=new IntentFilter(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        filter.addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED);
        if(Build.VERSION.SDK_INT>=33)registerReceiver(clockChanges,filter,Context.RECEIVER_EXPORTED);
        else registerReceiver(clockChanges,filter);
        if(!State.ready(this)&&State.due(this)>0)State.reconcile(this);
        checkNotices();offerNotices();render();
    }
    @Override protected void onPause(){
        resumed=false;home.pause();root.removeCallbacks(redraw);
        unregisterReceiver(clockChanges);
        State.prefs(this).unregisterOnSharedPreferenceChangeListener(changes);
        super.onPause();
    }
}
