package app.launcherstation.mobile;

/** No frame rate or Android dependencies. The same simulation runs in the JVM tests. */
final class ArcadeRules {
    static final class Race {
        static final int FINISH=30;
        int seed, lane=1, passed, boosts, shields=3;
        float progress;
        boolean playing;
        Race(int seed){this.seed=seed;}
        int obstacle(int row){
            int v=seed ^ (row*0x632be5ab);
            v=(v^(v>>>16))*0x45d9f3b;
            return Math.floorMod(v^(v>>>16),3);
        }
        int energy(int row){return (obstacle(row)+1+((row+seed)&1))%3;}
        boolean done(){return passed>=FINISH||shields==0;}
        int score(){return passed*100+boosts*75+shields*50;}
        void move(int d){lane=Math.min(2,Math.max(0,lane+Integer.signum(d)));}
        void tick(float seconds){
            if(!playing||done()||!Float.isFinite(seconds)||seconds<=0)return;
            progress+=Math.min(seconds,.1f)*(.78f+passed*.019f);
            if(progress>=1){
                progress-=1;
                if(lane==obstacle(passed))shields--;
                else if(lane==energy(passed))boosts++;
                passed++;
                if(done())playing=false;
            }
        }
        int[] save(){return new int[]{seed,lane,passed,boosts,shields,Float.floatToIntBits(progress)};}
        void restore(int[] a){
            if(a==null||a.length!=6||a[1]<0||a[1]>2||a[2]<0||a[2]>FINISH||
                a[3]<0||a[3]>a[2]||a[4]<0||a[4]>3)return;
            float f=Float.intBitsToFloat(a[5]);
            if(!(f>=0&&f<1))return;
            seed=a[0];lane=a[1];passed=a[2];boosts=a[3];shields=a[4];progress=f;playing=false;
        }
    }
    static final class Lights {
        static final int[] LEVELS={0x0040,0x0402,0x9002,0x4029,0x4491,0xe082,0x8285,0x6481,
            0x2705,0xc4a8,0x1993,0xae42,0x174c,0xe095,0x9a61,0x34b9};
        int level, cursor, moves, solution, board;
        Lights(int level){reset(level);}
        void reset(int stage){
            level=Math.floorMod(stage,LEVELS.length);
            cursor=5;moves=0;solution=LEVELS[level];board=lit(solution);
        }
        static int lit(int mask){
            // Each move is its own inverse. Start solved and apply the move mask.
            return 0xffff ^ mask ^ (mask>>>4) ^ ((mask<<4)&0xffff)
                ^ ((mask&0xeeee)>>>1) ^ ((mask&0x7777)<<1);
        }
        void move(int dir){
            if(dir==1||dir==-1)cursor=(cursor&12)|((cursor+dir)&3);
            if(dir==2||dir==-2)cursor=(cursor+dir*2)&15;
        }
        boolean done(){return board==0xffff;}
        void press(){
            if(done())return;
            solution^=1<<cursor;
            board=lit(solution);moves++;
        }
        void hint(){if(!done())cursor=Integer.numberOfTrailingZeros(solution);}
        int[] save(){return new int[]{level,cursor,moves,solution};}
        void restore(int[] s){
            if(s==null||s.length!=4||s[0]<0||s[0]>=LEVELS.length||s[1]<0||s[1]>15||
                s[2]<0||s[3]<0||s[3]>65535)return;
            level=s[0];cursor=s[1];moves=s[2];solution=s[3];board=lit(solution);
        }
    }
}
