package app.launcherstation.mobile;

import android.hardware.input.InputManager;
import android.os.SystemClock;
import android.view.*;
import static android.view.KeyEvent.*;
import static android.view.MotionEvent.*;
import static app.launcherstation.mobile.InputRules.Option.*;
import app.launcherstation.mobile.InputRules.Option;

/** Only Android foreground input. No raw USB, Bluetooth scanning or event injection. */
final class AccessoryInput implements InputManager.InputDeviceListener {
    private final MainActivity h;
    private InputManager manager;
    private long lastArrow,lastWheel;
    private int held,owner=-1;
    private final boolean[] axes=new boolean[2],buttons=new boolean[2];
    private final long[] triggered=new long[2];
    AccessoryInput(MainActivity host){h=host;}
    void start(){
        manager=h.getSystemService(InputManager.class);
        if(manager!=null)manager.registerInputDeviceListener(this,null);
        refresh();
    }
    void stop(){
        release();
        if(manager!=null)manager.unregisterInputDeviceListener(this);
        manager=null;
    }
    boolean connected;
    void refresh(){
        boolean now=false;
        if(manager!=null)for(int id:manager.getInputDeviceIds()){
            InputDevice d=manager.getInputDevice(id);
            if(d!=null&&!d.isVirtual()&&PadRules.direct(d.getSources())){now=true;break;}
        }
        if(connected!=now){
            connected=now;
            if(!now)h.padMode=false;
            if(h.home!=null)h.home.devices();
        }
        if(h.panel!=null)h.panel.devices();
        if(h.hub!=null)h.hub.devices();
    }
    @Override public void onInputDeviceAdded(int id){refresh();}
    @Override public void onInputDeviceRemoved(int id){
        if(owner==id)release();
        if(h.panel!=null)h.panel.disconnected(id);
        refresh();
    }
    @Override public void onInputDeviceChanged(int id){
        if(id==owner)release();
        if(h.panel!=null)h.panel.disconnected(id);
        refresh();
    }
    String devices(int group){
        if(manager==null)return "Conecte por Bluetooth ou USB";
        StringBuilder names=new StringBuilder();
        String directional="";
        for(int id:manager.getInputDeviceIds()){
            InputDevice d=manager.getInputDevice(id);
            if(d==null||d.isVirtual())continue;
            boolean pad=PadRules.direct(d.getSources());
            if(group==0&&PadRules.directionOnly(d.getSources(),d.getKeyboardType()==InputDevice.KEYBOARD_TYPE_ALPHABETIC))
                directional=d.getName();
            boolean match=group==0?pad:group==1?d.getKeyboardType()==InputDevice.KEYBOARD_TYPE_ALPHABETIC:
                d.supportsSource(InputDevice.SOURCE_MOUSE)||d.supportsSource(InputDevice.SOURCE_TOUCHPAD);
            if(!match)continue;
            if(names.length()>0)names.append("  ·  ");
            names.append(d.getName());
        }
        if(group==0&&names.length()==0)return directional.isEmpty()?"Android  ·  Nenhum controle identificado":"Direcional detectado  ·  "+directional;
        return names.length()==0?"Nenhum dispositivo detectado  ·  Bluetooth ou USB":"Conectado  ·  "+names;
    }
    void release(){
        held=0;owner=-1;
        triggered[0]=triggered[1]=0;lastArrow=0;
        axes[0]=axes[1]=buttons[0]=buttons[1]=false;
        if(h.window!=null)h.window.removeCallbacks(repeat);
    }
    private final Runnable repeat=new Runnable(){
        public void run(){
            if(held==0||h.isDestroyed()||(!h.hasWindowFocus()&&!dialogOpen())){release();return;}
            direction(held);
            if(held!=0)h.window.postDelayed(this,InputRules.interval(h.option(REPEAT)));
        }
    };
    private boolean dialogOpen(){return h.dialog!=null&&h.dialog.isShowing();}
    private void direction(int d){
        h.sendDirection(d==-1?KEYCODE_DPAD_LEFT:d==1?KEYCODE_DPAD_RIGHT:d==-2?KEYCODE_DPAD_UP:KEYCODE_DPAD_DOWN);
    }
    private void tab(int d){
        if(h.panel!=null){
            AccessoryPanel p=h.panel;
            if(p.testing||p.binding!=null)return;
            p.show(Math.floorMod(p.section+d,p.game.isEmpty()?5:3));
            p.entries[p.section].requestFocus();
        }else h.tab(h.page+d);
    }
    private void shift(int d,int action){
        if(h.hub!=null||h.userScreen!=null||action==2||dialogOpen())return;
        if(h.panel!=null||h.page!=0||action==1)tab(d);
        else h.step(d);
    }
    private void trigger(int index,boolean analog,boolean pressed){
        boolean before=axes[index]||buttons[index];
        if(analog)axes[index]=pressed;else buttons[index]=pressed;
        long now=SystemClock.uptimeMillis();
        if(pressed&&!before&&now-triggered[index]>85){
            triggered[index]=now;shift(index==0?-1:1,h.option(TRIGGERS));
        }
    }
    private void mapped(Option binding){
        if(h.panel!=null||dialogOpen())return;
        MainActivity.Entry e=h.atHome()&&!h.home.onTool()?h.current():null;
        switch(h.option(binding)){
            case 0:if(e!=null)h.gameOptions(e);break;
            case 1:if(e!=null)h.favorite(e);break;
            case 2:h.quick();break;
            case 3:h.lookup(false);break;
            case 4:h.settings();break;
            case 5:if(e!=null){h.launch(e);}break;
            default:break;
        }
    }
    static int normalize(int code){
        switch(code){
            case KEYCODE_BUTTON_1:return KEYCODE_BUTTON_A;
            case KEYCODE_BUTTON_2:return KEYCODE_BUTTON_B;
            case KEYCODE_BUTTON_3:return KEYCODE_BUTTON_X;
            case KEYCODE_BUTTON_4:return KEYCODE_BUTTON_Y;
            case KEYCODE_BUTTON_5:return KEYCODE_BUTTON_L1;
            case KEYCODE_BUTTON_6:return KEYCODE_BUTTON_R1;
            case KEYCODE_BUTTON_7:return KEYCODE_BUTTON_L2;
            case KEYCODE_BUTTON_8:return KEYCODE_BUTTON_R2;
            case KEYCODE_BUTTON_9:return KEYCODE_BUTTON_SELECT;
            case KEYCODE_BUTTON_10:return KEYCODE_BUTTON_START;
            case KEYCODE_BUTTON_11:return KEYCODE_BUTTON_THUMBL;
            case KEYCODE_BUTTON_12:return KEYCODE_BUTTON_THUMBR;
            default:return code;
        }
    }
    private void confirm(){
        View v=h.getCurrentFocus();
        if(v!=null&&v.isClickable()&&v.isEnabled()){v.performClick();return;}
        if(h.home.activateTool())return;
        if(h.atHome()&&!h.home.onTool()&&h.current()!=null){h.launch(h.current());}
        else h.sendDirection(KEYCODE_DPAD_CENTER);
    }
    boolean key(KeyEvent k){
        int code=normalize(k.getKeyCode());
        boolean down=k.getAction()==KeyEvent.ACTION_DOWN,first=down&&k.getRepeatCount()==0;
        boolean pad=k.isFromSource(InputDevice.SOURCE_GAMEPAD)||k.isFromSource(InputDevice.SOURCE_DPAD)||isGamepadButton(code);
        if(down){h.padMode=pad;h.keyMode=!pad&&k.isFromSource(InputDevice.SOURCE_KEYBOARD);}
        if(h.panel!=null&&h.panel.handle(k))return true;
        if(code==KEYCODE_ESCAPE){
            if(k.getAction()==KeyEvent.ACTION_UP)h.navigateBack();
            return true;
        }
        boolean plain=!k.isCtrlPressed()&&!k.isAltPressed()&&!k.isMetaPressed();
        if(code==KEYCODE_BUTTON_A||code==KEYCODE_BUTTON_B){
            if(first){
                if((code==KEYCODE_BUTTON_A)!=(h.option(SWAP)==1))confirm();
                else if(h.atHome())h.finish();else h.navigateBack();
            }
            return true;
        }
        if(plain&&(code==KEYCODE_ENTER||code==KEYCODE_NUMPAD_ENTER||code==KEYCODE_DPAD_CENTER||code==KEYCODE_SPACE)){
            if(first)confirm();
            return true;
        }
        if(code==KEYCODE_BUTTON_L2||code==KEYCODE_BUTTON_R2){
            if(owner!=k.getDeviceId()){release();owner=k.getDeviceId();}
            trigger(code==KEYCODE_BUTTON_L2?0:1,false,down);return true;
        }
        if(code==KEYCODE_BUTTON_L1||code==KEYCODE_BUTTON_R1){
            if(first&&h.option(SHOULDERS)==1)tab(code==KEYCODE_BUTTON_L1?-1:1);
            return true;
        }
        if(plain&&code==KEYCODE_TAB&&h.option(TABS)==1){
            if(first)tab(k.isShiftPressed()?-1:1);return true;
        }
        Option bind=code==KEYCODE_BUTTON_X?PAD_X:code==KEYCODE_BUTTON_Y?PAD_Y:
            code==KEYCODE_BUTTON_START?PAD_START:code==KEYCODE_BUTTON_SELECT?PAD_SELECT:
            code==KEYCODE_BUTTON_THUMBL?L3:code==KEYCODE_BUTTON_THUMBR?R3:null;
        if(bind!=null){if(first)mapped(bind);return true;}
        if(!down)return false;
        int ch=Character.toUpperCase(k.getUnicodeChar());
        if(plain&&first&&h.panel==null){
            if(ch==h.option(MENU)){h.quick();return true;}
            if(ch==h.option(ADD)){h.choose();return true;}
            if(h.atHome()&&!h.home.onTool()&&h.current()!=null){
                if(ch==h.option(PLAY)){h.launch(h.current());return true;}
                if(ch==h.option(FAVORITE)){h.favorite(h.current());return true;}
            }
        }
        int arrow=code;
        if(plain&&h.option(WASD)==1){
            if(ch=='A')arrow=KEYCODE_DPAD_LEFT;
            if(ch=='D')arrow=KEYCODE_DPAD_RIGHT;
            if(ch=='W')arrow=KEYCODE_DPAD_UP;
            if(ch=='S')arrow=KEYCODE_DPAD_DOWN;
        }
        if(arrow>=KEYCODE_DPAD_UP&&arrow<=KEYCODE_DPAD_RIGHT){
            long now=SystemClock.uptimeMillis();
            if(!first&&now-lastArrow<InputRules.interval(h.option(pad?REPEAT:KEY_SPEED)))return true;
            lastArrow=now;
            if(code!=arrow){
                    direction(arrow==KEYCODE_DPAD_LEFT?-1:arrow==KEYCODE_DPAD_RIGHT?1:arrow==KEYCODE_DPAD_UP?-2:2);
                return true;
            }
            return h.arrows(arrow);
        }
        return false;
    }
    static boolean padMotion(MotionEvent m){
        return PadRules.motion(m.getSource())&&!m.isFromSource(InputDevice.SOURCE_MOUSE)
            &&!m.isFromSource(InputDevice.SOURCE_TOUCHSCREEN);
    }
    private static InputDevice.MotionRange range(MotionEvent e,int axis){
        InputDevice d=e.getDevice();
        if(d==null)return null;
        InputDevice.MotionRange r=d.getMotionRange(axis,e.getSource());
        if(r==null&&PadRules.direct(d.getSources()))r=d.getMotionRange(axis,InputDevice.SOURCE_JOYSTICK);
        return r;
    }
    private static float value(MotionEvent e,int axis,boolean trigger,boolean useFlat){
        float v=e.getAxisValue(axis);
        InputDevice.MotionRange r=range(e,axis);
        if(r==null)return trigger?PadRules.pressure(v,0,1):PadRules.signed(v,-1,1,0);
        if(trigger)return PadRules.pressure(v,r.getMin(),r.getMax());
        return PadRules.signed(v,r.getMin(),r.getMax(),useFlat?r.getFlat():0);
    }
    static float axis(MotionEvent e,boolean right,boolean vertical){return axis(e,right,vertical,false);}
    private static float axis(MotionEvent e,boolean right,boolean vertical,boolean useFlat){
        int key=vertical?AXIS_Y:AXIS_X;
        if(right){
            boolean pair=range(e,AXIS_Z)!=null&&range(e,AXIS_RZ)!=null;
            boolean alternate=range(e,AXIS_RX)!=null&&range(e,AXIS_RY)!=null;
            boolean useZ=pair||!alternate&&(e.getAxisValue(AXIS_Z)!=0||e.getAxisValue(AXIS_RZ)!=0);
            key=useZ?(vertical?AXIS_RZ:AXIS_Z):(vertical?AXIS_RY:AXIS_RX);
        }
        return value(e,key,false,useFlat);
    }
    static float pressure(MotionEvent m,int side){
        return Math.max(value(m,side==0?AXIS_LTRIGGER:AXIS_RTRIGGER,true,false),
            value(m,side==0?AXIS_BRAKE:AXIS_GAS,true,false));
    }
    boolean motion(MotionEvent m){
        if(h.panel!=null&&h.panel.motion(m))return true;
        if(padMotion(m)){
            if(m.getActionMasked()!=MotionEvent.ACTION_MOVE){
                if(m.getActionMasked()==MotionEvent.ACTION_CANCEL&&m.getDeviceId()==owner)release();
                return m.getActionMasked()==MotionEvent.ACTION_CANCEL;
            }
            h.padMode=true;h.keyMode=false;
            if(owner!=m.getDeviceId()){release();owner=m.getDeviceId();}
            int stick=h.option(STICK);
            int dir=PadRules.choose(m.getAxisValue(AXIS_HAT_X),m.getAxisValue(AXIS_HAT_Y),
                axis(m,stick==1,false,true),axis(m,stick==1,true,true),stick,h.option(ZONE),
                h.option(INVERT_X)==1,h.option(INVERT_Y)==1,held);
            if(dir!=held){
                h.window.removeCallbacks(repeat);held=dir;
                if(dir!=0){
                    direction(dir);
                    if(held!=0)h.window.postDelayed(repeat,Math.max(270,InputRules.interval(h.option(REPEAT))+130));
                }
            }
            if(owner==m.getDeviceId()&&h.hub==null&&h.userScreen==null&&!dialogOpen()){
                for(int side=0;side<2;side++)trigger(side,true,InputRules.pressed(pressure(m,side),axes[side]));
            }
            return true;
        }
        if(h.userScreen!=null||!m.isFromSource(InputDevice.SOURCE_MOUSE)||dialogOpen())return false;
        if(m.getActionMasked()==ACTION_BUTTON_PRESS){
            int button=m.getActionButton();
            if(button==BUTTON_TERTIARY&&h.panel==null){mapped(MIDDLE);return true;}
            if((button==BUTTON_BACK||button==BUTTON_FORWARD)&&h.option(SIDE)!=2){
                shift(button==BUTTON_BACK?-1:1,h.option(SIDE));return true;
            }
        }
        if(m.getActionMasked()==ACTION_SCROLL&&h.atHome()&&h.option(WHEEL)==1){
            int d=InputRules.scroll(m.getAxisValue(AXIS_VSCROLL),m.getAxisValue(AXIS_HSCROLL),h.option(REVERSE)==1);
            long now=SystemClock.uptimeMillis();
            if(d!=0&&now-lastWheel>=InputRules.interval(h.option(WHEEL_SPEED))){
                lastWheel=now;shift(d,0);
            }
            return true;
        }
        return false;
    }
}
