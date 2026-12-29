package app.launcherstation.mobile;

public final class LibraryRules {
    private LibraryRules() {}
    public static final String[][] CATALOG = {
        {"GTA: San Andreas", "com.rockstargames.gtasa", "Mundo aberto", "PS2"},
        {"Bully: Anniversary Edition", "com.rockstargames.bully", "Aventura", "PS2"},
        {"Max Payne Mobile", "com.rockstar.maxpayne", "Ação", "PS2"},
        {"GTA: Vice City", "com.rockstargames.gtavc", "Mundo aberto", "PS2"},
        {"Hitman: Blood Money — Reprisal", "com.feralinteractive.hitmanbloodmoney_android", "Furtividade", "PS2"},
        {"Red Dead Redemption", "com.rockstargames.rdr", "Mundo aberto", "PS3"},
        {"GRID Autosport", "com.feralinteractive.gridas", "Corrida", "PS3"},
        {"Tomb Raider", "com.feralinteractive.tombraider_android", "Aventura", "PS3"},
        {"Brawlhalla", "air.com.ubisoft.brawl.halla.platform.fighting.action.pvp", "Luta", "PS4"},
        {"Alien: Isolation", "com.feralinteractive.alienisolation_android", "Suspense", "PS4"},
        {"Wreckfest", "com.hg.wreckfest", "Corrida", "PS4"},
        {"Dead Cells", "com.playdigious.deadcells.mobile", "Ação", "PS4"},
        {"Stardew Valley", "com.chucklefish.stardewvalley", "Simulação", "PS4"},
        {"SuperTuxKart", "org.supertuxkart.stk", "Corrida", "Livres"},
        {"Shattered Pixel Dungeon", "com.shatteredpixel.shatteredpixeldungeon", "RPG", "Livres"},
        {"Unciv", "com.unciv.app", "Estratégia", "Livres"}
    };
    // Editorial illustrations, not logos. Ranking snapshot for Brazil, 29 Dec 2026.
    public static final String[][] DISCOVER = {
        {"Projeto Grau 2","com.InsanityGroup.ProjetoGrau2","Motos","0"},
        {"Roblox","com.roblox.client","Criação","1"},
        {"Free Fire","com.dts.freefireth","Battle royale","2"},
        {"Brawl Stars","com.supercell.brawlstars","Arena","3"},
        {"eFootball","jp.konami.pesam","Futebol","4"},
        {"Paper.io 2","io.voodoo.paper2","Casual","14"},
        {"Asphalt Legends","com.gameloft.android.ANMP.GloftA9HM","Corrida","5"},
        {"Call of Duty Mobile","com.activision.callofduty.shooter","Ação","6"},
        {"Genshin Impact","com.miHoYo.GenshinImpact","Aventura","7"},
        {"Honkai Star Rail","com.HoYoverse.hkrpgoversea","RPG","8"},
        {"Granny","com.dvloper.granny","Terror","9"},
        {"Descenders","com.noodlecake.descenders","Esportes","10"},
        {"Grimvalor","com.direlight.grimvalor","RPG de ação","11"},
        {"Beach Buggy Racing","com.vectorunit.purple.googleplay","Corrida","12"},
        {"PUBG Mobile","com.tencent.ig","Battle royale","13"},
        {"Hay Day","com.supercell.hayday","Simulação","15"}
    };
    public static boolean known(String id) {
        for (String[] game : DISCOVER) if (game[1].equals(id)) return true;
        for (String[] game : CATALOG) if (game[1].equals(id)) return true;
        return false;
    }
    // Fallback for games whose distribution omits the Android category.
    private static boolean recognized(String id){
        switch(id){
            case "org.rems.rsdkv5":case "com.mojang.minecraftpe":case "com.roblox.client":
            case "com.supercell.clashroyale":case "com.supercell.clashofclans":
            case "com.supercell.brawlstars":case "com.dts.freefireth":
            case "com.dts.freefiremax":case "com.tencent.ig":
            case "com.activision.callofduty.shooter":case "com.epicgames.fortnite":
            case "com.kiloo.subwaysurf":case "com.Psyonix.RL2D":return true;
            default:return false;
        }
    }
    static boolean retired(String id){
        return id!=null&&id.startsWith("@")&&(id.equals("@lume")||id.equals("@nitro")||id.equals("@pairs")||
            id.matches("@pairs[.][0-7]"));
    }
    static String resolve(String previous,boolean present,String first){
        if(present&&previous!=null&&!previous.isEmpty()&&!retired(previous))return previous;
        return first==null?"":first;
    }
    static boolean onShelf(int filter,boolean installed,boolean favorite){
        return filter==0||filter==1&&favorite||filter==2&&installed||filter==3&&!installed;
    }
    public static boolean include(String id, String self, boolean classified, boolean manual, boolean hidden) {
        return id != null && !id.trim().isEmpty() && !retired(id) && !id.equals(self) && !hidden &&
               (classified || manual || known(id) || recognized(id));
    }
    public static String playUrl(String id) {
        if (!known(id)) throw new IllegalArgumentException("Fora do catálogo");
        return "https://play.google.com/store/apps/details?id=" + id;
    }
    public static int axis(float v, boolean highThreshold) {
        float threshold = highThreshold ? 0.78f : 0.52f;
        return v >= threshold ? 1 : v <= -threshold ? -1 : 0;
    }
    public static int next(int index, int delta, int count) {
        return count <= 0 ? -1 : (int)Math.floorMod((long)index + delta, (long)count);
    }
}
