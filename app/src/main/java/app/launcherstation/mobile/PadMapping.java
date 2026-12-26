package app.launcherstation.mobile;

import android.view.*;
import android.widget.EditText;
import android.content.SharedPreferences;
import static android.view.KeyEvent.*;

/** Explicit, local bindings for one accessory per profile. Raw input always
 * reaches the diagnostic and mapping screens before translation. */
final class PadMapping {
    private static final int[] TARGETS={KEYCODE_BUTTON_A,KEYCODE_BUTTON_B,KEYCODE_DPAD_LEFT,
        KEYCODE_DPAD_RIGHT,KEYCODE_DPAD_UP,KEYCODE_DPAD_DOWN};
    private static final int[] MORE={KEYCODE_BUTTON_X,KEYCODE_BUTTON_Y,KEYCODE_BUTTON_L1,KEYCODE_BUTTON_R1,
        KEYCODE_BUTTON_L2,KEYCODE_BUTTON_R2,KEYCODE_BUTTON_START,KEYCODE_BUTTON_SELECT,KEYCODE_BUTTON_THUMBL,KEYCODE_BUTTON_THUMBR};
    private static final String[] NAMES={"X / Quadrado","Y / Triângulo","L1","R1","L2","R2","Start / Options","Select / Create","L3","R3"};
    static final String[] LABELS={"A / Cruz","B / Círculo","Esquerda","Direita","Cima","Baixo"};
    private static final String MAP="pad.buttons",DEVICE="pad.device";
    private final MainActivity a;
    private final String game;
    private int index=0,device=-1;
    private String target="";
    private final boolean extra;
    private final String mapKey,deviceKey;
    private final PadRules.Buttons slots;
    PadMapping(MainActivity a,String game,boolean extra){
        this.a=a;this.game=game;this.extra=extra;
        mapKey=MAP+(extra?"more.":"");deviceKey=DEVICE+(extra?"more.":"");
        slots=new PadRules.Buttons(extra?10:6);
    }
    static String id(KeyEvent event){
        InputDevice d=event.getDevice();
        if(d==null||d.isVirtual()||d.getDescriptor()==null)return "";
        return d.getDescriptor();
    }
    static boolean allowed(int key){
        return isGamepadButton(key)||key>=KEYCODE_DPAD_UP&&key<=KEYCODE_DPAD_CENTER||
            key>=KEYCODE_A&&key<=KEYCODE_Z||key>=KEYCODE_0&&key<=KEYCODE_9||
            key==KEYCODE_SPACE||key==KEYCODE_ENTER||key==KEYCODE_NUMPAD_ENTER;
    }
    String prompt(){return "Passo "+(index+1)+" de "+(extra?10:6)+"   ·   Pressione "+(extra?NAMES:LABELS)[index];}
    String name(){return target;}
    int sourceId(){return device;}
    boolean accept(int code,String source,int id){
        String other=extra?"":"more.";
        if(source.equals(a.prefs.getString(DEVICE+other+game,""))&&
                PadRules.Buttons.read(a.prefs.getString(MAP+other+game,""),extra?6:10).find(code)>=0)return false;
        if(source.isEmpty()||!allowed(code)||(!target.isEmpty()&&!target.equals(source))||!slots.put(index,code))return false;
        device=id;target=source;index++;return true;
    }
    void skip(){index++;}
    boolean done(){return index>=(extra?MORE:TARGETS).length;}
    static String scope(MainActivity a){
        String id=a.panel!=null?a.panel.game:a.userScreen!=null||a.hub!=null||a.page==2?"":a.selected;
        return id!=null&&a.controls.custom(id)&&(a.prefs.contains(MAP+id)||a.prefs.contains(MAP+"more."+id))?id:"";
    }
    void save(){
        if(!target.isEmpty())a.prefs.edit().putString(deviceKey+game,target).putString(mapKey+game,slots.save()).apply();
    }
    static void reset(SharedPreferences p,String id){p.edit().remove(DEVICE+id).remove(MAP+id).remove(DEVICE+"more."+id).remove(MAP+"more."+id).apply();}
    static KeyEvent translate(MainActivity a,KeyEvent k,View focus){
        if(a.panel!=null&&(a.panel.testing||a.panel.binding!=null))return k;
        if(!allowed(k.getKeyCode())||k.isAltPressed()||k.isMetaPressed()||k.isCtrlPressed())return k;
        if(focus instanceof EditText&&!isGamepadButton(k.getKeyCode())&&a.userScreen==null)return k;
        String s=scope(a),map=a.prefs.getString(MAP+s,""),more=a.prefs.getString(MAP+"more."+s,"");
        if(map.isEmpty()&&more.isEmpty())return k;
        String device=id(k);
        if(device.isEmpty())return k;
        int i=device.equals(a.prefs.getString(DEVICE+s,""))?PadRules.Buttons.read(map).find(k.getKeyCode()):-1;
        int[] codes=TARGETS;
        if(i<0&&device.equals(a.prefs.getString(DEVICE+"more."+s,""))){
            i=PadRules.Buttons.read(more,10).find(k.getKeyCode());codes=MORE;
        }
        if(i<0)return k;
        return new KeyEvent(k.getDownTime(),k.getEventTime(),k.getAction(),codes[i],k.getRepeatCount(),
            k.getMetaState(),k.getDeviceId(),k.getScanCode(),k.getFlags(),InputDevice.SOURCE_GAMEPAD);
    }
}
