package app.launcherstation.mobile;
import java.io.*;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import java.util.*;
import android.os.SystemClock;
import android.widget.TextView;
import org.json.*;

/** The media host is fixed at build time. Catalog data cannot supply URLs or local paths. */
final class StationCatalog {
    private final MainActivity a;
    private final String origin,media;
    private final File folder;
    private final List<Item> titles=new ArrayList<>();
    private final ArrayDeque<Item> queue=new ArrayDeque<>();
    private volatile boolean paused,playing;
    void gameplay(boolean active){playing=active;}
    private boolean shouldPause(){
        // Keep a queued download off the CPU and storage while a PS2 session is active.
        while(playing&&!paused){
            try{Thread.sleep(180);}catch(InterruptedException ex){Thread.currentThread().interrupt();return true;}
        }
        return paused;
    }
    private boolean busy,loading;
    private Item active;
    private String message="Buscando jogos…";
    private TextView progress;
    private int page;
    private boolean pendingRestore;
    private static final String SAVED="catalog.queue.1";
    private static final int LIMIT=32;
    // Only store (id,digest), never an absolute path, bearer token or user-supplied URL.
    private void saveQueue(){
        StringBuilder ids=new StringBuilder();
        if(active!=null)ids.append(active.id).append(active.sha);
        for(Item t:queue)ids.append(t.id).append(t.sha);
        if(ids.length()==0)a.prefs.edit().remove(SAVED).apply();
        else a.prefs.edit().putString(SAVED,ids.toString()).apply();
    }
    private void restore(){
        if(!pendingRestore)return;
        pendingRestore=false;
        String saved=a.prefs.getString(SAVED,"");
        HashMap<String,Item> map=new HashMap<>();
        for(Item t:titles)if(!a.prefs.contains("doc."+t.key))map.put(t.id+t.sha,t);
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
    static final class Item {
        final String id,title,platform,kind,sha,key,cover;
        final long size;
        final String index;
        boolean same(Item other){return other!=null&&key.equals(other.key)&&sha.equals(other.sha)&&size==other.size&&kind.equals(other.kind);}
        Item(JSONObject j)throws JSONException{
            id=j.getString("id");platform=j.getString("platform");kind=j.getString("kind");
            sha=j.getString("digest");size=j.getLong("bytes");title=j.getString("title").trim();
            if(!id.matches("[0-9a-f]{32}")||!sha.matches("[0-9a-f]{64}")||title.isEmpty()||
               title.length()>160||title.matches(".*[\\p{Cc}\\p{Cf}].*")||!TransferRules.accepts(platform,kind,size))
                throw new JSONException("Item inválido");
            String image=j.optString("cover","");
            cover=image.matches("[0-9a-f]{64}")?image:"";
            index=CatalogIndex.index(title,platform);
            key=(platform.equals("PSP")?"@file.psp.":"@file.ps2.iso.")+"store."+id;
        }
    }
    StationCatalog(MainActivity host){
        a=host;pendingRestore=a.prefs.contains(SAVED);origin=a.getString(R.string.station_catalog_origin);
        String second=a.getString(R.string.station_media_origin);
        media=second.isEmpty()?origin:second;
        folder=new File(a.getNoBackupFilesDir(),"psp-"+a.players.storage());
    }
    HttpsURLConnection coverSource(Item item,boolean separate)throws IOException{
        return open(separate?origin+"/api/cover/"+item.id:media+"/download/"+item.id);
    }
    private HttpsURLConnection open(String url)throws IOException{
        HttpsURLConnection c=(HttpsURLConnection)new URL(url).openConnection();
        c.setInstanceFollowRedirects(false);c.setUseCaches(false);c.setConnectTimeout(9000);c.setReadTimeout(15000);
        c.setRequestProperty("Accept-Encoding","identity");return c;
    }
    private static final java.util.concurrent.ExecutorService INDEX=java.util.concurrent.Executors.newSingleThreadExecutor();
    private final android.os.Handler timer=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable poll=()->fetch(false);
    private boolean foreground,stopped,offline,ready;
    private int failures;
    private long requested=-1;
    private String etag,previous;
    private Runnable searchUpdate;
    private final Map<String,Item> byKey=new HashMap<>();
    boolean configured(){return TransferRules.origin(origin)&&TransferRules.origin(media);}
    boolean allowed(){return configured()&&!a.access.limited();}
    List<Item> items(){return Collections.unmodifiableList(titles);}
    Item sharedArt(String key){
        Item t=byKey.get(key);
        return t!=null&&!t.cover.isEmpty()&&allowed()?t:null;
    }
    boolean installed(Item item){return a.prefs.contains("doc."+item.key);}
    boolean unavailable(){return !ready||offline;}
    String status(){
        if(offline)return ready?"Sem conexão  ·  Última lista recebida":"Sem conexão  ·  Tentando novamente";
        if(!ready)return "Buscando jogos…";
        return titles.isEmpty()?"Nenhum jogo publicado":titles.size()==1?"1 jogo disponível":titles.size()+" jogos disponíveis";
    }
    private boolean watching(){
        return searchUpdate!=null||(a.hub!=null?a.hub.section==9:a.page==1||a.page==2);
    }
    void resume(){
        foreground=true;
        fetch(true);
    }
    void pause(){
        foreground=false;timer.removeCallbacks(poll);
    }
    void entered(){if(foreground)fetch(false);}
    void listen(Runnable update){searchUpdate=update;entered();}
    void unlisten(Runnable update){if(searchUpdate==update)searchUpdate=null;}
    private void schedule(){
        timer.removeCallbacks(poll);
        if(foreground&&!stopped&&allowed())
            timer.postDelayed(poll,CatalogIndex.nextDelay(watching(),failures));
    }
    private void refresh(){
        if(a.hub!=null&&a.hub.section==9&&a.hub.parent==null&&!a.isDestroyed())a.hub.show(9);
        if(a.home!=null)a.home.updateCatalog();
        if(searchUpdate!=null)searchUpdate.run();
    }
    private boolean current(){
        return !stopped&&!a.isDestroyed()&&!a.isFinishing()&&!a.switching&&a.room.catalog==this
            &&a.players.storage()==new Players(a.getSharedPreferences("players",0)).storage();
    }
    private void fetch(boolean manual){
        if(!foreground||stopped||loading||!allowed())return;
        if(!current()||a.userScreen!=null||a.arrival!=null){
            timer.removeCallbacks(poll);timer.postDelayed(poll,1000);return;
        }
        if(!manual&&requested>=0){
            long remaining=900-(SystemClock.elapsedRealtime()-requested);
            if(remaining>0){
                timer.removeCallbacks(poll);timer.postDelayed(poll,remaining);return;
            }
        }
        loading=true;requested=SystemClock.elapsedRealtime();
        String validator=etag,last=previous;
        INDEX.execute(()->{
            List<Item> parsed=new ArrayList<>();
            boolean valid=false;
            String body=null,tag=null;
            try{
                HttpsURLConnection c=open(origin+"/api/catalog");
                try{
                    c.setReadTimeout(6000);
                    if(validator!=null)c.setRequestProperty("If-None-Match",validator);
                    int code=c.getResponseCode();
                    if(code==304&&validator!=null){body=last;tag=validator;}
                    else if(code==200){
                        try(InputStream in=c.getInputStream();ByteArrayOutputStream buf=new ByteArrayOutputStream()){
                            byte[] b=new byte[16384];
                            for(int n;(n=in.read(b))!=-1;){
                                if(buf.size()+n>2097152)throw new IOException();
                                buf.write(b,0,n);
                            }
                            body=buf.toString("UTF-8");
                        }
                        tag=c.getHeaderField("ETag");
                        if(tag!=null&&(tag.length()>150||tag.contains("\r")||tag.contains("\n")))tag=null;
                    }else throw new IOException();
                    if(!Objects.equals(last,body)){
                        JSONObject catalog=new JSONObject(body);
                        if(catalog.getInt("schema")!=1)throw new IOException();
                        JSONArray games=catalog.getJSONArray("games");
                        HashSet<String> seen=new HashSet<>();
                        for(int i=0;i<games.length()&&i<5000;i++){
                            Item t=new Item(games.getJSONObject(i));if(seen.add(t.id))parsed.add(t);
                        }
                    }
                    valid=true;
                }finally{c.disconnect();}
            }catch(Exception ignored){valid=false;}
            final String received=body,header=tag;final boolean ok=valid;
            timer.post(()->{
                loading=false;
                if(stopped||a.isDestroyed()||a.isFinishing())return;
                if(!current()||!allowed()){schedule();return;}
                boolean changed=ok&&!Objects.equals(received,previous);
                boolean state=offline==ok;
                offline=!ok;
                if(ok){
                    ready=true;failures=0;previous=received;etag=header;
                    if(changed){
                        titles.clear();
                        for(Item t:parsed){
                            Item old=byKey.get(t.key);
                            titles.add(old!=null&&old.same(t)&&old.title.equals(t.title)&&old.cover.equals(t.cover)?old:t);
                        }
                        HashSet<Item> keep=new HashSet<>(titles);
                        for(Item old:byKey.values())if(!keep.contains(old))a.art.covers.remove(old.key);
                        for(Item item:titles)if(!item.cover.isEmpty()&&item!=byKey.get(item.key))a.art.covers.remove(item.key);
                        byKey.clear();for(Item t:titles)byKey.put(t.key,t);
                        queue.removeIf(t->!t.same(byKey.get(t.key)));
                        if(!pendingRestore&&active!=null)saveQueue();
                        page=Math.min(page,Math.max(0,(titles.size()-1)/15));
                    }
                    if(pendingRestore)restore();
                }else failures=Math.min(6,failures+1);
                schedule();
                if(changed||state){
                    if(active==null)message=status();
                    refresh();
                }else if(manual&&active==null&&a.hub!=null&&a.hub.section==9){
                    message=status();if(progress!=null)progress.setText(message);
                }
            });
        });
    }
    String action(Item t){
        return installed(t)?"Jogar":t.same(active)?busy?"Baixando":"Retomar":queued(t)?"Na fila":active==null?"Baixar":"Adicionar à fila";
    }
    private boolean queued(Item t){for(Item q:queue)if(t.same(q))return true;return false;}
    void select(Item item){
        if(!allowed()||!current())return;
        Item t=byKey.get(item.key);
        if(!item.same(t)){a.tip("A lista mudou. Escolha o jogo novamente.");return;}
        if(installed(t)){
            MainActivity.Entry e=a.byId(t.key);
            if(e!=null){if(a.hub!=null)a.closeCentral();a.launch(e);}else a.scan();
            return;
        }
        if(offline){fetch(true);a.tip("Reconectando ao catálogo…");return;}
        if(active==null)start(t);
        else if(t.same(active)){if(!busy)start(t);}
        else if(queued(t)){if(a.hub!=null){manage(a.hub);return;}}
        else{
            if(queue.size()>=LIMIT-1){a.tip("A fila já tem "+LIMIT+" itens.");return;}
            queue.add(t);saveQueue();refresh();
        }
        if(a.hub==null)a.central(9);
    }
    private File partial(Item t){return new File(folder,t.id+"-"+t.sha+".part");}
    void show(Hub h){
        progress=h.note(message);
        if(!TransferRules.origin(origin)||!TransferRules.origin(media)){
            progress.setText("O servidor Station ainda não foi configurado nesta versão.");
            h.row("Abrir biblioteca","Jogos locais e opções dos autores",R.drawable.ic_library,()->{a.closeCentral();a.tab(1);});
            return;
        }
        entered();
        if(active==null)h.row("Atualizar catálogo","Sincronização automática   ·   PSP e PS2",R.drawable.ic_refresh,()->fetch(true));
        if(active!=null){
            Item selected=active;
            h.row(busy?"Pausar":"Retomar",selected.title+"   ·   "+queue.size()+" na fila",R.drawable.ic_play,()->{
                if(busy){paused=true;progress.setText("Pausando…");}else start(selected);
            });
            if(!busy)h.row("Descartar download","Apaga apenas a cópia incompleta",R.drawable.ic_close,()->{
                IO.execute(()->partial(selected).delete());active=null;message="Download descartado.";saveQueue();next();
            });
        }
        if(!queue.isEmpty()){
            h.row("Organizar fila",queue.size()+" aguardando   ·   Priorizar ou remover",R.drawable.ic_tune,()->manage(h));
        }
        if(page>0)h.row("Página anterior","",R.drawable.ic_arrow,()->{page--;refresh();});
        for(int i=page*15;i<Math.min(titles.size(),page*15+15);i++){
            Item t=titles.get(i);
            h.row(t.title,t.platform+"   ·   "+t.kind.toUpperCase(Locale.ROOT)+"   ·   "+(t.size+1048575)/1048576+" MiB   ·   "+action(t),R.drawable.ic_library,()->select(t));
        }
        if((page+1)*15<titles.size())h.row("Próxima página","",R.drawable.ic_chevron,()->{page++;refresh();});
        h.note("A fila fica neste perfil. Ao reabrir a Station, escolha Retomar. Mantenha a Station aberta durante o download.");
    }
    private void manage(Hub h){
        h.start("Organizar fila",()->h.show(9));
        int order=1;
        for(Item item:queue){
            h.row(order+++"   ·   "+item.title,"Mover para o início da espera",R.drawable.ic_arrow,()->{
                if(queue.remove(item)){queue.addFirst(item);saveQueue();manage(h);}
            });
            h.row("Remover da fila",item.title,R.drawable.ic_close,()->{
                if(queue.remove(item)){saveQueue();if(queue.isEmpty())refresh();else manage(h);}
            });
        }
        h.row("Voltar aos downloads","",R.drawable.ic_arrow,()->h.show(9));
    }
    void stop(){stopped=true;pause();searchUpdate=null;paused=true;queue.clear();}
    private void next(){
        while(!queue.isEmpty()){
            Item next=queue.remove();
            if(next.same(byKey.get(next.key))&&!installed(next)){start(next);return;}
        }
        saveQueue();refresh();
    }
    private void start(Item t){
        if(busy||!current()||!allowed()||installed(t))return;
        if(!t.same(byKey.get(t.key))){a.tip("Este jogo saiu do catálogo. Descarte o download incompleto.");return;}
        active=t;busy=true;paused=false;saveQueue();message="Preparando "+t.title;refresh();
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
                a.runOnUiThread(()->{
                    busy=false;
                    if(!current())return;
                    if(paused||!t.same(byKey.get(t.key))||a.prefs.contains("doc."+t.key)||!tmp.renameTo(new File(folder,filename))){
                        message="Transferência pausada.";refresh();return;
                    }
                    a.prefs.edit().putString("doc."+t.key,PspRules.LOCAL+filename).putString("label."+t.key,t.title)
                        .putBoolean("add."+t.key,true).putBoolean("bt3."+t.key,bt3).remove("hide."+t.key).apply();
                    active=null;message=t.title+" disponível offline.";a.tone(a.downloadSound);a.notifyLocal(message);a.tip(message);a.scan();next();
                });
            }catch(Exception ex){
                a.runOnUiThread(()->{busy=false;if(!current())return;
                    message=paused?"Download pausado.":folder.getUsableSpace()<t.size-partial(t).length()+67108864?
                        "Espaço insuficiente.":"Falha na conexão ou na validação do disco. Tente novamente.";
                    refresh();});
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
                    report(t,note);
                }
            };
            boolean bt3=t.platform.equals("PS2")&&(t.size==Tenkaichi.USA.size||t.size==Tenkaichi.PAL.size);
            Runtime vm=Runtime.getRuntime();
            long free=vm.maxMemory()-vm.totalMemory()+vm.freeMemory();
            int window=attempt==0&&t.size-offset>=(64L<<20)&&vm.maxMemory()>=(96L<<20)&&free>=(40L<<20)
                ?(vm.maxMemory()>=(256L<<20)&&free>=(80L<<20)?8:4)*RangeTransfer.MIB:0;
            if(offset>0)report(t,"Conferindo os dados já baixados…");
            try{
                RangeTransfer stream=new RangeTransfer(tmp,t.size,()->open(media+"/download/"+t.id),observer,bt3,window);
                String digest=stream.receive(()->report(t,"Continuando em uma conexão…"));
                return new String[]{digest,stream.revision()};
            }catch(java.net.ProtocolException|javax.net.ssl.SSLException ex){throw ex;}
            catch(IOException ex){
                if(paused||attempt>=2||tmp.length()>=t.size)throw ex;
            }
            report(t,"Reconectando sem perder o progresso…");
            try{Thread.sleep(500L<<attempt);}catch(InterruptedException ex){Thread.currentThread().interrupt();throw new InterruptedIOException();}
        }
    }
    private void report(Item t,String note){
        timer.post(()->{if(active==t&&busy&&!paused&&!stopped){
            message=note;if(progress!=null&&progress.isAttachedToWindow())progress.setText(note);
        }});
    }
}
