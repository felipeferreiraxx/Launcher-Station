package app.launcherstation.mobile;

import android.app.Activity;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.io.*;
import com.virtualapplications.play.NativeInterop;
import com.virtualapplications.play.InputManager;
import static android.view.KeyEvent.*;

/** A separate private process keeps PS2 state away from the launcher and the PSP renderer. */
public final class Ps2Player extends Activity implements TextureView.SurfaceTextureListener {
    private PadPair pair;
    private boolean duo;
    private int keyboard,touch;
    private final int[] devices={-1,-1};
    private void controllersChanged(){
        for(int p=0;p<2;p++)if(devices[p]!=pair.seats.id[p]){
            clearPort(p);
            devices[p]=pair.seats.id[p];
            if(duo&&started)Toast.makeText(this,"J"+(p+1)+(devices[p]<0?" desconectado":" conectado"),Toast.LENGTH_SHORT).show();
        }
    }
    private final int[] down={0,0},directions={0,0},applied={0,0};
    private void flush(int p){
        int now=pair.mask(p,down[p]|directions[p]);
        if(p==0)now|=keyboard|touch;
        if(started)for(int i=0;i<16;i++)if(((applied[p]^now)&(1<<i))!=0)InputManager.setButtonState(Ps2Ports.button(p,i),(now&(1<<i))!=0);
        applied[p]=now;
    }
    private void clearPort(int p){
        down[p]=directions[p]=applied[p]=0;
        java.util.Arrays.fill(lastAxis[p],0);
        if(ready&&(p==0||PairBuild.PS2)){
            for(int i=0;i<16;i++)InputManager.setButtonState(Ps2Ports.button(p,i),false);
            for(int i=0;i<4;i++)InputManager.setAxisState(Ps2Ports.axis(p,i),0);
            if(p==0&&started)flush(0);
        }
    }
    private FrameLayout frame;
    private StationPad pad;
    private AthenaSurface compatibility;
    private volatile NetworkDisc network;
    private TextView networkInfo;
    private boolean networkFailed;
    private final Runnable networkMeter=new Runnable(){
        @Override public void run(){
            if(dead||isFinishing())return;
            NetworkDisc n=network;
            if(n!=null&&networkInfo!=null)networkInfo.setText(n.stats());
            frame.postDelayed(this,450);
        }
    };
    void networkError(){
        if(networkFailed||dead||isFinishing()||isDestroyed())return;
        networkFailed=true;
        new android.app.AlertDialog.Builder(this).setTitle("Não foi possível ler o jogo por partes")
            .setMessage("Confira sua internet e a disponibilidade da edição no catálogo. A Station interrompeu a leitura sem iniciar um download completo.")
            .setPositiveButton("Voltar à Station",(d,i)->exitStalled()).setOnCancelListener(d->exitStalled()).show();
    }
    private void failure(){
        if(network!=null||"station:parts".equals(getIntent().getStringExtra("game"))){networkError();return;}
        if(isFinishing()||isDestroyed())return;
        new android.app.AlertDialog.Builder(this).setTitle("Station • Jogo indisponível")
            .setMessage("Não foi possível iniciar este disco. Verifique se a imagem está completa e se corresponde à versão do catálogo.")
            .setPositiveButton("Voltar à Station",(d,i)->finish()).setOnCancelListener(d->finish()).show();
    }
    private void runAthena(String location)throws IOException{
        final AthenaDisc disc;
        try(InputStream in=location.startsWith("content://")?getContentResolver().openInputStream(android.net.Uri.parse(location)):new FileInputStream(location)){
            if(in==null)throw new IOException();disc=new AthenaDisc(in);
        }
        runOnUiThread(()->{
            if(isFinishing()||isDestroyed())return;
            TextView loading=new TextView(this);loading.setGravity(Gravity.CENTER);loading.setTextColor(0xfff6faff);
            loading.setTextSize(19);loading.setBackgroundColor(0xff071224);loading.setText("Station    •    Carregando pista…");
            compatibility=new AthenaSurface(this,disc,this::failure,()->frame.removeView(loading));
            frame.removeAllViews();
            frame.addView(compatibility,new FrameLayout.LayoutParams(-1,-1));
            pad=createPad();frame.addView(pad,-1,-1);frame.addView(loading,-1,-1);
            if(!active)compatibility.onPause();
        });
    }
    private boolean active,started,ready;
    private volatile boolean dead;
    private boolean vk;
    private static native int probeVulkan();
    private static boolean usableVulkan(){
        try{
            System.loadLibrary("stationgpu");
            int result=probeVulkan();
            android.util.Log.i("StationPS2","Vulkan probe="+result);
            return result==0;
        }catch(LinkageError|RuntimeException missing){return false;}
    }
    private Ps2Mode mode;
    private TextView meter;
    private Surface output;
    private int outWidth,outHeight;
    private int priorFrames;
    private long priorVideo,windowMs,windowFrames,windowSwaps,windowOmitted;
    private int windows;
    private long sampleAt,aliveAt;
    private boolean stalled,recorded;
    // Only the VM executor owns these three fields. Activities can overlap briefly on relaunch.
    private static Ps2Player owner;
    private Surface bound;
    private boolean running;
    private final int[][] lastAxis={new int[4],new int[4]};
    private static final int[] RX={0,1,12,13},Z={0,1,11,14};
    private static final java.util.concurrent.ExecutorService loader=java.util.concurrent.Executors.newSingleThreadExecutor();
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);sequence++;
        // Android only delivers this result on normal finish, never on a native process crash.
        setResult(RESULT_OK);
        duo=PairBuild.PS2&&!getIntent().getBooleanExtra("solo",true);
        pair=new PadPair(this,getIntent(),this::controllersChanged);controllersChanged();pair.start();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        frame=new FrameLayout(this);
        frame.setBackgroundColor(0xff050b17);
        TextView status=new TextView(this);status.setText("Iniciando PS2…");
        status.setTextSize(20);status.setGravity(Gravity.CENTER);frame.addView(status,-1,-1);setContentView(frame);
        mode=PairBuild.PS2?Ps2Mode.resolve(getIntent().getIntExtra("speed",0)):Ps2Mode.ORIGINAL;
        vk=mode.allowsVulkan()&&getIntent().getBooleanExtra("vk",false)&&getPackageManager().hasSystemFeature(
            android.content.pm.PackageManager.FEATURE_VULKAN_HARDWARE_VERSION,0x00400000);
        String game=getIntent().getStringExtra("game");
        if(game==null){finish();return;}
        if("station:parts".equals(game)){
            status.setText("Conectando ao jogo…");
            networkInfo=status;frame.post(networkMeter);
        }
        loader.execute(()->{
            try{
                if(DiscCatalog.RACING.id.equals(getIntent().getStringExtra("discKey"))){
                    runAthena(game);return;
                }
                if(dead)return;
                if(owner!=null)owner.closeEngine();
                owner=this;
                File home=new File(getFilesDir(),"ps2");
                if(!home.isDirectory()&&!home.mkdirs())throw new IOException();
                if(!NativeInterop.isVirtualMachineCreated()){
                    NativeInterop.setFilesDirPath(home.getAbsolutePath());
                    NativeInterop.setCacheDirPath(getCacheDir().getAbsolutePath());
                    NativeInterop.setAssetManager(getApplicationContext().getAssets());
                    NativeInterop.setContentResolver(getApplicationContext().getContentResolver());
                    NativeInterop.createVirtualMachine();
                }
                if(vk&&!usableVulkan()){
                    vk=false;
                    android.util.Log.i("StationPS2","Vulkan unavailable, switching to OpenGL before boot");
                    runOnUiThread(()->{
                        if(dead||isFinishing())return;
                        setResult(RESULT_OK,new android.content.Intent().putExtra("glFallback",true));
                        Toast.makeText(this,"Vulkan indisponível. Iniciando com OpenGL.",Toast.LENGTH_SHORT).show();
                    });
                }
                configure(mode,vk);
                if("station:parts".equals(game)){
                    NetworkDisc session=new NetworkDisc(this);network=session;
                    if(dead||isFinishing()){session.close();return;}
                    String uri=session.prepare();
                    if(dead||isFinishing()){session.close();return;}
                    NativeInterop.bootDiskImage(uri);
                }else if(game.startsWith("content://"))NativeInterop.bootDiskImage(game);
                else{
                    File f=new File(game);
                    if(!f.getCanonicalPath().startsWith(getNoBackupFilesDir().getCanonicalPath()+"/psp-")||
                        !f.getName().endsWith(".ps2.iso"))throw new IOException();
                    DiscCatalog disc=DiscCatalog.byId(getIntent().getStringExtra("discKey"));
                    if(disc!=null){
                        if(disc.psp)throw new IOException();
                        if(disc==DiscCatalog.INFINITE){
                            if(!DiscTransfer.infinite(f))throw new IOException();
                        }else disc.verify(f);
                    }else if(getIntent().getStringExtra("discKey")!=null&&getIntent().getStringExtra("discKey").startsWith("@file.ps2.iso.")){
                        try(FileInputStream in=new FileInputStream(f)){
                            String boot=Ps2Disc.boot(in.getChannel());
                            Tenkaichi expected=Tenkaichi.fromId(getIntent().getStringExtra("discKey"));
                            if(expected!=null&&(expected!=Tenkaichi.identify(boot)||expected.size!=f.length()))throw new IOException();
                        }
                    }else try(FileInputStream in=new FileInputStream(f)){
                        MarsGame.copy(in,new OutputStream(){
                            public void write(int b){}
                            public void write(byte[] data,int offset,int n){}
                        },n->{});
                    }
                    NativeInterop.bootDiskImage(game);
                }
                if(PairBuild.PS2&&NativeInterop.eePercent()!=mode.percent)throw new IOException("Perfil incompatível");
                runOnUiThread(this::showScreen);
            }catch(Exception|LinkageError e){runOnUiThread(this::failure);}
        });
    }
    static void configure(Ps2Mode mode,boolean vk){
        com.virtualapplications.play.SettingsManager.setPreferenceInteger("video.gshandler",vk?1:0);
        if(!PairBuild.PS2)return;
        com.virtualapplications.play.SettingsManager.setPreferenceInteger("station.ee",mode.eeSetting());
        com.virtualapplications.play.SettingsManager.setPreferenceBoolean("station.fast",mode.fast(vk));
        com.virtualapplications.play.SettingsManager.setPreferenceBoolean("station.glsafe",mode.compatibleGl(vk));
        com.virtualapplications.play.SettingsManager.setPreferenceInteger("renderer.opengl.resfactor",1);
        com.virtualapplications.play.SettingsManager.setPreferenceBoolean("renderer.ramreads.enabled",mode.readback(vk));
        com.virtualapplications.play.SettingsManager.setPreferenceBoolean("ps2.limitframerate",true);
    }
    private boolean direct(){
        return PairBuild.PS2&&mode.compatibleGl(vk);
    }
    private String renderer(){return vk?"Vulkan":mode.fast(vk)?"GL ½×":direct()?"OpenGL compatível":"OpenGL";}
    private View directScreen(){
        // The system compositor can present this surface without re-drawing a TextureView
        // into the launcher's UI. Android owns the holder and its surface.
        SurfaceView view=new SurfaceView(this);
        if(android.os.Build.VERSION.SDK_INT>=34)
            view.setSurfaceLifecycle(SurfaceView.SURFACE_LIFECYCLE_FOLLOWS_ATTACHMENT);
        SurfaceHolder holder=view.getHolder();
        boolean phone=Ps2Mode.g34(android.os.Build.MODEL);
        int width=mode.surfaceWidth(frame.getWidth(),frame.getHeight(),phone);
        if(width<=0)width=phone?480:640;
        holder.setFixedSize(width,width*3/4);
        holder.addCallback(new SurfaceHolder.Callback(){
            @Override public void surfaceCreated(SurfaceHolder h){}
            @Override public void surfaceChanged(SurfaceHolder h,int format,int w,int height){
                if(dead||isFinishing()||w<=0||height<=0||!h.getSurface().isValid())return;
                if(output==h.getSurface()&&outWidth==w&&outHeight==height)return;
                outWidth=w;outHeight=height;output=h.getSurface();sync();
            }
            @Override public void surfaceDestroyed(SurfaceHolder h){
                if(output!=h.getSurface())return;
                output=null;sync();
                // Complete the VM pause before the holder is taken away. Keep all native
                // operations on the same executor, including a possible subsequent rebind.
                java.util.concurrent.CountDownLatch released=new java.util.concurrent.CountDownLatch(1);
                loader.execute(()->{bound=null;released.countDown();});
                try{
                    if(!released.await(1200,java.util.concurrent.TimeUnit.MILLISECONDS))
                        android.util.Log.w("StationPS2","Surface pause timed out");
                }catch(InterruptedException ex){Thread.currentThread().interrupt();}
            }
        });
        return view;
    }
    private void showScreen(){
        if(dead||isFinishing()||isDestroyed())return;
        frame.removeAllViews();
        final View screen;
        if(direct())screen=directScreen();
        else{
            TextureView texture=new TextureView(this);
            texture.setSurfaceTextureListener(this);screen=texture;
        }
        frame.addView(screen,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        Runnable fit=()->{
            int w=Ps2Mode.ORIGINAL.width(frame.getWidth(),frame.getHeight());
            if(w>0&&screen.getLayoutParams().width!=w)
                screen.setLayoutParams(new FrameLayout.LayoutParams(w,w*3/4,Gravity.CENTER));
        };
        frame.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->fit.run());
        fit.run();
        pad=createPad();frame.addView(pad,-1,-1);
        if(getIntent().getBooleanExtra("meter",false)){
            meter=new TextView(this);
            meter.setTextSize(11);meter.setTextColor(0xffd3fcff);
            meter.setPadding(14,4,14,4);meter.setBackgroundColor(0xa0001020);
            meter.setText(mode.label+" · "+renderer());
            frame.addView(meter,new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL));
        }
        if(network!=null){
            networkInfo=new TextView(this);
            networkInfo.setTextSize(11);networkInfo.setTextColor(0xffb2edff);
            networkInfo.setPadding(12,5,12,5);networkInfo.setBackgroundColor(0x99080e1c);
            networkInfo.setText(network.stats());
            frame.addView(networkInfo,new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL));
        }
        ready=true;sync();
    }
    @Override public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);
        if(focus)getWindow().getDecorView().setSystemUiVisibility(5894);
        else reset();
    }
    @Override protected void onDestroy(){
        dead=true;pair.stop();frame.removeCallbacks(sample);frame.removeCallbacks(networkMeter);
        NetworkDisc n=network;if(n!=null)n.close();
        loader.execute(()->{closeEngine();closed=true;});
        super.onDestroy();
    }
    private void closeEngine(){
        if(owner!=this)return;
        owner=null;
        android.util.Log.i("StationPS2","Closing session");
        if(!NativeInterop.isVirtualMachineCreated())return;
        if(running)NativeInterop.pauseVirtualMachine();
        running=false;bound=null;
        if(PairBuild.PS2){
            android.util.Log.i("StationPS2","VM paused, releasing resources");
            NativeInterop.endSession();
        }
        android.util.Log.i("StationPS2","Session closed");
    }
    @Override protected void onResume(){super.onResume();active=true;if(compatibility!=null)compatibility.onResume();sync();}
    @Override protected void onPause(){active=false;reset();sync();if(compatibility!=null){if(isFinishing())compatibility.dispose();compatibility.onPause();}super.onPause();}
    @Override public void onSurfaceTextureAvailable(SurfaceTexture t,int w,int h){bind(t,w,h);}
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture t,int w,int h){bind(t,w,h);}
    private void bind(SurfaceTexture texture,int w,int h){
        int width=mode.width(w,h);
        if(width==0||dead)return;
        outWidth=width;outHeight=width*3/4;
        texture.setDefaultBufferSize(outWidth,outHeight);
        if(output!=null&&output.isValid())return;
        output=new Surface(texture);sync();
    }
    @Override public void onSurfaceTextureUpdated(SurfaceTexture texture){}
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture texture){
        Surface old=output;output=null;
        // Returning false transfers ownership. Pause the renderer BEFORE releasing its native window.
        sync();
        loader.execute(()->{
            if(old!=null)old.release();
            texture.release();
        });
        return false;
    }
    private int ticket;
    private void sync(){
        if(!ready||dead)return;
        Surface requested=active?output:null;
        int request=++ticket;
        started=false;
        frame.removeCallbacks(sample);
        if(requested!=null){
            aliveAt=android.os.SystemClock.elapsedRealtime();
            sampleAt=0;windowMs=windowFrames=windowSwaps=windowOmitted=0;windows=0;stalled=recorded=false;frame.postDelayed(sample,1000);
        }
        loader.execute(()->{
            if(owner!=this||(dead&&requested!=null))return;
            try{
                if(running&&bound!=requested){NativeInterop.pauseVirtualMachine();running=false;}
                if(requested==null)return;
                if(!requested.isValid())return;
                if(bound!=requested){
                    NativeInterop.setupGsHandler(requested);
                    if(PairBuild.PS2&&!vk&&NativeInterop.internalScale()!=(mode.fast(vk)?50:100))
                        throw new IllegalStateException("Escala gráfica divergente");
                    bound=requested;
                }
                if(!running){NativeInterop.resumeVirtualMachine();running=true;}
                runOnUiThread(()->{
                    if(request!=ticket||dead||isFinishing())return;
                    started=true;
                    android.util.Log.i("StationPS2","Started EE="+mode.percent+" output="+outWidth+"x"+outHeight+" vk="+vk+" direct="+direct()+" safeGL="+(PairBuild.PS2&&com.virtualapplications.play.SettingsManager.getPreferenceBoolean("station.glsafe"))+" scale="+(PairBuild.PS2&&!vk?NativeInterop.internalScale():100));
                });
            }catch(RuntimeException|LinkageError ex){
                runOnUiThread(()->{if(!dead&&request==ticket)failure();});
            }
        });
    }
    private final Runnable sample=new Runnable(){
        @Override public void run(){
            if(!active||dead||isFinishing()||output==null)return;
            long now=android.os.SystemClock.elapsedRealtime();
            if(started){
                int frames=com.virtualapplications.play.StatsManager.getFrames();
                boolean measure=PairBuild.PS2&&!vk;
                long video=measure?NativeInterop.renderCounters():0;
                if(sampleAt!=0){
                    long ticks=Ps2Mode.delta(frames,priorFrames,0xffffffffL);
                    if(ticks>0&&ticks<=10000){
                        if(!recorded)android.util.Log.i("StationPS2","Clock active EE="+mode.percent);
                        recorded=true;aliveAt=now;
                    }
                    windowMs+=now-sampleAt;
                    windowFrames+=ticks;
                    windowSwaps+=Ps2Mode.delta(video>>>32,priorVideo>>>32,0x7fffffffL);
                    windowOmitted+=Ps2Mode.delta(video,priorVideo,0xffffffffL);
                    if(windowMs>=2800){
                        String clock=Ps2Mode.rate(windowFrames,windowMs);
                        String fps=measure?Ps2Mode.rate(windowSwaps,windowMs):"–";
                        if(meter!=null)meter.setText(mode.label+" · "+renderer()+" · "+clock+" Hz"+(measure?" · "+fps+" FPS GL":""));
                        if(windows++<400)android.util.Log.i("StationPS2","Sample ms="+windowMs+" ticks="+windowFrames+
                                " swaps="+(measure?windowSwaps:-1)+" omitted="+windowOmitted+" ee="+mode.percent);
                        windowMs=windowFrames=windowSwaps=windowOmitted=0;
                    }
                }
                sampleAt=now;priorFrames=frames;priorVideo=video;
            }
            if(network!=null&&network.waiting())aliveAt=now;
            if(now-aliveAt>=15000&&!stalled&&!networkFailed&&hasWindowFocus()){
                stalled=true;
                new android.app.AlertDialog.Builder(Ps2Player.this)
                  .setTitle("O PS2 parou de responder")
                  .setMessage("Nenhum quadro novo em 15 segundos. Você pode aguardar ou sair e trocar o modo de vídeo. Ao sair, o progresso não salvo será perdido.")
                  .setNegativeButton("Aguardar",(d,i)->{aliveAt=android.os.SystemClock.elapsedRealtime();stalled=false;})
                  .setPositiveButton("Sair do jogo",(d,i)->exitStalled()).setCancelable(false).show();
            }
            frame.postDelayed(this,1000);
        }
    };
    private void exitStalled(){
        finish();
        // Limit a user-requested forced exit to the separate PS2 process if even Pause is stuck.
        if(android.os.Build.VERSION.SDK_INT>=28&&android.app.Application.getProcessName().equals(getPackageName()+":ps2")){
            int session=sequence;
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(()->{
                if(sequence==session&&!closed)android.os.Process.killProcess(android.os.Process.myPid());
            },2500);
        }
    }
    private static int sequence;
    private volatile boolean closed;
    private void reset(){
        keyboard=touch=0;
        if(pad!=null)pad.clear();
        if(compatibility!=null){compatibility.resetInput();return;}
        clearPort(0);clearPort(1);
    }
    static int code(int k){
        switch(k){
            case KEYCODE_DPAD_UP:case KEYCODE_W:return 4;
            case KEYCODE_DPAD_DOWN:case KEYCODE_S:return 5;
            case KEYCODE_DPAD_LEFT:case KEYCODE_A:return 6;
            case KEYCODE_DPAD_RIGHT:case KEYCODE_D:return 7;
            case KEYCODE_BUTTON_SELECT:case KEYCODE_TAB:return 8;
            case KEYCODE_BUTTON_START:case KEYCODE_SPACE:return 9;
            case KEYCODE_BUTTON_X:case KEYCODE_J:return 10;
            case KEYCODE_BUTTON_Y:case KEYCODE_I:return 11;
            case KEYCODE_BUTTON_B:case KEYCODE_L:return 12;
            case KEYCODE_BUTTON_A:case KEYCODE_K:case KEYCODE_DPAD_CENTER:case KEYCODE_ENTER:return 13;
            case KEYCODE_BUTTON_L1:return 14;
            case KEYCODE_BUTTON_L2:return 15;
            case KEYCODE_BUTTON_THUMBL:return 16;
            case KEYCODE_BUTTON_R1:return 17;
            case KEYCODE_BUTTON_R2:return 18;
            case KEYCODE_BUTTON_THUMBR:return 19;
            default:return -1;
        }
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        if(e.getKeyCode()==KEYCODE_ESCAPE||e.getKeyCode()==KEYCODE_BUTTON_MODE){
            if(e.getAction()==ACTION_UP)finish();return true;
        }
        if(compatibility!=null&&compatibility.key(e.getKeyCode(),e.getAction()==ACTION_DOWN))return true;
        int port=Ps2Ports.port(pair.seats,e.getDeviceId(),duo);
        if(compatibility==null&&started&&port>=0){

            int key=PadPair.button(e.getKeyCode());
            if(key<0)key=code(e.getKeyCode())-4;
            if(key>=0){
                if(e.getAction()==ACTION_DOWN)down[port]|=1<<key;else down[port]&=~(1<<key);
                flush(port);return true;
            }
        }
        if(compatibility==null&&port<0&&(pair.seats.index(e.getDeviceId())>=0||PadRules.direct(e.getSource())||
                e.getDevice()!=null&&PadRules.direct(e.getDevice().getSources())))return true;
        int id=code(e.getKeyCode());
        if(started&&id>=0){
            if(e.getAction()==ACTION_DOWN)keyboard|=1<<(id-4);else keyboard&=~(1<<(id-4));
            flush(0);
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    @Override public boolean dispatchGenericMotionEvent(MotionEvent e){
        if(compatibility!=null&&e.isFromSource(InputDevice.SOURCE_JOYSTICK)){compatibility.stick(e);return true;}
        if(!started||!e.isFromSource(InputDevice.SOURCE_JOYSTICK))return super.dispatchGenericMotionEvent(e);
        int port=Ps2Ports.port(pair.seats,e.getDeviceId(),duo);
        if(port<0)return true;
        InputDevice device=e.getDevice();
        boolean rx=device!=null&&device.getMotionRange(MotionEvent.AXIS_Z)==null&&device.getMotionRange(MotionEvent.AXIS_RX)!=null;
        int[] axes=rx?RX:Z;
        for(int i=0;i<4;i++){
            float value=Ps2Ports.value(e.getAxisValue(axes[i]));
            int step=Math.round(value*127);
            if(step!=lastAxis[port][i]){
                lastAxis[port][i]=step;
                InputManager.setAxisState(Ps2Ports.axis(port,i),value);
            }
        }
        directions[port]=PadPair.hat(e);flush(port);return true;
    }
    private StationPad createPad(){
        StationPad.Mode mode=compatibility!=null?StationPad.Mode.RACE:StationPad.Mode.PS2;
        return new StationPad(this,mode,(before,after)->{
            if(compatibility!=null){compatibility.virtual(after);return;}
            if(!started)return;
            touch=after;flush(0);
        },this::finish);
    }
}
