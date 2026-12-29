package app.launcherstation.mobile;
import android.content.SharedPreferences;
import android.os.SystemClock;
import java.time.LocalDate;
import java.util.*;
import static app.launcherstation.mobile.MainActivity.Entry;

/** Only successful dispatches followed by a lifecycle departure are registered. */
final class Journal {
    private final MainActivity a;
    private final SharedPreferences db;
    private String key;
    private long started;
    Journal(MainActivity a){
        this.a=a;db=a.getSharedPreferences("journal."+a.players.storage(),0);
    }
    boolean saving(){return db.getBoolean("enabled",true);}
    void toggle(){db.edit().putBoolean("enabled",!saving()).apply();}
    void clear(){db.edit().clear().putBoolean("enabled",saving()).apply();key=null;}
    int count(){return db.getInt("count",0);}
    long total(){return db.getLong("time",0);}
    long time(String id){return db.getLong("time:"+id,0);}
    int visits(String id){return db.getInt("n:"+id,0);}
    long last(String id){return db.getLong("last:"+id,0);}
    long xp(){return Math.min(Integer.MAX_VALUE,Math.max(0L,count()*10L+unique()*25L+days()*15L+total()/60000));}
    int rank(){return db.getInt("rank",0);}
    int days(){return db.getInt("days",0);}
    int unique(){return db.getInt("unique",0);}
    long daily(LocalDate date){return db.getLong("d:"+date.toEpochDay(),0);}
    List<Entry> list(boolean recents){
        List<Entry> out=new ArrayList<>();
        for(Entry e:a.games)if(last(e.id)>0)out.add(e);
        out.sort((l,r)->{int cmp=recents?0:Long.compare(time(r.id),time(l.id));
            return cmp==0?Long.compare(last(r.id),last(l.id)):cmp;});
        return out;
    }
    void leave(Entry game){
        if(!saving()||game==null||key!=null)return;
        a.house.played(game);a.friends.playing(game);key=game.id;started=SystemClock.elapsedRealtime();
        LocalDate today=LocalDate.now();
        int n=visits(key);
        SharedPreferences.Editor ed=db.edit().putLong("last:"+key,System.currentTimeMillis())
            .putInt("n:"+key,n+1).putInt("count",count()+1);
        if(n==0)ed.putInt("unique",unique()+1);
        if(db.getLong("day",-1)<today.toEpochDay())ed.putLong("day",today.toEpochDay()).putInt("days",days()+1);
        ed.apply();
    }
    void returned(){
        if(key==null)return;
        long ms=PlayRules.duration(started,SystemClock.elapsedRealtime());
        int rank=PlayRules.rank(count(),unique(),days(),total()+ms);
        SharedPreferences.Editor ed=db.edit().putLong("time:"+key,time(key)+ms).putLong("time",total()+ms)
            .putInt("rank",Math.max(rank,rank()));
        // Split overnight sessions at local midnight, including time zone changes.
        java.time.ZonedDateTime now=java.time.ZonedDateTime.now();
        LocalDate date=now.toLocalDate();
        long today=Math.min(ms,Math.max(0,java.time.Duration.between(date.atStartOfDay(now.getZone()),now).toMillis()));
        ed.putLong("d:"+date.toEpochDay(),daily(date)+today);
        if(ms>today)ed.putLong("d:"+date.minusDays(1).toEpochDay(),daily(date.minusDays(1))+ms-today);
        for(String field:db.getAll().keySet())if(field.startsWith("d:")){
            try{if(Long.parseLong(field.substring(2))<date.toEpochDay()-6)ed.remove(field);}
            catch(NumberFormatException invalid){ed.remove(field);}
        }
        if(rank>rank()){a.tone(a.starSound);a.tip("Troféu conquistado  ·  "+new String[]{"","Bronze","Prata","Ouro","Platina"}[rank]);}
        ed.apply();key=null;
    }
}
