package app.launcherstation.mobile;

import java.util.Locale;
import java.util.Set;

/** File names are labels only. Never use a provider name as a path or executable. */
public final class ImportRules {
    private ImportRules(){}
    public static final int MAX_BYTES=12*1024*1024;
    private static final Set<String> TYPES=new java.util.HashSet<>(java.util.Arrays.asList(
        "gb","gbc","gba","nes","sfc","smc","n64","z64","v64","nds","gen","sms","gg","pce",
        "chd","cso","iso","rvz","gcz","pbp","3ds","wad","gdi","cue","bin","rom"));
    static String shorten(String s){
        if(s.length()<=80)return s;
        int end=Character.isHighSurrogate(s.charAt(79))?79:80;
        return s.substring(0,end);
    }
    static String title(String raw){
        if(raw==null||raw.length()>220||raw.contains("/")||raw.contains("\\")||
            !raw.equals(raw.replaceAll("[\\p{Cc}\\p{Cf}]","")))return "";
        String s=raw.trim();
        int dot=s.lastIndexOf('.');
        if(dot<1||!TYPES.contains(s.substring(dot+1).toLowerCase(Locale.ROOT)))return "";
        String base=s.substring(0,dot).trim();
        if(base.isEmpty()||base.startsWith(".")||base.toLowerCase(Locale.ROOT).matches(".*[.](apk|apks|xapk|aab|exe|msi|dex|js|sh|jar)"))return "";
        return shorten(base);
    }
    static int sample(int w,int h,boolean wide){
        if(w<12||h<12||w>16384||h>16384||(long)w*h>80000000L)return 0;
        int target=wide?1600:512,scale=1;
        // Some decoders round both sampled edges up. Budget for that upper bound.
        while((Math.max(w,h)+scale-1)/scale>target*1.45||
            (long)((w+scale-1)/scale)*((h+scale-1)/scale)>(wide?2600000:520000))scale*=2;
        return scale;
    }
    static boolean allowedType(String type){
        if(type==null)return true;
        String t=type.trim().toLowerCase(Locale.ROOT);
        return !(t.contains("android.package")||t.contains("javascript")||t.contains("x-executable")||
            t.contains("x-msdos")||t.contains("x-msdownload")||t.contains("html")||t.contains("x-sh")||t.startsWith("image/"));
    }
}
