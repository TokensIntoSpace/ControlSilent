package dev.mysoft.quiet;
public class CountdownTest {
    static final long M=60000L;
    static void expect(long left,String value){
        Countdown c=new Countdown(left);
        if(!java.util.Objects.equals(value,c.chip))throw new AssertionError(left+" -> "+c.chip);
    }
    public static void main(String[] a){
        expect(0,null);
        expect(-1,null);
        expect(1,"1м");
        expect(60*M,"1ч");
        expect(59*M,"1ч");
        expect(31*M,"1ч");
        expect(30*M+1,"1ч");
        expect(30*M,"30м");
        expect(29*M,"29м");
        expect(445*M,"7ч");
        expect(480*M,"8ч");
        expect(480*M-30,"8ч");
        expect(720*M,"12ч");
        for(int i=1;i<=43200;i++){
            long left=i*1000L;
            Countdown c=new Countdown(left);
            if(c.delay<=0 || c.delay>left)throw new AssertionError("delay "+left);
            expect(left-c.delay+1,c.chip);
            if(c.chip.equals(new Countdown(left-c.delay).chip))throw new AssertionError("no update "+left);
        }
        System.out.println("Countdown OK");
    }
}
