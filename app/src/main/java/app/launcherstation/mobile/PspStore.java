package app.launcherstation.mobile;
import android.app.*;
import android.content.*;
import android.content.res.AssetFileDescriptor;
import android.database.Cursor;
import android.net.Uri;
import android.os.CancellationSignal;
import android.provider.OpenableColumns;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import static app.launcherstation.mobile.PspRules.*;

/** The Android document provider owns authentication. Only copy the single chosen game. */
final class PspStore {
    static final int CLOUD=706;
    private final MainActivity a;
    private volatile CancellationSignal signal;
    private volatile InputStream active;
    PspStore(MainActivity host){a=host;}
    boolean linked(){return a.byId(GAME)!=null;}
    private File dir(){return new File(a.getNoBackupFilesDir(),"psp-"+a.players.storage());}
    private File file(String id){
        if(!privateCopy(id))throw new IllegalArgumentException();
        File path=new File(dir(),id.substring(LOCAL.length()));
        return id.endsWith(".pbp")?new File(path,"EBOOT.PBP"):path;
    }
    boolean demoReady(){
        String path=a.prefs.getString("doc."+DEMO,"");
        return privateCopy(path)&&path.endsWith(".pbp")&&file(path).length()==DemoPackage.SIZE;
    }
    private volatile javax.net.ssl.HttpsURLConnection connection;
    boolean webReady(){
        String path=a.prefs.getString("doc."+WebFest.ID,"");
        return privateCopy(path)&&path.endsWith(".pbp")&&WebFest.ready(file(path).getParentFile());
    }
    boolean marsReady(){
        String path=a.prefs.getString("doc."+MarsGame.ID,"");
        return privateCopy(path)&&path.endsWith(".ps2.iso")&&file(path).length()==MarsGame.SIZE;
    }
    boolean puzzleReady(){
        String path=a.prefs.getString("doc."+PuzzleGame.ID,"");
        return privateCopy(path)&&path.endsWith(".pbp")&&file(path).length()==PuzzleGame.SIZE;
    }
    void puzzle(){install(PuzzleGame.ID);}
    void demo(){install(DEMO);}
    void web(){install(WebFest.ID);}
    void mars(){install(MarsGame.ID);}
    boolean ready(DiscCatalog disc){
        String path=a.prefs.getString("doc."+disc.id,"");
        return path.startsWith("content://")||privateCopy(path)&&(disc==DiscCatalog.INFINITE?file(path).length()>0:file(path).length()==disc.size);
    }
    void select(DiscCatalog disc){
        if(ready(disc)){
            MainActivity.Entry e=a.byId(disc.id);
            if(e!=null)a.launch(e);else a.scan();
        }else if(disc.upload==0)a.imports.infinite();
        else install(disc.id);
    }
    private void fallback(DiscCatalog disc){
        new ConsoleMenu(a).options("Não foi possível baixar",new String[]{
            "Tentar de novo","Página do autor no itch.io","Importar ISO do celular"},
            new int[]{R.drawable.ic_download,R.drawable.ic_bag,R.drawable.ic_library},i->{
                if(i==0)select(disc);
                if(i==1)try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(disc.page)));}
                    catch(RuntimeException ex){a.tip("Instale um navegador para abrir a página.");}
                if(i==2){if(disc.psp)a.imports.psp();else a.imports.ps2();}
            });
    }
    private static String publicLink(String response)throws IOException{
        try{
            org.json.JSONObject obj=new org.json.JSONObject(response);
            if(obj.has("errors")||obj.has("lightbox")||obj.optBoolean("external",true))throw new IOException();
            return obj.getString("url");
        }catch(org.json.JSONException e){throw new IOException();}
    }
    private void install(String key){
        DiscCatalog disc=DiscCatalog.byId(key);
        boolean catalog=disc!=null;
        if(catalog&&disc.upload==0)return;
        boolean puzzle=key.equals(PuzzleGame.ID),web=key.equals(WebFest.ID),mars=key.equals(MarsGame.ID),demo=key.equals(DEMO);
        String title=catalog?disc.title:puzzle?PuzzleGame.TITLE:mars?MarsGame.TITLE:web?WebFest.TITLE:DEMO_TITLE;
        int size=catalog?disc.size:puzzle?PuzzleGame.SIZE:mars?MarsGame.SIZE:web?WebFest.ARCHIVE:DemoPackage.SIZE;
        if(catalog?ready(disc):puzzle?puzzleReady():mars?marsReady():web?webReady():demoReady()){
            MainActivity.Entry e=a.byId(key);
            if(e!=null)a.launch(e);else a.scan();
            return;
        }
        if(signal!=null){a.tip("Já existe um download em andamento.");return;}
        int owner=a.players.storage();
        File folder=dir();
        boolean single=mars||catalog;
        String id=LOCAL+UUID.randomUUID()+(single?(catalog&&disc.psp?".iso":".ps2.iso"):".pbp");
        File executable=file(id);
        CancellationSignal job=new CancellationSignal();signal=job;
        ConsoleMenu menu=new ConsoleMenu(a);
        menu.heading(catalog?"Instalando "+title:puzzle?"Instalando PSP 2048":mars?"Instalando Mars Colony":web?"Instalando WebFest":"Instalando a demo");
        a.label(menu.body,catalog?(disc.psp?"PSP":"PS2 beta")+"   •   "+(size/1048576)+" MB   •   "+java.net.URI.create(disc.page).getHost():puzzle?"PSP   •   Quebra-cabeça":mars?"PS2   •   Estratégia   •   3,30 MB":web?"Jogo completo   •   20 fases   •   PSP":DEMO_NAME,17,0xfff0f5ff);
        TextView status=a.label(menu.body,catalog?"Conectando ao itch.io…":(mars||puzzle)?"Conectando ao GitHub…":web?"Conectando ao site de James Higgs…":"Conectando ao PlayDreamCreate…",14,0xffb5cae9);
        if(mars)a.label(menu.body,"PS2 experimental. O controle pode não responder na escolha do idioma.",14,0xffffcb9a);
        ProgressBar bar=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);
        bar.setIndeterminate(true);menu.body.addView(bar,new LinearLayout.LayoutParams(-1,a.dp(26)));
        a.label(menu.body,"Mantenha a Station aberta até terminar.",13,0xffb5cae9);
        Button cancel=a.action(menu.body,"Cancelar",false,menu.dialog::cancel);
        menu.show(false);
        menu.dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        cancel.requestFocusFromTouch();
        menu.dialog.setOnDismissListener(d->{
            a.input.release();if(a.dialog==menu.dialog)a.dialog=null;if(signal==job)cancel();
        });
        new Thread(()->{
            File stage=new File(folder,UUID.randomUUID()+".part");
            String failure="Falha ao baixar "+title+". Confira a conexão e tente novamente.";
            boolean committed=false;
            try{
                if(!folder.isDirectory()&&!folder.mkdirs())throw new IOException();
                if(folder.getUsableSpace()<(catalog||demo?size+33554432L:4194304L)){
                    failure=catalog?"Libere "+(size/1048576+33)+" MB para continuar.":!demo?"Libere pelo menos 4 MB.":"Libere pelo menos 205 MB para instalar a demo.";throw new IOException();
                }
                job.throwIfCanceled();
                javax.net.ssl.HttpsURLConnection c=catalog?
                    new ItchSource(current->{connection=current;job.throwIfCanceled();}).resolve(disc,PspStore::publicLink):
                    (javax.net.ssl.HttpsURLConnection)new java.net.URL(puzzle?PuzzleGame.URL:mars?MarsGame.URL:web?WebFest.URL:DemoPackage.URL).openConnection();
                connection=c;c.setInstanceFollowRedirects(false);c.setUseCaches(false);
                c.setConnectTimeout(15000);c.setReadTimeout(30000);
                c.setRequestProperty("Accept-Encoding","identity");
                c.setRequestProperty("User-Agent","LauncherStation/0.19 (Android)");
                job.throwIfCanceled();
                int code=c.getResponseCode();
                if(catalog?!disc.response(code,c.getContentLengthLong(),c.getHeaderField("ETag")):puzzle?(code!=200||(c.getContentLengthLong()!=-1&&c.getContentLengthLong()!=size)):mars?!MarsGame.accepted(code,c.getContentLengthLong()):web?!WebFest.accepted(code,c.getContentLengthLong()):
                    !DemoPackage.accepted(code,c.getContentLengthLong(),c.getHeaderField("ETag"))){
                    failure=title+" está indisponível ou o pacote mudou.";
                    throw new IOException();
                }
                try(InputStream in=new BufferedInputStream(c.getInputStream(),65536)){
                    active=in;
                    DemoPackage.Progress progress=new DemoPackage.Progress(){
                        long last=-1;
                        public void received(int bytes){
                            job.throwIfCanceled();
                            long now=android.os.SystemClock.uptimeMillis();
                            if(last>=0&&now-last<180&&bytes!=size)return;
                            last=now;
                            int percent=(int)(bytes*100L/size);
                            a.runOnUiThread(()->{
                                if(signal!=job||!menu.dialog.isShowing())return;
                                bar.setIndeterminate(false);bar.setProgress(percent);
                                if(catalog){status.setText(percent==100?"Verificando disco…":"Baixando   "+percent+"%");return;}
                                status.setText(percent==100?(puzzle?"Verificando PSP 2048…":mars?"Verificando Mars Colony…":web?"Verificando WebFest…":"Verificando a demo…"):
                                    "Baixando   "+((mars||puzzle)?bytes/1024+" / "+size/1024+" KiB":web?bytes/1024+" / 640 KiB":bytes/1000000+" / 169 MB")+"    ·    "+percent+"%");
                            });
                        }
                    };
                    if(catalog)disc.transfer(in,stage,progress);
                    else if(web)WebFest.install(in,stage,progress);
                    else try(FileOutputStream out=new FileOutputStream(stage)){
                        if(puzzle)MarsGame.copy(in,out,progress,size,PuzzleGame.HASH);
                        else if(mars)MarsGame.copy(in,out,progress);else DemoPackage.install(in,out,progress);
                        out.getFD().sync();
                    }
                }
                job.throwIfCanceled();
                File dest=executable.getParentFile();
                if(single){
                    if(executable.exists()||!stage.renameTo(executable))throw new IOException();
                }else if(web){
                    if(dest.exists()||!stage.renameTo(dest))throw new IOException();
                }else if(!dest.mkdirs()||!stage.renameTo(executable))throw new IOException();
                committed=true;
            }catch(DemoPackage.Invalid|EOFException ex){
                failure="Download inválido ou incompleto. Instalação cancelada.";
            }catch(IOException|RuntimeException ignored){
                // Keep the earlier library entry intact.
            }finally{
                active=null;
                javax.net.ssl.HttpsURLConnection c=connection;connection=null;
                if(c!=null)c.disconnect();
                if(web)WebFest.remove(stage);else if(stage.exists())stage.delete();
            }
            final String message=failure;
            final boolean saved=committed;
            a.runOnUiThread(()->{
                boolean visible=signal==job&&!job.isCanceled()&&menu.dialog.isShowing()
                    &&!a.isDestroyed()&&!a.isFinishing()&&a.players.storage()==owner;
                signal=null;menu.dialog.dismiss();
                if(!saved||!visible){
                    if(saved)release(id);
                    if(visible){a.tip(message);if(catalog&&!message.startsWith("Libere"))fallback(disc);}
                    return;
                }
                String previous=a.prefs.getString("doc."+key,"");
                a.prefs.edit().putString("doc."+key,id).putString("label."+key,title)
                    .putBoolean("add."+key,true).remove("hide."+key).putString("last",key).apply();
                if(!previous.isEmpty()&&!a.usedByAnotherPlayer(key,previous))release(previous);
                a.selected=key;a.page=demo?1:0;a.libraryFilter=0;a.scan();
                a.tip(!demo?title+" instalado. Selecione Jogar.":"Demo instalada. Selecione Jogar.");
            });
        },"Station-PSP").start();
    }
    void primary(){
        MainActivity.Entry game=a.byId(GAME);
        if(game!=null)a.launch(game);else download();
    }
    void settings(){
        new ConsoleMenu(a).options("Station   •   PSP",new String[]{"Configurar controle","Teclado","Mouse","Som do launcher","Como sair do jogo"},
            new int[]{R.drawable.ic_pad,R.drawable.ic_gear,R.drawable.ic_gear,R.drawable.ic_volume,R.drawable.ic_close},i->{
                if(i==4)a.tip("Use Voltar no Android, Esc no teclado ou o botão central do controle para voltar à Station.");
                else a.openSettings("","",i);
            });
    }
    void options(){
        new ConsoleMenu(a).options("Motores integrados",new String[]{
                "Baixar minha cópia da nuvem","Usar arquivo do celular","Abrir ajustes do PSP","Sobre o motor de PSP","Sobre o motor de PS2"},
            new int[]{R.drawable.ic_library,R.drawable.ic_phone,R.drawable.ic_gear,R.drawable.ic_pad,R.drawable.ic_pad},i->{
                if(i==0)download();
                if(i==1)a.imports.psp();
                if(i==2)settings();
                if(i==4)a.tip("Station • PS2 · Jean-Philip Desjardins · PS2 experimental · Licença em assets/licenses");
                if(i==3)a.tip("Station • PSP · Henrik Rydgård e colaboradores · GPL 2.0+ · Licença em assets/licenses");
            });
    }
    private void download(){
        if(signal!=null){a.tip("Já existe um download em andamento.");return;}
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*").putExtra(Intent.EXTRA_LOCAL_ONLY,false).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try{a.startActivityForResult(i,CLOUD);}
        catch(RuntimeException ex){a.tip("Ative o seletor de arquivos do Android.");}
    }
    Intent offline(String id,String key)throws IOException{
        File f=file(id);
        if(!f.isFile()||!f.canRead()||f.length()==0)throw new FileNotFoundException();
        if(id.endsWith(".ps2.iso"))return new Intent(a,Ps2Player.class).putExtra("game",f.getAbsolutePath()).putExtra("discKey",key);
        DiscCatalog disc=DiscCatalog.byId(key);
        if(disc!=null)disc.verify(f);
        return new Intent(Intent.ACTION_VIEW).setClassName(a,PLAYER)
            .putExtra("org.ppsspp.ppsspp.Shortcuts",f.getAbsolutePath());
    }
    void release(String id){
        if(privateCopy(id)){
            File old=file(id);
            boolean removed=id.endsWith(".pbp")?WebFest.remove(old.getParentFile()):!old.exists()||old.delete();
            if(!removed)a.tip("Não foi possível remover a cópia local.");
        }else if(id.startsWith("content://")){
            try{a.getContentResolver().releasePersistableUriPermission(Uri.parse(id),Intent.FLAG_GRANT_READ_URI_PERMISSION);}
            catch(RuntimeException ignored){}
        }
    }
    void cancel(){
        CancellationSignal s=signal;
        if(s==null)return;
        InputStream stream=active;
        javax.net.ssl.HttpsURLConnection c=connection;
        new Thread(()->{s.cancel();if(c!=null)c.disconnect();if(stream!=null)try{stream.close();}catch(IOException ignored){}},"PSP-cancel").start();
    }
    boolean offerCopy(Uri uri){
        // The native Path parser treats legacy raw: SAF documents as filesystem paths,
        // losing their read grant. Keep access within ContentResolver instead.
        if(!"content".equals(uri.getScheme())||uri.getLastPathSegment()==null||
            !uri.getLastPathSegment().startsWith("raw:/"))return false;
        new ConsoleMenu(a).options("Esta pasta exige uma cópia offline.",new String[]{
            "Copiar para a Station","Cancelar"},new int[]{R.drawable.ic_library,R.drawable.ic_close},
            i->{if(i==0)begin(new Intent().setData(uri),true);});
        return true;
    }
    void result(int result,Intent data){
        if(result==Activity.RESULT_OK)begin(data,false);
    }
    private void begin(Intent data,boolean local){
        if(data==null||signal!=null)return;
        Uri uri=data.getData();
        if(uri==null||!"content".equals(uri.getScheme())||uri.getAuthority()==null){a.tip("Selecione um documento válido.");return;}
        CancellationSignal job=new CancellationSignal();signal=job;
        ConsoleMenu menu=new ConsoleMenu(a);
        TextView status=a.label(menu.body,"Preparando sua cópia…",17,0xfff0f5ff);
        ProgressBar bar=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);
        bar.setIndeterminate(true);menu.body.addView(bar,new LinearLayout.LayoutParams(-1,a.dp(28)));
        a.label(menu.body,"Mantenha a Station aberta até terminar.",13,0xffb5cae9);
        Button cancel=a.action(menu.body,"Cancelar",false,menu.dialog::cancel);
        menu.show(false);cancel.requestFocusFromTouch();
        menu.dialog.setOnDismissListener(d->{a.input.release();if(a.dialog==menu.dialog)a.dialog=null;if(signal==job)cancel();});
        int owner=a.players.storage();File directory=dir();
        new Thread(()->copy(uri,job,menu,status,bar,local,owner,directory),"PSP-cloud").start();
    }
    private void copy(Uri uri,CancellationSignal job,ConsoleMenu menu,TextView status,ProgressBar bar,boolean local,int owner,File directory){
        File tmp=null;
        String failure="Não foi possível baixar. Confira o acesso ao arquivo e o espaço no celular.";
        try{
            ContentResolver r=a.getContentResolver();
            String name=null;
            try(Cursor c=r.query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null,job)){
                if(c!=null&&c.moveToFirst())name=c.getString(0);
            }
            if(!allowed(name)||!ImportRules.allowedType(r.getType(uri))){
                failure="Escolha o ISO ou CSO de PSP. Extraia o ZIP antes de baixar.";throw new IOException();
            }

            if(!directory.isDirectory()&&!directory.mkdirs())throw new IOException();
            final String suffix=name.trim().toLowerCase(Locale.ROOT).endsWith(".iso")?".iso":".cso";
            tmp=File.createTempFile("psp-", ".part",directory);
            try(AssetFileDescriptor fd=r.openAssetFileDescriptor(uri,"r",job)){
                if(fd==null)throw new IOException();
                long total=fd.getLength(), bytes=0, last=0;
                final long cap=Math.min(2147483648L,directory.getUsableSpace()-67108864L);
                if(total>cap||cap<1){failure="Sem espaço livre ou arquivo maior que 2 GB.";throw new IOException();}
                try(InputStream in=fd.createInputStream();FileOutputStream out=new FileOutputStream(tmp)){
                    active=in;
                    byte[] block=new byte[131072];
                    while(true){
                        job.throwIfCanceled();
                        int n=in.read(block);if(n<0)break;
                        bytes+=n;
                        if(n==0||bytes>cap)throw new IOException();
                        out.write(block,0,n);
                        long now=android.os.SystemClock.uptimeMillis();
                        if(now-last>=240){
                            last=now;final long pos=bytes;
                            a.runOnUiThread(()->{
                                if(signal!=job||!menu.dialog.isShowing())return;
                                int percent=total>0?(int)Math.min(100,pos*100/total):0;
                                if(total>0){bar.setIndeterminate(false);bar.setProgress(percent);}
                                status.setText((local?"Copiando  ·  ":"Baixando  ·  ")+pos/1048576+" MB"+(total>0?"  ·  "+percent+"%":""));
                            });
                        }
                    }
                    out.getFD().sync();
                }
                if(total>=0&&bytes!=total)throw new IOException();
            }
            final PspDisc disc;
            try(FileInputStream in=new FileInputStream(tmp)){
                disc=new PspDisc(in.getChannel(),name);
            }catch(IOException ex){failure="Imagem de PSP inválida ou incompleta. Verifique o ISO ou CSO.";throw ex;}
            final String game=disc.id,key="doc."+game;
            job.throwIfCanceled();
            String id=LOCAL+UUID.randomUUID()+suffix;
            File ready=new File(directory,id.substring(LOCAL.length()));
            if(!tmp.renameTo(ready))throw new IOException();
            a.runOnUiThread(()->{
                boolean ok=a.players.storage()==owner&&signal==job&&menu.dialog.isShowing()&&!job.isCanceled()&&!a.isDestroyed()&&!a.isFinishing();
                signal=null;menu.dialog.dismiss();
                if(!ok){ready.delete();return;}
                String previous=a.prefs.getString(key,"");
                a.prefs.edit().putString(key,id).putString("label."+game,DiscCatalog.byId(game)!=null?DiscCatalog.byId(game).title:disc.title)
                    .putBoolean("add."+game,true).remove("hide."+game).putString("last",game).apply();
                if(!previous.isEmpty()&&!a.usedByAnotherPlayer(game,previous))release(previous);
                a.selected=game;a.page=0;a.libraryFilter=0;a.scan();a.tip("Disponível offline • "+disc.title);
            });
            return;
        }catch(IOException|RuntimeException ex){
            final String message=failure;
            a.runOnUiThread(()->{
                boolean report=!a.isDestroyed()&&menu.dialog.isShowing()&&!job.isCanceled();
                signal=null;menu.dialog.dismiss();if(report)a.tip(message);
            });
        }finally{active=null;if(tmp!=null&&tmp.exists())tmp.delete();}
    }
}
