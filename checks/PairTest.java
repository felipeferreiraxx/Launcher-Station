package app.launcherstation.mobile;

import java.util.Arrays;
import java.util.Random;

public final class PairTest {
    static void check(boolean value){
        if(!value)throw new AssertionError("Estado inesperado na partida");
    }
    public static void main(String[] args){
        for(int seed=0;seed<1000;seed++){
            PairRound game=new PairRound(new Random(seed));
            check(!game.won()&&!game.flip(-1)&&!game.flip(8));
            int[] state=game.save();
            int[] a={-1,-1,-1,-1},b={-1,-1,-1,-1};
            for(int i=0;i<8;i++){
                int face=state[i];
                check(game.visible(i)==-1&&face>=0&&face<4);
                if(a[face]==-1)a[face]=i;else b[face]=i;
            }
            check(game.flip(a[0])&&!game.flip(a[0]));
            check(game.flip(a[1])&&game.waiting()&&!game.flip(a[2]));
            check(game.turns()==1&&game.pairs()==0);
            game=PairRound.restore(game.save());
            check(game.waiting());game.conceal();
            check(game.visible(a[1])==-1);
            for(int i=0;i<4;i++){
                check(game.flip(a[i])&&game.visible(a[i])==i);
                game=PairRound.restore(game.save());
                check(game.flip(b[i])&&game.pairs()==i+1&&!game.waiting());
                check(!game.flip(a[i])&&!game.flip(b[i]));
                check(game.won()==(i==3));
            }
            check(game.turns()==5);
            check(Arrays.equals(game.save(),PairRound.restore(game.save()).save()));
            state[0]=4000;
            check(PairRound.restore(state).turns()==0);
        }
        System.out.println("1.000 partidas aprovadas, incluindo rotação, erros, pares e vitória");
    }
}
