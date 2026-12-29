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
    private volatile boolean paused;
    private boolean busy,loading;
    private Item active;
    private String message="Atualize a lista para consultar os títulos disponíveis.";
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
    private static final class Item {
        final String id,title,platform,kind,sha,key;
        final long size;
        Item(JSONObject j)throws JSONException{
            id=j.getString("id");platform=j.getString("platform");kind=j.getString("kind");
            sha=j.getString("digest");size=j.getLong("bytes");title=j.getString("title").trim();
            if(!id.matches("[0-9a-f]{32}")||!sha.matches("[0-9a-f]{64}")||title.isEmpty()||
               title.length()>160||title.matches(".*[\\p{Cc}\\p{Cf}].*")||!TransferRules.accepts(platform,kind,size))
                throw new JSONException("Item inválido");
            key=(platform.equals("PSP")?"@file.psp.":"@file.ps2.iso.")+"store."+id;
        }
    }
    StationCatalog(MainActivity host){
        a=host;pendingRestore=a.prefs.contains(SAVED);origin=a.getString(R.string.station_catalog_origin);
        String second=a.getString(R.string.station_media_origin);
        media=second.isEmpty()?origin:second;
        folder=new File(a.getNoBackupFilesDir(),"psp-"+a.players.storage());
    }
    private HttpsURLConnection open(String url)throws IOException{
        HttpsURLConnection c=(HttpsURLConnection)new URL(url).openConnection();
        c.setInstanceFollowRedirects(false);c.setUseCaches(false);c.setConnectTimeout(9000);c.setReadTimeout(15000);
        c.setRequestProperty("Accept-Encoding","identity");return c;
    }
    private void refresh(){
        if(a.hub!=null&&a.hub.section==9&&!a.isDestroyed())a.hub.show(9);
    }
    private boolean current(){
        return !a.isDestroyed()&&!a.isFinishing()&&!a.switching&&a.players.storage()==new Players(a.getSharedPreferences("players",0)).storage();
    }
    private void fetch(){
        if(loading||busy||active!=null)return;
        loading=true;message="Consultando catálogo…";refresh();
        IO.execute(()->{
            List<Item> parsed=new ArrayList<>();String msg;boolean valid=false;
            try{
                HttpsURLConnection c=open(origin+"/api/catalog");
                try{
                    if(c.getResponseCode()!=200)throw new IOException();
                    try(InputStream in=c.getInputStream();ByteArrayOutputStream buf=new ByteArrayOutputStream()){
                        byte[] b=new byte[16384];
                        for(int n;(n=in.read(b))!=-1;){if(paused&&a.isDestroyed())throw new InterruptedIOException();if(buf.size()+n>2097152)throw new IOException();buf.write(b,0,n);}
                        JSONObject catalog=new JSONObject(buf.toString("UTF-8"));if(catalog.getInt("schema")!=1)throw new IOException();
                        JSONArray list=catalog.getJSONArray("games");
                        HashSet<String> seen=new HashSet<>();
                        for(int i=0;i<list.length()&&i<5000;i++){
                            Item item=new Item(list.getJSONObject(i));if(seen.add(item.id))parsed.add(item);
                        }
                    }
                }finally{c.disconnect();}
                valid=true;msg=parsed.size()+" títulos disponíveis • PSP e PS2";
            }catch(Exception ex){parsed.clear();msg="Catálogo indisponível. Os jogos instalados continuam acessíveis.";}
            final String result=msg;final boolean ok=valid;
            a.runOnUiThread(()->{if(!current())return;loading=false;titles.clear();titles.addAll(parsed);page=0;message=result;if(ok)restore();refresh();});
        });
    }
    private File partial(Item t){return new File(folder,t.id+"-"+t.sha+".part");}
    void show(Hub h){
        progress=h.note(message);
        if(!TransferRules.origin(origin)||!TransferRules.origin(media)){
            progress.setText("O servidor Station ainda não foi configurado nesta versão.");
            h.row("Abrir biblioteca","Jogos locais e opções dos autores",R.drawable.ic_library,()->{a.closeCentral();a.tab(1);});
            return;
        }
        if(!loading&&!busy&&active==null)h.row(pendingRestore?"Recuperar fila":"Atualizar catálogo","ISO de PSP e PS2 • CSO de PSP",R.drawable.ic_refresh,this::fetch);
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
            Item t=titles.get(i);boolean installed=a.prefs.contains("doc."+t.key);
            String label=installed?"Jogar":active==t?"Selecionado":queue.contains(t)?"Na fila":active==null?"Baixar":"Adicionar à fila";
            h.row(t.title,t.platform+"   ·   "+t.kind.toUpperCase(Locale.ROOT)+"   ·   "+(t.size+1048575)/1048576+" MiB   ·   "+label,R.drawable.ic_library,()->{
                if(installed){MainActivity.Entry e=a.byId(t.key);if(e!=null){a.closeCentral();a.launch(e);}else a.scan();return;}
                if(active==null)start(t);
                else if(queue.contains(t))manage(h);
                else if(active!=t){
                    if(queue.size()>=LIMIT-1){a.tip("A fila já tem "+LIMIT+" itens.");return;}
                    queue.add(t);saveQueue();refresh();
                }
            });
        }
        if((page+1)*15<titles.size())h.row("Próxima página","",R.drawable.ic_chevron,()->{page++;refresh();});
        h.note("A fila fica neste perfil. Ao reabrir a Station, recupere a fila e escolha Retomar. Mantenha a Station aberta durante o download.");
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
    void stop(){paused=true;queue.clear();}
    private void next(){
        while(!queue.isEmpty()){
            Item next=queue.remove();
            if(!a.prefs.contains("doc."+next.key)){start(next);return;}
        }
        saveQueue();refresh();
    }
    private void start(Item t){
        if(busy||!current()||a.prefs.contains("doc."+t.key))return;
        active=t;busy=true;paused=false;saveQueue();message="Preparando "+t.title;refresh();
        IO.execute(()->{
            try{
                if(!folder.isDirectory()&&!folder.mkdirs())throw new IOException();
                File tmp=partial(t);long offset=tmp.length();
                if(offset>t.size){if(!tmp.delete())throw new IOException();offset=0;}
                if(folder.getUsableSpace()<t.size-offset+67108864)throw new IOException("Espaço livre insuficiente.");
                if(offset<t.size)transfer(t,tmp,offset);
                if(paused)throw new InterruptedIOException();
                if(tmp.length()!=t.size||!TransferRules.digest(tmp).equals(t.sha)){
                    tmp.delete();throw new IOException("Falha de integridade.");
                }
                try(FileInputStream input=new FileInputStream(tmp)){
                    if(t.platform.equals("PSP"))new PspDisc(input.getChannel(),"Station."+t.kind);
                    else Ps2Disc.validate(input.getChannel());
                }catch(IOException|RuntimeException invalid){tmp.delete();throw invalid;}
                String filename=UUID.randomUUID()+(t.platform.equals("PSP")?"."+t.kind:".ps2.iso");
                a.runOnUiThread(()->{
                    busy=false;
                    if(!current())return;
                    if(paused||a.prefs.contains("doc."+t.key)||!tmp.renameTo(new File(folder,filename))){
                        message="Transferência pausada.";refresh();return;
                    }
                    a.prefs.edit().putString("doc."+t.key,PspRules.LOCAL+filename).putString("label."+t.key,t.title)
                        .putBoolean("add."+t.key,true).remove("hide."+t.key).apply();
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
    private void transfer(Item t,File tmp,long offset)throws IOException{
        HttpsURLConnection c=open(media+"/download/"+t.id);
        try{
            if(offset>0)c.setRequestProperty("Range","bytes="+offset+"-");
            if(!TransferRules.response(c.getResponseCode(),offset,c.getContentLengthLong(),t.size,c.getHeaderField("Content-Range")))throw new IOException();
            try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(tmp,offset>0)){
                long pos=offset,begin=SystemClock.elapsedRealtime(),last=begin;byte[] b=new byte[65536];
                for(int n;(n=in.read(b))!=-1;){
                    if(paused||pos+n>t.size)throw new InterruptedIOException();
                    out.write(b,0,n);pos+=n;
                    long now=SystemClock.elapsedRealtime();
                    if(now-last>600){
                        last=now;double rate=(pos-offset)*1000d/(now-begin);
                        String note=String.format(Locale.getDefault(),"%s   ·   %d%%   ·   %.1f MiB/s   ·   %d s",t.title,pos*100/t.size,rate/1048576,(long)((t.size-pos)/Math.max(1,rate)));
                        a.runOnUiThread(()->{if(active==t&&busy){message=note;if(progress!=null&&progress.isAttachedToWindow())progress.setText(note);}});
                    }
                }
                out.getFD().sync();
            }
        }finally{c.disconnect();}
    }
}
