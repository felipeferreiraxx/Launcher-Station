package app.launcherstation.mobile;

import java.util.Random;

final class PairRound {
    static final int SIZE=8;
    private final int[] faces=new int[SIZE];
    private int matched,first=-1,other=-1,attempts;
    PairRound(Random random){
        for(int i=0;i<SIZE;i++){
            int j=random.nextInt(i+1);
            faces[i]=faces[j];
            faces[j]=i/2;
        }
    }
    static PairRound restore(int[] state){
        PairRound round=new PairRound(new Random());
        if(state==null||state.length!=SIZE+4)return round;
        int[] counts=new int[SIZE/2];
        for(int i=0;i<SIZE;i++){
            if(state[i]<0||state[i]>=counts.length||++counts[state[i]]>2)return round;
        }
        int bits=state[SIZE],a=state[SIZE+1],b=state[SIZE+2],tries=state[SIZE+3];
        if(bits<0||bits>=1<<SIZE||a< -1||b< -1||a>=SIZE||b>=SIZE||tries<0)return round;
        if(a!=-1&&(bits&(1<<a))!=0)return round;
        if(b!=-1&&(a==-1||(bits&(1<<b))!=0||state[a]==state[b]))return round;
        for(int i=0;i<SIZE;i++)for(int j=i+1;j<SIZE;j++)
            if(state[i]==state[j]&&((bits>>i)&1)!=((bits>>j)&1))return round;
        System.arraycopy(state,0,round.faces,0,SIZE);
        round.matched=bits;round.first=a;round.other=b;round.attempts=tries;
        return round;
    }
    int[] save(){
        int[] out=java.util.Arrays.copyOf(faces,SIZE+4);
        out[SIZE]=matched;out[SIZE+1]=first;out[SIZE+2]=other;out[SIZE+3]=attempts;
        return out;
    }
    int visible(int i){return i==first||i==other||(matched&(1<<i))!=0?faces[i]:-1;}
    int pairs(){return Integer.bitCount(matched)/2;}
    int turns(){return attempts;}
    boolean won(){return pairs()==SIZE/2;}
    boolean waiting(){return other!=-1;}
    void conceal(){if(waiting())first=other=-1;}
    boolean flip(int i){
        if(waiting()||i<0||i>=SIZE||visible(i)!=-1)return false;
        if(first<0){first=i;return true;}
        attempts++;
        if(faces[first]==faces[i]){
            matched|=(1<<first)|(1<<i);
            first=-1;
        }else other=i;
        return true;
    }
}
