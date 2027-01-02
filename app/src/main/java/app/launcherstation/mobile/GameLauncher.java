package app.launcherstation.mobile;

import android.animation.ValueAnimator;
import android.app.ActivityOptions;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.*;
import android.view.*;
import android.widget.FrameLayout;
import java.io.IOException;
import static app.launcherstation.mobile.InputRules.Option.*;

/** One in-flight request for every input path. Only Android starts the destination. */
final class GameLauncher {
    private final MainActivity a;
    private final LaunchState state=new LaunchState();
    private final Handler timer=new Handler(Looper.getMainLooper());
    private LaunchScreen screen;
    private MainActivity.Entry game;
    private Intent target;
    private boolean resumed,animated,returning;
    private int stream;
    private CancellationSignal fileRead;
    static final int PS2_RESULT=731;
    private String launchedKey;
    private boolean enteredVulkan;
    private long enteredAt;
    void returnedPs2(int result,Intent data){
        String key=launchedKey;launchedKey=null;
        if(key==null)return;
        if(result==android.app.Activity.RESULT_OK){
            android.content.SharedPreferences.Editor save=a.prefs.edit().remove("ps2.issue."+key);
            if(data!=null&&data.getBooleanExtra("glFallback",false))save.putBoolean(Ps2Mode.videoKey(PairMenu.g34(),key),false);
            save.apply();
            return;
        }
        boolean previous=enteredVulkan;
        boolean g34=PairMenu.g34();
        String diagnostic="";
        long since=enteredAt;
        String reason="O emulador fechou durante o jogo.";
        if(Build.VERSION.SDK_INT>=30){
            try{
                for(android.app.ApplicationExitInfo info:a.getSystemService(android.app.ActivityManager.class)
                    .getHistoricalProcessExitReasons(a.getPackageName(),0,12)){
                    if(info.getTimestamp()<since||!(a.getPackageName()+":ps2").equals(info.getProcessName()))continue;
                    diagnostic=" Código Android "+info.getReason()+", status "+info.getStatus()+".";
                    switch(info.getReason()){
                        case android.app.ApplicationExitInfo.REASON_LOW_MEMORY:reason="O Android encerrou o PS2 por falta de memória.";break;
                        case android.app.ApplicationExitInfo.REASON_CRASH_NATIVE:reason="O motor de PS2 falhou.";break;
                        case android.app.ApplicationExitInfo.REASON_ANR:reason="O emulador parou de responder.";break;
                        case android.app.ApplicationExitInfo.REASON_CRASH:reason="A tela de PS2 falhou.";break;
                        case android.app.ApplicationExitInfo.REASON_USER_REQUESTED:return;
                        default:break;
                    }
                    break;
                }
            }catch(RuntimeException ignored){/* Android may not provide an exit reason. */}
        }
        // A failure on this model should not silently select the slow Vulkan path.
        boolean vk=!g34&&!previous&&a.getPackageManager().hasSystemFeature(
            android.content.pm.PackageManager.FEATURE_VULKAN_HARDWARE_VERSION,0x00400000);
        String note=reason+diagnostic+" Próximo início em Estável com "+(vk?"Vulkan":"OpenGL compatível")+(key.startsWith(StationCatalog.PARTS)?". Abra por partes de novo no catálogo.":". Seu jogo continua instalado.");
        a.prefs.edit().putInt(Ps2Mode.speedKey(g34,key),Ps2Mode.COMPAT.ordinal()).putBoolean(Ps2Mode.videoKey(g34,key),vk)
            .putString("ps2.issue."+key,note).apply();
        a.notifyLocal(note);a.window.postDelayed(()->{if(foreground()&&!a.access.limited()&&a.userScreen==null)a.tip(note);},550);
    }
    GameLauncher(MainActivity host){a=host;}
    boolean busy(){return state.busy();}
    private boolean foreground(){return resumed&&!a.isFinishing()&&!a.isDestroyed()&&a.hasWindowFocus();}
    void start(MainActivity.Entry item){start(item,null);}
    void start(MainActivity.Entry item,PadPair pair){start(item,pair,null);}
    void start(MainActivity.Entry item,PadPair pair,StationCatalog.Item remote){
        if(remote!=null&&(!a.room.catalog.playable(remote)||item==null||!item.id.equals(StationCatalog.PARTS+remote.id)))return;
        int profile=a.players.storage();
        if(a.hub!=null||item==null||busy()||!foreground()||a.panel!=null||a.userScreen!=null||a.switching)return;
        if(PspDisc.isDisc(item.id)&&a.psp.offerCopy(android.net.Uri.parse(a.prefs.getString("doc."+item.id,""))))return;
        int duration=LaunchState.duration(a.option(GAME_INTRO),a.option(REDUCE)==1,ValueAnimator.areAnimatorsEnabled());
        animated=duration>0;
        Object id=state.begin(animated);
        game=item;a.input.release();a.updateBack();
        if(animated||item.component==null){
            Bitmap picture=a.scenery.get(item.id);
            screen=new LaunchScreen(a,item,duration,picture);
            a.home.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            a.window.addView(screen,new FrameLayout.LayoutParams(-1,-1));
            if(picture==null){
                a.images.execute(()->{
                    try{
                        Bitmap art=a.scenery.get(item.id);
                        if(art==null)art=a.art.load(item,true);
                        final Bitmap result=art;
                        a.runOnUiThread(()->{
                            if(state.owns(id)&&state.waiting()&&screen!=null)screen.supply(result);
                        });
                    }catch(RuntimeException|OutOfMemoryError unavailable){ /* Keep the packaged landscape. */ }
                });
            }
        }
        if(animated){
            // Count visible time, not time spent queuing the first layout on a busy device.
            Runnable done=()->{state.finishIntro(id);dispatch(id);};
            timer.postDelayed(done,5000);
            screen.afterFirstFrame(()->{
                if(!state.owns(id)||!state.waiting())return;
                timer.removeCallbacks(done);
                playSound();timer.postDelayed(done,duration);
            });
        }else playSound();
        if(item.component!=null){
            target=Intent.makeMainActivity(item.component)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            state.prepared(id);dispatch(id);
        }else{
            CancellationSignal read=new CancellationSignal();fileRead=read;
            timer.postDelayed(()->{
                if(state.owns(id)&&state.waiting())fail("O arquivo demorou a responder. Tente de novo.");
            },10000);
            a.worker.execute(()->{
                try{
                    Intent launch=remote==null?a.imports.intentFor(item,read):new Intent(a,Ps2Player.class)
                        .putExtra("game","station:parts").putExtra("discKey",item.id)
                        .putExtra("partOwner",profile).putExtra("partId",remote.id)
                        .putExtra("partSha",remote.sha).putExtra("partSize",remote.size);
                    a.runOnUiThread(()->{
                        if(!state.owns(id)||!state.waiting())return;
                        if(pair!=null&&PairMenu.psp(item)){
                            String path=launch.getStringExtra("org.ppsspp.ppsspp.Shortcuts");
                            if(path==null&&launch.getData()!=null)path=launch.getData().toString();
                            if(path==null){fail("Copie o jogo para a Station primeiro.");return;}
                            target=new Intent(a,PairActivity.class).putExtra("path",path).putExtra("profile",a.players.storage());
                            pair.put(target);
                        }else{
                            target=launch;
                            if(PairMenu.ps2(item)){
                                PadPair pads=pair!=null?pair:new PadPair(a,null,()->{});
                                pads.load(a.prefs);pads.put(target);target.putExtra("solo",pair==null);
                                target.putExtra("vk",PairMenu.vulkan(a,item));
                                target.putExtra("speed",PairMenu.mode(a,item).ordinal());
                                target.putExtra("meter",PairMenu.performance(a,item)&&a.prefs.getBoolean("meter."+item.id,true));
                            }
                        }
                        state.prepared(id);dispatch(id);
                    });
                }catch(IOException|RuntimeException denied){
                    a.runOnUiThread(()->{
                        if(state.owns(id)&&state.waiting())fail("Arquivo inacessível. Importe novamente.");
                    });
                }
            });
        }
    }
    private void playSound(){
        if(a.option(GAME_AUDIO)==1&&a.option(MUTE)==0&&a.option(LEVEL)>0){
            float v=InputRules.volume(a.option(LEVEL),a.option(GAME_GAIN),.76f);
            if(v<=0)return;
            stream=a.sounds.play(a.gameSound,v,v,1,0,a.soundRate());
        }
    }
    private void dispatch(Object id){
        if(!state.owns(id)||!state.waiting())return;
        if(!foreground()){clear();return;}
        if(!state.claim(id))return;
        if(screen!=null)screen.opening();
        boolean file=game.component==null;
        try{
            Bundle transition=animated?ActivityOptions.makeCustomAnimation(a,android.R.anim.fade_in,android.R.anim.fade_out).toBundle():null;
            if(PairMenu.performance(a,game)){
                launchedKey=game.id;enteredVulkan=target.getBooleanExtra("vk",false);enteredAt=System.currentTimeMillis();
                a.startActivityForResult(target,PS2_RESULT,transition);
                a.scenery.evictAll();a.art.covers.evictAll();
            }else a.startActivity(target,transition);
        }catch(RuntimeException ex){
            launchedKey=null;
            fail(file?"Nenhum aplicativo compatível conseguiu abrir este formato.":"Jogo indisponível. Atualizando a biblioteca.");
            if(!file)a.scan();
            return;
        }
        if(PairMenu.ps2(game))a.room.catalog.gameplay(true);
        if(!game.id.startsWith(StationCatalog.PARTS)){
            a.selected=game.id;a.prefs.edit().putString("last",game.id).apply();
        }
        // Some external activities do not pause their caller in multi-window mode.
        timer.postDelayed(()->{if(state.owns(id)&&resumed)clear();},3000);
    }
    private void fail(String message){clear();a.tip(message);}
    void cancel(){if(state.waiting()){clear();a.tone(a.backSound);}}
    void lostFocus(){if(state.waiting())clear();}
    void pause(){
        resumed=false;
        if(state.waiting())clear();
        else if(state.launched()&&!returning){
            returning=true;a.journal.leave(game);
        }
    }
    void stop(){if(state.busy())clear();}
    void resume(){
        a.room.catalog.gameplay(false);
        resumed=true;
        if(state.launched())clear();
        if(!returning)return;
        returning=false;
        if(a.userScreen==null&&a.panel==null){
            a.page=0;a.filter();a.render();
            if(a.option(REDUCE)==0&&a.option(GAME_INTRO)!=0&&ValueAnimator.areAnimatorsEnabled()){
                a.home.animate().cancel();a.home.setAlpha(.2f);a.home.setTranslationY(a.dp(7));
                a.home.animate().alpha(1f).translationY(0).setDuration(210).start();
            }
        }
    }
    private void clear(){
        boolean stopSound=state.waiting();
        state.reset();timer.removeCallbacksAndMessages(null);
        if(fileRead!=null){fileRead.cancel();fileRead=null;}
        if(stream!=0&&stopSound)a.sounds.stop(stream);
        stream=0;
        if(screen!=null){
            a.window.removeView(screen);screen=null;
            a.home.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        }
        target=null;game=null;a.input.release();a.updateBack();
    }
    boolean key(KeyEvent k){
        int code=AccessoryInput.normalize(k.getKeyCode());
        if(code==KeyEvent.KEYCODE_VOLUME_UP||code==KeyEvent.KEYCODE_VOLUME_DOWN||code==KeyEvent.KEYCODE_VOLUME_MUTE)return false;
        if(k.getAction()==KeyEvent.ACTION_UP&&(code==KeyEvent.KEYCODE_BACK||code==KeyEvent.KEYCODE_ESCAPE||
            code==(a.option(SWAP)==0?KeyEvent.KEYCODE_BUTTON_B:KeyEvent.KEYCODE_BUTTON_A)))cancel();
        return true;
    }
}
