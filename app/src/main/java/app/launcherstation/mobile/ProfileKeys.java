package app.launcherstation.mobile;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import android.util.TypedValue;
import java.util.Locale;
import static android.view.KeyEvent.*;
import static app.launcherstation.mobile.InputRules.Option.*;

/** Self-contained name entry. The OS keyboard remains available for touch. */
@android.annotation.SuppressLint("ViewConstructor")
final class ProfileKeys extends LinearLayout {
    private final MainActivity a;
    private final UserScreen screen;
    private final TextView preview,count;
    private final StringBuilder draft;
    private final TextView[][] keys=new TextView[5][];
    private final float unit;
    private int row=2,col=0;
    private boolean upper,accent;
    private static final String[] BASIC={"1234567890","qwertyuiop","asdfghjklç","zxcvbnm-_."};
    private static final String[] ALT={"1234567890","áàãâéêíóôõ","úüçñèìòùäö","zxcvbnm-_."};
    private static final String[] ACTIONS={"Maiúsculas","Acentos","Espaço","Apagar","Concluir"};
    ProfileKeys(MainActivity a,UserScreen screen,String name,float scale){
        super(a);this.a=a;this.screen=screen;unit=scale;
        setOrientation(VERTICAL);setGravity(Gravity.CENTER);setBackgroundColor(0xf707101f);setClickable(true);
        draft=new StringBuilder(name);upper=name.isEmpty();
        LinearLayout heading=bar();
        put(heading,"Nome de usuário",21,388,38,Gravity.START|Gravity.CENTER_VERTICAL);
        count=put(heading,"",14,242,38,Gravity.END|Gravity.CENTER_VERTICAL);
        preview=put(bar(),"",22,630,47,Gravity.CENTER);
        preview.setBackground(shape(0x163ecaff,0x6698ccff));
        for(int r=0;r<5;r++){
            LinearLayout line=bar();
            keys[r]=new TextView[r==4?5:10];
            for(int k=0;k<keys[r].length;k++){
                final int rr=r,cc=k;
                TextView t=keys[r][k]=put(line,"",r==4?14:18,r==4?126:63,44,Gravity.CENTER);
                t.setFocusable(true);t.setSoundEffectsEnabled(false);
                t.setOnClickListener(v->{select(rr,cc);press();});
                t.setOnFocusChangeListener((v,on)->{if(on)select(rr,cc);});
            }
        }
        put(bar(),"L1   Aa      R1   Acentos      X   Apagar      Y   Espaço      Options   Concluir",13,630,30,Gravity.CENTER);
        TextView cancel=put(bar(),"Cancelar",14,154,35,Gravity.CENTER);
        cancel.setBackground(shape(0x1cffffff,0));cancel.setOnClickListener(v->screen.closeKeys(null));
        labels();refresh();style(keys[row][col],true);
        post(()->{if(isAttachedToWindow())keys[row][col].requestFocusFromTouch();});
    }
    private int px(float n){return Math.max(1,Math.round(n*unit));}
    private LinearLayout bar(){
        LinearLayout l=new LinearLayout(a);l.setGravity(Gravity.CENTER);
        addView(l,new LayoutParams(-2,-2));return l;
    }
    private TextView put(LinearLayout l,String s,int size,int w,int h,int gravity){
        TextView t=new TextView(a);t.setText(s);t.setTextColor(Color.WHITE);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(size));t.setTypeface(a.regular);
        t.setSingleLine();t.setGravity(gravity);
        LayoutParams p=new LayoutParams(px(w)-2*px(2),px(h)-2*px(2));p.setMargins(px(2),px(2),px(2),px(2));l.addView(t,p);
        return t;
    }
    private GradientDrawable shape(int fill,int edge){
        GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setCornerRadius(px(8));
        if(edge!=0)g.setStroke(px(1.4f),edge);return g;
    }
    private void style(TextView t,boolean on){
        t.setBackground(shape(on?0xffedfbff:t==keys[4][4]?0xff25669d:0x1dffffff,on?Color.WHITE:0));
        t.setTextColor(on?0xff071224:Color.WHITE);
    }
    private void labels(){
        for(int r=0;r<5;r++)for(int c=0;c<keys[r].length;c++){
            String s=r==4?ACTIONS[c]:String.valueOf((accent?ALT:BASIC)[r].charAt(c));
            if(r!=4&&upper)s=s.toUpperCase(Locale.ROOT);
            if(r==4&&c==0&&upper)s="Minúsculas";
            if(r==4&&c==1&&accent)s="Letras";
            keys[r][c].setText(s);style(keys[r][c],r==row&&c==col);
        }
    }
    private void select(int r,int c){
        if(row==r&&col==c)return;
        style(keys[row][col],false);row=r;col=c;
        style(keys[row][col],true);a.tone(a.move);
    }
    private void move(int dx,int dy){
        int r=Math.floorMod(row+dy,keys.length);
        int c=Math.floorMod((col+dx)*keys[r].length/keys[row].length,keys[r].length);
        select(r,c);keys[r][c].requestFocusFromTouch();
    }
    private int length(){return draft.codePointCount(0,draft.length());}
    private void refresh(){
        preview.setText(draft.toString()+"▏");count.setText(length()+" / 16");
        count.setTextColor(length()==16?0xffffd198:0xffacdfff);
    }
    private void append(String s){
        if(length()<16){draft.append(s);if(upper&&!s.equals(" ")){upper=false;labels();}refresh();}
    }
    private void action(int index){
        if(index==0){upper=!upper;labels();}
        if(index==1){accent=!accent;labels();}
        if(index==2)append(" ");
        if(index==3&&draft.length()>0){draft.setLength(draft.offsetByCodePoints(draft.length(),-1));refresh();}
        if(index==4){
            if(Players.normalize(draft.toString()).isEmpty()){count.setText("Digite um nome válido");return;}
            screen.closeKeys(draft.toString());
        }
    }
    private void press(){
        a.tone(a.click);
        if(row==4)action(col);else append(keys[row][col].getText().toString());
    }
    boolean key(KeyEvent k){
        int c=AccessoryInput.normalize(k.getKeyCode());
        if(c==KEYCODE_VOLUME_DOWN||c==KEYCODE_VOLUME_UP||c==KEYCODE_VOLUME_MUTE)return false;
        if(k.getAction()!=KeyEvent.ACTION_DOWN)return true;
        boolean repeat=k.getRepeatCount()!=0;
        if(c==KEYCODE_DPAD_LEFT)move(-1,0);
        else if(c==KEYCODE_DPAD_RIGHT)move(1,0);
        else if(c==KEYCODE_DPAD_UP)move(0,-1);
        else if(c==KEYCODE_DPAD_DOWN)move(0,1);
        else if(c==KEYCODE_DEL||c==KEYCODE_BUTTON_X)action(3);
        else if(!repeat){
            boolean swap=a.option(SWAP)==1;
            if(c==KEYCODE_ESCAPE||c==KEYCODE_BACK||c==(swap?KEYCODE_BUTTON_A:KEYCODE_BUTTON_B))screen.closeKeys(null);
            else if(c==(swap?KEYCODE_BUTTON_B:KEYCODE_BUTTON_A)||c==KEYCODE_DPAD_CENTER)press();
            else if(c==KEYCODE_BUTTON_L1)action(0);
            else if(c==KEYCODE_BUTTON_R1)action(1);
            else if(c==KEYCODE_BUTTON_Y||c==KEYCODE_SPACE)action(2);
            else if(c==KEYCODE_BUTTON_START||c==KEYCODE_ENTER||c==KEYCODE_NUMPAD_ENTER)action(4);
            else if(Character.isLetterOrDigit(k.getUnicodeChar()))append(new String(Character.toChars(k.getUnicodeChar())));
        }
        return true;
    }
}
