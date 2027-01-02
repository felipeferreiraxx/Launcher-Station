package app.launcherstation.mobile;

import java.io.*;
import java.util.*;
import android.content.SharedPreferences;

/** IO runs off the UI thread. The existing library always wins over a receipt. */
final class DownloadIndex {
    final List<DownloadRecord> found=new ArrayList<>();
    int skipped;
    private final File folder;
    private final int owner;
    DownloadIndex(File dir,int profile){folder=dir;owner=profile;}

    private DownloadRecord existing(Map<String,?> values,String key)throws IOException{
        String doc=(String)values.get("doc."+key);
        if(!PspRules.privateCopy(doc))throw new IOException();
        File file=new File(folder,doc.substring(PspRules.LOCAL.length()));
        Long time=(Long)values.get("downloaded."+key);
        return new DownloadRecord(owner,key,doc,(String)values.get("label."+key),
                (String)values.get("download.digest."+key),file.length(),time==null?0L:time,
                Boolean.TRUE.equals(values.get("bt3."+key)),Boolean.TRUE.equals(values.get("pin."+key)),
                Boolean.TRUE.equals(values.get("star."+key)),Boolean.TRUE.equals(values.get("hide."+key)));
    }
    void scan(Map<String,?> values){
        // Installations from 3.0.11/12 already have verified digests and UUIDs. No copy or rehash.
        HashSet<String> linked=new HashSet<>();
        for(String pref:values.keySet()){
            if(!pref.startsWith("doc."))continue;
            if(values.get(pref) instanceof String)linked.add((String)values.get(pref));
            String key=pref.substring(4);
            if(!DownloadRecord.catalogKey(key))continue;
            try{
                DownloadRecord r=existing(values,key);
                if(!r.present(folder)){skipped++;continue;}
                DownloadRecord old=null;
                try{old=DownloadRecord.read(r.index(folder),owner);}catch(IOException ignored){}
                if(old==null)r.save(folder);
                else if(!old.key.equals(key)||!old.digest.equals(r.digest)||old.size!=r.size)skipped++;
            }catch(IOException|RuntimeException ignored){skipped++;}
        }
        File[] entries=folder.listFiles((dir,name)->DownloadRecord.receipt(name));
        if(entries==null)return;
        Set<String> keys=new HashSet<>(),duplicates=new HashSet<>();
        for(File file:entries){
            try{
                DownloadRecord r=DownloadRecord.read(file,owner);
                if(values.containsKey("doc."+r.key)||linked.contains(r.doc))continue;
                Object known=values.get("download.digest."+r.key);
                // A staged receipt without the final media file is never an installation.
                if((known!=null&&!r.digest.equals(known))||!r.verified(folder)){skipped++;continue;}
                if(!keys.add(r.key))duplicates.add(r.key);
                found.add(r);
            }catch(IOException|RuntimeException ignored){skipped++;}
        }
        if(!duplicates.isEmpty()){
            skipped+=duplicates.size();
            found.removeIf(r->duplicates.contains(r.key));
        }
    }
    int merge(SharedPreferences prefs){
        if(found.isEmpty())return 0;
        int restored=0;
        SharedPreferences.Editor change=prefs.edit();
        for(DownloadRecord r:found){
            String key=r.key;
            if(prefs.contains("doc."+key)||!r.index(folder).isFile()||r.data(folder).length()!=r.size)continue;
            change.putString("doc."+key,r.doc).putString("download.digest."+key,r.digest)
                .putBoolean("bt3."+key,r.bt3);
            if(!prefs.contains("label."+key))change.putString("label."+key,r.title);
            if(!prefs.contains("downloaded."+key))change.putLong("downloaded."+key,r.when);
            if(!prefs.contains("add."+key))change.putBoolean("add."+key,true);
            if(r.pin&&!prefs.contains("pin."+key))change.putBoolean("pin."+key,true);
            if(r.star&&!prefs.contains("star."+key))change.putBoolean("star."+key,true);
            if(r.hidden&&!prefs.contains("hide."+key))change.putBoolean("hide."+key,true);
            restored++;
        }
        if(restored>0)change.apply();
        return restored;
    }
}
