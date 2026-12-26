package app.launcherstation.mobile;

import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;

/** A document shortcut. Format checks do not authenticate a commercial game. */
final class PspRules {
    static final String TITLE="God of War: Ghost of Sparta";
    static final String GAME="@file.psp.ghost";
    static final String EMULATOR="org.ppsspp.ppsspp";
    static final String GOLD="org.ppsspp.ppssppgold";
    static final String PLAY="com.android.vending";
    static final String URL="https://play.google.com/d?id="+EMULATOR;
    static final String LISTING="https://play.google.com/store/apps/details?id="+EMULATOR;
    static String action(boolean installed,boolean linked){
        return !installed?"Instalar PPSSPP":linked?"Jogar":"Importar minha cópia";
    }
    static boolean allowed(String filename){
        if(ImportRules.title(filename).isEmpty())return false;
        String name=filename.trim().toLowerCase(Locale.ROOT);
        return name.endsWith(".iso")||name.endsWith(".cso");
    }
    static boolean named(String filename){
        String stem=ImportRules.title(filename).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","");
        return stem.contains("ghostofsparta");
    }
    static boolean format(String name,InputStream input)throws IOException{
        if(input==null||!allowed(name))return false;
        boolean iso=name.trim().toLowerCase(Locale.ROOT).endsWith(".iso");
        byte[] prefix=new byte[iso?32768+2048:24];
        int n=0;
        while(n<prefix.length){
            int size=input.read(prefix,n,prefix.length-n);
            if(size<=0)return false;
            n+=size;
        }
        if(iso)return prefix[32768]==1&&prefix[32769]=='C'&&prefix[32770]=='D'
            &&prefix[32771]=='0'&&prefix[32772]=='0'&&prefix[32773]=='1'&&prefix[32774]==1;
        return prefix[0]=='C'&&prefix[1]=='I'&&prefix[2]=='S'&&prefix[3]=='O'&&
            prefix[16]==0&&prefix[17]==8&&prefix[18]==0&&prefix[19]==0&&
            (prefix[20]&255)<=2&&(prefix[21]&255)<32;
    }
}
