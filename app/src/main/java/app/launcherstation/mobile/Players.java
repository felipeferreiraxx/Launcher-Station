package app.launcherstation.mobile;

import android.content.SharedPreferences;
import java.text.Normalizer;

/** A local preferences directory. Names are display strings, never keys or file paths. */
final class Players {
    static final int MAX=5, ICONS=5;
    private final SharedPreferences index;
    final int active;
    Players(SharedPreferences store){
        index=store;
        int last=store.getInt("active",0);
        active=last>=0&&last<count()?last:0;
    }
    int count(){return Math.min(MAX,Math.max(1,index.getInt("count",1)));}
    String name(int id){return index.getString("name."+id,"Jogador "+(id+1));}
    int icon(int id){
        int i=index.getInt("icon."+id,id==0?2:id%ICONS);
        return i<0||i>=ICONS?0:i;
    }
    // Slots are compacted for presentation, but stored data always uses a permanent ID.
    int storage(int slot){return index.getInt("storage."+slot,slot);}
    int storage(){return storage(active);}
    int guest(){return index.getInt("guest",-1);}
    boolean isGuest(){return guest()==active;}
    boolean addGuest(){
        if(count()>=MAX||guest()>=0)return false;
        int id=count();
        String label="Convidado";
        for(int i=0;i<=MAX;i++){
            if(save(id,label,0).isEmpty()){
                index.edit().putInt("guest",id).putInt("previous",active).apply();
                return activate(id);
            }
            label="Convidado "+(i+2);
        }
        return false;
    }
    // Remove only an explicitly selected slot. Never let a new profile inherit its files.
    boolean remove(int slot){
        int n=count();
        if(n<=1||slot<0||slot>=n)return false;
        SharedPreferences.Editor e=index.edit();
        int next=index.getInt("nextStorage",MAX);
        for(int i=slot;i<n-1;i++)e.putString("name."+i,name(i+1)).putInt("icon."+i,icon(i+1)).putInt("storage."+i,storage(i+1));
        e.remove("name."+(n-1)).remove("icon."+(n-1)).remove("storage."+(n-1));
        int to=active==slot?0:active>slot?active-1:active;
        if(guest()==slot){
            to=Math.min(n-2,index.getInt("previous",0));
            e.remove("guest").remove("previous");
        }else if(guest()>slot)e.putInt("guest",guest()-1);
        e.putInt("count",n-1).putInt("active",to).putInt("nextStorage",next).putBoolean("automatic",false).apply();
        return true;
    }
    boolean auto(){return index.getBoolean("automatic",false);}
    void auto(boolean enabled){index.edit().putBoolean("automatic",enabled).apply();}
    static String library(int index){return index==0?"library":"library.user."+index;}
    static String artKey(int index,String game){return index==0?game:"player:"+index+":"+game;}
    static String normalize(String raw){
        if(raw==null||raw.length()>96)return "";
        String s=Normalizer.normalize(raw,Normalizer.Form.NFC).replaceAll("[\\p{C}\\p{Z}\\s]+"," ").trim();
        if(s.codePointCount(0,s.length())>16||!s.matches(".*[\\p{L}\\p{N}\\p{So}].*"))return "";
        return s;
    }
    String save(int id,String raw,int avatar){
        String name=normalize(raw);
        if(name.isEmpty())return "Use de 1 a 16 caracteres e inclua uma letra, um número ou um emoji.";
        if(id<0||id>count()||id>=MAX||avatar<0||avatar>=ICONS)return "Escolha um perfil e um avatar válidos.";
        for(int i=0;i<count();i++)if(i!=id&&name.equalsIgnoreCase(name(i)))return "Esse nome já está em uso.";
        SharedPreferences.Editor edit=index.edit();
        if(id==count()&&index.getInt("nextStorage",0)>=MAX){
            int next=index.getInt("nextStorage",MAX);
            edit.putInt("storage."+id,next).putInt("nextStorage",next+1);
        }
        edit.putString("name."+id,name).putInt("icon."+id,avatar)
            .putInt("count",Math.max(count(),id+1)).apply();
        return "";
    }
    boolean activate(int id){
        if(id<0||id>=count())return false;
        index.edit().putInt("active",id).apply();return true;
    }
}
