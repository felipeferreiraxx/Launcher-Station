package app.launcherstation.mobile;

import android.app.Activity;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import java.io.*;
import java.util.*;
import static app.launcherstation.mobile.MainActivity.Entry;

/** Only documents explicitly selected in Android's picker. Never installs packages. */
final class GameImports {
    final MainActivity a;
    static final int GAME=702, ART=703, PSP=705, PS2=710, EXPORT=732;
    private static final int READ=Intent.FLAG_GRANT_READ_URI_PERMISSION;
    String target="";
    int mode;
    final PrivateDisc own;
    GameImports(MainActivity host){a=host;own=new PrivateDisc(host);}
    void infinite(){target=DiscCatalog.INFINITE.id;mode=0;pick(PS2);}
    void ps2(){target="";mode=0;pick(PS2);}
    void importBt3(){
        if(a.access.limited())return;
        target=Tenkaichi.PREFIX;mode=0;pick(PS2);
    }
    void psp(){target="";mode=0;pick(PSP);}
    void browse(){if(a.access.limited()){a.tip("Arquivos bloqueados.");return;}target="";mode=0;pick(GAME);}
    void addMenu(){if(a.access.limited()){a.tip("Importação bloqueada.");return;}
        new ConsoleMenu(a).options("Adicionar jogo",
            new String[]{"Escolher app instalado","Importar arquivo de jogo","Ver jogos no Google Play","Tenkaichi 3 • importar ISO de PS2"},
            new int[]{R.drawable.ic_phone,R.drawable.ic_add,R.drawable.ic_bag,R.drawable.ic_pad},i->{
                if(i==0)a.lookup(true);
                else if(i==1)new ConsoleMenu(a).options("Arquivo do aparelho",
                    new String[]{"Escolher ISO, CHD, GBA, NES ou outro formato","Como abrir um arquivo?"},
                    new int[]{R.drawable.ic_add,R.drawable.ic_pad},n->{
                        if(n==0)browse();
                        else a.tip("Para Ghost of Sparta, use o cartão de PSP na Biblioteca. Outros atalhos exigem um leitor compatível.");
                    });
                else if(i==3)importBt3();
                else a.tab(2);
            });
    }
    // Export is always user initiated. The Android picker grants access to one new document.
    void export(Entry e){
        if(a.access.limited()||!MainActivity.downloaded(e.id))return;
        String doc=a.prefs.getString("doc."+e.id,"");
        if(!PspRules.privateCopy(doc))return;
        target=e.id;mode=a.players.storage();
        String name=e.title.replaceAll("[^\\p{L}\\p{N} ()._-]"," ").trim();
        if(name.isEmpty())name="Station";
        String ext=doc.substring(doc.lastIndexOf('.'));
        if(!name.toLowerCase(Locale.ROOT).endsWith(ext))name+=ext;
        Intent create=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE,name).putExtra(Intent.EXTRA_LOCAL_ONLY,true);
        try{a.startActivityForResult(create,EXPORT);}
        catch(RuntimeException ex){target="";a.tip("O seletor de arquivos não está disponível.");}
    }
    void exportResult(int code,Intent data){
        final String key=target;target="";
        if(code!=Activity.RESULT_OK||data==null||a.access.limited()||a.players.storage()!=mode||!MainActivity.downloaded(key))return;
        Uri out=data.getData();
        if(out==null||!"content".equals(out.getScheme()))return;
        String doc=a.prefs.getString("doc."+key,"");
        if(!PspRules.privateCopy(doc))return;
        File folder=new File(a.getNoBackupFilesDir(),"psp-"+mode);
        File src=new File(folder,doc.substring(PspRules.LOCAL.length()));
        String expected=a.prefs.getString("download.digest."+key,"");
        android.widget.ProgressBar bar=new android.widget.ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(a).setTitle("Salvando cópia no celular")
            .setMessage("O jogo original fica na Station. Aguarde a confirmação antes de fechar.")
            .setView(bar).setCancelable(false).create();
        dialog.show();
        a.worker.execute(()->{
            boolean complete=false;
            try{
                if(!src.isFile()||src.length()<=0||expected.isEmpty())throw new IOException();
                try(InputStream input=new FileInputStream(src);
                    OutputStream output=a.getContentResolver().openOutputStream(out,"wt")){
                    if(output==null)throw new IOException();
                    copyOffline(input,output,src.length(),expected,n->a.runOnUiThread(()->bar.setProgress(n)));
                }
                complete=true;
            }catch(IOException|RuntimeException ignored){/* A failed destination never removes the private original. */}
            boolean ok=complete;
            a.runOnUiThread(()->{
                if(a.isDestroyed()||a.isFinishing())return;
                dialog.dismiss();
                String note=ok?"Cópia salva. Para reutilizar, escolha Adicionar jogo e importe o arquivo.":"Cópia incompleta. Confira o espaço livre. O jogo original foi mantido.";
                a.notifyLocal(note);a.tip(note);
            });
        });
    }
    static void copyOffline(InputStream in,OutputStream out,long length,String expected,java.util.function.IntConsumer notify)throws IOException{
        java.security.MessageDigest digest=CopyStream.sha256();
        byte[] bytes=new byte[256*1024];long done=0;int last=-1;
        for(int n;(n=in.read(bytes))!=-1;){
            if(n==0||n>length-done)throw new IOException();
            out.write(bytes,0,n);digest.update(bytes,0,n);done+=n;
            int progress=(int)(done*100/length);
            if(progress!=last){last=progress;notify.accept(progress);}
        }
        if(done!=length||!CopyStream.hex(digest).equals(expected))throw new IOException();
        out.flush();
    }
    void design(Entry e){
        new ConsoleMenu(a).options("Capa e fundo",
            new String[]{"Usar uma imagem nos dois","Escolher capa quadrada","Escolher fundo horizontal","Restaurar arte automática"},
            new int[]{R.drawable.ic_display,R.drawable.ic_library,R.drawable.ic_display,R.drawable.ic_reset},choice->{
                if(choice==3){a.worker.execute(()->{a.art.erase(e.id);refresh(e.id,"Arte automática restaurada");});return;}
                mode=choice;target=e.id;pick(ART);
            });
    }
    private void pick(int request){
        Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType(request==ART?"image/*":"*/*").addFlags(READ);
        if(request!=ART)pick.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION).putExtra(Intent.EXTRA_LOCAL_ONLY,false);
        else pick.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"image/jpeg","image/png","image/webp"});
        try{a.startActivityForResult(pick,request);}
        catch(ActivityNotFoundException ex){a.tip("Ative o seletor Arquivos do Android nas configurações de aplicativos.");}
        catch(RuntimeException ex){a.tip("Não foi possível abrir o seletor de arquivos.");}
    }
    void result(int request,int code,Intent data){
        if(code!=Activity.RESULT_OK||data==null||(request!=ART&&request!=GAME&&request!=PSP&&request!=PS2))return;
        Uri uri=data.getData();
        if(uri==null||!"content".equals(uri.getScheme())||uri.getAuthority()==null){
            a.tip("Escolha um documento no seletor do Android.");return;
        }
        if(request==PSP&&a.psp.offerCopy(uri))return;
        String key=target;int slot=mode;target="";
        if(request==PS2&&Tenkaichi.PREFIX.equals(key)){own.tenkaichi(uri);return;}
        if(request==PS2&&DiscCatalog.INFINITE.id.equals(key)){own.choose(uri,true);return;}
        if(request==ART&&key.isEmpty()){a.tip("Selecione o jogo novamente.");return;}
        a.worker.execute(()->{
            try{
                if(request==ART){
                    a.art.save(key,uri,slot);refresh(key,"Arte salva no celular");
                }else addFile(uri,request,key);
            }catch(IOException|RuntimeException|OutOfMemoryError err){
                a.runOnUiThread(()->{if(!a.isDestroyed())a.tip(request==ART?
                    "Escolha JPEG, PNG ou WebP de até 12 MB.":"Arquivo incompatível ou sem acesso. Use um jogo local, não um APK.");});
            }
        });
    }
    private void refresh(String key,String msg){
        a.runOnUiThread(()->{
            if(a.isDestroyed())return;
            a.art.covers.remove(key);a.scenery.remove(key);a.lastScene="";a.sceneTicket++;
            if(a.page==1||a.page==2)a.render();
            else {if(a.byId(key)!=null)a.selected=key;a.tab(0);}
            a.tip(msg);
        });
    }
    private void warn(String message){
        a.runOnUiThread(()->{if(!a.isDestroyed())a.tip(message);});
    }
    private void addFile(Uri uri,int request,String targetId)throws IOException{
        boolean psp=request==PSP;
        ContentResolver r=a.getContentResolver();
        String name="";
        try(Cursor cursor=r.query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(cursor!=null&&cursor.moveToFirst())name=cursor.getString(0);
        }
        if(request==PS2&&name!=null&&name.toLowerCase(Locale.ROOT).endsWith(".rar")){
            a.runOnUiThread(()->{if(!a.isDestroyed()&&!a.isFinishing())own.choose(uri,false);});
            return;
        }
        String label=ImportRules.title(name);
        if(label.isEmpty()||!ImportRules.allowedType(r.getType(uri))){
            String file=name==null?"":name.toLowerCase(Locale.ROOT);
            if(file.endsWith(".apk"))warn("Instale o app primeiro. Depois use Adicionar jogo → Escolher app instalado.");
            else if(file.endsWith(".zip"))warn("Extraia o ZIP e escolha o arquivo do jogo, como ISO, CSO ou GBA.");
            else if(file.endsWith(".rsdk"))warn("Configure o Data.rsdk no port do jogo e adicione o app instalado.");
            else warn("Formato incompatível. Escolha um jogo como ISO, CHD, CSO, NES ou GBA.");
            return;
        }
        boolean genericIso=request==GAME&&name!=null&&name.toLowerCase(Locale.ROOT).endsWith(".iso");
        if(genericIso||request==PS2){
            boolean bt3=Tenkaichi.named(label);
            try(android.content.res.AssetFileDescriptor fd=r.openAssetFileDescriptor(uri,"r")){
                if(fd==null||fd.getStartOffset()!=0||!name.toLowerCase(Locale.ROOT).endsWith(".iso"))throw new IOException();
                DiscCatalog found;
                try(FileInputStream stream=fd.createInputStream()){
                    String boot=Ps2Disc.boot(stream.getChannel());
                    bt3|=Tenkaichi.identify(boot)!=null;
                    found=DiscCatalog.ps2(boot,stream.getChannel().size());
                }
                if(bt3){importTenkaichi(uri);return;}
                if(DiscCatalog.INFINITE.id.equals(targetId)&&found!=DiscCatalog.INFINITE){
                    warn("O disco não corresponde a Dragon Ball Z: Infinite World. Confira sua ISO de PS2.");return;
                }
                if(found!=null)save(uri,found.title,found.id);
                else save(uri,label+" • PS2","@file.ps2.iso."+UUID.nameUUIDFromBytes(uri.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
                return;
            }catch(IOException ex){
                if(bt3){importTenkaichi(uri);return;}
                if(!genericIso){warn("Escolha uma ISO local de PS2 com SYSTEM.CNF e BOOT2.");return;}
            }
        }
        if(psp&&!PspRules.allowed(name)){warn("Para este jogo, selecione sua cópia de PSP em ISO ou CSO.");return;}
        if(psp){
            try(android.content.res.AssetFileDescriptor fd=r.openAssetFileDescriptor(uri,"r")){
                if(fd==null||fd.getStartOffset()!=0)throw new IOException();
                try(FileInputStream stream=fd.createInputStream()){
                    PspDisc disc=new PspDisc(stream.getChannel(),name);
                    save(uri,DiscCatalog.byId(disc.id)!=null?DiscCatalog.byId(disc.id).title:disc.title,disc.id);
                }
            }catch(IOException ex){
                warn("Verifique a imagem de PSP. Para arquivos da nuvem, use Opções e baixe a cópia.");
            }
            return;
        }
        try(InputStream stream=r.openInputStream(uri)){
            if(stream==null||stream.read()<0)throw new IOException();
        }
        save(uri,label,"@file."+UUID.nameUUIDFromBytes(uri.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }
    private void importTenkaichi(Uri uri){
        a.runOnUiThread(()->{if(!a.isDestroyed()&&!a.isFinishing()&&!a.access.limited())own.tenkaichi(uri);});
    }
    private void save(Uri uri,String label,String id){
        if(a.isDestroyed()||a.isFinishing())return;
        boolean psp=PspDisc.isDisc(id);
        ContentResolver r=a.getContentResolver();
        String previous=a.prefs.getString("doc."+id,"");
        try{r.takePersistableUriPermission(uri,READ);}
        catch(RuntimeException ex){warn("O provedor não permite salvar o acesso. Copie para Downloads e selecione o arquivo lá.");return;}
        a.prefs.edit().putString("doc."+id,uri.toString()).putString("label."+id,label)
            .putBoolean("add."+id,true).remove("hide."+id).putString("last",id).apply();
        a.runOnUiThread(()->{
            if(a.isDestroyed())return;
            if(!previous.isEmpty()&&!previous.equals(uri.toString())&&!a.usedByAnotherPlayer(id,previous))
                a.psp.release(previous);
            a.selected=id;a.page=0;a.libraryFilter=0;a.scan();
            a.tip(id.startsWith("@file.ps2.")?"PS2 na biblioteca • "+label:psp?"PSP na biblioteca • "+label:"Atalho importado. Use um app compatível para jogar.");
        });
    }
    void collect(List<Entry> entries){
        for(String key:a.prefs.getAll().keySet())if(key.startsWith("doc.@file.")){
            String id=key.substring(4);
            entries.add(new Entry(id,a.prefs.getString("label."+id,"Arquivo"),null));
        }
    }
    void remove(Entry e){
        String path=a.prefs.getString("doc."+e.id,"");
        if(MainActivity.downloaded(e.id))DownloadRecord.forget(new File(a.getNoBackupFilesDir(),"psp-"+a.players.storage()),path);
        if(!path.isEmpty()&&!a.usedByAnotherPlayer(e.id,path))a.psp.release(path);
        SharedPreferences.Editor edit=a.prefs.edit();
        for(String prefix:new String[]{"doc.","label.","downloaded.","download.digest.","bt3.","add.","star.","pin.","hide.","input.","own."})edit.remove(prefix+e.id);
        for(InputRules.Option o:InputRules.Option.values())if(o.group<3)edit.remove(a.controls.key(e.id,o));
        if(a.prefs.getString("last","").equals(e.id))edit.remove("last");
        edit.remove("art.version."+e.id).apply();a.worker.execute(()->{a.art.erase(e.id);a.art.erase("catalog-auto."+e.id);});
        a.all.remove(e);a.tab(0);a.scan();a.tip(PspRules.privateCopy(path)?"Removido da biblioteca.":"Atalho removido. O arquivo original foi mantido.");
    }
    /** Prepare on the worker. The main thread checks that the ticket is still current. */
    Intent intentFor(Entry e,android.os.CancellationSignal cancel)throws IOException{
        String saved=a.prefs.getString("doc."+e.id,"");
        if((e.id.startsWith("@file.ps2.iso.")||DiscCatalog.byId(e.id)!=null||MarsGame.ID.equals(e.id)||PspDisc.isDisc(e.id)||PspRules.DEMO.equals(e.id))&&PspRules.privateCopy(saved))
            return a.psp.offline(saved,e.id);
        Uri u=Uri.parse(saved);
        if(!"content".equals(u.getScheme())||u.getAuthority()==null)throw new IOException();
        ContentResolver cr=a.getContentResolver();
        cancel.throwIfCanceled();
        String type=cr.getType(u);
        if(!ImportRules.allowedType(type))throw new IOException();
        try(android.content.res.AssetFileDescriptor fd=cr.openAssetFileDescriptor(u,"r",cancel)){
            if(fd==null)throw new IOException();
            try(InputStream stream=fd.createInputStream()){if(stream.read()<0)throw new IOException();}
        }
        cancel.throwIfCanceled();
        Intent intent=new Intent(Intent.ACTION_VIEW).setDataAndType(u,type==null?"application/octet-stream":type).addFlags(READ);
        if(e.id.startsWith("@file.ps2.iso.")){
            try(android.content.res.AssetFileDescriptor fd=cr.openAssetFileDescriptor(u,"r",cancel)){
                if(fd==null||fd.getStartOffset()!=0)throw new IOException();
                try(FileInputStream in=fd.createInputStream()){
                    String boot=Ps2Disc.boot(in.getChannel());
                    DiscCatalog expected=DiscCatalog.byId(e.id);
                    if(expected!=null&&DiscCatalog.ps2(boot,in.getChannel().size())!=expected)throw new IOException();
                }
            }
            return new Intent(a,Ps2Player.class).putExtra("game",saved).putExtra("discKey",e.id);
        }
        if(PspDisc.isDisc(e.id))intent.setClassName(a,PspRules.PLAYER);
        return intent;
    }
}
