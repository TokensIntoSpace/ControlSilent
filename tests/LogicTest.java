package dev.mysoft.quiet;
import java.util.Arrays;
public class LogicTest {
    static int checks;
    static void check(boolean a){checks++;if(!a)throw new AssertionError("check "+checks);}
    public static void main(String[] argv){
        check(Arrays.equals(Logic.MIN,new int[]{0,15,30,60,120,240,480,720}));
        for(int old=-1;old<=2;old++)for(int mode=0;mode<=2;mode++)for(int flag=0;flag<8;flag++){
            boolean allowed=flag==7 && mode==0 && (old==1||old==2);
            check(Logic.offer(old,mode,(flag&1)>0,(flag&2)>0,(flag&4)>0)==allowed);
        }
        for(int old=-1;old<=2;old++)for(int mode=0;mode<=2;mode++){
            boolean restore=mode==0 && old>0;
            check(Logic.canRestore(mode,old,true,100,100)==restore);
            check(Logic.canRestore(mode,old,true,100,101)==restore);
            check(!Logic.canRestore(mode,old,true,100,99));
            check(!Logic.canRestore(mode,old,true,0,101));
            check(!Logic.canRestore(mode,old,false,100,101));
        }
        for(int h=158;h<=290;h++){
            check(Logic.slot(h,22,h-22)==0);
            check(Logic.slot(0,22,h-22)==7);
            for(int i=0;i<8;i++){
                float center=h-22-i*(h-44)/7f;
                check(Logic.slot(center,22,h-22)==i);
            }
        }
        for(int i=0;i<Motion.MAX;i++){
            check(Motion.step(i+.51f,i)==i);
            check(Motion.step(i+.49f,i+1)==i+1);
            check(Motion.step(i+.57f,i)==i+1);
            check(Motion.step(i+.43f,i+1)==i);
        }
        for(int hz:new int[]{30,60,90,120,144}){
            Motion m=new Motion();
            for(int k=0;k<hz;k++){
                float old=m.position;
                m.advance(7,true,1f/hz);
                check(m.position>=old && m.position<=7);
            }
            check(m.position==7);
            for(int k=0;k<hz;k++){
                float old=m.position;
                m.advance(3,false,1f/hz);
                check(m.position<=old && m.position>=3);
            }
            check(m.position==3);
            for(int k=0;k<300;k++){
                float pos=Motion.position((float)(145+132*Math.sin(k*.15)),22,268);
                m.advance(pos,true,1f/hz);
                check(m.position>=0&&m.position<=7);
            }
        }
        System.out.println("OK: "+checks);
    }
}
