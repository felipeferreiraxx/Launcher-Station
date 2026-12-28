import static app.launcherstation.mobile.InputRules.*;
import static app.launcherstation.mobile.InputRules.Option.*;
import java.util.HashSet;
class InputTest {
    static int count;
    static void check(boolean v){
        if(!v)throw new AssertionError("Erro na verificação de entrada "+(count+1));
        count++;
    }
    public static void main(String[] args){
        for(float peak:new float[]{.56f,.76f,1f})for(int master=0;master<=100;master++)
            for(int gain=0;gain<=100;gain++)check(Math.abs(volume(master,gain,peak)-master/100d*gain/100d*peak)<1e-6);
        check(volume(-1,80,1)==0&&volume(101,101,1)==1);
        check(direction(.34f,0,35)==0);
        check(direction(.35f,0,35)==1);
        check(direction(-.35f,0,35)==-1);
        check(direction(.3f,.6f,35)==2);
        check(direction(.3f,-.8f,80)==-2);
        check(direction(.3f,-.7f,80)==0);
        check(direction(.4f,-.3f,105)==1);
        check(direction(Float.NaN,1,10)==0);
        check(direction(1,Float.POSITIVE_INFINITY,10)==0);
        check(interval(0)>interval(1)&&interval(1)>interval(2));
        check(interval(49)==interval(1));
        check(wheel(0,false)==0);
        check(wheel(-1,false)==1);
        check(wheel(-1,true)==-1);
        check(wheel(2,true)==1);
        check(wheel(Float.NaN,true)==0);
        check(ZONE.check(8)==35);
        check(ZONE.check(82)==35);
        check(ZONE.check(65)==65);
        check(LEVEL.check(100)==100);
        check(LEVEL.check(0)==0);
        check(LEVEL.check(-10)==65);
        check(STICK.check(3)==0);
        check(STICK.check(2)==2);
        check(PLAY.check('W')=='J');
        check(FAVORITE.check('X')=='X');
        check(!accepted('D')&&!accepted('S')&&!accepted('A'));
        check(accepted('0')&&accepted('9')&&!accepted(':'));
        check(scroll(0,1,false)==1&&scroll(0,1,true)==-1);
        check(scroll(-1,-.5f,false)==1&&scroll(0,0,true)==0);
        check(scroll(1,Float.NaN,true)==0);
        check(stick(-1,0,0,1,2,35,true,true)==-1);
        check(stick(0,0,1,0,2,35,false,false)==0);
        check(stick(0,0,1,0,0,35,true,false)==-1);
        check(stick(0,0,0,1,1,35,false,true)==-2);
        check(stick(0,0,.34f,0,0,35,true,false)==0);
        check(!pressed(.4f,false)&&pressed(.4f,true));
        check(pressed(.62f,false)&&!pressed(.34f,true));
        check(!pressed(Float.NaN,true));
        var codes=new HashSet<Integer>();
        for(Option o:Option.values()){
            check(o.initial==o.check(o.initial));
            check(!o.display(o.initial).isEmpty()&&o.check(Integer.MAX_VALUE)==o.initial);
            if(o.isKey())check(codes.add(o.initial));
        }
        System.out.println(count+" verificações de entrada aprovadas");
    }
}
