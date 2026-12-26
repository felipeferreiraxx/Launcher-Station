package app.launcherstation.mobile;
import java.util.Random;

public class PadTest {
    static int assertions;
    static void check(boolean v){if(!v)throw new AssertionError("Falha #"+assertions);assertions++;}
    public static void main(String[] args){
        check(!PadRules.direct(0x101)); // keyboard
        check(!PadRules.motion(0x2002)); // mouse
        check(!PadRules.motion(0x1002)); // touch
        check(PadRules.motion(0x401)&&PadRules.motion(0x201)&&PadRules.motion(0x1000010));
        check(PadRules.directionOnly(0x201,false)&&!PadRules.directionOnly(0x301,true));
        check(!PadRules.directionOnly(0x601,false));
        check(PadRules.direct(0x401)&&PadRules.direct(0x1000010));
        check(PadRules.signed(Float.NaN,-1,1,0)==0&&PadRules.signed(1,1,1,0)==0);
        check(PadRules.pressure(Float.POSITIVE_INFINITY,-1,1)==0);
        check(PadRules.signed(128,0,255,1)==0&&PadRules.signed(0,0,255,1)==-1&&PadRules.signed(255,0,255,1)==1);
        check(PadRules.usb(true,true,0,0,0).contains("Nenhum"));
        check(PadRules.usb(false,true,0,0,0).contains("OTG"));
        check(PadRules.usb(true,false,1,0,0).contains("indisponível"));
        check(PadRules.usb(true,true,3,1,0).contains("sem correspondência"));
        check(PadRules.usb(true,true,3,1,1).contains("compatível"));
        check(!PadRules.matches(0,0,0,0)&&!PadRules.matches(4,7,4,8)&&PadRules.matches(4,7,4,7));
        check(PadRules.Buttons.read("1,1,2,3,4,5,").find(1)==-1);
        check(PadRules.Buttons.read("1,2,3,4,5,6,7,").find(2)==-1);
        check(PadRules.Buttons.read("1,invalid,2,3,4,5,").find(1)==-1);
        check(PadRules.Buttons.read(null).find(0)==-1);
        Random r=new Random(25122609L);
        for(int i=0;i<24000;i++){
            int z=10+5*r.nextInt(15);
            float limit=z/100f;
            int sign=r.nextBoolean()?1:-1;
            boolean flip=r.nextBoolean();
            float a=sign*(limit+.05f);
            int active=PadRules.choose(0,0,a,0,0,z,flip,false,0);
            check(active==(flip?-sign:sign));
            check(PadRules.choose(0,0,sign*limit*.9f,0,0,z,flip,false,active)==active);
            check(PadRules.choose(0,0,sign*limit*.7f,0,0,z,flip,false,active)==0);
            check(PadRules.choose(0,0,sign*limit*.9f,0,0,z,flip,false,0)==0);
            check(PadRules.choose(0,0,0,-1,0,z,false,flip,active)==(flip?2:-2));
            check(PadRules.choose(0,0,a,a,2,z,flip,flip,active)==0);
            check(PadRules.choose(sign,0,a,a,2,z,flip,flip,active)==sign);
            check(PadRules.choose(0,sign,a,a,1,z,flip,flip,active)==2*sign);
            check(PadRules.choose(0,0,0,0,1,z,flip,flip,active)==0);
            float x=r.nextFloat()*4-2;
            float p=PadRules.pressure(x,-1,1);
            check(p>=0&&p<=1);
            check(PadRules.pressure(-1,-1,1)==0&&PadRules.pressure(0,0,1)==0);
            float y=PadRules.signed(x,-1,1,.03f);
            check(Math.abs(y)<=1&&Math.signum(y)*x>=0);
            PadRules.Buttons b=new PadRules.Buttons();
            int k=1+r.nextInt(160);
            for(int n=0;n<6;n++){
                check(b.put(n,k+n));
                check(!b.put((n+1)%6,k+n));
            }
            PadRules.Buttons c=PadRules.Buttons.read(b.save());
            for(int n=0;n<6;n++)check(c.find(k+n)==n);
            PadRules.Buttons more=new PadRules.Buttons(10);
            for(int n=0;n<10;n++){
                check(more.put(n,k+n));
                check(!more.put((n+1)%10,k+n));
            }
            PadRules.Buttons extra=PadRules.Buttons.read(more.save(),10);
            for(int n=0;n<10;n++)check(extra.find(k+n)==n);
            check(PadRules.Buttons.read(b.save(),10).find(k)==-1);
            check(PadRules.Buttons.read(more.save()).find(k)==-1);
            check(!c.put(7,0)&&!c.put(-1,k)&&c.find(0)==-1);
        }
        System.out.println("Controle — 24000 cenários, "+assertions+" verificações aprovadas");
    }
}
