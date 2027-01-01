package app.launcherstation.mobile;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import org.ppsspp.ppsspp.PairService;

/** Only the foreground window accepts devices. Each surface and each button stream
 * belongs to exactly one private service. No capture or overlay permission. */
public final class PairActivity extends Activity {
    final Lane[] lane={new Lane(0),new Lane(1)};
    PadPair pads;
    final Handler main=new Handler(Looper.getMainLooper());
    boolean closing;
    int dp(int n){return Math.round(getResources().getDisplayMetrics().density*n);}
    class Lane implements ServiceConnection,SurfaceHolder.Callback {
        final int p;
        TextView status;
        SurfaceHolder holder;
        Messenger service;
        boolean bound,ready,sent;
        int buttons,hat,last;
        float x,y;
        Lane(int p){this.p=p;}
        final Messenger reply=new Messenger(new Handler(Looper.getMainLooper(),msg->{
            if(msg.what==2){ready=true;display();send(true);}
            if(msg.what==3)error();
            return true;
        }));
        void display(){
            if(status==null)return;
            boolean here=pads.seats.id[p]>=0;
            status.setText("J"+(p+1)+"    "+(!ready?"Iniciando PSP…":here?pads.name(p):"Reconecte o controle"));
            status.setTextColor(!here?0xffffbe75:p==0?0xff78ebff:0xffc5a2ff);
        }
        public void onServiceConnected(ComponentName name,IBinder b){service=new Messenger(b);boot();}
        public void onServiceDisconnected(ComponentName name){if(!closing)error();}
        public void onBindingDied(ComponentName name){if(!closing)error();}
        public void surfaceCreated(SurfaceHolder h){holder=h;boot();}
        public void surfaceChanged(SurfaceHolder h,int f,int w,int hgt){}
        public void surfaceDestroyed(SurfaceHolder h){holder=null;if(!closing&&sent)finish();}
        void boot(){
            if(sent||closing||service==null||holder==null)return;
            Message m=Message.obtain(null,1);m.replyTo=reply;
            Bundle data=new Bundle();
            data.putParcelable("surface",holder.getSurface());data.putString("path",getIntent().getStringExtra("path"));
            data.putInt("profile",getIntent().getIntExtra("profile",0));m.setData(data);
            try{service.send(m);sent=true;}catch(RemoteException e){error();}
        }
        void send(boolean force){
            int mask=pads.mask(p,buttons|hat);
            if(!ready||closing||(!force&&mask==last))return;
            last=mask;Message m=Message.obtain(null,2,mask,0);
            Bundle data=new Bundle();data.putFloat("x",x);data.putFloat("y",y);m.setData(data);
            try{service.send(m);}catch(RemoteException e){error();}
        }
        void reset(){buttons=hat=0;x=y=0;send(true);display();}
    }
    void error(){
        if(!closing&&!isFinishing()){Toast.makeText(this,"Não foi possível manter os dois PSP. Tente o modo solo.",Toast.LENGTH_LONG).show();finish();}
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON|WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().getDecorView().setSystemUiVisibility(5894);
        pads=new PadPair(this,getIntent(),()->{for(Lane l:lane)l.reset();});
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(0xff050c17);
        LinearLayout top=new LinearLayout(this);
        LinearLayout play=new LinearLayout(this);play.setGravity(Gravity.CENTER);
        root.addView(top,-1,dp(36));root.addView(play,new LinearLayout.LayoutParams(-1,0,1));
        TextView hint=new TextView(this);hint.setGravity(Gravity.CENTER);hint.setTextColor(0xffa4b8d4);hint.setTextSize(12);
        hint.setText("Ad hoc local     •     J1 cria a sala      /      J2 entra      •     Voltar encerra as duas telas");
        root.addView(hint,-1,dp(30));setContentView(root);
        for(Lane l:lane){
            l.status=new TextView(this);l.status.setSingleLine(true);l.status.setTextSize(14);l.status.setGravity(Gravity.CENTER);
            l.status.setTypeface(Typeface.DEFAULT_BOLD);l.display();
            top.addView(l.status,new LinearLayout.LayoutParams(0,-1,1));
            FrameLayout wrap=new FrameLayout(this);play.addView(wrap,new LinearLayout.LayoutParams(0,-1,1));
            SurfaceView screen=new SurfaceView(this);screen.getHolder().setFixedSize(480,272);
            screen.getHolder().addCallback(l);
            wrap.addView(screen,new FrameLayout.LayoutParams(1,1,Gravity.CENTER));
            wrap.addOnLayoutChangeListener((v,left,t,r,b,ol,ot,or,ob)->{
                int w=Math.min(r-left-dp(4),(b-t)*480/272);
                if(w>0&&screen.getLayoutParams().width!=w)screen.setLayoutParams(new FrameLayout.LayoutParams(w,w*272/480,Gravity.CENTER));
            });
            Intent i=new Intent(this,l.p==0?PairService.Host.class:PairService.Guest.class);
            l.bound=bindService(i,l,BIND_AUTO_CREATE);
            if(!l.bound){error();return;}
        }
        pads.start();main.postDelayed(()->{if(!lane[0].ready||!lane[1].ready)error();},30000);
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        int k=e.getKeyCode();
        if(k==KeyEvent.KEYCODE_BACK||k==KeyEvent.KEYCODE_ESCAPE||k==KeyEvent.KEYCODE_BUTTON_MODE){
            if(e.getAction()==KeyEvent.ACTION_UP&&!e.isCanceled())finish();return true;
        }
        int p=pads.seats.index(e.getDeviceId());
        if(p<0)return super.dispatchKeyEvent(e);
        int b=PadPair.button(k);
        if(b>=0&&e.getRepeatCount()==0){
            if(e.getAction()==KeyEvent.ACTION_DOWN)lane[p].buttons|=1<<b;else lane[p].buttons&=~(1<<b);
            lane[p].send(false);
        }
        return b>=0||super.dispatchKeyEvent(e);
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e){
        int p=pads.seats.index(e.getDeviceId());
        if(p<0||!e.isFromSource(InputDevice.SOURCE_JOYSTICK))return super.dispatchGenericMotionEvent(e);
        Lane l=lane[p];l.hat=PadPair.hat(e);l.x=PadPair.axis(e,0);l.y=PadPair.axis(e,1);l.send(true);return true;
    }
    @Override protected void onPause(){for(Lane l:lane)l.reset();super.onPause();}
    @Override protected void onStop(){super.onStop();if(!isFinishing())finish();}
    @Override public void finish(){closing=true;super.finish();}
    @Override protected void onDestroy(){
        closing=true;main.removeCallbacksAndMessages(null);pads.stop();
        for(Lane l:lane)if(l.bound)unbindService(l);
        super.onDestroy();
    }
}