package app.launcherstation.mobile;
import java.util.Random;
public final class PlayTest {
    static long assertions;
    static void verify(boolean ok){if(!ok)throw new AssertionError("#"+assertions);assertions++;}
    public static void main(String[] args){
        Random random=new Random(24601224);
        int loops=24000;
        verify(PlayRules.duration(43,42)==0);
        verify(PlayRules.duration(42,42)==0);
        verify(PlayRules.duration(-2,50)==0);
        verify(PlayRules.duration(8,Long.MAX_VALUE)==28800000);
        verify(PlayRules.rank(0,0,0,0)==0);
        verify(PlayRules.rank(2,2,2,3000000)==1);
        verify(PlayRules.rank(3,1,1,2000000)==2);
        verify(PlayRules.rank(3,2,2,1800000)==3);
        verify(PlayRules.rank(10,2,3,1800000)==4);
        verify(PlayRules.recommend(Float.NaN)==-1);
        verify(PlayRules.recommend(Float.NEGATIVE_INFINITY)==-1);
        verify(PlayRules.recommend(0)==10);
        verify(PlayRules.time(60000).equals("1 min"));
        verify(PlayRules.time(3600001).equals("1 h 0 min"));
        for(int i=0;i<loops;i++){
            long base=random.nextInt(99999999),diff=random.nextInt(155000000)-25000000;
            long elapsed=PlayRules.duration(base,base+diff);
            verify(elapsed>=0&&elapsed<=28800000);
            verify(diff<=0?elapsed==0:diff<=28800000?elapsed==diff:elapsed==28800000);
            int n=random.nextInt(100),games=random.nextInt(9),days=random.nextInt(8);
            int rank=PlayRules.rank(n,games,days,elapsed);
            verify(rank>=0&&rank<=4);
            verify(rank<=PlayRules.rank(n+1,games+1,days+1,elapsed+1));
            verify((rank==4)==(n>=10&&days>=3&&games>=2&&elapsed>=1800000));
            float peak=random.nextFloat()*1.2f;
            int zone=PlayRules.recommend(peak);
            verify(peak>.65f?zone==-1:zone>peak*100&&zone%5==0&&zone>=10&&zone<=80);
            verify(zone==-1||InputRules.Option.ZONE.check(zone)==zone);
            verify(!PlayRules.time(elapsed).isEmpty());
        }
        System.out.println(loops+" cenários de atividade e calibração. "+assertions+" verificações aprovadas.");
    }
}
