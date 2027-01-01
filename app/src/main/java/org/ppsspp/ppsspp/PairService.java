package org.ppsspp.ppsspp;

import android.app.Service;
import android.content.*;
import android.os.*;
import android.view.Surface;
import android.system.Os;
import android.opengl.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import app.launcherstation.mobile.StationPad;
import static android.opengl.EGL14.*;

/** Bound, same-UID only. One Android process and one EGL producer per PSP. */
public abstract class PairService extends Service {
    public static final class Host extends PairService {}
    public static final class Guest extends PairService {}
    private final boolean guest=this instanceof Guest;
    private Messenger client;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private boolean started;
    private volatile boolean ready,ending;
    private int previous;
    private final int[] axes={0,1};
    private final float[] values={0,0};
    private Surface screen;
    private Callbacks bridge;
    private final Messenger endpoint=new Messenger(new Handler(Looper.getMainLooper(),msg->{
        if(msg.sendingUid!=android.os.Process.myUid()||ending)return true;
        Bundle b=msg.getData();
        if(msg.what==1&&!started&&msg.replyTo!=null){
            started=true;client=msg.replyTo;
            try{
                b.setClassLoader(Surface.class.getClassLoader());
                screen=b.getParcelable("surface");boot(b.getString("path"),b.getInt("profile"));
            }catch(Exception|LinkageError e){fail(e);}
        }else if(msg.what==2&&ready){
            int mask=msg.arg1;
            for(int i=0;i<16;i++)if(((previous^mask)&(1<<i))!=0){
                int key=StationPad.pspKey(i);
                if(key!=0){
                    if((mask&(1<<i))!=0)NativeApp.keyDown(NativeApp.DEVICE_ID_PAD_0,key,false);
                    else NativeApp.keyUp(NativeApp.DEVICE_ID_PAD_0,key);
                }
            }
            previous=mask;values[0]=b.getFloat("x");values[1]=b.getFloat("y");
            NativeApp.joystickAxis(NativeApp.DEVICE_ID_PAD_0,axes,values,2);
        }
        return true;
    }));
    public IBinder onBind(Intent intent){return endpoint.getBinder();}
    private void report(int code){
        try{if(!ending&&client!=null)client.send(Message.obtain(null,code));}catch(RemoteException ignored){}
    }
    private void fail(Throwable t){android.util.Log.e("StationPair","engine",t);report(3);}
    // Reuse upstream's exact JNI storage callback signatures. No activity window is launched.
    static final class Callbacks extends PpssppActivity {
        PairService owner;
        void attach(PairService s){owner=s;attachBaseContext(s);}
        @Override public void postCommand(String cmd,String arg){
            if("finish".equals(cmd))owner.report(3);
        }
        @Override public String getDebugString(String name){return "";}
    }
    private void boot(String path,int profile)throws Exception {
        if(guest)Os.setenv("STATION_SECOND_PSP","1",true);
        File game=new File(path).getCanonicalFile();
        boolean document=path.startsWith("content://")&&path.indexOf('"')<0&&path.indexOf('\\')<0;
        if(!document&&(!game.isFile()||!game.getParentFile().equals(new File(getNoBackupFilesDir(),"psp-"+profile).getCanonicalFile())
           ||!game.getName().matches("[a-f0-9-]{36}[.](iso|cso)")))throw new IOException("Game");
        File root=new File(getFilesDir(),"duo-"+profile+"/"+(guest?"p2":"p1"));
        File save=new File(root,"memory"),system=new File(save,"PSP/SYSTEM"),cache=new File(root,"cache");
        Files.createDirectories(system.toPath());Files.createDirectories(cache.toPath());
        Files.write(new File(root,"memstick_dir.txt").toPath(),save.getAbsolutePath().getBytes(StandardCharsets.UTF_8));
        String conf="[General]\nCheckForNewVersion = False\nEnableCheats = False\n"+
            "[Graphics]\nGraphicsBackend = 0 (OPENGL)\nInternalResolution = 1\nAutoFrameSkip = True\nFrameSkip = 1\n"+
            "[SystemParam]\nNickName = Station J"+(guest?"2":"1")+"\nMacAddress = 02:30:08:00:00:0"+(guest?"2":"1")+"\n"+
            "[Sound]\nEnable = "+(guest?"False":"True")+"\n[Control]\nShowTouchControls = False\nTouchButtonOpacity = 0\n"+
            "[Network]\nEnableWlan = True\nEnableAdhocServer = "+(guest?"False":"True")+
            "\nproAdhocServer = 127.0.0.1\nPortOffset = 10000\nEnableUPnP = False\nDontDownloadInfraJson = True\n";
        Files.write(new File(system,"ppsspp.ini").toPath(),conf.getBytes(StandardCharsets.UTF_8));
        bridge=new Callbacks();bridge.attach(this);
        TextRenderer.init(this);bridge.registerCallbacks();
        NativeApp.setDisplayParameters(480,272,160,60);
        NativeApp.audioConfig(256,48000);
        NativeApp.init(Build.MANUFACTURER+":"+Build.MODEL,0,"pt_BR",getApplicationInfo().sourceDir,root.getAbsolutePath(),
            save.getAbsolutePath(),save.getAbsolutePath(),getApplicationInfo().nativeLibraryDir,"",cache.getAbsolutePath(),
            "--pause-menu-exit \""+(document?path:game.getAbsolutePath())+"\"",Build.VERSION.SDK_INT,Build.BOARD);
        if(!"true".equalsIgnoreCase(NativeApp.queryConfig("androidJavaGL")))throw new IOException("OpenGL required");
        NativeApp.audioInit();NativeApp.computeDesiredBackbufferDimensions();
        NativeApp.backbufferResize(480,272,1);NativeApp.resume();
        new Thread(this::render,"StationPSP").start();
    }
    private void render(){
        try{
            EGLDisplay d=eglGetDisplay(EGL_DEFAULT_DISPLAY);
            int[] n=new int[2];
            if(!eglInitialize(d,n,0,n,1))throw new IOException("eglInitialize");
            int[] spec={EGL_SURFACE_TYPE,EGL_WINDOW_BIT,EGL_RENDERABLE_TYPE,EGL_OPENGL_ES2_BIT,EGL_RED_SIZE,8,
                EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,EGL_DEPTH_SIZE,24,EGL_STENCIL_SIZE,8,EGL_NONE};
            EGLConfig[] cfg=new EGLConfig[1];
            if(!eglChooseConfig(d,spec,0,cfg,0,1,n,0)||n[0]<1)throw new IOException("EGL config");
            EGLContext c=eglCreateContext(d,cfg[0],EGL_NO_CONTEXT,new int[]{EGL_CONTEXT_CLIENT_VERSION,3,EGL_NONE},0);
            EGLSurface window=eglCreateWindowSurface(d,cfg[0],screen,new int[]{EGL_NONE},0);
            if(c==EGL_NO_CONTEXT||window==EGL_NO_SURFACE||!eglMakeCurrent(d,window,window,c))throw new IOException("EGL window "+eglGetError());
            NativeRenderer renderer=new NativeRenderer(bridge);
            if(!renderer.displayInit())throw new IOException("displayInit");
            ready=true;report(2);
            while(!ending){
                renderer.displayRender();
                if(!eglSwapBuffers(d,window))break;
            }
            if(!ending)report(3);
        }catch(Exception|LinkageError e){fail(e);}
    }
    @Override public void onDestroy(){
        ending=true;
        if(ready)NativeApp.pause();
        if(screen!=null)screen.release();
        super.onDestroy();
        // Each dedicated process is disposable. Do not reuse native globals for the next disc.
        android.os.Process.killProcess(android.os.Process.myPid());
    }
}