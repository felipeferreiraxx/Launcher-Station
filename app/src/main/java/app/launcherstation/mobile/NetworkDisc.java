package app.launcherstation.mobile;

import android.app.AlertDialog;
import android.content.*;
import android.os.*;
import java.io.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Per-session consent, budget, cancellation and presentation. All I/O is off the UI thread. */
final class NetworkDisc implements PieceReader.Signal {
    private final Ps2Player host;
    private final PieceReader reader;
    private final Tenkaichi edition;
    private volatile boolean closed;
    private volatile CountDownLatch choice;
    private AlertDialog prompt;
    private DiscProvider.Session mount;
    private volatile long bytes,saved;
    private volatile boolean pending;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final AtomicBoolean signalled=new AtomicBoolean();
    NetworkDisc(Ps2Player player)throws IOException{
        host=player;
        Intent data=host.getIntent();
        String id=data.getStringExtra("partId"),sha=data.getStringExtra("partSha");
        int profile=data.getIntExtra("partOwner",-1);
        long size=data.getLongExtra("partSize",-1);
        String origin=host.getString(R.string.station_media_origin);
        if(origin.isEmpty())origin=host.getString(R.string.station_catalog_origin);
        if(!PairBuild.PS2||!TransferRules.origin(origin)||id==null||!id.matches("[0-9a-f]{32}")||
            sha==null||!sha.matches("[0-9a-f]{64}")||!(StationCatalog.PARTS+id).equals(data.getStringExtra("discKey"))||
            profile<0||profile!=new Players(host.getSharedPreferences("players",0)).storage()||
            host.getSharedPreferences("station.locks",0).getBoolean("child."+profile,false))throw new IOException();
        if(size==Tenkaichi.USA.size)edition=Tenkaichi.USA;
        else if(size==Tenkaichi.PAL.size)edition=Tenkaichi.PAL;
        else throw new IOException();
        final String url=origin+"/download/"+id;
        reader=new PieceReader(host.getCacheDir(),profile,sha,size,()->StationCatalog.open(url),this);
    }
    String prepare()throws IOException{
        reader.begin();
        if(closed)throw new InterruptedIOException();
        mount=DiscProvider.attach(host,reader,this::error);
        if(closed){mount.close();throw new InterruptedIOException();}
        try(ParcelFileDescriptor fd=host.getContentResolver().openFileDescriptor(mount.uri,"r")){
            if(fd==null)throw new IOException();
            try(FileInputStream in=new ParcelFileDescriptor.AutoCloseInputStream(fd)){
                String boot=Ps2Disc.boot(in.getChannel());
                if(Tenkaichi.identify(boot)!=edition)throw new IOException("Edição inesperada");
            }
        }
        // Play! converts content:/authority/path into an Android content URI.
        return "content:/"+mount.uri.getAuthority()+mount.uri.getPath();
    }
    @Override public void show(long used,long reused,boolean waiting){
        bytes=used;saved=reused;pending=waiting;
    }
    boolean waiting(){return pending;}
    String stats(){
        long tenths=bytes*10/1048576;
        return (pending?"Lendo…":"Por partes")+"  ·  "+(tenths/10)+","+(tenths%10)+" MiB de rede"
            +(saved>0?"  ·  "+saved/1048576+" MiB locais":"");
    }
    @Override public boolean allow(boolean budget,long used){
        if(closed)return false;
        CountDownLatch gate=new CountDownLatch(1);choice=gate;
        AtomicBoolean yes=new AtomicBoolean();
        main.post(()->{
            if(closed||host.isFinishing()||host.isDestroyed()||gate.getCount()==0){gate.countDown();return;}
            String title=budget?"Continuar por partes?":"Conexão interrompida";
            String body=budget?"Já foram lidos "+(used/1048576)+" MiB da rede. Permitir mais 256 MiB nesta partida?":
                "Confira sua conexão e tente novamente. Os trechos salvos serão reaproveitados.";
            prompt=new AlertDialog.Builder(host).setTitle(title)
                .setMessage(body+" Ao sair, você perde o progresso que não salvou.")
                .setPositiveButton(budget?"Continuar":"Tentar de novo",(d,i)->{yes.set(true);gate.countDown();})
                .setNegativeButton("Sair da partida",(d,i)->{host.finish();gate.countDown();})
                .setCancelable(false).show();
        });
        try{
            if(!gate.await(120,TimeUnit.SECONDS)){gate.countDown();main.post(()->{if(prompt!=null)prompt.dismiss();});return false;}
            return yes.get()&&!closed;
        }catch(InterruptedException e){Thread.currentThread().interrupt();return false;}
        finally{choice=null;}
    }
    void error(){
        if(!closed&&signalled.compareAndSet(false,true))main.post(()->{if(!closed)host.networkError();});
    }
    void close(){
        if(closed)return;closed=true;reader.stop();
        CountDownLatch gate=choice;if(gate!=null)gate.countDown();
        if(mount!=null)mount.close();
        main.post(()->{if(prompt!=null)prompt.dismiss();});
        new Thread(reader::disconnect,"Station-Disconnect").start();
    }
}
