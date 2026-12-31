    // This activity only plays games. Keep configuration and navigation in Station.
    private final android.os.Handler stationTimer=new android.os.Handler(android.os.Looper.getMainLooper());
    private int stationMenuFrames;
    private boolean stationEntered;
    private final Runnable stationPoll=new Runnable(){
        public void run(){
            if(isFinishing()||isDestroyed()||shuttingDown)return;
            if(NativeApp.isAtTopLevel()){
                if(++stationMenuFrames>=(stationEntered?2:24)){stationLeave();return;}
            }else {stationEntered=true;stationMenuFrames=0;}
            stationTimer.postDelayed(this,125);
        }
    };
    @android.annotation.TargetApi(33)
    private static final class StationBack33 {
        static void install(NativeActivity activity) {
            activity.getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_OVERLAY,activity::stationLeave);
        }
    }
    private void stationWatch(){
        stationTimer.removeCallbacks(stationPoll);
        stationMenuFrames=0;
        stationTimer.postDelayed(stationPoll,800);
    }
    private void stationLeave(){
        if(isFinishing()||isDestroyed()||shuttingDown)return;
        stationTimer.removeCallbacks(stationPoll);
        processCommand("finish","");
    }
    @Override public void onBackPressed(){stationLeave();}
    private boolean stationBack(android.view.KeyEvent event){
        int k=event.getKeyCode();
        if(k!=KeyEvent.KEYCODE_BACK&&k!=KeyEvent.KEYCODE_ESCAPE&&k!=KeyEvent.KEYCODE_MENU
            &&k!=KeyEvent.KEYCODE_BUTTON_MODE)return false;
        if(event.isAltPressed()||event.isFromSource(android.view.InputDevice.SOURCE_MOUSE))return false;
        if(event.getAction()==KeyEvent.ACTION_UP&&!event.isCanceled())stationLeave();
        return true;
    }
    private void stationOptions(File save){
        stationSkin=false;
        File system=new File(save,"PSP/SYSTEM");
        if(!system.isDirectory()&&!system.mkdirs())return;
        File[] perGame=system.listFiles((dir,name)->name.toLowerCase(java.util.Locale.ROOT).endsWith("_ppsspp.ini"));
        if(perGame==null)return;
        for(File ini:perGame)if(!stationHideNative(ini))return;
        stationSkin=stationHideNative(new File(system,"ppsspp.ini"));
    }
    private boolean stationHideNative(File ini){
        if(ini.length()>1048576)return false;
        android.util.AtomicFile file=new android.util.AtomicFile(ini);
        java.io.FileOutputStream out=null;
        try{
            String text;
            try{text=new String(file.readFully(),java.nio.charset.StandardCharsets.UTF_8);}
            catch(java.io.FileNotFoundException missing){if(ini.exists())return false;text="";}
            String clean=app.launcherstation.mobile.StationTouchConfig.apply(text);
            if(clean.equals(text))return true;
            out=file.startWrite();
            out.write(clean.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            file.finishWrite(out);out=null;
            return clean.equals(new String(file.readFully(),java.nio.charset.StandardCharsets.UTF_8));
        }catch(java.io.IOException e){if(out!=null)file.failWrite(out);return false;}
    }
    // NativeActivity reuses its static initialized engine after Activity recreation.
    private static boolean stationSkin;
    private app.launcherstation.mobile.StationPad stationPad;
    private void stationDetachPad(){
        if(stationPad==null)return;
        stationPad.clear();
        android.view.ViewParent parent=stationPad.getParent();
        if(parent instanceof android.view.ViewGroup)((android.view.ViewGroup)parent).removeView(stationPad);
        stationPad=null;
    }
    private boolean stationBackInstalled;
    private void stationExitButton(){
        if(android.os.Build.VERSION.SDK_INT>=33&&!stationBackInstalled){
            StationBack33.install(this);stationBackInstalled=true;
        }
        if(stationPad!=null&&stationPad.getParent()!=null)return;
        stationDetachPad();
        if(stationSkin){
            stationPad=new app.launcherstation.mobile.StationPad(this,
                app.launcherstation.mobile.StationPad.Mode.PSP,
                new app.launcherstation.mobile.StationPad.Sink(){
                    final int[] axes={android.view.MotionEvent.AXIS_X,android.view.MotionEvent.AXIS_Y};
                    final float[] values=new float[2];
                    public void buttons(int before,int after){
                        int changed=before^after;
                        for(int i=0;i<16;i++){
                            if((changed&(1<<i))==0)continue;
                            int key=app.launcherstation.mobile.StationPad.pspKey(i);
                            if(key==0)continue;
                            if((after&(1<<i))!=0)NativeApp.keyDown(NativeApp.DEVICE_ID_PAD_0,key,false);
                            else NativeApp.keyUp(NativeApp.DEVICE_ID_PAD_0,key);
                        }
                    }
                    public void stick(float x,float y){
                        values[0]=x;values[1]=y;
                        NativeApp.joystickAxis(NativeApp.DEVICE_ID_PAD_0,axes,values,2);
                    }
                },this::stationLeave);
            addContentView(stationPad,new android.widget.FrameLayout.LayoutParams(-1,-1));
            return;
        }
        // Keep the native pad and a way out if storage is unavailable.
        android.widget.TextView exit=new android.widget.TextView(this);
        float d=getResources().getDisplayMetrics().density;
        exit.setText("‹  Station");exit.setTextSize(12);exit.setTextColor(0xefffffff);
        exit.setGravity(android.view.Gravity.CENTER);
        exit.setBackgroundColor(0x60041324);exit.setContentDescription("Voltar à Station");
        exit.setFocusable(false);exit.setOnClickListener(v->stationLeave());
        addContentView(exit,new android.widget.FrameLayout.LayoutParams((int)(90*d),(int)(38*d),
            android.view.Gravity.CENTER_HORIZONTAL|android.view.Gravity.TOP));
    }
