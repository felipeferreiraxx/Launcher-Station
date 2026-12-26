package app.launcherstation.mobile;

/** Pure rules shared by the foreground controller and its tests. */
public final class PadRules {
    private PadRules(){}
    // Android InputDevice source masks, including the source class bits.
    static final int GAMEPAD=0x401, DPAD=0x201, JOYSTICK=0x1000010;
    static boolean has(int sources,int mask){return (sources&mask)==mask;}
    static boolean motion(int sources){
        return has(sources,0x10)||has(sources,GAMEPAD)||has(sources,DPAD);
    }
    static boolean direct(int sources){return has(sources,GAMEPAD)||has(sources,JOYSTICK);}
    static boolean directionOnly(int sources,boolean alphabetic){
        return !direct(sources)&&!alphabetic&&has(sources,DPAD);
    }
    static float signed(float v,float min,float max,float flat){
        if(!Float.isFinite(v)||!Float.isFinite(min)||!Float.isFinite(max)||min>=max)return 0;
        float center=min<0&&max>0?0:(min+max)*.5f;
        if(!Float.isFinite(center)||Math.abs(v-center)<=Math.max(0,flat))return 0;
        float norm=(v-center)/(v<center?center-min:max-center);
        return Float.isFinite(norm)?Math.max(-1,Math.min(1,norm)):0;
    }
    static float pressure(float v,float min,float max){
        if(!Float.isFinite(v)||!Float.isFinite(min)||!Float.isFinite(max)||min>=max)return 0;
        float norm=(v-min)/(max-min);
        return Float.isFinite(norm)?Math.max(0,Math.min(1,norm)):0;
    }
    // Lower the release threshold only on the active axis. A direction change
    // must still cross the activation threshold, and the hat takes priority.
    static int choose(float hx,float hy,float x,float y,int stick,int zone,boolean flipX,boolean flipY,int previous){
        int hat=InputRules.direction(hx,hy,35);
        if(hat!=0||stick==2)return hat;
        if(!Float.isFinite(x)||!Float.isFinite(y))return 0;
        if(flipX)x=-x;if(flipY)y=-y;
        float primary=Math.abs(previous)==1?x:y,other=Math.abs(previous)==1?y:x;
        float limit=InputRules.Option.ZONE.check(zone)/100f;
        if(previous!=0&&primary*Math.signum(previous)>=limit*.78f&&Math.abs(other)<Math.max(limit,Math.abs(primary)+.08f))return previous;
        return InputRules.direction(x,y,zone);
    }
    static boolean matches(int v1,int p1,int v2,int p2){
        return v1>0&&p1>0&&v1==v2&&p1==p2;
    }
    static String usb(boolean supported,boolean readable,int devices,int hid,int matches){
        if(!readable)return "USB  ·  Leitura indisponível neste Android.";
        if(matches>0)return "USB  ·  Controle com identificação compatível na porta. Teste os botões.";
        if(devices>0)return "USB  ·  "+devices+" acessório(s) visível(is), "+hid+" HID. Controle USB sem correspondência.";
        return supported?"USB  ·  Nenhum acessório visível. Teste o cabo de dados direto ou outra porta do hub.":
            "USB  ·  Este Android não informa suporte a USB host (OTG).";
    }
    static final class Buttons {
        private final int[] slots;
        Buttons(){this(6);}
        Buttons(int size){slots=new int[size];}
        boolean put(int i,int code){
            if(i<0||i>=slots.length||code<=0)return false;
            int old=find(code);
            if(old>=0&&old!=i)return false;
            slots[i]=code;return true;
        }
        int find(int code){if(code>0)for(int i=0;i<slots.length;i++)if(slots[i]==code)return i;return -1;}
        int get(int i){return slots[i];}
        String save(){
            StringBuilder b=new StringBuilder();
            for(int i:slots)b.append(i).append(',');
            return b.toString();
        }
        static Buttons read(String s){return read(s,6);}
        static Buttons read(String s,int n){
            Buttons out=new Buttons(n);
            if(s==null||s.length()>72)return out;
            String[] raw=s.split(",",-1);
            if(raw.length!=n+1||!raw[n].isEmpty())return out;
            try{
                for(int i=0;i<n;i++){
                    int value=Integer.parseInt(raw[i]);
                    if(value!=0&&!out.put(i,value))return new Buttons(n);
                }
            }catch(NumberFormatException ex){return new Buttons(n);}
            return out;
        }
    }
}
