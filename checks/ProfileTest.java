package app.launcherstation.mobile;

import java.util.*;
import android.content.SharedPreferences;
import static app.launcherstation.mobile.InputRules.Option.*;

class ProfileTest {
    static final class Fake implements SharedPreferences {
        Map<String,Object> data=new HashMap<>();
        public boolean getBoolean(String k,boolean def){return (Boolean)data.getOrDefault(k,def);}
        public int getInt(String k,int def){return (Integer)data.getOrDefault(k,def);}
        public String getString(String k,String def){return (String)data.getOrDefault(k,def);}
        public Map<String,?> getAll(){return new HashMap<>(data);}
        public Editor edit(){
            return new Editor(){
                Map<String,Object> pending=new HashMap<>();
                public Editor putBoolean(String k,boolean v){pending.put(k,v);return this;}
                public Editor putString(String k,String v){pending.put(k,v);return this;}
                public Editor putLong(String k,long v){pending.put(k,v);return this;}
                public Editor putInt(String k,int v){pending.put(k,v);return this;}
                public Editor remove(String k){pending.put(k,null);return this;}
                public void apply(){pending.forEach((k,v)->{if(v==null)data.remove(k);else data.put(k,v);});}
            };
        }
    }
    static int checks;
    static void check(boolean pass){if(!pass)throw new AssertionError("Perfil "+checks);checks++;}
    public static void main(String[] args){
        Fake storage=new Fake();
        String game="example.runner",other="example.puzzle";
        storage.data.put("last","@lume");
        storage.data.put("label.@file.keep","Keep");
        storage.data.put("own.@pairs.1",true);
        storage.data.put("control.ZONE.@nitro",55);
        storage.data.put("star."+game,true);
        new ControlPrefs(storage).retireBuiltins();
        check(storage.getString("last","").isEmpty()&&!storage.data.containsKey("own.@pairs.1"));
        check(!storage.data.containsKey("control.ZONE.@nitro"));
        check(storage.getString("label.@file.keep","").equals("Keep")&&storage.getBoolean("star."+game,false));
        ControlPrefs p=new ControlPrefs(storage);
        check(!p.custom(game)&&!p.put(game,ZONE,70));
        check(p.put("",ZONE,65)&&p.put("",PLAY,'8')&&p.put("",REVERSE,1));
        check(!p.put("",PLAY,'W')&&!p.put("",PLAY,'F'));
        check(p.get(game,PLAY)=='8'&&p.get(other,REVERSE)==1);
        p.setCustom(game,true);
        for(InputRules.Option o:values())if(o.group<3)check(p.get("",o)==p.get(game,o));
        check(p.put(game,ZONE,10)&&p.put(game,STICK,1)&&p.put(game,INVERT_X,1));
        check(!p.put(game,ZONE,99)&&!p.put(game,STICK,3));
        check(p.put(game,MIDDLE,4)&&p.put(game,PAD_START,3));
        check(p.put("",WASD,1)&&p.put("",PLAY,'7'));
        p=new ControlPrefs(storage);
        check(p.custom(game)&&!p.custom(other));
        check(p.get(game,ZONE)==10&&p.get(other,ZONE)==65);
        check(p.get(game,PAD_START)==3&&p.get(other,PAD_START)==2);
        check(p.get(game,WASD)==0&&p.get(other,WASD)==1);
        check(p.get(game,PLAY)=='8'&&p.get(other,PLAY)=='7');
        check(p.get(game,MIDDLE)==4&&p.get(other,MIDDLE)==2);
        p.reset(game,0);
        check(p.get(game,STICK)==0&&p.get(game,ZONE)==35&&p.get(game,INVERT_X)==0);
        check(p.get(game,MIDDLE)==4&&p.get(other,ZONE)==65);
        p.setCustom(game,false);
        for(InputRules.Option o:values())check(p.get(game,o)==p.get("",o));
        System.out.println(checks+" verificações de perfil aprovadas");
    }
}
