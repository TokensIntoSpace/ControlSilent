package dev.mysoft.quiet;

import android.content.Context;
import android.view.*;
import android.widget.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.animation.ValueAnimator;
import android.view.animation.PathInterpolator;

/** In-activity modal: drag down only when the scroll view is at its top. */
final class BottomSheet extends FrameLayout {
    final ScrollView panel;
    final LinearLayout body;
    private final View veil;
    private final Runnable dismissed;
    private final int slop;
    private float down, start;
    private long time;
    private boolean maybe,dragging,closing;
    private ValueAnimator motion;
    int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    BottomSheet(Context c,Artwork palette,Runnable done){
        super(c);dismissed=done;slop=ViewConfiguration.get(c).getScaledTouchSlop();
        veil=new View(c);veil.setBackgroundColor(0x90000000);veil.setAlpha(0f);
        veil.setOnClickListener(v->close());veil.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(veil,-1,-1);
        panel=new ScrollView(c);
        panel.setVerticalScrollBarEnabled(false);
        GradientDrawable bg=new GradientDrawable();bg.setColor(palette.sheet);
        float r=dp(30);bg.setCornerRadii(new float[]{r,r,r,r,0,0,0,0});panel.setBackground(bg);
        panel.setOutlineProvider(ViewOutlineProvider.BACKGROUND);panel.setClipToOutline(true);
        body=new LinearLayout(c);body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(20),dp(14),dp(20),dp(22));panel.addView(body,-1,-2);
        addView(panel,new LayoutParams(-1,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL));
        panel.setTranslationY(c.getResources().getDisplayMetrics().heightPixels);
        panel.addOnLayoutChangeListener(new OnLayoutChangeListener(){
            @Override public void onLayoutChange(View v,int l,int t,int right,int b,int ol,int ot,int or,int ob){
                if(b==t)return;
                panel.removeOnLayoutChangeListener(this);
                if(!closing){shift(panel.getHeight());slide(false);}
            }
        });
    }
    void insets(Insets i,int width){

        panel.setPadding(0,0,0,i.bottom);
        LayoutParams p=(LayoutParams)panel.getLayoutParams();
        p.leftMargin=i.left;p.rightMargin=i.right;p.topMargin=i.top+dp(12);
        p.width=Math.min(dp(540),Math.max(dp(1),width-i.left-i.right));panel.setLayoutParams(p);
    }
    private void shift(float offset){
        panel.setTranslationY(offset);
        veil.setAlpha(1-Math.min(1,offset/Math.max(1,panel.getHeight())));
    }
    void close(){if(!closing)slide(true);}
    private void slide(boolean hide){
        if(motion!=null)motion.cancel();
        closing=hide;
        motion=ValueAnimator.ofFloat(panel.getTranslationY(),hide?panel.getHeight():0);
        motion.setDuration(hide?210:360);
        motion.setInterpolator(hide?new PathInterpolator(.3f,0,.65f,.4f):Artwork.EASE);
        motion.addUpdateListener(a->shift((float)a.getAnimatedValue()));
        if(hide)motion.addListener(new android.animation.AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(android.animation.Animator a){dismissed.run();}
        });
        motion.start();
    }
    @Override public boolean onInterceptTouchEvent(android.view.MotionEvent e){
        if(closing)return true;
        switch(e.getActionMasked()){
            case android.view.MotionEvent.ACTION_DOWN:
                down=e.getY();time=e.getEventTime();dragging=false;
                maybe=down>=panel.getY() && e.getX()>=panel.getX() && e.getX()<panel.getX()+panel.getWidth()
                        && !panel.canScrollVertically(-1);break;
            case android.view.MotionEvent.ACTION_MOVE:
                if(e.getY()<down-slop || panel.canScrollVertically(-1))maybe=false;
                if(maybe && e.getY()>down+slop){
                    if(motion!=null)motion.cancel();
                    dragging=true;start=panel.getTranslationY();return true;
                }
        }
        return false;
    }
    @Override public boolean onTouchEvent(android.view.MotionEvent e){
        if(!dragging||closing)return true;
        float delta=e.getY()-down;
        if(e.getActionMasked()==android.view.MotionEvent.ACTION_MOVE)shift(Math.max(0,start+delta-slop));
        if(e.getActionMasked()==android.view.MotionEvent.ACTION_UP || e.getActionMasked()==android.view.MotionEvent.ACTION_CANCEL){
            dragging=false;
            slide(e.getActionMasked()==android.view.MotionEvent.ACTION_UP &&
                    (delta>panel.getHeight()*.26f || (delta>dp(34) && delta>dp(1)*(e.getEventTime()-time)*.70f)));
        }
        return true;
    }
}
