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
    private final String key="doc."+GAME;
    private volatile CancellationSignal signal;
    private volatile InputStream active;
    PspStore(MainActivity host){a=host;}
    boolean linked(){return a.byId(GAME)!=null;}
    private File dir(){return new File(a.getNoBackupFilesDir(),"psp-"+a.players.active);}
    private File file(String id){return new File(dir(),id.substring(LOCAL.length()));}
    void primary(){
        MainActivity.Entry game=a.byId(GAME);
        if(game!=null)a.launch(game);else download();
    }
    void options(){
        new ConsoleMenu(a).options("PSP integrado",new String[]{
                "Baixar minha cópia da nuvem","Usar arquivo do celular","Abrir ajustes do PSP","Sobre o motor de PSP"},
            new int[]{R.drawable.ic_library,R.drawable.ic_phone,R.drawable.ic_gear,R.drawable.ic_pad},i->{
                if(i==0)download();
                if(i==1)a.imports.psp();
                if(i==2){
                    try{a.startActivity(new Intent(Intent.ACTION_MAIN).setClassName(a,PLAYER));}
                    catch(RuntimeException e){a.tip("Não foi possível abrir o motor.");}
                }
                if(i==3)a.tip("PPSSPP 1.19.3 · Henrik Rydgård e colaboradores · GPL 2.0+ · Licença em assets/licenses");
            });
    }
    private void download(){
        if(signal!=null){a.tip("Já existe um download em andamento.");return;}
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*").putExtra(Intent.EXTRA_LOCAL_ONLY,false).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try{a.startActivityForResult(i,CLOUD);}
        catch(RuntimeException ex){a.tip("Ative o seletor de arquivos do Android.");}
    }
    Intent offline(String id)throws IOException{
        File f=file(id);
        if(!f.isFile()||!f.canRead()||f.length()==0)throw new FileNotFoundException();
        return new Intent(Intent.ACTION_VIEW).setClassName(a,PLAYER)
            .putExtra("org.ppsspp.ppsspp.Shortcuts",f.getAbsolutePath());
    }
    void release(String id){
        if(privateCopy(id)){
            File old=file(id);
            if(old.exists()&&!old.delete())a.tip("Não foi possível remover a cópia local.");
        }else if(id.startsWith("content://")){
            try{a.getContentResolver().releasePersistableUriPermission(Uri.parse(id),Intent.FLAG_GRANT_READ_URI_PERMISSION);}
            catch(RuntimeException ignored){}
        }
    }
    void cancel(){
        CancellationSignal s=signal;
        if(s==null)return;
        InputStream stream=active;
        new Thread(()->{s.cancel();if(stream!=null)try{stream.close();}catch(IOException ignored){}},"PSP-cancel").start();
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
        new Thread(()->copy(uri,job,menu,status,bar,local),"PSP-cloud").start();
    }
    private void copy(Uri uri,CancellationSignal job,ConsoleMenu menu,TextView status,ProgressBar bar,boolean local){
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
            if(!local&&!named(name)){
                failure="Confirme o título. Use um arquivo com Ghost of Sparta no nome.";throw new IOException();
            }
            File directory=dir();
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
            try(InputStream in=new FileInputStream(tmp)){
                if(!format(name,in)){failure="Arquivo de PSP inválido ou incompleto.";throw new IOException();}
            }
            job.throwIfCanceled();
            String id=LOCAL+UUID.randomUUID()+suffix;
            File ready=file(id);
            if(!tmp.renameTo(ready))throw new IOException();
            a.runOnUiThread(()->{
                boolean ok=signal==job&&menu.dialog.isShowing()&&!job.isCanceled()&&!a.isDestroyed()&&!a.isFinishing();
                signal=null;menu.dialog.dismiss();
                if(!ok){ready.delete();return;}
                String previous=a.prefs.getString(key,"");
                a.prefs.edit().putString(key,id).putString("label."+GAME,TITLE)
                    .putBoolean("add."+GAME,true).remove("hide."+GAME).putString("last",GAME).apply();
                if(!previous.isEmpty()&&!a.usedByAnotherPlayer(GAME,previous))release(previous);
                a.selected=GAME;a.page=0;a.libraryFilter=0;a.scan();a.tip("Cópia disponível offline.");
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
