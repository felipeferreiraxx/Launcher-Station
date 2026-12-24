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
    private void refresh(){if(h.panel!=null)h.panel.devices();}
    @Override public void onInputDeviceAdded(int id){refresh();}
    @Override public void onInputDeviceRemoved(int id){release();refresh();}
    @Override public void onInputDeviceChanged(int id){if(id==owner)release();refresh();}
    String devices(int group){
        if(manager==null)return "Conecte por Bluetooth ou USB";
        StringBuilder names=new StringBuilder();
        for(int id:manager.getInputDeviceIds()){
            InputDevice d=manager.getInputDevice(id);
            if(d==null||d.isVirtual())continue;
            boolean pad=d.supportsSource(InputDevice.SOURCE_GAMEPAD)||d.supportsSource(InputDevice.SOURCE_JOYSTICK);
            boolean match=group==0?pad:group==1?d.getKeyboardType()==InputDevice.KEYBOARD_TYPE_ALPHABETIC:
                d.supportsSource(InputDevice.SOURCE_MOUSE)||d.supportsSource(InputDevice.SOURCE_TOUCHPAD);
            if(!match)continue;
            if(names.length()>0)names.append("  ·  ");
            names.append(d.getName());
        }
        return names.length()==0?"Nenhum dispositivo detectado  ·  Bluetooth ou USB":"Conectado  ·  "+names;
    }
    void release(){
        held=0;owner=-1;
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
        if(h.arcade!=null){h.arcade.move(d);return;}
        h.sendDirection(d==-1?KEYCODE_DPAD_LEFT:d==1?KEYCODE_DPAD_RIGHT:d==-2?KEYCODE_DPAD_UP:KEYCODE_DPAD_DOWN);
    }
    private void tab(int d){
        if(h.arcade!=null||h.pairs!=null)return;
        if(h.panel!=null){
            AccessoryPanel p=h.panel;
            if(p.testing||p.binding!=null)return;
            p.show(Math.floorMod(p.section+d,p.game.isEmpty()?5:3));
            p.entries[p.section].requestFocus();
        }else h.tab(h.page+d);
    }
    private void shift(int d,int action){
        if(action==2||dialogOpen())return;
        if(h.arcade!=null){direction(d);return;}
        if(h.pairs!=null){direction(d);return;}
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
        if(h.panel!=null||h.pairs!=null||dialogOpen())return;
        if(h.arcade!=null){
            if(binding==PAD_START&&h.arcade.racing)h.arcade.performClick();
            else if(binding==PAD_X&&!h.arcade.racing)h.arcade.extra();
            return;
        }
        MainActivity.Entry e=h.atHome()?h.current():null;
        switch(h.option(binding)){
            case 0:if(e!=null)h.gameOptions(e);break;
            case 1:if(e!=null)h.favorite(e);break;
            case 2:h.quick();break;
            case 3:h.lookup(false);break;
            case 4:h.settings();break;
            case 5:if(e!=null){h.tone(h.openSound);h.launch(e);}break;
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
        if(h.arcade!=null){h.arcade.performClick();return;}
        View v=h.getCurrentFocus();
        if(v!=null&&v.isClickable()&&v.isEnabled()){v.performClick();return;}
        if(h.atHome()&&h.current()!=null){h.tone(h.openSound);h.launch(h.current());}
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
            owner=k.getDeviceId();trigger(code==KEYCODE_BUTTON_L2?0:1,false,down);return true;
        }
        if(code==KEYCODE_BUTTON_L1||code==KEYCODE_BUTTON_R1){
            if(first&&h.option(SHOULDERS)==1)tab(code==KEYCODE_BUTTON_L1?-1:1);
            return true;
        }
        if(plain&&code==KEYCODE_TAB&&h.option(TABS)==1&&h.arcade==null&&h.pairs==null){
            if(first)tab(k.isShiftPressed()?-1:1);return true;
        }
        Option bind=code==KEYCODE_BUTTON_X?PAD_X:code==KEYCODE_BUTTON_Y?PAD_Y:
            code==KEYCODE_BUTTON_START?PAD_START:code==KEYCODE_BUTTON_SELECT?PAD_SELECT:
            code==KEYCODE_BUTTON_THUMBL?L3:code==KEYCODE_BUTTON_THUMBR?R3:null;
        if(bind!=null){if(first)mapped(bind);return true;}
        if(!down)return false;
        int ch=Character.toUpperCase(k.getUnicodeChar());
        if(plain&&first&&h.arcade!=null){
            if(ch=='H'&&!h.arcade.racing){h.arcade.extra();return true;}
            if(ch==h.option(PLAY)){confirm();return true;}
        }
        if(plain&&first&&h.arcade==null&&h.pairs==null&&h.panel==null){
            if(ch==h.option(MENU)){h.quick();return true;}
            if(ch==h.option(ADD)){h.choose();return true;}
            if(h.atHome()&&h.current()!=null){
                if(ch==h.option(PLAY)){h.tone(h.openSound);h.launch(h.current());return true;}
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
            if(h.arcade!=null||code!=arrow){
                direction(arrow==KEYCODE_DPAD_LEFT?-1:arrow==KEYCODE_DPAD_RIGHT?1:arrow==KEYCODE_DPAD_UP?-2:2);
                return true;
            }
            return h.arrows(arrow);
        }
        return false;
    }
    static float axis(MotionEvent m,boolean right,boolean vertical){
        if(!right)return m.getAxisValue(vertical?AXIS_Y:AXIS_X);
        float x=m.getAxisValue(AXIS_Z),y=m.getAxisValue(AXIS_RZ);
        if(x!=0||y!=0)return vertical?y:x;
        return m.getAxisValue(vertical?AXIS_RY:AXIS_RX);
    }
    static float pressure(MotionEvent m,int side){
        return Math.max(m.getAxisValue(side==0?AXIS_LTRIGGER:AXIS_RTRIGGER),m.getAxisValue(side==0?AXIS_BRAKE:AXIS_GAS));
    }
    boolean motion(MotionEvent m){
        if(h.panel!=null&&h.panel.motion(m))return true;
        if(m.isFromSource(InputDevice.SOURCE_CLASS_JOYSTICK)){
            if(m.getActionMasked()!=MotionEvent.ACTION_MOVE){release();return true;}
            h.padMode=true;h.keyMode=false;
            if(owner!=m.getDeviceId()){release();owner=m.getDeviceId();}
            int stick=h.option(STICK);
            int dir=InputRules.stick(m.getAxisValue(AXIS_HAT_X),m.getAxisValue(AXIS_HAT_Y),
                axis(m,stick==1,false),axis(m,stick==1,true),stick,h.option(ZONE),
                h.option(INVERT_X)==1,h.option(INVERT_Y)==1);
            if(dir!=held){
                h.window.removeCallbacks(repeat);held=dir;
                if(dir!=0){
                    direction(dir);
                    if(held!=0)h.window.postDelayed(repeat,Math.max(270,InputRules.interval(h.option(REPEAT))+130));
                }
            }
            for(int side=0;side<2;side++)trigger(side,true,InputRules.pressed(pressure(m,side),axes[side]));
            return true;
        }
        if(!m.isFromSource(InputDevice.SOURCE_MOUSE)||dialogOpen())return false;
        if(m.getActionMasked()==ACTION_BUTTON_PRESS){
            int button=m.getActionButton();
            if(button==BUTTON_TERTIARY&&h.panel==null&&h.pairs==null){mapped(MIDDLE);return true;}
            if((button==BUTTON_BACK||button==BUTTON_FORWARD)&&h.option(SIDE)!=2){
                shift(button==BUTTON_BACK?-1:1,h.option(SIDE));return true;
            }
        }
        if(m.getActionMasked()==ACTION_SCROLL&&(h.atHome()||h.arcade!=null)&&h.option(WHEEL)==1){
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
