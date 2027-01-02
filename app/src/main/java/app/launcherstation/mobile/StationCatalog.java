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
    private final List<Item> titles=new ArrayList<>();
    private final CatalogDownloads jobs;
    private boolean loading;
    private TextView progress;
    private int page;
    void gameplay(boolean active){jobs.gameplay(active);}
    void progress(String note){if(progress!=null&&progress.isAttachedToWindow())progress.setText(note);}
    void finished(Item t,String note){
        if(!current())return;
        if(foreground){a.tone(a.downloadSound);a.tip(note);a.scan();}
    }
    void repaired(int restored,boolean manual){
        if(!current())return;
        if(restored>0)a.scan();
        if(manual)a.tip(restored>0?"Jogos recuperados neste perfil: "+restored:
                jobs.unavailable>0?"Alguns arquivos não puderam ser confirmados. Nenhum foi apagado.":"Biblioteca conferida. Nenhum jogo precisava ser recuperado.");
        if(manual||restored>0||a.hub!=null&&a.hub.section==9)refresh();
    }
    private void updates(){
        if(!current()||!allowed())return;
        String info="Instale o APK atualizado sobre a Station atual e escolha Atualizar. Não desinstale nem limpe os dados. Depois, entre no mesmo perfil.\n\n"+
            "A Station confere os jogos baixados automaticamente. Se um jogo sumir da lista, confira os arquivos locais sem baixar de novo.\n\n"+
            "Para guardar uma cópia fora do aplicativo, mantenha o jogo pressionado e escolha Salvar cópia no celular. O modo por partes usa cache e internet.";
        if(jobs.recovered>0)info+="\n\nJogos recuperados neste perfil: "+jobs.recovered+".";
        if(jobs.unavailable>0)info+="\nItens sem confirmação: "+jobs.unavailable+".";
        new android.app.AlertDialog.Builder(a).setTitle("Jogos salvos e atualizações").setMessage(info)
            .setNegativeButton("Fechar",null).setPositiveButton("Conferir jogos",(d,i)->{
                if(!current()||!allowed())return;
                if(jobs.busy||jobs.checking){a.tip("Aguarde o fim da transferência ou da conferência.");return;}
                jobs.recover(true);refresh();
            }).show();
    }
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
        a=host;origin=a.getString(R.string.station_catalog_origin);
        String second=a.getString(R.string.station_media_origin);
        media=second.isEmpty()?origin:second;
        jobs=CatalogDownloads.attach(a,this,media);
    }
    HttpsURLConnection coverSource(Item item,boolean separate)throws IOException{
        return open(separate?origin+"/api/cover/"+item.id:media+"/download/"+item.id);
    }
    static HttpsURLConnection open(String url)throws IOException{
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
        return t!=null&&allowed()?t:null;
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
        boolean returning=!foreground;foreground=true;
        if(returning&&a.hub!=null&&a.hub.section==9)refresh();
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
    void refresh(){
        if(!foreground||!current())return;
        if(a.hub!=null&&a.hub.section==9&&a.hub.parent==null&&!a.isDestroyed())a.hub.show(9);
        if(a.home!=null)a.home.updateCatalog();
        if(a.page==0&&a.home!=null)a.home.refreshDownloads();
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
                        for(Item item:titles)if(item!=byKey.get(item.key))a.art.covers.remove(item.key);
                        byKey.clear();for(Item t:titles)byKey.put(t.key,t);
                        jobs.sync(byKey);
                        page=Math.min(page,Math.max(0,(titles.size()-1)/15));
                    }
                }else failures=Math.min(6,failures+1);
                schedule();
                if(changed||state){
                    if(jobs.active==null)jobs.message=status();
                    refresh();
                }else if(manual&&jobs.active==null&&a.hub!=null&&a.hub.section==9){
                    jobs.message=status();if(progress!=null)progress.setText(jobs.message);
                }
            });
        });
    }
    static final String PARTS="@file.ps2.remote.";
    private boolean eligible(Item t){
        return PairBuild.PS2&&"PS2".equals(t.platform)&&"iso".equals(t.kind)&&
            (t.size==Tenkaichi.USA.size||t.size==Tenkaichi.PAL.size);
    }
    boolean playable(Item t){
        return t!=null&&current()&&allowed()&&!offline&&eligible(t)&&t.same(byKey.get(t.key))&&
            !installed(t)&&!t.same(jobs.active)&&!queued(t);
    }
    private void parts(Item t){
        if(!playable(t)){fetch(true);a.tip("Atualize o catálogo e confira sua conexão.");return;}
        new android.app.AlertDialog.Builder(a).setTitle("Jogar por partes")
            .setMessage("A Station lê a ISO da internet enquanto você joga. Pode haver pausas. Use Wi-Fi se quiser evitar dados móveis.\n\nA cada 256 MiB de jogo, pedimos confirmação. Até 512 MiB de trechos recentes ficam no celular. Este modo não instala o jogo inteiro.")
            .setNegativeButton("Voltar",null)
            .setPositiveButton("Continuar",(d,i)->a.window.postDelayed(()->{
                if(!playable(t)){a.tip("O jogo ficou indisponível. Confira a conexão.");return;}
                if(a.hub!=null)a.closeCentral();
                new PairMenu(a,new MainActivity.Entry(PARTS+t.id,t.title,null),t).show();
            },180)).show();
    }
    String action(Item t){
        return installed(t)?"Jogar":t.same(jobs.active)?jobs.busy?"Baixando":"Retomar":queued(t)?"Na fila":eligible(t)?"Jogar ou baixar":jobs.active==null?"Baixar":"Adicionar à fila";
    }
    private boolean queued(Item t){for(Item q:jobs.queue)if(t.same(q))return true;return false;}
    private void start(Item item){
        jobs.start(item);
        if(jobs.busy&&android.os.Build.VERSION.SDK_INT>=33&&
            a.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
            android.content.SharedPreferences asked=a.getSharedPreferences("station.notifications",0);
            if(!asked.getBoolean("asked",false)){
                asked.edit().putBoolean("asked",true).apply();
                a.requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},310);
            }
        }
    }
    private static final String OLD="app.launcherstation.mobile.pilot3.r9.bt3";
    private boolean hasOldStation(){
        return allowed()&&a.getPackageManager().getLaunchIntentForPackage(OLD)!=null;
    }
    private void openOldStation(){
        if(!current()||!allowed())return;
        android.content.Intent open=a.getPackageManager().getLaunchIntentForPackage(OLD);
        // Open its ordinary launcher only, with no file paths, grants or private data.
        if(open!=null&&open.getComponent()!=null&&OLD.equals(open.getComponent().getPackageName())){
            try{a.startActivity(open);return;}catch(RuntimeException unavailable){}
        }
        a.tip("Não encontrei a Station 3.0.9 neste aparelho.");
    }
    void select(Item item){select(item,false);}
    private void select(Item item,boolean confirmed){
        if(!allowed()||!current())return;
        Item t=byKey.get(item.key);
        if(!item.same(t)){a.tip("A lista mudou. Escolha o jogo novamente.");return;}
        if(installed(t)){
            MainActivity.Entry e=a.byId(t.key);
            if(e!=null){if(a.hub!=null)a.closeCentral();a.launch(e);}else a.scan();
            return;
        }
        if(jobs.checking){a.tip("Conferindo os jogos salvos neste perfil…");return;}
        if(!confirmed&&eligible(t)&&!t.same(jobs.active)&&!queued(t)){
            boolean old=hasOldStation();
            String[] labels={"Jogar por partes · usa internet","Baixar jogo inteiro · "+((t.size+1048575)/1048576)+" MiB",
                "Importar ISO do celular","Abrir na 3.0.9 · usa o motor antigo"};
            int[] icons={R.drawable.ic_play,R.drawable.ic_download,R.drawable.ic_library,R.drawable.ic_arrow};
            new ConsoleMenu(a).options(t.title,Arrays.copyOf(labels,old?4:3),Arrays.copyOf(icons,old?4:3),choice->{
                if(choice==0)parts(t);
                else if(choice==1)select(t,true);
                else if(choice==2)a.imports.importBt3();
                else if(choice==3&&old)openOldStation();
            });
            return;
        }
        if(!confirmed&&!t.same(jobs.active)&&!queued(t)&&"PS2".equals(t.platform)
                &&(Tenkaichi.named(t.title)||t.size==Tenkaichi.USA.size||t.size==Tenkaichi.PAL.size)&&hasOldStation()){
            new ConsoleMenu(a).options("Já baixou na Station 3.0.9?",
                new String[]{"Abrir a 3.0.9 e escolher o jogo","Importar uma ISO do celular",
                    "Baixar nesta versão · "+((t.size+1048575)/1048576)+" MiB"},
                new int[]{R.drawable.ic_play,R.drawable.ic_library,R.drawable.ic_download},choice->{
                    if(choice==0)openOldStation();
                    else if(choice==1)a.imports.importBt3();
                    else if(choice==2)select(t,true);
                });
            return;
        }
        if(offline){fetch(true);a.tip("Reconectando ao catálogo…");return;}
        if(jobs.active==null)start(t);
        else if(t.same(jobs.active)){if(!jobs.busy)start(t);}
        else if(queued(t)){if(a.hub!=null){manage(a.hub);return;}}
        else{
            if(jobs.queue.size()>=CatalogDownloads.LIMIT-1){a.tip("A fila já tem "+CatalogDownloads.LIMIT+" itens.");return;}
            jobs.queue.add(t);jobs.saveQueue();refresh();
        }
        if(a.hub==null)a.central(9);
    }
    void show(Hub h){
        progress=h.note(jobs.checking?"Conferindo jogos salvos…":jobs.message);
        if(!TransferRules.origin(origin)||!TransferRules.origin(media)){
            progress.setText("O servidor Station ainda não foi configurado nesta versão.");
            h.row("Abrir biblioteca","Jogos locais e opções dos autores",R.drawable.ic_library,()->{a.closeCentral();a.tab(1);});
            return;
        }
        entered();
        if(hasOldStation())h.row("Abrir a Station 3.0.9","Escolha lá o jogo já baixado. Os arquivos ficam na versão antiga.",
            R.drawable.ic_play,this::openOldStation);
        if(jobs.active==null)h.row("Atualizar catálogo","Sincronização automática   ·   PSP e PS2",R.drawable.ic_refresh,()->fetch(true));
        if(jobs.active!=null){
            Item selected=jobs.active;
            h.row(jobs.busy?"Pausar":"Retomar",selected.title+"   ·   "+jobs.queue.size()+" na fila",R.drawable.ic_play,()->{
                if(jobs.busy)jobs.pause();else start(selected);
            });
            if(!jobs.busy)h.row("Descartar download","Apaga apenas a cópia incompleta",R.drawable.ic_close,()->{
                jobs.discard();
            });
        }
        if(!jobs.queue.isEmpty()){
            h.row("Organizar fila",jobs.queue.size()+" aguardando   ·   Priorizar ou remover",R.drawable.ic_tune,()->manage(h));
        }
        if(page>0)h.row("Página anterior","",R.drawable.ic_arrow,()->{page--;refresh();});
        for(int i=page*15;i<Math.min(titles.size(),page*15+15);i++){
            Item t=titles.get(i);
            h.gameRow(t,t.platform+"   ·   "+t.kind.toUpperCase(Locale.ROOT)+"   ·   "+(t.size+1048575)/1048576+" MiB   ·   "+action(t),()->select(t));
        }
        if((page+1)*15<titles.size())h.row("Próxima página","",R.drawable.ic_chevron,()->{page++;refresh();});
        if(allowed())h.row("Jogos salvos e atualizações",jobs.checking?"Conferindo os arquivos deste perfil…":
            "Atualize sem desinstalar   ·   Conferir jogos neste celular",R.drawable.ic_library,this::updates);
        h.note("Pode apagar a tela. Se o Android interromper o download, escolha Retomar neste perfil.");
        if(!a.getSystemService(android.app.NotificationManager.class).areNotificationsEnabled())
            h.row("Ativar notificações","Receber um aviso quando o jogo estiver pronto",R.drawable.ic_tune,()->{
                try{a.startActivity(new android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,a.getPackageName()));}
                catch(android.content.ActivityNotFoundException ex){a.tip("Abra Notificações nos ajustes da Station.");}
            });
    }
    private void manage(Hub h){
        h.start("Organizar fila",()->h.show(9));
        int order=1;
        for(Item item:jobs.queue){
            h.row(order+++"   ·   "+item.title,"Mover para o início da espera",R.drawable.ic_arrow,()->{
                if(jobs.queue.remove(item)){jobs.queue.addFirst(item);jobs.saveQueue();manage(h);}
            });
            h.row("Remover da fila",item.title,R.drawable.ic_close,()->{
                if(jobs.queue.remove(item)){jobs.saveQueue();if(jobs.queue.isEmpty())refresh();else manage(h);}
            });
        }
        h.row("Voltar aos downloads","",R.drawable.ic_arrow,()->h.show(9));
    }
    void stop(){stopped=true;pause();searchUpdate=null;progress=null;jobs.detach(this);}
}
