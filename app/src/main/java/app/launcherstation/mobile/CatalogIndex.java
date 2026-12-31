package app.launcherstation.mobile;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** Build the index once per item. Match accents, punctuation, acronyms and word prefixes. */
final class CatalogIndex {
    private static final Pattern MARKS=Pattern.compile("\\p{M}+"), SEP=Pattern.compile("[^\\p{L}\\p{N}]+");
    static String clean(String raw){
        String lower=Normalizer.normalize(raw.toLowerCase(Locale.ROOT),Normalizer.Form.NFD);
        return SEP.matcher(MARKS.matcher(lower).replaceAll("")," ").replaceAll(" ").trim();
    }
    static String index(String title,String platform){
        String label=clean(title);
        StringBuilder initials=new StringBuilder();
        for(String s:label.split(" "))if(!s.isEmpty())initials.append(s.charAt(0));
        return " "+label+" "+label.replace(" ","")+" "+initials+" "+clean(platform);
    }
    static boolean matches(String index,String[] words){
        for(String w:words)if(!w.isEmpty()&&!index.contains(w))return false;
        return true;
    }
    static int nextDelay(boolean visible,int failures){
        return failures>0 ? Math.min(60000,3000<<Math.min(failures-1,5)) : visible ? 2000 : 30000;
    }
}