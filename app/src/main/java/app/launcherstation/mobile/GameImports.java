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
    static final int GAME=702, ART=703;
    private static final int READ=Intent.FLAG_GRANT_READ_URI_PERMISSION;
    String target="";
    int mode;
    GameImports(MainActivity host){a=host;}
    void addMenu(){
        new ConsoleMenu(a).options("Adicionar jogo",
            new String[]{"Escolher app instalado","Importar arquivo de jogo","Ver jogos no Google Play"},
            new int[]{R.drawable.ic_phone,R.drawable.ic_add,R.drawable.ic_bag},i->{
                if(i==0)a.lookup(true);
                else if(i==1)new ConsoleMenu(a).options("Arquivo do aparelho",
                    new String[]{"Escolher ISO, CHD, GBA, NES ou outro formato","Como abrir um arquivo?"},
                    new int[]{R.drawable.ic_add,R.drawable.ic_pad},n->{
                        if(n==0)pick(GAME);
                        else a.tip("Use um arquivo seu e um app compatível já instalado. O launcher não emula consoles.");
                    });
                else a.tab(2);
            });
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
        if(request==GAME)pick.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        else pick.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"image/jpeg","image/png","image/webp"});
        try{a.startActivityForResult(pick,request);}
        catch(RuntimeException ex){a.tip("Não foi possível abrir o seletor de arquivos.");}
    }
    void result(int request,int code,Intent data){
        if(code!=Activity.RESULT_OK||data==null||(request!=ART&&request!=GAME))return;
        Uri uri=data.getData();
        if(uri==null||!"content".equals(uri.getScheme())||uri.getAuthority()==null){
            a.tip("Escolha um documento no seletor do Android.");return;
        }
        String key=target;int slot=mode;target="";
        if(request==ART&&key.isEmpty()){a.tip("Selecione o jogo novamente.");return;}
        a.worker.execute(()->{
            try{
                if(request==ART){
                    a.art.save(key,uri,slot);refresh(key,"Arte salva no celular");
                }else addFile(uri);
            }catch(IOException|RuntimeException|OutOfMemoryError err){
                a.runOnUiThread(()->{if(!a.isDestroyed())a.tip(request==ART?
                    "Escolha JPEG, PNG ou WebP de até 12 MB.":"Arquivo incompatível ou sem acesso. Use um jogo local, não um APK.");});
            }
        });
    }
    private void refresh(String key,String msg){
        a.runOnUiThread(()->{
            if(a.isDestroyed())return;
            a.art.covers.remove(key);a.scenery.remove(key);a.lastScene="";a.sceneTicket++;a.selected=key;a.tab(0);a.tip(msg);
        });
    }
    private void addFile(Uri uri)throws IOException{
        ContentResolver r=a.getContentResolver();
        String name="";
        try(Cursor cursor=r.query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(cursor!=null&&cursor.moveToFirst())name=cursor.getString(0);
        }
        String label=ImportRules.title(name);
        if(label.isEmpty()||!ImportRules.allowedType(r.getType(uri)))throw new IOException();
        try(InputStream stream=r.openInputStream(uri)){
            if(stream==null||stream.read()<0)throw new IOException();
        }
        String id="@file."+UUID.nameUUIDFromBytes(uri.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        r.takePersistableUriPermission(uri,READ);
        a.prefs.edit().putString("doc."+id,uri.toString()).putString("label."+id,label)
            .putBoolean("add."+id,true).remove("hide."+id).putString("last",id).apply();
        a.runOnUiThread(()->{
            if(a.isDestroyed())return;
            a.selected=id;a.page=0;a.libraryFilter=0;a.scan();a.tip("Atalho importado. Use um app compatível para jogar.");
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
        if(!path.isEmpty()&&!a.usedByAnotherPlayer(e.id,path))try{a.getContentResolver().releasePersistableUriPermission(Uri.parse(path),READ);}
        catch(RuntimeException ignored){}
        SharedPreferences.Editor edit=a.prefs.edit();
        for(String prefix:new String[]{"doc.","label.","add.","star.","hide.","input.","own."})edit.remove(prefix+e.id);
        for(InputRules.Option o:InputRules.Option.values())if(o.group<3)edit.remove(a.controls.key(e.id,o));
        if(a.prefs.getString("last","").equals(e.id))edit.remove("last");
        edit.apply();a.worker.execute(()->a.art.erase(e.id));
        a.all.remove(e);a.tab(0);a.scan();a.tip("Atalho removido. O arquivo original foi mantido.");
    }
    void launch(Entry e){
        Uri u=Uri.parse(a.prefs.getString("doc."+e.id,""));
        a.worker.execute(()->{
            try{
                ContentResolver cr=a.getContentResolver();
                String type=cr.getType(u);
                if(!"content".equals(u.getScheme())||!ImportRules.allowedType(type))throw new IOException();
                try(InputStream stream=cr.openInputStream(u)){if(stream==null||stream.read()<0)throw new IOException();}
                Intent i=new Intent(Intent.ACTION_VIEW).setDataAndType(u,type==null?"application/octet-stream":type).addFlags(READ);
                a.runOnUiThread(()->{
                    if(a.isDestroyed()||a.isFinishing())return;
                    try{a.startActivity(i);a.prefs.edit().putString("last",e.id).apply();}
                    catch(RuntimeException ex){a.tip("Nenhum aplicativo compatível conseguiu abrir este formato.");}
                });
            }catch(IOException|RuntimeException err){
                a.runOnUiThread(()->{if(!a.isDestroyed())a.tip("Arquivo inacessível. Importe novamente.");});
            }
        });
    }
}
