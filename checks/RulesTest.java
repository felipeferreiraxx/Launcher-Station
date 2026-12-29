import static app.launcherstation.mobile.LibraryRules.*;
import java.util.HashSet;

class RulesTest {
    static int n;
    static void check(boolean ok) {
        if (!ok) throw new AssertionError("Falha no teste " + (n+1));
        n++;
    }
    public static void main(String[] args) {
        check(include("g","self",true,false,false));
        check(!include("g","self",false,false,false));
        check(include("g","self",false,true,false));
        check(!include("self","self",true,true,false));
        check(!include(null,"self",true,true,false));
        check(!include("","self",true,true,false));
        check(!include("g","self",true,true,true));
        for(String pkg:new String[]{"com.mojang.minecraftpe","com.roblox.client","com.supercell.clashroyale",
            "com.supercell.clashofclans","com.supercell.brawlstars","com.dts.freefireth","com.dts.freefiremax","com.tencent.ig",
            "com.activision.callofduty.shooter","com.epicgames.fortnite","com.kiloo.subwaysurf","com.Psyonix.RL2D"}){
            check(include(pkg,"self",false,false,false));
            check(!include(pkg,"self",false,true,true));
            check(!include(pkg+".unrelated","self",false,false,false));
            check(known(pkg)==java.util.Set.of("com.roblox.client","com.supercell.brawlstars","com.dts.freefireth","com.tencent.ig","com.activision.callofduty.shooter").contains(pkg));
        }
        var seen = new HashSet<String>();
        check(DISCOVER.length==16);
        for(String[] g:DISCOVER){
            check(g.length==4&&seen.add(g[1]));
            check(Integer.parseInt(g[3])>=0&&Integer.parseInt(g[3])<16);
            check(g[1].matches("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+"));
            check(playUrl(g[1]).equals("https://play.google.com/store/apps/details?id="+g[1]));
            check(include(g[1],"self",false,false,false));
            check(!include(g[1],"self",true,true,true));
        }
        for (String[] g : CATALOG) {
            check(seen.add(g[1]));
            check(include(g[1],"self",false,false,false));
            check(!include(g[1],"self",true,true,true));
            check(playUrl(g[1]).equals("https://play.google.com/store/apps/details?id="+g[1]));
        }
        for (String bad : new String[]{null,"","x","a&next=http://other","org.supertuxkart.stk123"}) {
            try { playUrl(bad); throw new AssertionError(); }
            catch (IllegalArgumentException ok) { n++; }
        }
        check(axis(0,false)==0); check(axis(-1,true)==-1); check(axis(.60f,false)==1);
        check(axis(.60f,true)==0); check(axis(.77f,true)==0); check(axis(.8f,true)==1);
        check(next(0,-1,6)==5); check(next(5,1,6)==0); check(next(0,1,0)==-1);
        check(next(0,1,1)==0);
        System.out.println(n+" verificações de lógica aprovadas");
    }
}
