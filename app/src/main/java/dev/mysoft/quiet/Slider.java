package dev.mysoft.quiet;

import android.animation.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.os.Build;
import android.os.Bundle;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.PathInterpolator;

final class Slider extends View implements Choreographer.FrameCallback {
    private final Monitor monitor;
    private final int old;
    private final float d, fontScale;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect=new RectF();
    private final float[] corners=new float[8];
    private final Path shape=new Path();
    private final int accent, base, empty, ink;
    private final Motion motion=new Motion();
    private final String[] labels=new String[Logic.MIN.length];
    final View bubble;
    private int slot, saved, previousLabel, pointer=-1;
    private float switchProgress=1;
    private float target, grip, press, labelWidth, desiredWidth, reveal;
    private boolean leaving, pending;
    private long lastFrame;
    private ValueAnimator transition;

    Slider(Monitor m,int previous){
        super(m);
        monitor=m;
        old=previous;
        d=getResources().getDisplayMetrics().density;
        Configuration cfg=getResources().getConfiguration();
        fontScale=Math.max(.9f,Math.min(cfg.fontScale,1.35f));
        boolean dark=(cfg.uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        if(Build.VERSION.SDK_INT>=34){
            accent=m.getColor(dark?android.R.color.system_primary_dark:android.R.color.system_primary_light);
            ink=m.getColor(dark?android.R.color.system_on_primary_dark:android.R.color.system_on_primary_light);
            empty=m.getColor(dark?android.R.color.system_surface_variant_dark:android.R.color.system_surface_variant_light);
        }else{
            accent=m.getColor(dark?android.R.color.system_accent1_200:android.R.color.system_accent1_600);
            ink=m.getColor(dark?android.R.color.system_accent1_900:android.R.color.system_accent1_0);
            empty=m.getColor(dark?android.R.color.system_neutral2_700:android.R.color.system_neutral2_100);
        }
        base=m.getColor(dark?android.R.color.system_accent1_800:android.R.color.system_accent1_200);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        for(int i=0;i<labels.length;i++)labels[i]=Logic.label(i);
        labelWidth=desiredWidth=measureLabel();
        setClickable(true);
        setSoundEffectsEnabled(false);
        setContentDescription("Срок беззвучного режима");
        setStateDescription("Бессрочно");
        bubble=new View(m){
            @Override protected void onDraw(Canvas c){drawHint(c,getWidth()/d);}
        };
        bubble.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void enter(){animatePanel(1f,290,null);}
    void exit(Runnable done){
        if(leaving)return;
        leaving=true;
        pointer=-1;
        animatePanel(0f,175,done);
    }
    private void stopTransition(){
        if(transition!=null){
            transition.removeAllListeners();
            transition.removeAllUpdateListeners();
            transition.cancel();
            transition=null;
        }
    }
    void dispose(){
        leaving=true;
        stopTransition();
        Choreographer.getInstance().removeFrameCallback(this);
        pending=false;
    }
    private void animatePanel(float end,long duration,Runnable done){
        stopTransition();
        if(!ValueAnimator.areAnimatorsEnabled() || reveal==end){
            present(end);
            if(done!=null)post(done);
            return;
        }
        transition=ValueAnimator.ofFloat(reveal,end);
        transition.setDuration(duration);
        transition.setInterpolator(end==1f?new PathInterpolator(.16f,.78f,.14f,1f)
                                         :new PathInterpolator(.4f,0,.8f,.5f));
        transition.addUpdateListener(a->present((Float)a.getAnimatedValue()));
        if(done!=null)transition.addListener(new AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(Animator a){done.run();}
        });
        transition.start();
    }
    private void present(float f){
        reveal=f;
        invalidate();
        bubble.invalidate();
    }
    private void begin(Canvas c, float opacity){
        if(opacity<1f)c.saveLayerAlpha(null,Math.round(255*opacity));
        else c.save();
        c.scale(d,d);
        c.translate((1-reveal)*54,0);
    }
    private float bottom(){return getHeight()/d-22;}
    private float thumb(){return bottom()-(bottom()-22)*motion.position/Motion.MAX;}
    private float measureLabel(){
        paint.setTextSize((slot==0?24f:16f)*fontScale);
        return Math.min(99f,Math.max(44f,paint.measureText(labels[slot])+25f));
    }
    private void requestMotion(){
        if(pending || leaving)return;
        pending=true;
        lastFrame=0;
        Choreographer.getInstance().postFrameCallback(this);
    }
    @Override public void doFrame(long time){
        if(leaving){pending=false;return;}
        float dt=lastFrame==0?1f/100f:Math.max(0,Math.min(.065f,(time-lastFrame)*1e-9f));
        if(!ValueAnimator.areAnimatorsEnabled())dt=1;
        lastFrame=time;
        boolean dragging=pointer!=-1;
        boolean again=motion.advance(target,dragging,dt);
        float wanted=dragging?1:0;
        press=Motion.follow(press,wanted,23,dt);
        if(Math.abs(press-wanted)<.004f)press=wanted;
        labelWidth=Motion.follow(labelWidth,desiredWidth,34,dt);
        if(Math.abs(labelWidth-desiredWidth)<.05f)labelWidth=desiredWidth;
        switchProgress=Math.min(1,switchProgress+dt/.085f);
        invalidate();
        bubble.invalidate();
        pending=switchProgress<1 || again || press!=wanted || labelWidth!=desiredWidth;
        if(pending)Choreographer.getInstance().postFrameCallback(this);
    }

    private void segment(Canvas c,float x,float a,float b,boolean filled){
        if(b-a<=0)return;
        float r=Math.min(12f,(b-a)*.5f);
        for(int i=0;i<8;i++)corners[i]=((i>=4)==filled)?r:Math.min(2f,r);
        rect.set(x-20,a,x+20,b);
        shape.rewind();
        shape.addRoundRect(rect,corners,Path.Direction.CW);
        paint.setColor(filled?accent:empty);
        c.drawPath(shape,paint);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        begin(c,reveal);
        float w=getWidth()/d,h=getHeight()/d,x=w*.5f,y=thumb();
        paint.setColor(base);
        c.drawRoundRect(0,0,w,h,x,x,paint);
        segment(c,x,14,y-8,false);
        segment(c,x,y+8,h-14,true);
        paint.setColor(accent);
        float half=26-2*press,thick=2+press*.65f;
        c.drawRoundRect(x-half,y-thick,x+half,y+thick,thick,thick,paint);
        // A clock occupies the same spot as the media note, fading before contact.
        if(y>51){
            paint.setAlpha(Math.round(255*Math.min(1,(y-51)/18f)));
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.7f);
            c.drawCircle(x,34,7.4f,paint);
            c.drawLine(x,30,x,34,paint);
            c.drawLine(x,34,x+3,36,paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setAlpha(255);
        }
        c.restore();
    }
    private void drawHint(Canvas c,float w){
        begin(c,reveal*reveal);
        float right=w-14, y=thumb();
        c.translate(right,y);
        float scale=.95f+.05f*press;
        c.scale(scale,scale);
        paint.setColor(accent);
        float width=labelWidth;
        c.drawRoundRect(-width,-21,0,21,21,21,paint);
        shape.rewind();
        shape.moveTo(-4,-13);
        shape.cubicTo(-1,-6,7,-3,7,0);
        shape.cubicTo(7,3,-1,6,-4,13);
        shape.close();
        c.drawPath(shape,paint);
        float t=switchProgress*switchProgress*(3-2*switchProgress);
        int direction=slot>previousLabel?1:-1;
        if(t<1)drawValue(c,previousLabel,width,1-t,-direction*6*t);
        drawValue(c,slot,width,t,direction*6*(1-t));
        c.restore();
    }
    private void drawValue(Canvas c,int at,float width,float opacity,float dy){
        paint.setColor(ink);
        paint.setAlpha(Math.round(255*opacity));
        paint.setTextSize((at==0?24:16)*fontScale);
        float fit=Math.min(1,(width-12)/paint.measureText(labels[at]));
        c.save();
        c.translate(-width/2,dy);
        c.scale(fit,fit);
        c.drawText(labels[at],0,-(paint.ascent()+paint.descent())/2,paint);
        c.restore();
    }

    private void select(int next,boolean haptic){
        if(slot==next)return;
        previousLabel=slot;
        switchProgress=0;
        slot=next;
        desiredWidth=measureLabel();
        if(haptic)performHapticFeedback(Build.VERSION.SDK_INT>=34
            ?HapticFeedbackConstants.SEGMENT_TICK:HapticFeedbackConstants.CLOCK_TICK);
        setStateDescription(slot==0?"Бессрочно":labels[slot]);
    }
    private void move(float y,boolean first){
        target=Motion.position(y-grip,22,bottom());
        select(first?Math.round(target):Motion.step(target,slot),true);
        requestMotion();
    }
    private void cancelDrag(){
        pointer=-1;
        select(saved,false);
        target=saved;
        requestMotion();
        monitor.finishDrag(this,true);
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(leaving)return true;
        int action=e.getActionMasked();
        switch(action){
            case MotionEvent.ACTION_OUTSIDE:
                monitor.outside(this);
                return true;
            case MotionEvent.ACTION_DOWN:
                float radius=getWidth()/2f;
                float dx=e.getX()-radius;
                float dy=radius-Math.min(e.getY(),getHeight()-e.getY());
                if(dy>0 && dx*dx+dy*dy>radius*radius){
                    monitor.outside(this);
                    return true;
                }
                pointer=e.getPointerId(0);
                monitor.beginDrag(this);
                float y=e.getY()/d;
                float distance=y-thumb();
                grip=Math.abs(distance)<Math.min(14,(bottom()-22)/Motion.MAX*.44f)?distance:0;
                move(y,true);
                return true;
            case MotionEvent.ACTION_CANCEL:
                cancelDrag();
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                return true;
            case MotionEvent.ACTION_POINTER_UP:
                if(pointer!=e.getPointerId(e.getActionIndex()))return true;
                break;
            case MotionEvent.ACTION_MOVE:
            case MotionEvent.ACTION_UP:
                break;
            default:
                return super.onTouchEvent(e);
        }
        if(pointer==-1)return true;
        int index=e.findPointerIndex(pointer);
        if(index<0){cancelDrag();return true;}
        move(e.getY(index)/d,false);
        if(action!=MotionEvent.ACTION_MOVE){
            pointer=-1;
            target=slot;
            monitor.finishDrag(this,false);
            performClick();
        }
        return true;
    }
    @Override public boolean performClick(){
        if(leaving)return false;
        super.performClick();
        saved=slot;
        monitor.choose(slot,old);
        return true;
    }
    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info){
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.SeekBar");
        info.setRangeInfo(new AccessibilityNodeInfo.RangeInfo(
                AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT,0,Motion.MAX,slot));
        if(slot<Motion.MAX)info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
        if(slot>0)info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS);
    }
    @Override public boolean performAccessibilityAction(int a,Bundle b){
        if(leaving)return false;
        int next;
        if(a==AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)next=slot+1;
        else if(a==AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)next=slot-1;
        else if(a==AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.getId() && b!=null
                && b.containsKey(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE))
            next=Math.round(b.getFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE));
        else return super.performAccessibilityAction(a,b);
        if(next<0||next>Motion.MAX||next==slot)return false;
        select(next,true);
        target=slot;
        requestMotion();
        performClick();
        monitor.dismissIn(6000);
        return true;
    }
}
