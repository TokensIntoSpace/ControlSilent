package dev.mysoft.quiet;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.animation.PathInterpolator;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Switch;

/** Roles derived from Android's wallpaper palette. All page art is vector drawn. */
final class Artwork {
    final boolean dark;
    final int surface, sheet, tile, row, text, secondary, primary, onPrimary, soft, hill, sun;
    static final int BOOK=0, BELL=1, SHIELD=2, UPDATE=3, MUTED=4, GO=5, CHECK=6, DOT=7;
    static final PathInterpolator EASE=new PathInterpolator(.18f,.82f,.24f,1);
    Artwork(Context c){
        dark=(c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        int neutral=c.getColor(dark?android.R.color.system_neutral1_900:android.R.color.system_neutral1_10);
        int toned=c.getColor(dark?android.R.color.system_neutral2_800:android.R.color.system_neutral2_100);
        text=c.getColor(dark?android.R.color.system_neutral1_50:android.R.color.system_neutral1_900);
        secondary=c.getColor(dark?android.R.color.system_neutral2_200:android.R.color.system_neutral2_700);
        primary=c.getColor(dark?android.R.color.system_accent1_200:android.R.color.system_accent1_600);
        onPrimary=c.getColor(dark?android.R.color.system_accent1_900:android.R.color.system_accent1_0);
        hill=c.getColor(dark?android.R.color.system_accent2_400:android.R.color.system_accent2_500);
        sun=c.getColor(dark?android.R.color.system_accent1_100:android.R.color.system_accent1_300);
        surface=dark?mix(neutral,Color.BLACK,.49f):mix(neutral,primary,.024f);
        sheet=mix(surface,toned,.62f);
        tile=mix(toned,primary,dark?.045f:.035f);
        row=mix(tile,text,dark?.035f:.025f);
        soft=mix(surface,primary,dark?.13f:.12f);
    }
    static int mix(int a,int b,float f){
        float g=1-f;
        return Color.rgb(Math.round(Color.red(a)*g+Color.red(b)*f),
                Math.round(Color.green(a)*g+Color.green(b)*f),Math.round(Color.blue(a)*g+Color.blue(b)*f));
    }

    static final class Mark extends Drawable {
        final int type,size;
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path=new Path();
        Mark(int kind,int color,int pixels){
            type=kind;size=pixels;
            paint.setColor(color);paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.95f);paint.setStrokeJoin(Paint.Join.ROUND);paint.setStrokeCap(Paint.Cap.ROUND);
            switch(kind){
                case BOOK:
                    path.moveTo(12,6);path.quadTo(7,3,2,4.7f);path.lineTo(2,19);
                    path.quadTo(7,17,12,20.2f);path.quadTo(17,17,22,19);
                    path.lineTo(22,4.7f);path.quadTo(17,3,12,6);path.lineTo(12,20);break;
                case BELL: case MUTED:
                    path.moveTo(12,2);path.lineTo(12,4);
                    if(kind==BELL){
                        path.moveTo(5.5f,11);path.cubicTo(5.5f,1.8f,18.5f,1.8f,18.5f,11);
                        path.lineTo(18.5f,14);path.lineTo(20.5f,17.4f);
                    }else{
                        path.moveTo(10,4.5f);path.cubicTo(15,3,18.5f,6,18.5f,11);path.lineTo(18.5f,13);
                        path.moveTo(3,3);path.lineTo(21,21);path.moveTo(17.4f,17.4f);
                    }
                    path.lineTo(3.5f,17.4f);path.lineTo(5.5f,14);path.lineTo(5.5f,11);
                    if(kind==MUTED)path.quadTo(5.5f,8,6.8f,7);
                    path.moveTo(10,20.5f);path.quadTo(12,23,14,20.5f);break;
                case SHIELD:
                    path.moveTo(12,2);path.lineTo(3.5f,5.5f);path.cubicTo(3.5f,13,4,18,12,22);
                    path.cubicTo(20,18,20.5f,13,20.5f,5.5f);path.close();
                    path.moveTo(8,12);path.lineTo(11,14.7f);path.lineTo(16.5f,9);break;
                case UPDATE:
                    path.moveTo(12,2.5f);path.lineTo(12,15);path.moveTo(7,10);path.lineTo(12,15);path.lineTo(17,10);
                    path.moveTo(3.5f,15);path.lineTo(3.5f,18);path.quadTo(3.5f,21,6.5f,21);
                    path.lineTo(17.5f,21);path.quadTo(20.5f,21,20.5f,18);path.lineTo(20.5f,15);break;
                case GO:
                    path.moveTo(5,19);path.lineTo(19,5);path.moveTo(6,5);path.lineTo(19,5);path.lineTo(19,18);break;
                case CHECK:
                    path.moveTo(4,12);path.lineTo(10,18);path.lineTo(20,6);break;
                case DOT:
                    paint.setStyle(Paint.Style.FILL);path.addCircle(12,12,10,Path.Direction.CW);break;
            }
        }
        @Override public int getIntrinsicWidth(){return size;}
        @Override public int getIntrinsicHeight(){return size;}
        @Override public void draw(Canvas c){
            Rect r=getBounds();c.save();c.translate(r.left,r.top);c.scale(r.width()/24f,r.height()/24f);
            c.drawPath(path,paint);c.restore();
        }
        @Override public void setAlpha(int a){paint.setAlpha(a);}
        @Override public void setColorFilter(ColorFilter f){paint.setColorFilter(f);}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }

