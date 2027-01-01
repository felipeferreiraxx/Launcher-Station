package app.launcherstation.mobile;

import java.util.*;

/** Two independent seats. Keep the other player in place through a disconnect. */
final class Seats {
    final int[] id={-1,-1};
    final String[] last={"",""};
    int index(int device){return device<0?-1:device==id[0]?0:device==id[1]?1:-1;}
    void refresh(Map<Integer,String> live){
        for(int p=0;p<2;p++)if(!last[p].equals(live.get(id[p])))id[p]=-1;
        for(int pass=0;pass<3;pass++)for(Map.Entry<Integer,String> e:live.entrySet()){
            int key=e.getKey();
            if(key<0||index(key)>=0)continue;
            for(int p=0;p<2;p++){
                if(id[p]>=0)continue;
                if(pass==0&&!last[p].equals(e.getValue())||pass==1&&!last[p].isEmpty())continue;
                id[p]=key;last[p]=e.getValue();break;
            }
        }
    }
    void swap(){
        int i=id[0];id[0]=id[1];id[1]=i;
        String s=last[0];last[0]=last[1];last[1]=s;
    }
    boolean ready(){return id[0]>=0&&id[1]>=0;}
    static int[] mapping(){int[] m=new int[16];for(int i=0;i<16;i++)m[i]=i;return m;}
    static void assign(int[] m,int key,int output){
        if(key<0||output<0||key>=16||output>=16)return;
        for(int i=0;i<16;i++)if(m[i]==output){m[i]=m[key];m[key]=output;return;}
    }
}