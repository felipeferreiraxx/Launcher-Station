package app.launcherstation.mobile;

import java.math.BigInteger;
import java.util.*;
import static app.launcherstation.mobile.LibraryRules.*;
import static app.launcherstation.mobile.InputRules.*;
import static app.launcherstation.mobile.InputRules.Option.*;

/** Seeded scenarios. Count one case per input tuple, regardless of assertion count. */
public class ScenarioTest {
    private static final int ROUNDS=12000;
    private static final long SEED=6122406L;
    private static final Random rand=new Random(SEED);
    static int iteration;
    static String suite;
    static int checks;
    static void check(boolean ok){
        checks++;
        if(!ok)throw new AssertionError(suite+" #"+iteration+" seed "+SEED);
    }
    static void library(){
        String[] ids={"com.example.runner","com.example.chess","com.mojang.minecraftpe",
            "com.unciv.app","@file.123","org.demo.launcher","@pairs.4","@nitro","@lume","app.editor"};
        ArrayList<String> visible=new ArrayList<>();
        ArrayList<String> installed=new ArrayList<>(),files=new ArrayList<>();
        String last=ids[rand.nextInt(ids.length)];
        int active=rand.nextInt(1<<ids.length);
        if(iteration%101==0)active=0;
        int fav=rand.nextInt(),manual=rand.nextInt(),hidden=rand.nextInt(),meta=rand.nextInt();
        String first="";
        for(int i=0;i<ids.length;i++){
            if((active&(1<<i))==0)continue;
            String key=ids[i];
            boolean star=(fav&(1<<i))!=0;
            boolean shown=include(key,ids[5],(meta&(1<<i))!=0,(manual&(1<<i))!=0,(hidden&(1<<i))!=0);
            boolean expected=(i<5||i==9)&&((hidden>>i)&1)==0&&(i==2||i==3||(((meta|manual)>>i)&1)==1);
            check(shown==expected);
            if(!shown)continue;
            visible.add(key);
            if(first.isEmpty())first=key;
            boolean app=i!=4;
            if(onShelf(2,app,star))installed.add(key);
            if(onShelf(3,app,star))files.add(key);
            check(onShelf(0,app,star)&&onShelf(1,app,star)==star);
            check(onShelf(2,app,star)==app&&onShelf(3,app,star)==!app);
        }
        check(Collections.disjoint(files,installed)&&visible.size()==files.size()+installed.size());
        String selected=resolve(last,visible.contains(last),first);
        check(visible.isEmpty()?selected.isEmpty():selected.equals(visible.contains(last)?last:visible.get(0)));
        if(!visible.isEmpty()){
            visible.remove(selected);
            String next=resolve(selected,false,visible.isEmpty()?"":visible.get(0));
            check(!next.equals(selected)&&(visible.isEmpty()?next.isEmpty():visible.contains(next)));
        }
    }
    static void navigation(){
        int size=rand.nextInt(10000),i=rand.nextInt(),d=rand.nextInt();
        if(iteration%37==0)size=0;
        if(iteration%29==0)size=1;
        if(iteration%71==0){i=Integer.MAX_VALUE;d=Integer.MAX_VALUE;}
        int got=next(i,d,size);
        if(size==0)check(got==-1);
        else{
            int expected=BigInteger.valueOf(i).add(BigInteger.valueOf(d)).mod(BigInteger.valueOf(size)).intValue();
            check(got>=0&&got<size&&got==expected);
            check(next(next(got,1,size),-1,size)==got);
            check(next(got,0,size)==got);
        }
    }
    static void input(){
        int x=rand.nextInt(201)-100,y=rand.nextInt(201)-100;
        float xf=x/100f,yf=y/100f;
        int zone=(2+rand.nextInt(15))*5;
        boolean flipX=rand.nextBoolean(),flipY=rand.nextBoolean();
        int mode=rand.nextInt(3);
        int dir=stick(0,0,xf,yf,mode,zone,flipX,flipY);
        int expected=Math.abs(x)>Math.abs(y)?Integer.signum(x)*(flipX?-1:1):
            2*Integer.signum(y)*(flipY?-1:1);
        if(mode==2||Math.max(Math.abs(x),Math.abs(y))<zone)expected=0;
        check(dir==expected);
        check(stick(1,0,xf,yf,mode,zone,flipX,flipY)==1);
        check(stick(0,-1,xf,yf,mode,zone,flipX,flipY)==-2);
        check(direction(xf,Float.NaN,zone)==0);
        check(scroll(xf,yf,false)==-scroll(xf,yf,true));
        check(pressed(xf,false)==(x>=62)&&pressed(xf,true)==(x>=35));
        check(scroll(xf,Float.POSITIVE_INFINITY,true)==0);
    }
    static void pictures(){
        int w=rand.nextInt(18000),h=rand.nextInt(18000);
        if((iteration&1)==0){w=12+rand.nextInt(6100);h=12+rand.nextInt(9000);}
        if(iteration%173==0)w=Integer.MAX_VALUE;
        boolean wide=rand.nextBoolean();
        int step=ImportRules.sample(w,h,wide);
        if(w<12||h<12||w>16384||h>16384||(long)w*h>80000000L){check(step==0);return;}
        check(step>=1&&Integer.bitCount(step)==1);
        long width=(long)Math.ceil((double)w/step),height=(long)Math.ceil((double)h/step);
        check(width*height<=(wide?2600000:520000));
        check(Math.max(width,height)<=(wide?2320:742));
        check(ImportRules.sample(h,w,wide)==step);
    }
    static void documents(){
        String[] ext={".iso",".CHD",".gBa",".rom",".N64",".nEs",".rvz",".Bin",".gdi",".cue"};
        String suffix=ext[rand.nextInt(ext.length)];
        String base="Teste "+iteration+" "+"a".repeat(rand.nextInt(155))+"🎮";
        String title=ImportRules.title(base+suffix);
        check(!title.isEmpty()&&base.startsWith(title)&&title.length()<=80);
        check(!Character.isHighSurrogate(title.charAt(title.length()-1)));
        String[] bad={"../","/","..\\","\u202e","\u200b","\t","\n","\0"};
        check(ImportRules.title(bad[rand.nextInt(bad.length)]+base+suffix).isEmpty());
        String[] reject={".apk",".APKS",".XAPK",".exe",".DEX",".aab",".js",".jar",".sh",".msi"};
        String unsafe=reject[rand.nextInt(reject.length)];
        check(ImportRules.title(base+unsafe+suffix).isEmpty());
        check(ImportRules.title(base+suffix+unsafe).isEmpty());
        check(!ImportRules.allowedType("  image/"+iteration));
    }
    static void profile(){
        ProfileTest.Fake store=new ProfileTest.Fake();
        String game="com.example.game"+iteration;
        String[] removed={"@pairs","@pairs.1","@pairs.7","@nitro","@lume"};
        String old=removed[rand.nextInt(removed.length)];
        boolean keep=rand.nextBoolean();
        store.data.put("last",keep?game:old);
        store.data.put("add."+game,true);store.data.put("star."+game,true);
        store.data.put("label.@file."+iteration,"x");
        store.data.put("control.PLAY."+old,74);
        store.data.put("hide."+old,true);
        ControlPrefs p=new ControlPrefs(store);p.retireBuiltins();
        check(store.getString("last","").equals(keep?game:""));
        check(!store.data.containsKey("control.PLAY."+old)&&!store.data.containsKey("hide."+old));
        check(store.getBoolean("add."+game,false)&&store.getBoolean("star."+game,false));
        check(store.getString("label.@file."+iteration,"").equals("x"));
        int zone=10+rand.nextInt(15)*5;
        check(p.put("",ZONE,zone));
        p.setCustom(game,true);
        int key=rand.nextInt(128);
        boolean free=(key>='A'&&key<='Z'&&"WASDFPM".indexOf(key)<0)||(key>='0'&&key<='9');
        check(p.put(game,PLAY,key)==free);
        check(p.get("",PLAY)=='J');
        check(!p.put(game,ZONE,zone+1)&&p.get(game,ZONE)==zone);
        check(p.put("",ZONE,zone==10?80:10)&&p.get(game,ZONE)==zone);
        p.reset(game,1);check(p.get(game,PLAY)=='J'&&p.get(game,ZONE)==zone);
        p.setCustom(game,false);check(p.get(game,ZONE)==p.get("",ZONE));
        Map<String,?> oldPrefs=store.getAll();
        p.retireBuiltins();check(store.data.equals(oldPrefs));
    }
    static void run(String name,Runnable f){
        suite=name;
        for(iteration=0;iteration<ROUNDS;iteration++)f.run();
        System.out.println(suite+" — "+ROUNDS+" cenários aprovados");
    }
    public static void main(String[] args){
        run("Biblioteca",ScenarioTest::library);
        run("Navegação",ScenarioTest::navigation);
        run("Acessórios",ScenarioTest::input);
        run("Imagens",ScenarioTest::pictures);
        run("Importação",ScenarioTest::documents);
        run("Perfis e migração",ScenarioTest::profile);
        System.out.println((ROUNDS*6)+" cenários, "+checks+" asserções, semente "+SEED);
    }
}
