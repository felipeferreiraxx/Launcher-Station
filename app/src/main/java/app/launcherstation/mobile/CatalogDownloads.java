package app.launcherstation.mobile;

import java.io.*;
import java.util.*;
import android.content.*;
import android.os.*;
import app.launcherstation.mobile.StationCatalog.Item;

/** The foreground service owns ongoing work. A screen is only an optional observer.
 * State transitions run on the main looper. The serial worker only writes validated prefixes. */
final class CatalogDownloads {
    private static CatalogDownloads instance;
    static CatalogDownloads attach(MainActivity a,StationCatalog view,String media){
        int id=a.players.storage();
        if(instance!=null&&instance.owner!=id){
            instance.detach(instance.ui);
            instance.cancel();
            instance=null;
        }
        if(instance==null)instance=new CatalogDownloads(a,id,media);
        instance.ui=view;
        if(!instance.checked)instance.recover(false);
        return instance;
    }
    static CatalogDownloads pending(){return instance!=null&&instance.busy?instance:null;}
    static void erase(int id){
        if(instance!=null&&instance.owner==id){instance.cancel();instance=null;}
    }
    private final int owner;
    private final Context app;
    private final SharedPreferences prefs;
    private final String media;
    private final Handler timer=new Handler(Looper.getMainLooper());
    private final Map<String,Item> byKey=new HashMap<>();
    private StationCatalog ui;
    private StationDownloadService service;
    private boolean started,invalid;
    private long position;
    private CatalogDownloads(MainActivity a,int id,String server){
        owner=id;media=server;app=a.getApplicationContext();
        prefs=app.getSharedPreferences(Players.library(owner),0);
        pendingRestore=prefs.contains(SAVED);
        folder=new File(app.getNoBackupFilesDir(),"psp-"+owner);
    }
    void detach(StationCatalog screen){if(ui==screen)ui=null;}
    private boolean valid(){
        return !invalid&&instance==this&&owner==new Players(app.getSharedPreferences("players",0)).storage()
            &&!app.getSharedPreferences("station.locks",0).getBoolean("child."+owner,false);
    }
    private boolean checked,catalogReady;
    boolean checking;
    int recovered,unavailable;
    void recover(boolean manual){
        if(checking||busy||!valid())return;
        checked=true;checking=true;
        IO.execute(()->{
            DownloadIndex index=new DownloadIndex(folder,owner);
            try{index.scan(prefs.getAll());}catch(RuntimeException ignored){index.skipped++;}
            timer.post(()->{
                checking=false;
                if(!valid()){checked=false;return;}
                int restored=index.merge(prefs);
                recovered+=restored;unavailable=index.skipped;
                if(catalogReady&&pendingRestore)restore();
                if(active!=null&&!busy&&installed(active)){
                    active=queue.pollFirst();
                    while(active!=null&&installed(active))active=queue.pollFirst();
                    saveQueue();
                }
                if(ui!=null)ui.repaired(restored,manual);
            });
        });
    }
    void sync(Map<String,Item> entries){
        catalogReady=true;
        byKey.clear();byKey.putAll(entries);
        queue.removeIf(t->!t.same(byKey.get(t.key)));
        if(checking)return;
        if(pendingRestore)restore();
        else if(active!=null)saveQueue();
    }
    private boolean installed(Item t){return prefs.contains("doc."+t.key);}
    private void refresh(){if(ui!=null)ui.refresh();}
    private void cancel(){
        invalid=true;paused=true;busy=false;
        end();
    }
    private void end(){
        started=false;
        StationDownloadService last=service;
        service=null;
        if(last!=null)last.done(this);
    }
    void stopped(StationDownloadService last){
        if(service!=last)return;
        service=null;paused=true;
        message="Transferência interrompida. Escolha Retomar.";
        refresh();
    }
    void pause(){
        if(!busy)return;
        paused=true;message="Pausando…";
        if(ui!=null)ui.progress(message);
        if(service!=null)service.update(this,true);
    }
    void discard(){
        if(busy||active==null||!valid())return;
        Item selected=active;
        IO.execute(()->partial(selected).delete());
        active=null;message="Download descartado.";saveQueue();next();
    }
    int percent(){return active==null?0:(int)Math.min(100,position*100/active.size);}
    String notice(){
        if(paused)return "Pausando…";
        if(playing)return "Em espera até o fim da partida";
        if(active!=null&&message.startsWith(active.title+"   ·   "))return message.substring(active.title.length()+7);
        return message;
    }
    private final File folder;
    final ArrayDeque<Item> queue=new ArrayDeque<>();
    private volatile boolean paused,playing;
    void gameplay(boolean active){playing=active;if(service!=null)service.update(this,true);}
    private boolean shouldPause(){
        // Keep a queued download off the CPU and storage while a PS2 session is active.
        while(playing&&!paused){
            try{Thread.sleep(180);}catch(InterruptedException ex){Thread.currentThread().interrupt();return true;}
        }
        return paused;
    }
    boolean busy;
    Item active;
    String message="Buscando jogos…";
    private boolean pendingRestore;
    private static final String SAVED="catalog.queue.1";
    static final int LIMIT=32;
    // Only store (id,digest), never an absolute path, bearer token or user-supplied URL.
    void saveQueue(){
        StringBuilder ids=new StringBuilder();
        if(active!=null)ids.append(active.id).append(active.sha);
        for(Item t:queue)ids.append(t.id).append(t.sha);
        if(ids.length()==0)prefs.edit().remove(SAVED).apply();
        else prefs.edit().putString(SAVED,ids.toString()).apply();
    }
    private void restore(){
        if(!pendingRestore)return;
        pendingRestore=false;
        String saved=prefs.getString(SAVED,"");
        HashMap<String,Item> map=new HashMap<>();
        for(Item t:byKey.values())if(!prefs.contains("doc."+t.key))map.put(t.id+t.sha,t);
        int missing=0;
        for(int pos=0;pos+96<=saved.length()&&pos<96*LIMIT;pos+=96){
            Item t=map.remove(saved.substring(pos,pos+96));
            if(t==null){missing++;continue;}
            if(active==null)active=t;
            else queue.add(t);
        }
        if(active!=null)message="Fila recuperada. Escolha Retomar para continuar.";
        if(missing!=0)message+="   ·   "+missing+" removido(s) ou atualizado(s).";
        saveQueue();
    }
    private static final java.util.concurrent.ExecutorService IO=java.util.concurrent.Executors.newSingleThreadExecutor();
    private File partial(Item t){return new File(folder,t.id+"-"+t.sha+".part");}
    private void next(){
        if(!valid()){end();return;}
        while(!queue.isEmpty()){
            Item next=queue.remove();
            if(next.same(byKey.get(next.key))&&!installed(next)){start(next);return;}
        }
        saveQueue();end();refresh();
    }
    void start(Item t){
        if(checking||busy||!valid()||installed(t))return;
        if(!t.same(byKey.get(t.key))){message="Este jogo saiu do catálogo. Descarte o download incompleto.";refresh();return;}
        active=t;busy=true;paused=false;position=0;saveQueue();message="Preparando "+t.title;refresh();
        if(service!=null){begin(service);return;}
        try{app.startForegroundService(new Intent(app,StationDownloadService.class));}
        catch(RuntimeException ex){failedToStart();}
    }
    void failedToStart(){
        busy=false;message="Abra a Station e escolha Retomar para iniciar o download.";
        end();refresh();
    }
    void begin(StationDownloadService host){
        if(started||active==null||!busy)return;
        service=host;
        if(!valid()||paused){failedToStart();return;}
        started=true;host.update(this,true);
        Item t=active;
        IO.execute(()->{
            try{
                if(!folder.isDirectory()&&!folder.mkdirs())throw new IOException();
                File tmp=partial(t);long offset=tmp.length();
                if(offset>t.size){if(!tmp.delete())throw new IOException();offset=0;}
                if(folder.getUsableSpace()<t.size-offset+67108864)throw new IOException("Espaço livre insuficiente.");
                String[] sums=transfer(t,tmp,offset);
                if(paused)throw new InterruptedIOException();
                if(tmp.length()!=t.size||!sums[0].equals(t.sha)){
                    tmp.delete();throw new IOException("Falha de integridade.");
                }
                boolean recognized=false;
                try(FileInputStream input=new FileInputStream(tmp)){
                    if(t.platform.equals("PSP"))new PspDisc(input.getChannel(),"Station."+t.kind);
                    else{
                        Tenkaichi disc=Tenkaichi.identify(Ps2Disc.boot(input.getChannel()));
                        if(disc!=null){
                            if(tmp.length()!=disc.size||!disc.sha1.equals(sums[1]))throw new IOException("Edição incorreta");
                            recognized=true;
                        }
                        else if(Tenkaichi.named(t.title))throw new IOException("Disco diferente do Tenkaichi 3.");
                    }
                }catch(IOException|RuntimeException invalid){tmp.delete();throw invalid;}
                final boolean bt3=recognized;
                String filename=UUID.randomUUID()+(t.platform.equals("PSP")?"."+t.kind:".ps2.iso");
                // Write a durable receipt before publishing the complete, verified file.
                // If the process stops between rename and SharedPreferences.apply, startup repairs the link.
                DownloadRecord saved=new DownloadRecord(owner,t.key,PspRules.LOCAL+filename,t.title,t.sha,
                    t.size,System.currentTimeMillis(),bt3,prefs.getBoolean("pin."+t.key,false),
                    prefs.getBoolean("star."+t.key,false),false);
                saved.save(folder);
                timer.post(()->{
                    busy=false;started=false;
                    if(!valid()){saved.index(folder).delete();end();return;}
                    if(paused||!t.same(byKey.get(t.key))||prefs.contains("doc."+t.key)||saved.data(folder).exists()||!tmp.renameTo(saved.data(folder))){
                        saved.index(folder).delete();
                        message="Transferência pausada.";end();refresh();return;
                    }
                    String history=prefs.getString("inbox","");
                    String note=t.title+" disponível offline.";
                    prefs.edit().putLong("downloaded."+t.key,saved.when).putString("download.digest."+t.key,t.sha)
                        .putString("inbox",note+"\n"+history.substring(0,Math.min(1600,history.length())))
                        .putString("doc."+t.key,PspRules.LOCAL+filename).putString("label."+t.key,t.title)
                        .putBoolean("add."+t.key,true).putBoolean("bt3."+t.key,bt3).remove("hide."+t.key).apply();
                    active=null;message=note;
                    if(service!=null)service.complete(t);
                    if(ui!=null)ui.finished(t,note);
                    next();
                });
            }catch(Exception ex){
                timer.post(()->{busy=false;started=false;if(!valid()){end();return;}
                    message=paused?"Download pausado.":folder.getUsableSpace()<t.size-partial(t).length()+67108864?
                        "Espaço insuficiente.":"Falha na conexão ou na validação do disco. Tente novamente.";
                    if(service!=null&&!paused)service.failure(t,message);
                    end();refresh();});
            }
        });
    }
    private String[] transfer(Item t,File tmp,long initial)throws IOException{
        for(int attempt=0;;attempt++){
            long offset=attempt==0?initial:tmp.length();
            if(paused||offset>t.size)throw new InterruptedIOException();
            CopyStream.Observer observer=new CopyStream.Observer(){
                long last=SystemClock.elapsedRealtime(),mark=offset;
                double rate;
                public boolean paused(){return shouldPause();}
                public void progress(long pos){
                    long now=SystemClock.elapsedRealtime();
                    if(now-last<400&&pos!=t.size)return;
                    double instant=(pos-mark)*1000d/Math.max(1,now-last);
                    rate=rate==0?instant:rate*.65+instant*.35;
                    mark=pos;last=now;
                    String note=String.format(Locale.getDefault(),"%s   ·   %d%%   ·   %.1f MiB/s   ·   %d s",t.title,pos*100/t.size,rate/1048576,(long)Math.ceil((t.size-pos)/Math.max(1,rate)));
                    report(t,pos,note);
                }
            };
            boolean bt3=t.platform.equals("PS2")&&(t.size==Tenkaichi.USA.size||t.size==Tenkaichi.PAL.size);
            Runtime vm=Runtime.getRuntime();
            long free=vm.maxMemory()-vm.totalMemory()+vm.freeMemory();
            int mib=RangeTransfer.MIB;
            // Leave headroom for the launcher and keep outstanding data bounded to 32 MiB.
            int lanes=attempt==0&&free>=72L*mib&&vm.maxMemory()>=128L*mib?4:2;
            int window=attempt<2&&t.size-offset>=16L*mib&&free>=40L*mib?
                (free>=96L*mib&&t.size-offset>=64L*mib?8:4)*mib:0;
            report(t,offset,"Preparando "+t.title);
            if(offset>0)report(t,offset,"Conferindo os dados já baixados…");
            try{
                RangeTransfer stream=new RangeTransfer(tmp,t.size,()->StationCatalog.open(media+"/download/"+t.id),observer,bt3,window,lanes);
                String digest=stream.receive(()->report(t,-1,"Continuando em uma conexão…"));
                return new String[]{digest,stream.revision()};
            }catch(java.net.ProtocolException|javax.net.ssl.SSLException ex){throw ex;}
            catch(IOException ex){
                if(paused||attempt>=4||tmp.length()>=t.size)throw ex;
            }
            report(t,-1,"Reconectando sem perder o progresso…");
            try{Thread.sleep(500L<<attempt);}catch(InterruptedException ex){Thread.currentThread().interrupt();throw new InterruptedIOException();}
        }
    }
    private void report(Item t,long at,String note){
        timer.post(()->{if(active==t&&busy&&!paused&&instance==this){
            if(at>=0)position=at;
            message=note;
            if(ui!=null)ui.progress(note);
            if(service!=null)service.update(this,false);
        }});
    }
}
