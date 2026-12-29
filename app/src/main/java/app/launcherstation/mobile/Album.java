package app.launcherstation.mobile;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import static app.launcherstation.mobile.MainActivity.Entry;

/** Only references to explicitly selected content. Never scans shared storage. */
final class Album {
    static final int PICK=704,READ=Intent.FLAG_GRANT_READ_URI_PERMISSION;
    final MainActivity a;
    final SharedPreferences db;
    String target="";
    Album(MainActivity a){this.a=a;db=store(a.players.active);}
    SharedPreferences store(int id){return a.getSharedPreferences("album."+a.players.storage(id),0);}
    private static boolean supported(String t){
        return t!=null&&(t.matches("image/(jpeg|png|webp|gif|heif|heic|avif)")||t.matches("video/(mp4|webm|3gpp|x-matroska|quicktime)"));
    }
    void show(Hub h){
        if(h.game.isEmpty())h.game=a.selected;
        Entry game=a.byId(h.game);
        if(game==null||!a.games.contains(game)){game=a.current();h.game=game==null?"":game.id;}
        if(game!=null){
            h.row("Vincular captura",game.title+"   ·   Imagem ou vídeo",R.drawable.ic_add,()->pick(h.game));
            h.row("Trocar jogo","Escolha onde guardar as próximas capturas",R.drawable.ic_pad,()->{
                h.start("Escolha um jogo",()->h.show(5));
                for(Entry e:a.games)h.row(e.title,"",R.drawable.ic_pad,()->{h.game=e.id;h.show(5);});
            });
        }else h.note("Adicione um jogo à biblioteca para vincular capturas.");
        Map<String,?> all=db.getAll();ArrayList<String> items=new ArrayList<>();
        for(String k:all.keySet())if(k.startsWith("uri."))items.add(k.substring(4));
        items.sort((x,y)->Long.compare(db.getLong("date."+y,0),db.getLong("date."+x,0)));
        if(items.isEmpty()){h.note("Escolha fotos ou vídeos já salvos no aparelho. Os arquivos originais continuam no mesmo lugar.");return;}
        String filter=h.game;
        h.row(h.allMedia?"Mostrar apenas deste jogo":"Ver todos os jogos",items.size()+" itens no perfil",R.drawable.ic_library,()->{h.allMedia=!h.allMedia;h.show(5);});
        int count=0;
        for(String id:items){
            if(!h.allMedia&&!filter.isEmpty()&&!filter.equals(db.getString("game."+id,"")))continue;
            count++;
            String mime=db.getString("type."+id,"");
            Uri uri=Uri.parse(db.getString("uri."+id,""));
            String label=db.getString("name."+id,"Captura");
            LinearLayout row=h.row(label,(mime.startsWith("video/")?"Vídeo":"Imagem")+"  ·  "+java.text.DateFormat.getDateTimeInstance(3,3).format(new Date(db.getLong("date."+id,0))),0,()->{
                h.start(label,()->h.show(5));
                h.row("Abrir captura","No visualizador do Android",R.drawable.ic_play,()->{
                    try{a.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri,mime).addFlags(READ));}
                    catch(RuntimeException e){a.tip("Arquivo indisponível ou sem visualizador.");}
                });
                h.row("Desvincular","O original será preservado",R.drawable.ic_close,()->{remove(id,uri);h.show(5);});
            });
            ImageView preview=new ImageView(a);preview.setImageResource(mime.startsWith("video/")?R.drawable.ic_play:R.drawable.ic_display);
            preview.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(h.px(71),h.px(42));lp.rightMargin=h.px(12);row.addView(preview,0,lp);
            if(Build.VERSION.SDK_INT>=29&&count<=12)a.images.execute(()->{
                try{
                    Bitmap pic=a.getContentResolver().loadThumbnail(uri,new android.util.Size(160,95),null);
                    a.runOnUiThread(()->{if(preview.isAttachedToWindow()){preview.setScaleType(ImageView.ScaleType.CENTER_CROP);preview.setImageBitmap(pic);}});
                }catch(IOException|RuntimeException|OutOfMemoryError absent){/* Generic media icon. */}
            });
        }
        if(count==0)h.note("Este jogo ainda não tem capturas.");
    }
    void pick(String id){
        if(db.getAll().size()>=320){a.tip("Limite de 64 capturas por perfil.");return;}
        target=id;
        Intent picker=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"image/*","video/*"})
            .addFlags(READ|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try{a.startActivityForResult(picker,PICK);}catch(RuntimeException ex){a.tip("Seletor de arquivos indisponível.");}
    }
    void result(int result,Intent data){
        String game=target;target="";
        if(result!=Activity.RESULT_OK||game.isEmpty())return;
        Uri uri=data==null?null:data.getData();
        if(uri==null||!"content".equals(uri.getScheme())||uri.getAuthority()==null||uri.toString().length()>4096){a.tip("Arquivo inválido.");return;}
        Entry e=a.byId(game);String title=e==null?"Captura":e.title;
        a.worker.execute(()->{
            try{
                ContentResolver cr=a.getContentResolver();String mime=cr.getType(uri);
                if(!supported(mime))throw new IOException();
                try(android.content.res.AssetFileDescriptor fd=cr.openAssetFileDescriptor(uri,"r")){
                    if(fd==null||fd.getLength()==0)throw new IOException();
                }
                String key=UUID.nameUUIDFromBytes((game+"\n"+uri).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
                cr.takePersistableUriPermission(uri,READ);
                db.edit().putString("uri."+key,uri.toString()).putString("type."+key,mime).putString("game."+key,game)
                    .putString("name."+key,title).putLong("date."+key,System.currentTimeMillis()).apply();
                a.runOnUiThread(()->{if(!a.isDestroyed()){a.tip("Captura vinculada");if(a.hub!=null&&a.hub.section==5){a.hub.game=game;a.hub.show(5);}}});
            }catch(IOException|RuntimeException ex){a.runOnUiThread(()->{if(!a.isDestroyed())a.tip("Escolha uma imagem ou um vídeo local compatível.");});}
        });
    }
    boolean used(String uri){
        for(int i=0;i<a.players.count();i++){
            if(store(i).getAll().containsValue(uri)||a.getSharedPreferences(Players.library(a.players.storage(i)),0).getAll().containsValue(uri))return true;
        }
        return false;
    }
    private void remove(String id,Uri uri){
        SharedPreferences.Editor ed=db.edit();
        for(String prefix:new String[]{"uri.","type.","game.","name.","date."})ed.remove(prefix+id);
        ed.apply();
        if(!used(uri.toString()))try{a.getContentResolver().releasePersistableUriPermission(uri,READ);}catch(RuntimeException ignored){}
    }
}
