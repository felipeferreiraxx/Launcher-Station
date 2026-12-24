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
        var codes=new HashSet<Integer>();
        for(Option o:Option.values()){
            check(o.initial==o.check(o.initial));
            check(!o.display(o.initial).isEmpty()&&o.check(Integer.MAX_VALUE)==o.initial);
            if(o.isKey())check(codes.add(o.initial));
        }
        System.out.println(count+" verificações de entrada aprovadas");
    }
}
