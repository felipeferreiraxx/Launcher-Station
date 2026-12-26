package app.launcherstation.mobile;

import android.app.Activity;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import android.annotation.SuppressLint;
import java.io.*;
import com.virtualapplications.play.NativeInterop;
import com.virtualapplications.play.InputManager;
import static android.view.KeyEvent.*;

/** A separate private process keeps PS2 state away from the launcher and the PSP renderer. */
public final class Ps2Player extends Activity implements SurfaceHolder.Callback {
    private FrameLayout frame;
    private Pad pad;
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
            pad=new Pad();frame.addView(pad,-1,-1);frame.addView(loading,-1,-1);
            if(!active)compatibility.onPause();
        });
    }
    private boolean active,attached,started,ready;
    private static final java.util.concurrent.ExecutorService loader=java.util.concurrent.Executors.newSingleThreadExecutor();
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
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
                        try(FileInputStream in=new FileInputStream(f)){Ps2Disc.validate(in.getChannel());}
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
                    pad=new Pad();frame.addView(pad,-1,-1);ready=true;frame.requestLayout();
                });
            }catch(Exception|LinkageError e){runOnUiThread(this::failure);}
        });
    }
    @Override public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);
        if(focus)getWindow().getDecorView().setSystemUiVisibility(5894);
        else reset();
    }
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
        if(compatibility!=null){compatibility.resetInput();pad.clear();return;}
        if(!ready)return;
        pad.clear();
        for(int i=4;i<20;i++)InputManager.setButtonState(i,false);
        for(int i=0;i<4;i++)InputManager.setAxisState(i,0);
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
        int id=code(e.getKeyCode());
        if(started&&id>=0){
            if(e.getRepeatCount()==0)InputManager.setButtonState(id,e.getAction()==ACTION_DOWN);
            return true;
        }
        return super.dispatchKeyEvent(e);
    }
    private int hat;
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e){
        if(compatibility!=null&&e.isFromSource(InputDevice.SOURCE_JOYSTICK)){compatibility.stick(e);return true;}
        if(!started||!e.isFromSource(InputDevice.SOURCE_JOYSTICK))return super.dispatchGenericMotionEvent(e);
        int[] axes={0,1,11,14};
        for(int i=0;i<4;i++){
            float x=e.getAxisValue(axes[i]);InputManager.setAxisState(i,Math.abs(x)>.16f?x:0);
        }
        float x=e.getAxisValue(MotionEvent.AXIS_HAT_X),y=e.getAxisValue(MotionEvent.AXIS_HAT_Y);
        int next=(x<-.5?64:x>.5?128:0)|(y<-.5?16:y>.5?32:0)|
            (e.getAxisValue(MotionEvent.AXIS_LTRIGGER)>.45?1<<15:0)|
            (e.getAxisValue(MotionEvent.AXIS_RTRIGGER)>.45?1<<18:0);
        for(int i=4;i<20;i++)if(((next^hat)&(1<<i))!=0)InputManager.setButtonState(i,(next&(1<<i))!=0);
        hat=next;return true;
    }
    @SuppressLint({"ViewConstructor","ClickableViewAccessibility"})
    private final class Pad extends View {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        final String[] labels={"↑","↓","←","→","SEL","START","□","△","○","×","L1","L2","L3","R1","R2","R3"};
        final float[] xs={83,83,31,135,37,-37,-135,-83,-31,-83,32,89,144,-32,-89,-144};
        final float[] ys={208,312,260,260,362,362,260,208,260,312,44,44,44,44,44,44};
        float scale;
        int down;
        Pad(){super(Ps2Player.this);setContentDescription("Controle virtual de PS2");}
        void clear(){down=0;hat=0;invalidate();}
        float x(int i){return xs[i]*scale+(xs[i]<0?getWidth():0);}
        protected void onDraw(Canvas c){
            scale=getHeight()/400f;p.setTextAlign(Paint.Align.CENTER);
            for(int i=0;i<16;i++){
                if(compatibility!=null&&i!=2&&i!=3&&i!=9)continue;
                float x=x(i),y=ys[i]*scale,r=23*scale;
                p.setStyle(Paint.Style.FILL);p.setColor((down&(1<<i))==0?0x8a071328:0xda258fc8);c.drawCircle(x,y,r,p);
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(scale*1.35f);p.setColor(0xb6e4f6ff);c.drawCircle(x,y,r,p);
                p.setStyle(Paint.Style.FILL);p.setTextSize(scale*(labels[i].length()==1?26:11));
                c.drawText(labels[i],x,y-(p.ascent()+p.descent())/2,p);
            }
        }
        public boolean onTouchEvent(MotionEvent ev){
            if(!started&&compatibility==null)return true;
            int next=0,action=ev.getActionMasked();
            if(action!=MotionEvent.ACTION_CANCEL&&action!=MotionEvent.ACTION_UP)
                for(int j=0;j<ev.getPointerCount();j++){
                    if(action==MotionEvent.ACTION_POINTER_UP&&j==ev.getActionIndex())continue;
                    for(int i=0;i<16;i++)if(Math.hypot(ev.getX(j)-x(i),ev.getY(j)-ys[i]*scale)<26*scale){
                        next|=1<<i;break;
                    }
                }
            if(compatibility!=null)compatibility.virtual(next);
            else for(int i=0;i<16;i++)if(((next^down)&(1<<i))!=0)InputManager.setButtonState(i+4,(next&(1<<i))!=0);
            down=next;invalidate();return true;
        }
    }
}
