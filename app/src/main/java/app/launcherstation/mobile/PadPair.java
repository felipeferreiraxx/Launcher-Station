package app.launcherstation.mobile;

import android.content.*;
import android.hardware.input.InputManager;
import android.view.*;
import java.util.*;

final class PadPair implements InputManager.InputDeviceListener {
    final Seats seats=new Seats();
    final int[][] map={Seats.mapping(),Seats.mapping()};
    final InputManager manager;
    final Runnable changed;
    static final String[] labels={"↑","↓","←","→","Select","Start","X / □","Y / △","B / ○","A / ×","L1","L2","L3","R1","R2","R3"};
    static final int[] codes={19,20,21,22,109,108,99,100,97,96,102,104,106,103,105,107};
    PadPair(Context context,Intent in,Runnable changed){
        manager=context.getSystemService(InputManager.class);this.changed=changed;
        if(in!=null)for(int p=0;p<2;p++){
            seats.id[p]=in.getIntExtra("seat"+p,-1);
            String descriptor=in.getStringExtra("descriptor"+p);
            if(descriptor!=null)seats.last[p]=descriptor;
            int[] m=in.getIntArrayExtra("mapping"+p);
            if(m!=null&&m.length==16)map[p]=m;
        }
        seats.refresh(live());
    }
    static Map<Integer,String> live(){
        Map<Integer,String> devices=new TreeMap<>();
        for(int id:InputDevice.getDeviceIds()){
            InputDevice d=InputDevice.getDevice(id);
            if(d!=null&&!d.isVirtual()&&PadRules.direct(d.getSources()))devices.put(id,d.getDescriptor());
        }
        return devices;
    }
    void start(){manager.registerInputDeviceListener(this,null);refresh();}
    void stop(){manager.unregisterInputDeviceListener(this);}
    void refresh(){
        int a=seats.id[0],b=seats.id[1];
        seats.refresh(live());if(a!=seats.id[0]||b!=seats.id[1])changed.run();
    }
    public void onInputDeviceAdded(int id){refresh();}
    public void onInputDeviceRemoved(int id){refresh();}
    public void onInputDeviceChanged(int id){refresh();}
    String name(int p){
        InputDevice d=seats.id[p]<0?null:InputDevice.getDevice(seats.id[p]);
        return d==null?"Conecte um controle":d.getName();
    }
    static int button(int key){
        for(int i=0;i<16;i++)if(codes[i]==key)return i;
        return -1;
    }
    int mask(int p,int raw){
        int result=0;
        for(int i=0;i<16;i++)if((raw&(1<<i))!=0)result|=1<<map[p][i];
        return result;
    }
    static float axis(MotionEvent e,int i){
        float v=e.getAxisValue(i);return Math.abs(v)<.16f?0:Math.max(-1,Math.min(1,v));
    }
    static int hat(MotionEvent e){
        float x=axis(e,15),y=axis(e,16);
        return (x<-.5?4:x>.5?8:0)|(y<-.5?1:y>.5?2:0)|
          (Math.max(axis(e,17),axis(e,23))>.45?1<<11:0)|(Math.max(axis(e,18),axis(e,22))>.45?1<<14:0);
    }
    void load(SharedPreferences prefs){
        for(int p=0;p<2;p++)for(int i=0;i<16;i++)
            Seats.assign(map[p],i,prefs.getInt("pad308."+p+"."+i,i));
    }
    void save(SharedPreferences prefs){
        SharedPreferences.Editor edit=prefs.edit();
        for(int p=0;p<2;p++)for(int i=0;i<16;i++)edit.putInt("pad308."+p+"."+i,map[p][i]);
        edit.apply();
    }
    void put(Intent intent){
        for(int p=0;p<2;p++)intent.putExtra("seat"+p,seats.id[p]).putExtra("descriptor"+p,seats.last[p]).putExtra("mapping"+p,map[p]);
    }
}