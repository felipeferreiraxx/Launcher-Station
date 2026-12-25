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
    static final String[] LABELS={"A / Cruz","B / Círculo","Esquerda","Direita","Cima","Baixo"};
    private static final String MAP="pad.buttons",DEVICE="pad.device";
    private final MainActivity a;
    private final String game;
    private int index=0,device=-1;
    private String target="";
    private final PadRules.Buttons slots=new PadRules.Buttons();
    PadMapping(MainActivity a,String game){this.a=a;this.game=game;}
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
    String prompt(){return "Passo "+(index+1)+" de 6   ·   Pressione "+LABELS[index];}
    String name(){return target;}
    int sourceId(){return device;}
    boolean accept(int code,String source,int id){
        if(source.isEmpty()||!allowed(code)||(!target.isEmpty()&&!target.equals(source))||!slots.put(index,code))return false;
        device=id;target=source;index++;return true;
    }
    void skip(){index++;}
    boolean done(){return index>=TARGETS.length;}
    static String scope(MainActivity a){
        String id=a.panel!=null?a.panel.game:a.userScreen!=null||a.hub!=null||a.page==2?"":a.selected;
        return id!=null&&a.controls.custom(id)&&a.prefs.contains(MAP+id)?id:"";
    }
    void save(){
        if(!target.isEmpty())a.prefs.edit().putString(DEVICE+game,target).putString(MAP+game,slots.save()).apply();
    }
    static void reset(SharedPreferences p,String id){p.edit().remove(DEVICE+id).remove(MAP+id).apply();}
    static KeyEvent translate(MainActivity a,KeyEvent k,View focus){
        if(a.panel!=null&&(a.panel.testing||a.panel.binding!=null))return k;
        if(!allowed(k.getKeyCode())||k.isAltPressed()||k.isMetaPressed()||k.isCtrlPressed())return k;
        if(focus instanceof EditText&&!isGamepadButton(k.getKeyCode()))return k;
        String s=scope(a),map=a.prefs.getString(MAP+s,"");
        if(map.isEmpty())return k;
        String device=id(k);
        if(device.isEmpty()||!device.equals(a.prefs.getString(DEVICE+s,"")))return k;
        int i=PadRules.Buttons.read(map).find(k.getKeyCode());
        if(i<0)return k;
        return new KeyEvent(k.getDownTime(),k.getEventTime(),k.getAction(),TARGETS[i],k.getRepeatCount(),
            k.getMetaState(),k.getDeviceId(),k.getScanCode(),k.getFlags(),InputDevice.SOURCE_GAMEPAD);
    }
}
