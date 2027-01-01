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
public final class Ps2Player extends Activity implements SurfaceHolder.Callback {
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
        if(ready&&(p==0||PairBuild.PS2)){
            for(int i=0;i<16;i++)InputManager.setButtonState(Ps2Ports.button(p,i),false);
            for(int i=0;i<4;i++)InputManager.setAxisState(Ps2Ports.axis(p,i),0);
            if(p==0&&started)flush(0);
        }
    }
    private FrameLayout frame;
    private StationPad pad;
    private AthenaSurface compatibility;
    private void failure(){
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
    private boolean active,attached,started,ready;
    private static final java.util.concurrent.ExecutorService loader=java.util.concurrent.Executors.newSingleThreadExecutor();
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        duo=PairBuild.PS2&&!getIntent().getBooleanExtra("solo",true);
        pair=new PadPair(this,getIntent(),this::controllersChanged);controllersChanged();pair.start();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        frame=new FrameLayout(this);
        frame.setBackgroundColor(0xff050b17);
        TextView status=new TextView(this);status.setText("Iniciando PS2…");
        status.setTextSize(20);status.setGravity(Gravity.CENTER);frame.addView(status,-1,-1);setContentView(frame);
        String game=getIntent().getStringExtra("game");
        if(game==null){finish();return;}
        loader.execute(()->{
            try{
                if(DiscCatalog.RACING.id.equals(getIntent().getStringExtra("discKey"))){
                    runAthena(game);return;
                }
                File home=new File(getFilesDir(),"ps2");
                if(!home.isDirectory()&&!home.mkdirs())throw new IOException();
                if(!NativeInterop.isVirtualMachineCreated()){
                    NativeInterop.setFilesDirPath(home.getAbsolutePath());
                    NativeInterop.setCacheDirPath(getCacheDir().getAbsolutePath());
                    NativeInterop.setAssetManager(getApplicationContext().getAssets());
                    NativeInterop.setContentResolver(getApplicationContext().getContentResolver());
                    NativeInterop.createVirtualMachine();
                }
                boolean vulkan=getIntent().getBooleanExtra("vk",false)&&getPackageManager().hasSystemFeature(
                    android.content.pm.PackageManager.FEATURE_VULKAN_HARDWARE_VERSION,0x00400000);
                com.virtualapplications.play.SettingsManager.setPreferenceInteger("video.gshandler",vulkan?1:0);
                if(game.startsWith("content://"))NativeInterop.bootDiskImage(game);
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
                runOnUiThread(()->{
                    if(isFinishing()||isDestroyed())return;
                    frame.removeAllViews();
                    SurfaceView screen=new SurfaceView(this);screen.getHolder().addCallback(this);
                    frame.addView(screen,new FrameLayout.LayoutParams(1,1,Gravity.CENTER));
                    frame.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
                        int w=Math.min(r-l,(b-t)*4/3);
                        if(w>0&&screen.getLayoutParams().width!=w)
                            screen.setLayoutParams(new FrameLayout.LayoutParams(w,w*3/4,Gravity.CENTER));
                    });
                    pad=createPad();frame.addView(pad,-1,-1);ready=true;frame.requestLayout();
                });
            }catch(Exception|LinkageError e){runOnUiThread(this::failure);}
        });
    }
    @Override public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);
        if(focus)getWindow().getDecorView().setSystemUiVisibility(5894);
        else reset();
    }
    @Override protected void onDestroy(){pair.stop();super.onDestroy();}
    @Override protected void onResume(){super.onResume();active=true;if(compatibility!=null)compatibility.onResume();sync();}
    @Override protected void onPause(){active=false;reset();sync();if(compatibility!=null){if(isFinishing())compatibility.dispose();compatibility.onPause();}super.onPause();}
    @Override public void surfaceCreated(SurfaceHolder h){}
    @Override public void surfaceChanged(SurfaceHolder h,int fmt,int w,int height){
        if(w<2||height<2||isFinishing()||!ready)return;
        NativeInterop.setupGsHandler(h.getSurface());attached=true;sync();
    }
    @Override public void surfaceDestroyed(SurfaceHolder h){attached=false;sync();}
    private void sync(){
        boolean play=attached&&active&&ready;
        if(started==play)return;
        if(play)NativeInterop.resumeVirtualMachine();else NativeInterop.pauseVirtualMachine();
        started=play;
    }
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
        int[] axes=rx?new int[]{0,1,12,13}:new int[]{0,1,11,14};
        for(int i=0;i<4;i++){
            InputManager.setAxisState(Ps2Ports.axis(port,i),Ps2Ports.value(e.getAxisValue(axes[i])));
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
