package app.launcherstation.mobile;

import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;

final class PrivateDisc {
    private final MainActivity a;
    private CancellationSignal running;
    PrivateDisc(MainActivity host){a=host;}
    void choose(Uri uri){
        a.worker.execute(()->{
            String name="";
            try(Cursor c=a.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
                if(c!=null&&c.moveToFirst()&&c.getString(0)!=null)name=c.getString(0).toLowerCase(Locale.ROOT);
            }catch(RuntimeException ignored){}
            boolean rar=name.endsWith(".rar"),iso=name.endsWith(".iso");
            a.runOnUiThread(()->{
                if(a.isDestroyed()||a.isFinishing())return;
                if(rar)password(uri);
                else if(iso)start(uri,null);
                else a.tip("Escolha uma ISO de PS2 ou um RAR com um único disco.");
            });
        });
    }
    private void password(Uri uri){
        ConsoleMenu menu=new ConsoleMenu(a);menu.heading("Station   •   Disco privado");
        a.label(menu.body,"RAR com uma ISO de Infinite World. Reserve cerca de 5 GB livres. A cópia fica no seu aparelho.",14,0xffccdefb);
        EditText field=new EditText(a);
        field.setHint("Senha do RAR, se houver");field.setSingleLine(true);
        field.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        field.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI|android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING|android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);field.setSaveEnabled(false);
        field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(128)});
        field.setTextColor(0xffffffff);field.setHintTextColor(0xffbecde2);menu.body.addView(field);
        Button go=a.action(menu.body,"Importar para este perfil",true,()->{
            String value=field.getText().toString();field.setText("");menu.dialog.dismiss();start(uri,value);
        });
        field.setOnEditorActionListener((v,i,k)->{if(i==android.view.inputmethod.EditorInfo.IME_ACTION_DONE){go.performClick();return true;}return false;});
        menu.show(false);
    }
    void cancel(){if(running!=null)running.cancel();}
    private void start(Uri uri,String password){
        if(running!=null){a.tip("Aguarde a importação em andamento.");return;}
        boolean rar=password!=null;int owner=a.players.active;
        CancellationSignal job=new CancellationSignal();running=job;
        ConsoleMenu m=new ConsoleMenu(a);m.heading("Dragon Ball Z: Infinite World");
        TextView line=a.label(m.body,"Obtendo sua cópia…",15,0xffe2edff);
        ProgressBar bar=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);
        bar.setIndeterminate(true);m.body.addView(bar,new LinearLayout.LayoutParams(-1,a.dp(25)));
        a.label(m.body,"Mantenha a Station aberta. O original será preservado.",13,0xffb5cae9);
        a.action(m.body,"Cancelar",false,m.dialog::cancel);
        m.show(false);m.dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        m.dialog.setOnDismissListener(d->{a.input.release();if(a.dialog==d)a.dialog=null;if(running==job)job.cancel();});
        File folder=new File(a.getNoBackupFilesDir(),"psp-"+owner);
        String filename=UUID.randomUUID()+".ps2.iso";
        File dest=new File(folder,filename);
        new Thread(()->{
            File packed=new File(folder,filename+".rar.part"),stage=new File(folder,filename+".part");
            String failure="Não foi possível ler o arquivo. Confira a conexão e o espaço livre.";
            boolean saved=false;
            try{
                if(!folder.isDirectory()&&!folder.mkdirs())throw new IOException();
                long cap=Math.min(ArchiveReader.MAX,folder.getUsableSpace()-67108864L);
                try(android.content.res.AssetFileDescriptor fd=a.getContentResolver().openAssetFileDescriptor(uri,"r",job)){
                    if(fd==null)throw new IOException();
                    long expected=fd.getLength();
                    if(expected>cap)throw new IOException();
                    try(InputStream in=fd.createInputStream()){
                        job.setOnCancelListener(()->{try{in.close();}catch(IOException ignored){}});
                        long size=DiscTransfer.copy(in,rar?packed:stage,cap,progress(job,line,"Copiando",expected));
                        if(size==0||expected>=0&&size!=expected)throw new IOException();
                    }finally{job.setOnCancelListener(null);}
                }
                job.throwIfCanceled();
                if(rar){
                    failure="Não foi possível extrair. Confira a senha, o espaço livre e se há uma única ISO.";
                    a.runOnUiThread(()->line.setText("Abrindo o RAR…"));
                    DiscTransfer.unpack(a,packed,stage,password,job,progress(job,line,"Extraindo ISO",-1));
                }
                failure="O disco não corresponde a Infinite World para PS2.";
                if(!DiscTransfer.infinite(stage))throw new IOException();
                job.throwIfCanceled();
                if(!stage.renameTo(dest))throw new IOException();
                saved=true;
            }catch(Exception|LinkageError ignored){}finally{
                packed.delete();stage.delete();
            }
            boolean ok=saved;String message=failure;
            a.runOnUiThread(()->{
                boolean visible=!job.isCanceled()&&!a.isFinishing()&&!a.isDestroyed()&&owner==a.players.active&&m.dialog.isShowing();
                running=null;m.dialog.dismiss();
                if(!visible){if(ok)dest.delete();return;}
                if(!ok){a.tip(message);return;}
                String key=DiscCatalog.INFINITE.id,previous=a.prefs.getString("doc."+key,"");
                a.prefs.edit().putString("doc."+key,PspRules.LOCAL+filename).putString("label."+key,DiscCatalog.INFINITE.title)
                    .putBoolean("add."+key,true).remove("hide."+key).putString("last",key).apply();
                if(!previous.isEmpty()&&!a.usedByAnotherPlayer(key,previous))a.psp.release(previous);
                a.selected=key;a.page=0;a.libraryFilter=0;a.scan();a.tip("Disco verificado e disponível offline.");
            });
        },"Station-import").start();
    }
    private DiscTransfer.Progress progress(CancellationSignal job,TextView line,String phase,long total){
        long[] last={0};
        return amount->{
            job.throwIfCanceled();long now=SystemClock.uptimeMillis();
            if(now-last[0]<300&&amount!=total)return;
            last[0]=now;
            String caption=phase+"    "+(amount/1048576)+" MB"+(total>0?"   •   "+Math.min(100,amount*100/total)+"%":"");
            a.runOnUiThread(()->{if(!job.isCanceled())line.setText(caption);});
        };
    }
}
