package app.launcherstation.mobile;

import java.util.Random;

/** Tests the same request gate used by the UI, without a game or Android runtime. */
public final class LaunchTest {
    private static int checks;
    private static void check(boolean condition){
        if(!condition)throw new AssertionError("Falha na abertura, verificação "+checks);
        checks++;
    }
    public static void main(String[] args){
        Random r=new Random(8122408L);
        LaunchState g=new LaunchState();
        for(int i=0;i<12000;i++){
            int choice=i%3;
            boolean reduce=r.nextInt(6)==0,enabled=r.nextInt(7)!=0;
            int ms=LaunchState.duration(choice,reduce,enabled);
            check(ms==(!enabled||reduce||choice==0?0:choice==1?1450:2600));
            Object stale=g.begin(true);
            check(stale!=null&&g.busy()&&g.waiting()&&!g.launched());
            if(r.nextBoolean())g.prepared(stale);else g.finishIntro(stale);
            check(!g.claim(stale));g.reset();
            check(!g.busy()&&!g.owns(stale)&&!g.owns(null));
            Object active=g.begin(ms!=0);
            check(active!=null&&active!=stale&&g.owns(active));
            boolean done=ms==0,ready=false,aborted=false;
            int deliveries=0;
            int events=3+r.nextInt(14);
            for(int j=0;j<events;j++){
                switch(r.nextInt(10)){
                    case 0:case 1:g.prepared(active);ready=true;break;
                    case 2:case 3:g.finishIntro(active);done=true;break;
                    case 4:g.prepared(stale);break;
                    case 5:g.finishIntro(stale);break;
                    case 6:if(!aborted)check(g.begin(false)==null);break;
                    case 7:if(deliveries==0){aborted=true;g.reset();}break;
                    case 8:check(!g.claim(null));break;
                    default:break;
                }
                check(!g.claim(stale));
                boolean allow=done&&ready&&!aborted&&deliveries==0;
                boolean sent=g.claim(active);check(sent==allow);
                if(sent)deliveries++;
                check(!g.claim(active)&&deliveries<=1);
                check(g.waiting()==(!aborted&&deliveries==0));
            }
            g.prepared(active);g.finishIntro(active);
            if(g.claim(active))deliveries++;
            check(deliveries==(aborted?0:1));
            check(g.launched()==!aborted);
            g.reset();check(!g.claim(active)&&!g.launched()&&!g.busy());
        }
        System.out.println("Abertura — 12000 cenários, "+checks+" verificações aprovadas");
    }
}
