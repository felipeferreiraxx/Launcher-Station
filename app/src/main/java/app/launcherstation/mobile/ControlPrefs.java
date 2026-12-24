package app.launcherstation.mobile;

import android.content.SharedPreferences;
import java.util.Locale;
import app.launcherstation.mobile.InputRules.Option;

final class ControlPrefs {
    private final SharedPreferences storage;
    ControlPrefs(SharedPreferences storage){this.storage=storage;}
    // Remove only settings scoped to the retired built-in IDs, once per installation.
    void retireBuiltins(){
        if(storage.getBoolean("migration.externalOnly",false))return;
        SharedPreferences.Editor edit=storage.edit();
        String last=storage.getString("last","");
        if(LibraryRules.retired(last))edit.remove("last");
        edit.remove("lume.level").remove("nitro.best").remove("control.DEMO.");
        for(String key:storage.getAll().keySet()){
            int i=key.lastIndexOf(".@");
            if(i>=0&&LibraryRules.retired(key.substring(i+1)))edit.remove(key);
        }
        edit.putBoolean("migration.externalOnly",true).apply();
    }
    boolean custom(String game){return !game.isEmpty()&&storage.getBoolean("own."+game,false);}
    String key(String game,Option o){
        return "control."+o.name()+"."+(o.group<3?game:"");
    }
    int get(String game,Option o){
        String scope=custom(game)?game:"";
        int def=o.initial;
        if(o==Option.ZONE&&storage.getBoolean("dead",false))def=80;
        if(o==Option.MUTE||o==Option.REDUCE||o==Option.SWAP||o==Option.WASD||o==Option.REVERSE)
            def=storage.getBoolean(o.name().toLowerCase(Locale.ROOT),false)?1:0;
        return o.check(storage.getInt(key(scope,o),def));
    }
    boolean put(String game,Option o,int val){
        if(o.check(val)!=val||!game.isEmpty()&&!custom(game))return false;
        if(o.isKey())for(Option other:Option.values())
            if(other!=o&&other.isKey()&&get(game,other)==val)return false;
        storage.edit().putInt(key(game,o),val).apply();
        return true;
    }
    void setCustom(String game,boolean enable){
        if(game.isEmpty())return;
        SharedPreferences.Editor e=storage.edit().putBoolean("own."+game,enable);
        for(Option o:Option.values())if(o.group<3){
            if(enable)e.putInt(key(game,o),get("",o));else e.remove(key(game,o));
        }
        e.apply();
    }
    void reset(String game,int group){
        SharedPreferences.Editor e=storage.edit();
        for(Option o:Option.values())if(o.group==group)e.putInt(key(game,o),o.initial);
        e.apply();
    }
}
