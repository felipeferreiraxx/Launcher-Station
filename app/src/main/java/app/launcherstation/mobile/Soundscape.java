package app.launcherstation.mobile;

import android.content.res.AssetFileDescriptor;
import android.media.*;
import android.os.PowerManager;
import android.view.Display;
import android.view.WindowManager;
import static app.launcherstation.mobile.InputRules.Option.*;

/** One asynchronous score per activity. The system remains in charge of the physical display. */
final class Soundscape {
    private final MainActivity a;
    private MediaPlayer music;
    private boolean active,prepared,failed;
    Soundscape(MainActivity a){this.a=a;}
    void resume(){active=true;sync();}
    void pause(){active=false;if(prepared&&music.isPlaying())music.pause();}
    void release(){active=prepared=false;if(music!=null)music.release();music=null;}
    void sync(){
        if(!active)return;
        requestRate();
        float gain=a.option(MUTE)==1?0:a.option(MUSIC)*.006f;
        if(gain==0||failed){if(prepared&&music.isPlaying())music.pause();return;}
        if(music==null){
            music=new MediaPlayer();
            try(AssetFileDescriptor file=a.getResources().openRawResourceFd(R.raw.orbital)){
                music.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
                music.setDataSource(file.getFileDescriptor(),file.getStartOffset(),file.getLength());
                music.setLooping(true);
                music.setOnPreparedListener(mp->{if(mp==music){prepared=true;sync();}});
                music.setOnErrorListener((mp,what,extra)->{failed=true;prepared=false;return true;});
                music.prepareAsync();
            }catch(Exception e){failed=true;music.release();music=null;}
        }else if(prepared){music.setVolume(gain,gain);if(!music.isPlaying())music.start();}
    }
    private void requestRate(){
        Display d=a.getWindowManager().getDefaultDisplay();
        float desired=new float[]{0,60,90,120,144}[a.option(RATE)],match=0;
        if(a.getSystemService(PowerManager.class).isPowerSaveMode()||a.option(RENDER)==0)desired=60;
        for(float rate:d.getSupportedRefreshRates())if(Math.abs(rate-desired)<1)match=rate;
        WindowManager.LayoutParams p=a.getWindow().getAttributes();
        if(p.preferredRefreshRate!=match){p.preferredRefreshRate=match;a.getWindow().setAttributes(p);}
    }
}
