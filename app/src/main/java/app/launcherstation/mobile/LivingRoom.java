package app.launcherstation.mobile;

import android.app.ActivityManager;
import android.content.*;
import android.graphics.Color;
import android.hardware.display.DisplayManager;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import static app.launcherstation.mobile.InputRules.Option.*;

/** Profile-local TV, idle display and diagnostics. No global input interception. */
final class LivingRoom implements DisplayManager.DisplayListener {
    final MainActivity a;
    final StationCatalog catalog;
    private final DisplayManager displays;
    private final PowerManager power;
    boolean dock,awake,hot,saving;
    private long idleSince;
    private FrameLayout screen;
    private int swallow=-1;
    private boolean swallowTouch;
    private final Runnable tick=this::checkIdle;
    private final Runnable redraw=this::display;
    LivingRoom(MainActivity host){
        a=host;power=a.getSystemService(PowerManager.class);displays=a.getSystemService(DisplayManager.class);
        catalog=new StationCatalog(a);
    }
    boolean economy(){return hot||saving||a.controls.get("",RENDER)==0;}
    void resume(){
        if(awake)return;
        awake=true;catalog.resume();
        if(displays!=null)displays.registerDisplayListener(this,new Handler(Looper.getMainLooper()));
        display();interact();checkIdle();
    }
    void pause(){
        if(!awake)return;
        catalog.pause();awake=false;swallow=-1;swallowTouch=false;
        if(displays!=null)displays.unregisterDisplayListener(this);
        a.window.removeCallbacks(tick);a.window.removeCallbacks(redraw);hide();
    }
    private void changed(){a.window.removeCallbacks(redraw);a.window.postDelayed(redraw,220);}
    public void onDisplayChanged(int id){changed();}
    public void onDisplayAdded(int id){changed();}
    public void onDisplayRemoved(int id){changed();}
    private void display(){
        if(!awake)return;
        Display window=a.window.getDisplay();
        boolean external=window!=null&&window.getDisplayId()!=Display.DEFAULT_DISPLAY||
                displays!=null&&displays.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION).length>0;
        if(dock!=external){dock=external;if(a.option(DOCK)==1)a.render();}
    }
    void interact(){idleSince=SystemClock.uptimeMillis();}
    boolean key(KeyEvent event){
        interact();
        int code=event.getKeyCode();
        if(code==KeyEvent.KEYCODE_VOLUME_UP||code==KeyEvent.KEYCODE_VOLUME_DOWN||code==KeyEvent.KEYCODE_VOLUME_MUTE)return false;
        if(screen!=null){hide();swallow=code;}
        if(swallow!=code)return false;
        if(event.getAction()==KeyEvent.ACTION_UP)swallow=-1;
        return true;
    }
    boolean touch(MotionEvent event){
        interact();
        if(screen!=null){hide();swallowTouch=true;}
        boolean handled=swallowTouch;
        if(event.getActionMasked()==MotionEvent.ACTION_UP||event.getActionMasked()==MotionEvent.ACTION_CANCEL)swallowTouch=false;
        return handled;
    }
    boolean motion(MotionEvent ev){
        if(ev.isFromSource(InputDevice.SOURCE_JOYSTICK)&&Math.abs(ev.getX())<.2f&&Math.abs(ev.getY())<.2f&&
            Math.abs(ev.getAxisValue(MotionEvent.AXIS_HAT_X))<.5f&&Math.abs(ev.getAxisValue(MotionEvent.AXIS_HAT_Y))<.5f)return screen!=null;
        interact();if(screen==null)return false;hide();return true;
    }
    private void hide(){
        if(screen!=null){a.window.removeView(screen);screen=null;a.ambience.awake(awake);}
    }
    private void checkIdle(){
        if(!awake)return;
        boolean wasHot=hot;
        saving=power!=null&&power.isPowerSaveMode();
        hot=power!=null&&Build.VERSION.SDK_INT>=29&&power.getCurrentThermalStatus()>=PowerManager.THERMAL_STATUS_SEVERE;
        if(hot&&!wasHot)a.tip("Android detectou aquecimento. Efeitos reduzidos.");
        long delay=new int[]{0,1,5,15}[a.option(SAVER)]*60000L;
        if(!a.atHome()||a.intro!=null||!a.hasWindowFocus()||delay==0){hide();interact();}
        else if(screen==null&&SystemClock.uptimeMillis()-idleSince>=delay){
            a.input.release();a.ambience.awake(false);
            screen=new FrameLayout(a);screen.setBackgroundColor(0xc5060e1d);
            TextClock clock=new TextClock(a);clock.setFormat12Hour("HH:mm");clock.setFormat24Hour("HH:mm");
            clock.setTextSize(58);clock.setTypeface(a.regular);clock.setTextColor(Color.WHITE);
            screen.addView(clock,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
            TextView hint=new TextView(a);hint.setText("STATION    /    Pressione um botão para voltar");
            hint.setTextColor(0xffc8d9ed);hint.setPadding(0,0,0,a.dp(32));
            screen.addView(hint,new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL));
            a.window.addView(screen,new FrameLayout.LayoutParams(-1,-1));
        }
        if(screen!=null)screen.getChildAt(0).setTranslationX(a.dp((int)((SystemClock.uptimeMillis()/60000)%5-2)*9));
        a.window.postDelayed(tick,4000);
    }
    void preset(Hub hub,int tint,int wall,int sound){
        a.controls.put("",THEME,tint);a.controls.put("",WALL,wall);a.controls.put("",AUDIOSET,sound);
        a.restyle();hub.show(4);a.tone(a.tabSound);
    }
    void system(Hub h){
        ActivityManager.MemoryInfo mem=new ActivityManager.MemoryInfo();
        a.getSystemService(ActivityManager.class).getMemoryInfo(mem);
        long available=a.getFilesDir().getUsableSpace();
        h.highlight(new String[]{"Android","RAM total","Armazenamento livre"},new String[]{
            Build.VERSION.RELEASE,h.gb(mem.totalMem),h.gb(available)});
        h.note(Build.MODEL+"    ·    "+Build.SUPPORTED_ABIS[0]+"    ·    "+a.window.getWidth()+" × "+a.window.getHeight());
        h.note((dock?"Tela externa detectada":"Tela principal")+"   ·   "+(hot?"Alerta térmico":saving?"Economia do Android ativa":"Energia normal"));
        h.setting(RENDER,R.drawable.ic_tune);h.setting(SAVER,R.drawable.ic_power);
        h.row("Medir a interface","Quadros do menu durante 5 segundos",R.drawable.ic_stats,()->measure(h));
        h.row("Teste de processamento","Memória e escrita no cache local",R.drawable.ic_tune,()->bench(h));
        h.note(a.prefs.getString("bench.result","Ainda não há medição neste perfil."));
        h.row("Recomendar efeitos","Usar a memória e o estado térmico atuais",R.drawable.ic_display,()->{
            int recommended=hot||saving||mem.lowMemory||mem.totalMem<3L*1024*1024*1024?0:mem.totalMem<7L*1024*1024*1024?1:2;
            h.start("Efeitos recomendados",()->h.show(8));
            h.note(RENDER.display(recommended)+"   ·   Apenas o visual do launcher será alterado.");
            h.row("Aplicar",RENDER.display(recommended),R.drawable.ic_check,()->{a.controls.put("",RENDER,recommended);a.restyle();h.show(8);});
        });
        h.row("Liberar imagens em memória","Preserva capas salvas, jogos e partidas",R.drawable.ic_library,()->{
            a.scenery.evictAll();a.art.covers.evictAll();a.tip("Cache de imagens liberado.");
        });
        h.row("Aplicativo de início","Escolha ou restaure a tela inicial pelo Android",R.drawable.ic_home,()->{
            try{a.startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));}catch(ActivityNotFoundException|SecurityException ex){a.tip("Acesse Apps padrão nas configurações do Android.");}
        });
        h.note("Emuladores integrados exigem ARM64 ou x86_64. A taxa de quadros dos jogos externos não é acessada.");
    }
    private void measure(Hub h){
        h.start("Fluidez do menu",()->h.show(8));int rev=h.revision;
        TextView info=h.note("Medindo o ritmo de desenho desta tela…");
        h.note("Fique nesta tela por 5 segundos. O resultado não estima o FPS de um jogo.");
        h.postOnAnimation(new Runnable(){
            long first,last,max;int count,slow;
            public void run(){
                if(!awake||a.hub!=h||h.revision!=rev)return;
                long now=System.nanoTime();
                if(first==0)first=now;
                else{long delta=now-last;max=Math.max(max,delta);if(delta>33000000)slow++;count++;}
                last=now;
                if(now-first<5000000000L){info.setTranslationX(a.dp(3)*(float)Math.sin((now-first)*1e-8));h.postOnAnimation(this);}
                else{info.setTranslationX(0);info.setText(String.format(Locale.getDefault(),"%.1f FPS de animação   ·   %d intervalos acima de 33 ms   ·   maior intervalo %.1f ms",count*1e9/(now-first),slow,max/1e6));}
            }
        });
    }
    private boolean running;
    private void bench(Hub h){
        if(running||hot||saving){a.tip("Teste indisponível durante economia, aquecimento ou outro teste.");return;}
        running=true;h.start("Teste local",()->h.show(8));int rev=h.revision;
        TextView info=h.note("Medindo 4 MiB em arquivo temporário…");
        a.worker.execute(()->{
            File tmp=null;String result;
            try{
                tmp=File.createTempFile("station-bench-", ".tmp",a.getCacheDir());
                byte[] data=new byte[262144];long start=System.nanoTime();
                new Random(74).nextBytes(data);long cpu=System.nanoTime()-start;
                long write=System.nanoTime();
                try(FileOutputStream stream=new FileOutputStream(tmp)){
                    for(int i=0;i<16;i++){
                        if(Thread.currentThread().isInterrupted()||Build.VERSION.SDK_INT>=29&&power!=null&&power.getCurrentThermalStatus()>=PowerManager.THERMAL_STATUS_SEVERE)throw new IOException();
                        stream.write(data);
                    }
                    stream.getFD().sync();
                }
                result=String.format(Locale.getDefault(),"CPU e memória • gerar 256 KiB em %.1f ms   ·   escrita de 4 MiB em %.1f ms",cpu/1e6,(System.nanoTime()-write)/1e6);
            }catch(IOException|RuntimeException ex){result="Teste interrompido. Confira espaço e temperatura.";}
            finally{if(tmp!=null)tmp.delete();}
            String label=result;
            a.runOnUiThread(()->{running=false;if(!a.isDestroyed()&&a.hub==h&&h.revision==rev){
                info.setText(label);a.prefs.edit().putString("bench.result",label).apply();
            }});
        });
    }
}
