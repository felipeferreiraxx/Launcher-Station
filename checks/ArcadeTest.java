package app.launcherstation.mobile;

import static app.launcherstation.mobile.ArcadeRules.*;
import java.util.*;

class ArcadeTest {
    static int checks;
    static void check(boolean b){if(!b)throw new AssertionError("Arcade "+checks);checks++;}
    public static void main(String[] args){
        Set<Integer> boards=new HashSet<>();
        for(int i=0;i<Lights.LEVELS.length;i++){
            Lights l=new Lights(i);
            check(!l.done()&&boards.add(l.board));
            int b=l.board;
            l.move(-2);l.move(2);l.move(-1);l.move(1);check(l.cursor==5);
            l.press();if(!l.done()){l.press();check(l.board==b);}
            l.reset(i);
            Random r=new Random(i);
            for(int j=0;j<30&&!l.done();j++){l.cursor=r.nextInt(16);l.press();}
            Lights second=new Lights(0);second.restore(l.save());
            check(Arrays.equals(l.save(),second.save())&&l.board==second.board);
            for(int j=0;j<16&&!l.done();j++){l.hint();check(l.cursor>=0&&l.cursor<16);l.press();}
            check(l.done());
        }
        for(int i=0;i<500;i++){
            Race race=new Race(i);
            race.tick(.1f);check(race.progress==0);
            race.move(-1);race.move(-1);check(race.lane==0);
            race.move(1);race.move(1);race.move(1);check(race.lane==2);
            race.playing=true;
            race.tick(Float.NaN);check(race.progress==0);
            for(int step=0;step<4000&&!race.done();step++){
                int row=race.passed;
                int target=i%2==0?race.energy(row):race.obstacle(row);
                race.move(target-race.lane);
                race.tick(.02f);
                if(step==76){
                    Race copy=new Race(-1);copy.restore(race.save());
                    check(!copy.playing&&Arrays.equals(copy.save(),race.save()));
                    copy.playing=true;race=copy;
                }
            }
            check(race.done()&&!race.playing);
            check(i%2==0?race.passed==Race.FINISH&&race.boosts==Race.FINISH&&race.shields==3:
                race.shields==0&&race.passed==3);
            int[] state=race.save();
            race.tick(5f);check(Arrays.equals(state,race.save()));
        }
        System.out.println(checks+" verificações de arcade aprovadas em "+boards.size()+" fases e 500 corridas");
    }
}
