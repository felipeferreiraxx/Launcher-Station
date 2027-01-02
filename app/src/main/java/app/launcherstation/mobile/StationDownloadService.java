package app.launcherstation.mobile;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.os.*;

/** Started only by a user action. Never restarts from boot or after a force-stop. */
public final class StationDownloadService extends Service {
    static final String PROGRESS="station.transfer",READY="station.ready";
    static final int RUNNING=310;
    private static final String PAUSE="app.launcherstation.mobile.PAUSE_DOWNLOAD";
    private final Handler timer=new Handler(Looper.getMainLooper());
    private NotificationManager manager;
    private CatalogDownloads owner;
    private PowerManager.WakeLock awake;
    private PendingIntent open;
    private long updated;
    private final Runnable renew=new Runnable(){
        public void run(){
            if(owner==null||!owner.busy)return;
            if(awake!=null)awake.acquire(10*60*1000L);
            timer.postDelayed(this,6*60*1000L);
        }
    };
    @Override public IBinder onBind(Intent i){return null;}
    @Override public void onCreate(){
        super.onCreate();
        manager=getSystemService(NotificationManager.class);
        NotificationChannel low=new NotificationChannel(PROGRESS,"Progresso de downloads",NotificationManager.IMPORTANCE_LOW);
        low.setShowBadge(false);low.setSound(null,null);manager.createNotificationChannel(low);
        manager.createNotificationChannel(new NotificationChannel(READY,"Jogos prontos e avisos",NotificationManager.IMPORTANCE_DEFAULT));
        open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class).addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE);
        awake=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Station:Transfer");
        awake.setReferenceCounted(false);
    }
    private Notification progress(CatalogDownloads task){
        PendingIntent pause=PendingIntent.getService(this,1,new Intent(this,StationDownloadService.class)
            .setAction(PAUSE),PendingIntent.FLAG_IMMUTABLE);
        int percent=task==null?0:task.percent();
        String title=task==null||task.active==null?"Station":task.active.title;
        return new Notification.Builder(this,PROGRESS).setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false).setVisibility(Notification.VISIBILITY_PRIVATE)
            .setCategory(Notification.CATEGORY_PROGRESS).setContentTitle(title)
            .setContentText(task==null?"Preparando download":task.notice()).setContentIntent(open)
            .setProgress(100,percent,percent==0||percent==100)
            .addAction(new Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this,
                android.R.drawable.ic_media_pause),"Pausar",pause).build()).build();
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent!=null&&PAUSE.equals(intent.getAction())){
            if(owner!=null)owner.pause();else stopSelf(startId);
            return START_NOT_STICKY;
        }
        CatalogDownloads task=CatalogDownloads.pending();
        try{
            Notification notice=progress(task);
            if(Build.VERSION.SDK_INT>=29)startForeground(RUNNING,notice,ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
            else startForeground(RUNNING,notice);
            if(task==null){stopForeground(STOP_FOREGROUND_REMOVE);stopSelf(startId);return START_NOT_STICKY;}
            owner=task;timer.removeCallbacks(renew);renew.run();
            task.begin(this);
        }catch(RuntimeException blocked){
            if(task!=null)task.failedToStart();
            close();
        }
        return START_NOT_STICKY;
    }
    void update(CatalogDownloads task,boolean immediate){
        long now=SystemClock.elapsedRealtime();
        if(task!=owner||(!immediate&&now-updated<1000))return;
        updated=now;
        if(manager.areNotificationsEnabled())try{manager.notify(RUNNING,progress(task));}catch(SecurityException denied){}
    }
    void complete(StationCatalog.Item t){result(t,"Jogo pronto para jogar","Abra a Station para jogar offline.");}
    void failure(StationCatalog.Item t,String message){result(t,"Download interrompido",message);}
    private void result(StationCatalog.Item t,String heading,String detail){
        if(!manager.areNotificationsEnabled())return;
        String body=t.title+" · "+detail;
        try{
            manager.notify(t.key,311,new Notification.Builder(this,READY)
                .setSmallIcon(android.R.drawable.stat_sys_download_done).setContentTitle(heading)
                .setContentText(body).setStyle(new Notification.BigTextStyle().bigText(body))
                .setContentIntent(open).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build());
        }catch(SecurityException denied){/* The game stays installed regardless of consent. */}
    }
    private void release(){
        timer.removeCallbacks(renew);
        if(awake!=null&&awake.isHeld())awake.release();
    }
    private void close(){
        CatalogDownloads previous=owner;owner=null;
        if(previous!=null)previous.stopped(this);
        release();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();
    }
    void done(CatalogDownloads task){if(task==owner)close();}
    @Override public void onTimeout(int startId,int fgsType){close();}
    @Override public void onDestroy(){
        if(owner!=null)owner.stopped(this);
        owner=null;release();super.onDestroy();
    }
}
