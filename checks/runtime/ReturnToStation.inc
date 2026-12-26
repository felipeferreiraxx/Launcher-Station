    // This activity only plays games. Keep configuration and navigation in Station.
    private final android.os.Handler stationTimer=new android.os.Handler(android.os.Looper.getMainLooper());
    private int stationMenuFrames;
    private final Runnable stationPoll=new Runnable(){
        public void run(){
            if(isFinishing()||isDestroyed()||shuttingDown)return;
            if(NativeApp.isAtTopLevel()){
                if(++stationMenuFrames>=2){stationLeave();return;}
            }else stationMenuFrames=0;
            stationTimer.postDelayed(this,125);
        }
    };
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
        File system=new File(save,"PSP/SYSTEM");
        if(!system.isDirectory()&&!system.mkdirs())return;
        File ini=new File(system,"ppsspp.ini");
        if(ini.length()>1048576)return;
        android.util.AtomicFile file=new android.util.AtomicFile(ini);
        java.io.FileOutputStream out=null;
        try{
            String text=ini.exists()?new String(file.readFully(),java.nio.charset.StandardCharsets.UTF_8):"";
            String section="(?im)^\\s*\\[Control\\]\\s*$";
            String key="(?im)^[ \\t]*ShowTouchPause[ \\t]*=.*$";
            if(java.util.regex.Pattern.compile(key).matcher(text).find())
                text=text.replaceAll(key,"ShowTouchPause = False");
            else if(java.util.regex.Pattern.compile(section).matcher(text).find())
                text=text.replaceFirst(section,"[Control]\nShowTouchPause = False\n");
            else text+="\n[Control]\nShowTouchPause = False\n";
            out=file.startWrite();out.write(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            file.finishWrite(out);
        }catch(java.io.IOException e){if(out!=null)file.failWrite(out);}
    }
    private void stationExitButton(){
        android.widget.TextView exit=new android.widget.TextView(this);
        float d=getResources().getDisplayMetrics().density;
        exit.setText("‹  Station");exit.setTextSize(12);exit.setTextColor(0xefffffff);
        exit.setGravity(android.view.Gravity.CENTER);
        exit.setBackgroundColor(0x60041324);exit.setContentDescription("Voltar à Station");
        exit.setFocusable(false);exit.setOnClickListener(v->stationLeave());
        addContentView(exit,new android.widget.FrameLayout.LayoutParams((int)(90*d),(int)(38*d),
            android.view.Gravity.CENTER_HORIZONTAL|android.view.Gravity.TOP));
    }
