package dev.mysoft.quiet;

import android.view.*;
import android.widget.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.content.res.ColorStateList;
import java.util.Calendar;
import java.util.Locale;
import static dev.mysoft.quiet.Artwork.*;

/** Home screen. The artwork lives below the controls so it cannot hide text. */
final class Home extends ScrollView {
    final Main main;
    final Artwork colors;
    final LinearLayout column, menu;
    final TextView greeting,status,powerLabel;
    final Horizon horizon;
    final Power power;
    private boolean initialized;
    private int width;
    private Insets safe=Insets.NONE;
    private final Runnable clock=this::refreshTime;
    private int icon=-1;
    private int action=-1;
    private static final Typeface MEDIUM=Typeface.create("sans-serif-medium",Typeface.NORMAL);
    static RippleDrawable ripple(int base,int ink,int radius){
        GradientDrawable bg=new GradientDrawable();bg.setColor(base);bg.setCornerRadius(radius);
        return new RippleDrawable(ColorStateList.valueOf((ink&0xffffff)|0x2c000000),bg,null);
    }
    int dp(int value){return main.dp(value);}
    private TextView text(String title,int size,int color){
        TextView v=new TextView(main);v.setText(title);v.setTextSize(size);v.setTextColor(color);
        v.setTypeface(MEDIUM);v.setIncludeFontPadding(false);v.setGravity(Gravity.CENTER_VERTICAL);return v;
    }
    private void gap(int minimum,float weight){
        column.addView(new Space(main),new LinearLayout.LayoutParams(1,dp(minimum),weight));
    }
    Home(Main a){
        super(a);main=a;colors=a.colors;
        setBackgroundColor(colors.surface);
        setFillViewport(true);setVerticalScrollBarEnabled(false);
        column=new LinearLayout(a);column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);addView(column,-1,-2);
        TextView brand=text("ControlSilent",21,colors.text);
        brand.setCompoundDrawablesWithIntrinsicBounds(new Mark(MUTED,colors.primary,dp(26)),null,null,null);
        brand.setCompoundDrawablePadding(dp(10));brand.setPadding(dp(24),dp(22),dp(18),0);
        column.addView(brand,-1,-2);
        gap(22,.08f);
        greeting=text("",36,colors.text);greeting.setLetterSpacing(-.03f);
        greeting.setAccessibilityHeading(true);
        greeting.setPadding(dp(24),0,dp(14),0);
        column.addView(greeting,-1,-2);
        status=text("",17,colors.secondary);
        status.setPadding(dp(24),dp(6),dp(18),dp(6));
        status.setCompoundDrawablePadding(dp(9));status.setMinHeight(dp(46));
        column.addView(status,-1,-2);
        gap(18,.34f);
        LinearLayout center=new LinearLayout(a);
        center.setGravity(Gravity.CENTER_VERTICAL);center.setBaselineAligned(false);
        center.setPadding(dp(16),0,dp(16),0);
        column.addView(center,-1,-2);
        menu=new LinearLayout(a);menu.setOrientation(LinearLayout.VERTICAL);
        center.addView(menu,new LinearLayout.LayoutParams(0,-2,.585f));
        for(int i=0;i<Main.TIMER;i++){
            int section=i;
            Button b=new Button(a);b.setAllCaps(false);b.setText(Main.TITLES[i]);
            b.setTextColor(colors.text);b.setTypeface(MEDIUM);b.setTextSize(16);
            b.setBackground(ripple(colors.tile,colors.primary,dp(100)));
            b.setMinHeight(dp(56));b.setMinimumHeight(dp(56));b.setStateListAnimator(null);
            b.setLetterSpacing(0);b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            b.setOnClickListener(v->main.open(section));
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);
            if(i>0)p.topMargin=dp(10);menu.addView(b,p);
        }
        LinearLayout right=new LinearLayout(a);right.setGravity(Gravity.CENTER);
        right.setOrientation(LinearLayout.VERTICAL);
        center.addView(right,new LinearLayout.LayoutParams(0,-2,.415f));
        right.setPadding(dp(8),0,0,0);
        power=new Power(a,colors);power.setOnClickListener(v->{
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);main.togglePower();
        });
        right.addView(power,dp(124),dp(124));
        powerLabel=text("",16,colors.primary);powerLabel.setGravity(Gravity.CENTER);
        powerLabel.setPadding(0,dp(7),0,0);powerLabel.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        right.addView(powerLabel,-1,-2);
        gap(28,.58f);
        horizon=new Horizon(a,colors);
        column.addView(horizon,-1,dp(150));
    }
    void insets(Insets bars){safe=bars;width=0;requestLayout();}
    @Override protected void onMeasure(int ws,int hs){
        int w=MeasureSpec.getSize(ws)-safe.left-safe.right;
        if(width!=w && w>0){
            width=w;
            int extra=Math.max(0,(w-dp(520))/2);
            column.setPadding(safe.left+extra,safe.top,safe.right+extra,0);
            int content=w-2*extra;
            int space=(int)((content-dp(32))*.585f);
            boolean large=getResources().getConfiguration().fontScale>1.3f;
            boolean compact=space<dp(180)||large;
            int padding=dp(compact?10:17),iconSize=dp(compact?20:23),offset=dp(compact?6:11);
            for(int i=0;i<menu.getChildCount();i++){
                Button b=(Button)menu.getChildAt(i);
                b.setCompoundDrawablesWithIntrinsicBounds(new Mark(i,colors.primary,iconSize),null,null,null);
                b.setCompoundDrawablePadding(offset);b.setPadding(padding,dp(9),dp(7),dp(9));
                int available=space-padding-iconSize-offset-dp(10);
                b.setTextSize(16);
                if(b.getPaint().measureText("Уведомления")>available){
                    float size=b.getTextSize()*available/b.getPaint().measureText("Уведомления");
                    b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,Math.max(dp(13),size));
                }
            }
            int size=Math.min(dp(158),content-dp(42)-space);
            power.getLayoutParams().height=power.getLayoutParams().width=Math.max(dp(64),size);
            horizon.getLayoutParams().height=Math.max(safe.bottom+dp(56),Math.round(content*.425f));
        }
        super.onMeasure(ws,hs);
    }
    void refresh(){
        boolean enabled=State.enabled(main),ready=State.ready(main);
        boolean active=enabled && Monitor.alive && ready;
        power.setOn(active,initialized);initialized=true;
        powerLabel.setText(active?"Включено":enabled && !ready?"Нет доступа":enabled?"Запуск…":"Выключено");
        powerLabel.setTextColor(active?colors.primary:colors.secondary);
        power.setContentDescription(active?"Выключить ControlSilent":!ready?"Настроить разрешения":"Включить ControlSilent");
        refreshTime();
    }
    void refreshTime(){
        removeCallbacks(clock);
        Calendar now=Calendar.getInstance();
        int hour=now.get(Calendar.HOUR_OF_DAY);
        String hi=hour<5||hour>=23?"Доброй ночи!":hour<12?"Доброе утро!":hour<18?"Добрый день!":"Добрый вечер!";
        if(!hi.contentEquals(greeting.getText()))greeting.setText(hi);
        horizon.time(hour*60+now.get(Calendar.MINUTE));
        long left=State.due(main)-System.currentTimeMillis();
        boolean running=State.enabled(main)&&Monitor.alive;
        boolean ready=State.ready(main);
        boolean active=running&&ready&&State.clear(main);
        String msg;
        if(left>0){
            long seconds=(left+999)/1000;
            msg=String.format(Locale.ROOT,"Без звука  ·  %d:%02d:%02d",seconds/3600,seconds/60%60,seconds%60);
        }else if(!ready)msg="Настрой разрешения";
        else if(!State.clear(main))msg="Включён «Не беспокоить»";
        else if(running)msg="Таймер наготове";
        else msg=State.enabled(main)?"Запуск утилиты…":"Утилита выключена";
        int tone=active?colors.primary:colors.secondary;
        if(icon!=tone){
            icon=tone;status.setCompoundDrawablesWithIntrinsicBounds(new Mark(DOT,tone,dp(13)),null,null,null);
        }
        status.setText(msg);
        int target=left>0?Main.TIMER:!ready?SHIELD:-1;
        if(action!=target){
            action=target;
            status.setOnClickListener(action<0?null:v->main.open(action));
            status.setClickable(action>=0);status.setFocusable(action>=0);
            status.setBackground(action<0?null:ripple(colors.surface,colors.primary,dp(22)));
        }
        if(main.resumed)postDelayed(clock,left>0?Math.min(1000,left):60000-now.getTimeInMillis()%60000);
    }
    void pause(){removeCallbacks(clock);}
}
