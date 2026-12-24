package app.launcherstation.mobile;

public class ImportTest {
    static int checks;
    static void test(boolean ok) {
        if(!ok)throw new AssertionError("Falha na importação " + checks);
        checks++;
    }
    public static void main(String[] args) {
        for(String name:new String[]{null,"abc","a.","..gb","game.apk","x.apks","game.zip","page.html",
            "a.iso.exe","/sdcard/x.iso","../game.nes","a\\b.gb","x\u202e.gba","a\n.gba","a\u0000.chd","a".repeat(400)+".gb"})
            test(ImportRules.title(name).isEmpty());
        for(String ext:new String[]{"GBA","ChD","ISO","CUE","Rvz","cso","sfc","gba","nes","NDS","bin","pce","n64","gbc","smc"})
            test(ImportRules.title("Aventura do João."+ext).equals("Aventura do João"));
        for(String type:new String[]{"application/vnd.android.package-archive","image/webp","application/x-sh",
            "application/x-msdownload","text/html","text/JavaScript","application/x-executable"})
            test(!ImportRules.allowedType(type));
        test(ImportRules.allowedType("application/octet-stream"));
        test(ImportRules.allowedType(null));
        test(ImportRules.allowedType("application/x-gba-rom"));
        for(int[] dim:new int[][]{{-1,2},{0,0},{20000,150},{16000,16000},{Integer.MAX_VALUE,2},{10,2000}})
            test(ImportRules.sample(dim[0],dim[1],true)==0);
        for(int[] size:new int[][]{{12,12},{3840,2160},{256,256},{16000,920},{12000,6000},{1920,1080},{512,384},{300,1600}}){
            for(boolean wide:new boolean[]{false,true}){
                int step=ImportRules.sample(size[0],size[1],wide);
                test(step>=1&&(step&(step-1))==0);
                test((long)size[0]*size[1]/step/step<=(wide?2600000:520000));
            }
        }
        for(String[] row:LibraryRules.CATALOG){
            test(row.length==4&&java.util.List.of("PS2","PS3","PS4","Livres").contains(row[3]));
            test(row[1].matches("[a-z][a-z0-9_]*(\\.[a-z0-9_]+)+"));
        }
        System.out.println(checks+" verificações de importação, imagens e catálogo aprovadas");
    }
}