    static final class Power extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final Artwork colors;
        boolean on;
        private float fraction;
        private ValueAnimator change;
        Power(Context c,Artwork palette){
            super(c);colors=palette;setFocusable(true);setContentDescription("ControlSilent");
        }
        void setOn(boolean enabled,boolean animate){
            if(on==enabled)return;
            on=enabled;
            if(change!=null)change.cancel();
            float end=on?1:0;
            if(animate){
                change=ValueAnimator.ofFloat(fraction,end);
                change.setInterpolator(EASE);change.setDuration(350);
                change.addUpdateListener(a->{fraction=(float)a.getAnimatedValue();invalidate();});
                change.start();
            }else{fraction=end;invalidate();}
            setStateDescription(on?"Включено":"Выключено");
        }
        @Override protected void drawableStateChanged(){
            super.drawableStateChanged();
            float s=isPressed()?.91f:1;
            animate().scaleX(s).scaleY(s).setDuration(isPressed()?90:280).setInterpolator(EASE).start();
            invalidate();
        }
        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info){
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName(Switch.class.getName());info.setCheckable(true);info.setChecked(on);
        }
        @Override protected void onDraw(Canvas c){
            float r=Math.min(getWidth(),getHeight())*.5f;
            c.translate(getWidth()*.5f,getHeight()*.5f);c.scale(r,r);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(mix(colors.surface,colors.soft,.55f+.45f*fraction));
            c.drawCircle(0,0,1,paint);
            paint.setColor(mix(colors.tile,colors.primary,fraction));
            c.drawCircle(0,0,.70f+.055f*fraction,paint);
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(.078f);paint.setColor(mix(colors.secondary,colors.onPrimary,fraction));
            c.drawArc(-.27f,-.243f,.27f,.297f,-48,276,false,paint);
            c.drawLine(0,-.315f,0,-.063f,paint);
            if(isFocused()){paint.setColor(colors.text);paint.setStrokeWidth(.034f);c.drawCircle(0,0,.975f,paint);}
        }
    }

    /** Local clock only. The sun and moon travel along the horizon without location access. */
    static final class Horizon extends View {
        final Artwork colors;
        final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path=new Path();
        private int minutes;
        Horizon(Context context,Artwork palette){super(context);colors=palette;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        void time(int value){if(minutes!=value){minutes=value;invalidate();}}
        void star(Canvas canvas,float x,float y,float s){
            path.rewind();path.moveTo(x,y-s);path.quadTo(x,y,x+s,y);path.quadTo(x,y,x,y+s);
            path.quadTo(x,y,x-s,y);path.quadTo(x,y,x,y-s);canvas.drawPath(path,brush);
        }
        void fill(Canvas c,int color){
            path.lineTo(400,170);path.lineTo(0,170);path.close();brush.setColor(color);
            c.drawPath(path,brush);path.rewind();
        }
        @Override protected void onDraw(Canvas c){
            float scale=getWidth()/400f;
            if(scale<=0)return;
            c.save();c.translate(0,getHeight()-170*scale);c.scale(scale,scale);
            float hour=minutes/60f;
            float day=Math.min(1,Math.max(0,Math.min(hour-5,21-hour)/2));
            float arc=Math.max(0,Math.min(1,(hour-5)/16));
            float x=48+arc*302,y=92-51*(float)Math.sin(arc*Math.PI);
            brush.setColor(mix(colors.sun,colors.surface,.18f+.36f*day));
            star(c,53,38,5);star(c,142,64,3);star(c,180,31,8);star(c,341,54,4);
            if(day<1){
                brush.setColor(mix(colors.sun,colors.surface,day));
                star(c,96,23,3);star(c,206,57,4);star(c,364,25,6);
                float night=(hour+5)%24/12f;
                float mx=65+night*270,my=76-38*(float)Math.sin(Math.PI*night);
                c.drawCircle(mx,my,26,brush);brush.setColor(colors.surface);
                c.drawCircle(mx+11,my-9,24,brush);
            }
            if(day>0){
                brush.setColor(mix(colors.surface,mix(colors.sun,0xffffbd62,(float)Math.abs(arc-.5)*.8f),day));
                c.drawCircle(x,y,34,brush);
            }
            path.moveTo(0,85);path.cubicTo(85,106,181,31,288,69);path.quadTo(358,98,400,86);
            fill(c,mix(colors.surface,colors.hill,colors.dark?.40f:.33f));
            path.moveTo(0,65);path.cubicTo(98,9,180,140,302,103);path.lineTo(400,90);
            fill(c,mix(colors.surface,colors.primary,(colors.dark?.37f:.29f)+day*.065f));
            path.moveTo(0,91);path.cubicTo(134,58,185,194,400,91);
            fill(c,mix(colors.surface,colors.hill,colors.dark?.24f:.60f));
            path.moveTo(0,154);path.cubicTo(175,193,298,23,400,60);
            fill(c,mix(colors.surface,colors.primary,colors.dark?.28f:.19f));
            path.moveTo(0,134);path.cubicTo(148,68,263,205,400,117);
            fill(c,mix(colors.surface,colors.hill,colors.dark?.13f:.36f));
            c.restore();
        }
    }
}
