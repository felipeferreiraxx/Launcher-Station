package app.launcherstation.mobile;

public final class LibraryRules {
    private LibraryRules() {}
    public static final String[][] CATALOG = {
        {"SuperTuxKart", "org.supertuxkart.stk", "Corrida"},
        {"Shattered Pixel Dungeon", "com.shatteredpixel.shatteredpixeldungeon", "RPG"},
        {"Unciv", "com.unciv.app", "Estratégia"}
    };
    public static boolean known(String id) {
        for (String[] game : CATALOG) if (game[1].equals(id)) return true;
        return false;
    }
    public static boolean include(String id, String self, boolean classified, boolean manual, boolean hidden) {
        return id != null && !id.isEmpty() && !id.equals(self) && !hidden &&
               (classified || manual || known(id));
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
        return count <= 0 ? -1 : Math.floorMod(index + delta, count);
    }
}
