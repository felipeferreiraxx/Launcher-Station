package app.launcherstation.mobile;
import java.io.*;
import java.util.*;
public final class TenkaichiTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        for(Tenkaichi disc:Tenkaichi.values()){
            check(Tenkaichi.identify(disc.boot.toLowerCase(Locale.ROOT))==disc);
            check(Tenkaichi.fromId(disc.id())==disc&&Tenkaichi.named(disc.label()));
            check(disc.size>Integer.MAX_VALUE&&disc.size%2048==0);
            File temp=File.createTempFile("station-test",".iso");
            try{
                try{disc.verify(temp,n->{});throw new AssertionError("empty disc");}catch(IOException ok){}
            }finally{if(!temp.delete())throw new IOException();}
        }
        check(Tenkaichi.identify("SLUS_218.42")==null&&!Tenkaichi.named("Shin Budokai"));
        check(Tenkaichi.fingerprint(new ByteArrayInputStream(new byte[]{97,98,99}),n->check(n==3))
            .equals("a9993e364706816aba3e25717850c26c9cd0d89d"));
        try{Tenkaichi.fingerprint(new ByteArrayInputStream(new byte[400000]),n->{throw new InterruptedIOException();});
            throw new AssertionError("cancel");}catch(InterruptedIOException expected){}
        Random random=new Random(21678);
        Seats seats=new Seats();seats.refresh(Map.of(5,"same",7,"same"));
        for(int i=0;i<20000;i++){
            if(random.nextBoolean())seats.swap();
            int p=random.nextInt(2),id=seats.id[p];
            check(Ps2Ports.port(seats,id,true)==p&&Ps2Ports.port(seats,id,false)==(p==1?-1:0));
            check(Ps2Ports.port(seats,42,true)==-1);
            int key=random.nextInt(16),mapped=random.nextInt(16);
            int[] m=Seats.mapping();Seats.assign(m,key,mapped);
            check(Ps2Ports.mask(m,1<<key)==(1<<mapped));
            check(Ps2Ports.button(p,mapped)==p*20+4+mapped);
            check(Ps2Ports.axis(1-p,key%4)==(1-p)*20+key%4);
            float f=Ps2Ports.value(Float.intBitsToFloat(random.nextInt()));
            check(Float.isFinite(f)&&Math.abs(f)<=1);
        }
        System.out.println("BT3: disc metadata, invalid size, cancellation and 20000 synthetic input cases passed");
    }
}
