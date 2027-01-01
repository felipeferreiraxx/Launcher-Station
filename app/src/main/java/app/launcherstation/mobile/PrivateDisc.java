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
    void tenkaichi(Uri uri){choose(uri,false,true);}
    void choose(Uri uri,boolean specific){choose(uri,specific,false);}
    private void choose(Uri uri,boolean specific,boolean bt3){
        int original=a.players.storage();
        a.worker.execute(()->{
            String name="";
            try(Cursor c=a.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
                if(c!=null&&c.moveToFirst()&&c.getString(0)!=null)name=c.getString(0).toLowerCase(Locale.ROOT);
            }catch(RuntimeException ignored){}
            final String display=name;boolean rar=name.endsWith(".rar"),iso=name.endsWith(".iso");
            a.runOnUiThread(()->{
                if(a.isDestroyed()||a.isFinishing()||original!=a.players.storage())return;
                if(bt3){
                    if(!iso||ImportRules.title(display).isEmpty())a.tip("Escolha a ISO de PS2 do Tenkaichi 3 (USA ou PAL).");
                    else start(uri,null,Tenkaichi.TITLE);
                    return;
                }
                if(rar){
                    String label=ImportRules.title(display.substring(0,display.length()-4)+".iso");
                    if(label.isEmpty()){a.tip("Escolha um RAR com nome válido.");return;}
                    password(uri,specific?null:label);
                }
                else if(iso&&specific)start(uri,null,null);
                else a.tip("Escolha uma ISO de PS2 ou um RAR com um único disco.");
            });
        });
    }
    private void password(Uri uri,String label){
        ConsoleMenu menu=new ConsoleMenu(a);menu.heading("Station   •   Disco privado");
        a.label(menu.body,"RAR com uma única ISO de PS2. Reserve espaço para o RAR e a ISO extraída.",14,0xffccdefb);
        EditText field=new EditText(a);
        field.setHint("Senha do RAR, se houver");field.setSingleLine(true);
        field.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        field.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI|android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING|android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);field.setSaveEnabled(false);
        field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(128)});
        field.setTextColor(0xffffffff);field.setHintTextColor(0xffbecde2);menu.body.addView(field);
        Button go=a.action(menu.body,"Importar para este perfil",true,()->{
            String value=field.getText().toString();field.setText("");menu.dialog.dismiss();start(uri,value,label);
        });
        field.setOnEditorActionListener((v,i,k)->{if(i==android.view.inputmethod.EditorInfo.IME_ACTION_DONE){go.performClick();return true;}return false;});
        menu.show(false);
    }
    void cancel(){if(running!=null)running.cancel();}
    private void start(Uri uri,String password,String label){
        if(running!=null){a.tip("Aguarde a importação em andamento.");return;}
        boolean rar=password!=null,bt3=!rar&&Tenkaichi.TITLE.equals(label);int owner=a.players.storage();
        CancellationSignal job=new CancellationSignal();running=job;
        ConsoleMenu m=new ConsoleMenu(a);m.heading(label==null?"Dragon Ball Z: Infinite World":label);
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
            boolean saved=false;DiscCatalog found=null;Tenkaichi edition=null;
            try{
                if(!folder.isDirectory()&&!folder.mkdirs())throw new IOException();
                long cap=Math.min(ArchiveReader.MAX,folder.getUsableSpace()-67108864L);
                try(android.content.res.AssetFileDescriptor fd=a.getContentResolver().openAssetFileDescriptor(uri,"r",job)){
                    if(fd==null)throw new IOException();
                    long expected=fd.getLength();
                    if(bt3&&expected>=0&&expected!=Tenkaichi.USA.size&&expected!=Tenkaichi.PAL.size){
                        failure="Tamanho incorreto. Escolha a ISO original USA ou PAL do Tenkaichi 3.";throw new IOException();
                    }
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
                if(label!=null)failure=bt3?"Escolha a ISO original USA ou PAL do Tenkaichi 3.":"O RAR deve conter uma ISO válida de PS2.";
                try(FileInputStream stream=new FileInputStream(stage)){
                    String boot=Ps2Disc.boot(stream.getChannel());
                    found=DiscCatalog.ps2(boot,stage.length());edition=Tenkaichi.identify(boot);
                }
                if(label==null&&found!=DiscCatalog.INFINITE)throw new IOException();
                if(bt3&&edition==null)throw new IOException();
                if(edition!=null){
                    failure="A ISO difere da edição original do Tenkaichi 3. Importação cancelada.";
                    edition.verify(stage,progress(job,line,"Verificando disco",edition.size)::update);
                }
                if(found!=null&&found!=DiscCatalog.INFINITE)found.verify(stage);
                job.throwIfCanceled();
                if(!stage.renameTo(dest))throw new IOException();
                saved=true;
            }catch(Exception|LinkageError ignored){}finally{
                packed.delete();stage.delete();
            }
            final DiscCatalog game=found;final Tenkaichi disc=edition;boolean ok=saved;String message=failure;
            a.runOnUiThread(()->{
                boolean visible=!job.isCanceled()&&!a.isFinishing()&&!a.isDestroyed()&&owner==a.players.storage()&&m.dialog.isShowing();
                running=null;m.dialog.dismiss();
                if(!visible){if(ok)dest.delete();return;}
                if(!ok){a.tip(message);return;}
                String key=disc!=null?disc.id():game!=null?game.id:"@file.ps2.iso."+UUID.randomUUID(),previous=a.prefs.getString("doc."+key,"");
                a.prefs.edit().putString("doc."+key,PspRules.LOCAL+filename).putString("label."+key,disc!=null?disc.label():game!=null?game.title:label+" • PS2")
                    .putBoolean("add."+key,true).remove("hide."+key).putString("last",key).apply();
                if(!previous.isEmpty()&&!a.usedByAnotherPlayer(key,previous))a.psp.release(previous);
                a.selected=key;a.page=0;a.libraryFilter=0;a.scan();a.tip(disc!=null?"Tenkaichi 3 • conecte os dois controles e abra o jogo.":"Disco verificado e disponível offline.");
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
